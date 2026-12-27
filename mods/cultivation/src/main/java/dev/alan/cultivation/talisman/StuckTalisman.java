package dev.alan.cultivation.talisman;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.secret.SecretRealms;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A talisman on a block: a trap, one end of a passage, or several that have become a combination. Saved with the world; it hardly does anything by itself, so that there may be hundreds. */
public final class StuckTalisman extends Entity {
    /** Ticks between two looks whether the block is still there. */
    private static final int CHECK = 10;
    private static final double HALF_WIDTH = 0.28, HALF_HEIGHT = 0.42, THICK = 0.04;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(StuckTalisman.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FACE = SynchedEntityData.defineId(StuckTalisman.class, EntityDataSerializers.INT);
    /** 0 for none, otherwise one more than its order. */
    private static final EntityDataAccessor<Integer> COMBO = SynchedEntityData.defineId(StuckTalisman.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> OWNER = SynchedEntityData.defineId(StuckTalisman.class, EntityDataSerializers.STRING);
    /** Set by the client: whether its own player could tear this one off right now. Any other time the crosshair goes through to the block. */
    public static Predicate<StuckTalisman> within = sheet -> false;

    private BlockPos block = BlockPos.ZERO;
    private int quality = 1;
    private float attack;
    /** When it was put there. */
    private long placed;
    /** What else a combination was made of. */
    private final List<Paper> others = new ArrayList<>();
    private @Nullable UUID owner;
    /** Who stood on a passage last tick: arriving must not send anyone straight back. */
    final Set<UUID> standing = new HashSet<>();

    private record Paper(Talisman talisman, int quality, float attack) {
        static final Codec<Paper> CODEC = RecordCodecBuilder.create(i -> i.group(Talisman.CODEC.fieldOf("talisman").forGetter(Paper::talisman),
            Codec.intRange(1, Tracing.MAX_QUALITY).fieldOf("quality").forGetter(Paper::quality), Codec.FLOAT.fieldOf("attack").forGetter(Paper::attack)).apply(i, Paper::new));
    }

    public StuckTalisman(EntityType<? extends StuckTalisman> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static StuckTalisman put(ServerLevel level, ServerPlayer owner, Talisman talisman, int quality, BlockHitResult hit) {
        var sheet = new StuckTalisman(TalismanContent.STUCK, level);
        sheet.block = hit.getBlockPos().immutable();
        sheet.quality = quality;
        sheet.attack = TalismanArts.attack(owner);
        sheet.placed = level.getGameTime();
        sheet.entityData.set(KIND, talisman.ordinal());
        sheet.entityData.set(FACE, hit.getDirection().get3DDataValue());
        sheet.setOwner(owner.getUUID());
        Vec3 at = hit.getLocation().add(hit.getDirection().getUnitVec3().scale(0.01));
        sheet.snapTo(at.x, at.y, at.z, owner.getYRot(), 0);
        level.addFreshEntity(sheet);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 1.3f);
        if (talisman == Talisman.PASSAGE) Passages.opened(level, owner, sheet);
        return sheet;
    }

    // --- combinations

    /** The latest one of this player on that side of the block that becomes something new together with this kind. */
    static @Nullable StuckTalisman partner(ServerLevel level, ServerPlayer owner, Talisman added, BlockHitResult hit) {
        return level.getEntitiesOfClass(StuckTalisman.class, new AABB(hit.getBlockPos()).inflate(0.5), s -> s.beside(hit.getBlockPos(), hit.getDirection(), owner.getUUID()) && Combo.of(s.talisman(), added, true) != null).stream()
            .max(Comparator.<StuckTalisman>comparingLong(s -> s.placed).thenComparingInt(Entity::getId)).orElse(null);
    }

    /** Whether it is there, by itself. */
    private boolean beside(BlockPos where, Direction side, UUID whose) { return !isRemoved() && combo() == null && block.equals(where) && face() == side && whose.equals(owner); }

    /** All of its kind on the same side of the block join, except passages: each of those leads somewhere. */
    void combine(ServerLevel level, ServerPlayer owner, Talisman added, int quality) {
        Combo combo = Combo.of(talisman(), added, true);
        if (combo == null) return;
        if (talisman().element()) for (var other : level.getEntitiesOfClass(StuckTalisman.class, new AABB(block).inflate(0.5), s -> s != this && s.talisman() == talisman() && s.beside(block, face(), owner.getUUID()))) {
            others.add(new Paper(other.talisman(), other.quality, other.attack));
            other.discard();
        }
        others.add(new Paper(added, quality, TalismanArts.attack(owner)));
        // A stone from the floor flies the way its owner looked.
        setYRot(owner.getYRot());
        entityData.set(COMBO, combo.ordinal() + 1);
        Traps.unloaded(this, level);
        Traps.set(this, level);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 1.3f);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.6f);
        level.sendParticles(ParticleTypes.ENCHANT, getX(), getY() + 0.3, getZ(), 20, 0.3, 0.3, 0.3, 0.2);
    }

