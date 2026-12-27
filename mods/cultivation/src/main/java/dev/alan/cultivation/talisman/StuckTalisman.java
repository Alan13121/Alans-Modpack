package dev.alan.cultivation.talisman;

import dev.alan.cultivation.pet.Pets;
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

/** A talisman on a block: a trap, or one end of a passage. Saved with the world; it hardly does anything by itself, so that there may be hundreds. */
public final class StuckTalisman extends Entity {
    /** Ticks between two looks whether the block is still there. */
    private static final int CHECK = 10;
    private static final double HALF_WIDTH = 0.28, HALF_HEIGHT = 0.42, THICK = 0.04;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(StuckTalisman.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FACE = SynchedEntityData.defineId(StuckTalisman.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> OWNER = SynchedEntityData.defineId(StuckTalisman.class, EntityDataSerializers.STRING);
    /** Set by the client: whether its own player could tear this one off right now. Any other time the crosshair goes through to the block. */
    public static Predicate<StuckTalisman> within = sheet -> false;

    private BlockPos block = BlockPos.ZERO;
    private int quality = 1;
    private float attack;
    private @Nullable UUID owner;
    /** Who stood on a passage last tick: arriving must not send anyone straight back. */
    final Set<UUID> standing = new HashSet<>();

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
        discard();
    }

    private boolean tear(Player player) {
        if (!belongsTo(player) || isRemoved()) return false;
        if (player instanceof ServerPlayer server) {
            if (!server.hasInfiniteMaterials()) TalismanArts.giveBack(server, talisman(), quality);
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
        data.define(OWNER, "");
    }

    @Override protected void addAdditionalSaveData(ValueOutput output) {
        output.store("talisman", Talisman.CODEC, talisman());
        output.store("face", Direction.CODEC, face());
        output.store("block", BlockPos.CODEC, block);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
        output.putInt("quality", quality);
        output.putFloat("attack", attack);
    }

    @Override protected void readAdditionalSaveData(ValueInput input) {
        entityData.set(KIND, input.read("talisman", Talisman.CODEC).orElse(Talisman.BLADES).ordinal());
        entityData.set(FACE, input.read("face", Direction.CODEC).orElse(Direction.UP).get3DDataValue());
        block = input.read("block", BlockPos.CODEC).orElse(blockPosition());
        Optional<UUID> id = input.read("owner", UUIDUtil.CODEC);
        id.ifPresent(this::setOwner);
        quality = Math.clamp(input.getIntOr("quality", 1), 1, Tracing.MAX_QUALITY);
        attack = input.getFloatOr("attack", 0);
        setPos(position());
    }
}
