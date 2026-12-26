package dev.alan.cultivation.treasure;

import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayEye;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.Spells;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The heaven-turning seal on its way down, as wide as the ground it crushes. */
public final class SealEntity extends Entity {
    /** Ticks between two seals in an array. */
    static final int EVERY = 100;
    private static final int FALL = 10, REST = 10;
    private static final double HEIGHT = 16, RANGE = 32;
    private static final EntityDataAccessor<Integer> RADIUS = SynchedEntityData.defineId(SealEntity.class, EntityDataSerializers.INT);
    /** Element of the core set into it plus one, or 0; the client only shows its colour. */
    private static final EntityDataAccessor<Integer> CORE = SynchedEntityData.defineId(SealEntity.class, EntityDataSerializers.INT);
    /** The last seal of each player; the next one waits until it has landed. */
    private static final Map<UUID, SealEntity> THROWN = new HashMap<>();

    private @Nullable ServerPlayer owner;
    /** The array it belongs to, if any. */
    private @Nullable ArrayBlockEntity array;
    /** As it was when the seal was thrown. */
    private @Nullable Inlay inlay;
    /** What was looked at; it is hit even when it is no enemy. */
    private @Nullable LivingEntity aimed;
    private Vec3 ground = Vec3.ZERO;
    private float damage;

    public SealEntity(EntityType<? extends SealEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static void clear() { THROWN.clear(); }

    private static SealEntity drop(ServerLevel level, Vec3 ground, int radius, float damage, @Nullable Inlay inlay, @Nullable ServerPlayer owner) {
        var seal = new SealEntity(TreasureContent.SEAL_ENTITY, level);
        seal.entityData.set(RADIUS, radius);
        seal.ground = ground;
        seal.damage = damage * Inlay.factor(inlay);
        seal.set(inlay);
        seal.owner = owner;
        seal.snapTo(ground.x, ground.y + HEIGHT, ground.z, 0, 0);
        level.addFreshEntity(seal);
        level.playSound(null, ground.x, ground.y + 4, ground.z, SoundEvents.TRIDENT_RIPTIDE_3, SoundSource.PLAYERS, 1.2f, 0.5f);
        return seal;
    }

    static boolean strike(ServerPlayer player, int quality, @Nullable Inlay inlay) {
        SealEntity last = THROWN.get(player.getUUID());
        if (last != null && last.falling()) return false;
        var aim = Spells.aim(player, 1, 1, RANGE);
        Vec3 ground = aim.target() != null ? aim.target().position() : Spells.floor(aim, aim.aim());
        var seal = drop(player.level(), ground, Treasure.sealRadius(quality), Treasure.sealDamage(quality) + (float) Cultivations.attackBonus(player), inlay, player);
        seal.aimed = aim.target();
        THROWN.put(player.getUUID(), seal);
        return true;
    }

    public int radius() { return entityData.get(RADIUS); }

    private void set(@Nullable Inlay inlay) {
        this.inlay = inlay;
        entityData.set(CORE, inlay == null ? 0 : inlay.element().ordinal() + 1);
    }

    /** The element of the core set into it, on both sides. */
    public @Nullable Element core() { return entityData.get(CORE) == 0 ? null : Element.values()[entityData.get(CORE) - 1]; }

    private boolean falling() { return !isRemoved() && tickCount < FALL; }

    private boolean harms(LivingEntity victim) {
        if (array != null) return Arrays.hostile(victim);
        return owner != null && (victim == aimed ? Targets.canHit(owner, victim) : Targets.isEnemy(owner, victim));
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (tickCount >= FALL + REST) {
            discard();
            return;
        }
        if (tickCount > FALL) return;
        double t = (double) tickCount / FALL;
        setPos(ground.x, ground.y + HEIGHT * (1 - t * t), ground.z);
        if (tickCount == FALL) land(level);
    }

    private void land(ServerLevel level) {
        int r = radius();
        LivingEntity healed = array != null ? array.masterInside() : owner;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(ground, ground).inflate(r, r, r),
            e -> harms(e) && e.position().subtract(ground).horizontalDistance() <= r + e.getBbWidth() / 2)) {
            // What an array kills counts for whoever set it up.
            if (array != null && owner != null) victim.setLastHurtByPlayer(owner, 100);
            victim.damageCooldownTime = 0;
            Inlay.strike(inlay, level, victim, healed, () -> victim.hurtServer(level, array != null ? level.damageSources().magic() : level.damageSources().indirectMagic(this, owner), damage));
            if (Arrays.boss(victim)) continue;
            victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.3, 0, 0.3).add(0, 0.35, 0));
            victim.syncVelocity = true;
        }
        var under = level.getBlockState(BlockPos.containing(ground.x, ground.y - 0.5, ground.z));
        var dust = new BlockParticleOption(ParticleTypes.BLOCK, under.isAir() ? Blocks.STONE.defaultBlockState() : under);
        for (int i = 0, n = r * 14; i < n; i++) {
            double angle = Math.PI * 2 * i / n;
            level.sendParticles(dust, ground.x + Math.cos(angle) * r, ground.y + 0.2, ground.z + Math.sin(angle) * r, 3, 0.25, 0.2, 0.25, 0.15);
        }
        level.sendParticles(ParticleTypes.EXPLOSION, ground.x, ground.y + 0.5, ground.z, r * 2, r / 2.0, 0.2, r / 2.0, 0);
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.5f, 0.45f);
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 2f, 0.8f);
    }

    static final ArrayEye EYE = new ArrayEye() {
        @Override public void tick(ArrayBlockEntity array, ItemStack eye) {
            if (!(array.getLevel() instanceof ServerLevel level) || (level.getGameTime() + array.getBlockPos().hashCode()) % EVERY != 0) return;
            int quality = TreasureItem.quality(eye), r = Treasure.sealRadius(quality), most = 0;
            // Where it hits the most of them.
            Mob middle = null;
            var enemies = Arrays.enemies(array);
            for (Mob enemy : enemies) {
                int count = 0;
                for (Mob other : enemies) if (Math.abs(other.getY() - enemy.getY()) <= r && other.position().subtract(enemy.position()).horizontalDistance() <= r) count++;
                if (count > most) {
                    most = count;
                    middle = enemy;
                }
            }
            if (middle != null) drop(level, middle.position(), r, Treasure.sealEyeDamage(quality), Inlay.of(eye), array.master()).array = array;
        }
    };

    @Override protected InterpolationHandler createInterpolationHandler() { return LinearInterpolationHandler.create(this, 1); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) { data.define(RADIUS, 3).define(CORE, 0); }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
}