    /** What it has become, or null. */
    public @Nullable Combo combo() {
        int combo = entityData.get(COMBO);
        return combo <= 0 || combo > Combo.values().length ? null : Combo.values()[combo - 1];
    }

    /** Whether it waits for enemies. */
    boolean waits() { return talisman().element() || combo() != null; }

    /** Whether it does anything at all to this one. */
    boolean fits(ServerLevel level, Mob mob) {
        Combo combo = combo();
        if (combo == null) return true;
        if (!combo.harms() && Arrays.boss(mob)) return false;
        if (combo != Combo.INTO_THE_JAR) return true;
        var player = Blasts.player(level, owner);
        return (player == null || !SecretRealms.trying(player)) && Passages.leads(level.getServer(), getUUID()) != null;
    }

    /** Someone is near enough. */
    void spring(ServerLevel level, Mob mob) {
        Combo combo = combo();
        int best = quality, sheets = 1;
        float strongest = attack;
        for (Paper paper : others) {
            best = Math.max(best, paper.quality);
            strongest = Math.max(strongest, paper.attack);
            if (paper.talisman == talisman()) sheets++;
        }
        if (combo == Combo.INTO_THE_JAR) {
            if (!Passages.send(level, mob, this)) return;
            // Only the binding one is used up.
            others.clear();
            entityData.set(COMBO, 0);
            Traps.unloaded(this, level);
            TalismanArts.bind(mob, owner, best, strongest);
            Combos.tried(Blasts.player(level, owner), combo);
            return;
        }
        Vec3 at = position().add(face().getUnitVec3().scale(0.6));
        discard();
        var blast = new Blasts.Blast(level, owner, at, null, talisman(), best, strongest, sheets, true);
        if (combo == null) Blasts.set(blast);
        else Combos.set(combo, blast, mob, face().getAxis().isHorizontal() ? face().getUnitVec3() : Vec3.directionFromRotation(0, getYRot()));
    }

    private void setOwner(UUID id) {
        owner = id;
        entityData.set(OWNER, id.toString());
    }

    public Talisman talisman() { return Talisman.values()[Math.clamp(entityData.get(KIND), 0, Talisman.values().length - 1)]; }
    public Direction face() { return Direction.from3DDataValue(entityData.get(FACE)); }
    public int quality() { return quality; }
    public BlockPos block() { return block; }
    @Nullable UUID owner() { return owner; }
    float attack() { return attack; }
    public boolean belongsTo(Player player) { return entityData.get(OWNER).equals(player.getStringUUID()); }

    /** Nothing of what other entities do each tick. */
    @Override public void tick() {
        if (!(level() instanceof ServerLevel level)) return;
        if ((tickCount + getId()) % CHECK == 0 && level.isLoaded(block) && level.getBlockState(block).getCollisionShape(level, block).isEmpty()) {
            drop(level);
            return;
        }
        if (talisman() == Talisman.PASSAGE && tickCount % 2 == 0) walk(level);
    }

    private void walk(ServerLevel level) {
        if (tickCount % 10 == 0) level.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 0.2, getZ(), 2, 0.2, 0.2, 0.2, 0.2);
        AABB plate = getBoundingBox().inflate(0.06);
        var present = new HashSet<UUID>();
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (player.isSpectator() || !player.isAlive() || !plate.intersects(Pets.space(player))) continue;
            present.add(player.getUUID());
            if (standing.add(player.getUUID())) Passages.travel(level, player, this);
        }
        standing.retainAll(present);
    }

    void drop(ServerLevel level) {
        spawnAtLocation(level, TalismanItem.stack(talisman(), quality, 1));
        for (Paper paper : others) spawnAtLocation(level, TalismanItem.stack(paper.talisman, paper.quality, 1));
        discard();
    }

    private boolean tear(Player player) {
        if (!belongsTo(player) || isRemoved()) return false;
        if (player instanceof ServerPlayer server) {
            if (!server.hasInfiniteMaterials()) {
                TalismanArts.giveBack(server, talisman(), quality);
                for (Paper paper : others) TalismanArts.giveBack(server, paper.talisman, paper.quality);
            }
            server.level().playSound(null, getX(), getY(), getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 0.8f);
            discard();
        }
        return true;
    }

    @Override public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        return hand == InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty() && tear(player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    /** A bare fist takes it off as well, instead of doing nothing. */
    @Override public boolean skipAttackInteraction(Entity source) {
        if (source instanceof Player player && player.getMainHandItem().isEmpty()) tear(player);
        return true;
    }

    @Override public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (reason.shouldDestroy() && level() instanceof ServerLevel level && talisman() == Talisman.PASSAGE) Passages.closed(level, getUUID());
    }

    /** In front of its block: what others take for the eyes may lie inside of it, where it is dark. */
    @Override public Vec3 getLightProbePosition(float partial) { return position().add(face().getUnitVec3().scale(0.2)); }
    @Override public boolean isPickable() { return level().isClientSide() && within.test(this); }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean ignoreExplosion(Explosion explosion) { return true; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IMMOVEABLE; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }

    /** As flat as it looks. Asked for the first time by the super constructor, before there is any data. */
    @Override protected AABB makeBoundingBox(Vec3 at) {
        if (entityData == null) return super.makeBoundingBox(at);
        return switch (face().getAxis()) {
            case X -> new AABB(at.x - THICK, at.y - HALF_HEIGHT, at.z - HALF_WIDTH, at.x + THICK, at.y + HALF_HEIGHT, at.z + HALF_WIDTH);
            case Y -> new AABB(at.x - HALF_HEIGHT, at.y - THICK, at.z - HALF_HEIGHT, at.x + HALF_HEIGHT, at.y + THICK, at.z + HALF_HEIGHT);
            case Z -> new AABB(at.x - HALF_WIDTH, at.y - HALF_HEIGHT, at.z - THICK, at.x + HALF_WIDTH, at.y + HALF_HEIGHT, at.z + THICK);
        };
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (FACE.equals(accessor)) setPos(position());
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(KIND, 0);
        data.define(FACE, Direction.UP.get3DDataValue());
        data.define(COMBO, 0);
        data.define(OWNER, "");
    }

    @Override protected void addAdditionalSaveData(ValueOutput output) {
        output.store("talisman", Talisman.CODEC, talisman());
        output.store("face", Direction.CODEC, face());
        output.store("block", BlockPos.CODEC, block);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
        output.putInt("quality", quality);
        output.putFloat("attack", attack);
        output.putLong("placed", placed);
        if (combo() == null) return;
        output.store("combo", Combo.CODEC, combo());
        output.store("others", Paper.CODEC.listOf(), List.copyOf(others));
    }

    @Override protected void readAdditionalSaveData(ValueInput input) {
        entityData.set(KIND, input.read("talisman", Talisman.CODEC).orElse(Talisman.BLADES).ordinal());
        entityData.set(FACE, input.read("face", Direction.CODEC).orElse(Direction.UP).get3DDataValue());
        block = input.read("block", BlockPos.CODEC).orElse(blockPosition());
        Optional<UUID> id = input.read("owner", UUIDUtil.CODEC);
        id.ifPresent(this::setOwner);
        quality = Math.clamp(input.getIntOr("quality", 1), 1, Tracing.MAX_QUALITY);
        attack = input.getFloatOr("attack", 0);
        // The two below are missing in worlds from before there were combinations.
        placed = input.getLongOr("placed", 0);
        others.clear();
        others.addAll(input.read("others", Paper.CODEC.listOf()).orElse(List.of()));
        entityData.set(COMBO, input.read("combo", Combo.CODEC).map(c -> c.ordinal() + 1).orElse(0));
        setPos(position());
    }
}
