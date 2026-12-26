package dev.alan.cultivation.treasure;

import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayEye;
import dev.alan.cultivation.array.ArrayType;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.Spells;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The cosmos ring in flight: from one enemy to the next, and back to the hand that threw it. */
public final class RingEntity extends Entity {
    private static final double SPEED = 1.6, RANGE = 24, BOUNCE = 10, ARRAY_BOUNCE = 8;
    /** It always comes back, but should something go wrong it does not fly forever. */
    private static final int LIFE = 300;
    /** Element of the core set into it plus one, or 0; the client only shows its colour. */
    private static final EntityDataAccessor<Integer> CORE = SynchedEntityData.defineId(RingEntity.class, EntityDataSerializers.INT);
    private static final Map<UUID, RingEntity> THROWN = new HashMap<>();

    private @Nullable ServerPlayer owner;
    /** What was looked at; it is hit even when it is no enemy. */
    private @Nullable LivingEntity aimed;
    private @Nullable LivingEntity target;
    private final Set<Integer> struck = new HashSet<>();
    private Vec3 way = Vec3.ZERO;
    private double flown;
    private float damage;
    private int left, returning;
    /** As it was when the ring was thrown. */
    private @Nullable Inlay inlay;

    public RingEntity(EntityType<? extends RingEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static void clear() { THROWN.clear(); }

    private void set(@Nullable Inlay inlay) {
        this.inlay = inlay;
        entityData.set(CORE, inlay == null ? 0 : inlay.element().ordinal() + 1);
    }

    /** The element of the core set into it, on both sides. */
    public @Nullable Element core() { return entityData.get(CORE) == 0 ? null : Element.values()[entityData.get(CORE) - 1]; }

    static boolean cast(ServerPlayer player, int quality, @Nullable Inlay inlay) {
        RingEntity last = THROWN.get(player.getUUID());
        if (last != null && !last.isRemoved()) return false;
        var ring = new RingEntity(TreasureContent.RING_ENTITY, player.level());
        ring.owner = player;
        ring.aimed = ring.target = Spells.aim(player, 1, 1, RANGE).target();
        ring.way = player.getLookAngle();
        ring.damage = (Treasure.ringDamage(quality) + (float) Cultivations.attackBonus(player)) * Inlay.factor(inlay);
        ring.set(inlay);
        ring.left = Treasure.ringTargets(quality);
        Vec3 from = player.getEyePosition().add(ring.way).add(0, -0.3, 0);
        ring.snapTo(from.x, from.y, from.z, 0, 0);
        player.level().addFreshEntity(ring);
        THROWN.put(player.getUUID(), ring);
        player.level().playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1f, 1.4f);
        return true;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (owner == null || owner.isRemoved() || !owner.isAlive() || owner.level() != level || tickCount > LIFE) {
            discard();
            return;
        }
        setYRot(getYRot() + 40);
        level.sendParticles(trail(inlay), getX(), getY(), getZ(), 1, 0.1, 0.1, 0.1, 0);
        if (returning > 0) comeBack(level);
        else if (target != null) chase(level);
        else fly(level);
    }

    private static ParticleOptions trail(@Nullable Inlay inlay) { return inlay == null ? ParticleTypes.WAX_ON : new DustParticleOptions(inlay.element().color, 0.9f); }

    /** Straight ahead, until something is in the way. */
    private void fly(ServerLevel level) {
        Vec3 from = position(), to = from.add(way.scale(SPEED));
        var wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean blocked = wall.getType() != HitResult.Type.MISS;
        if (blocked) to = wall.getLocation();
        var swept = getBoundingBox().minmax(getBoundingBox().move(to.subtract(from))).inflate(0.5);
        for (LivingEntity met : level.getEntitiesOfClass(LivingEntity.class, swept, e -> Targets.isEnemy(owner, e))) {
            target = met;
            strike(level);
            return;
        }
        setPos(to);
        flown += SPEED;
        if (blocked || flown >= RANGE) returning = 1;
    }

    private void chase(ServerLevel level) {
        if (!target.isAlive() || target.level() != level || target != aimed && !Targets.isEnemy(owner, target)) {
            next(level);
            return;
        }
        Vec3 to = target.getBoundingBox().getCenter().subtract(position());
        if (to.length() <= SPEED + target.getBbWidth() / 2) strike(level);
        else setPos(position().add(to.normalize().scale(SPEED)));
    }

    private void strike(ServerLevel level) {
        LivingEntity victim = target;
        setPos(victim.getBoundingBox().getCenter());
        struck.add(victim.getId());
        left--;
        victim.damageCooldownTime = 0;
        Inlay.strike(inlay, level, victim, owner, () -> victim.hurtServer(level, level.damageSources().indirectMagic(this, owner), damage));
        level.sendParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 12, 0.3, 0.3, 0.3, 0.3);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5f, 1.3f);
        next(level);
    }

    /** The nearest enemy that has not been struck yet, or home. */
    private void next(ServerLevel level) {
        target = left <= 0 ? null : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BOUNCE), e -> !struck.contains(e.getId()) && Targets.isEnemy(owner, e) && e.distanceToSqr(this) <= BOUNCE * BOUNCE)
            .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(this))).orElse(null);
        if (target == null) returning = 1;
    }

    /** Through walls, and ever faster: nobody can outrun it. */
    private void comeBack(ServerLevel level) {
        double speed = SPEED + returning++ * 0.05;
        Vec3 to = owner.getEyePosition().add(0, -0.4, 0).subtract(position());
        if (to.length() > speed + 0.5) {
            setPos(position().add(to.normalize().scale(speed)));
            return;
        }
        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1f, 1.5f);
        discard();
    }

    /** What a killing array strikes passes half of it on to enemies nearby. */
    static final ArrayEye EYE = new ArrayEye() {
        @Override public void affect(ArrayBlockEntity array, ItemStack eye, LivingEntity victim) {
            if (array.type() != ArrayType.KILLING || !(array.getLevel() instanceof ServerLevel level)) return;
            var master = array.master();
            Inlay inlay = Inlay.of(eye);
            float damage = ArrayType.damage(array.star()) / 2 * Inlay.factor(inlay);
            level.getEntitiesOfClass(Mob.class, victim.getBoundingBox().inflate(ARRAY_BOUNCE), e -> e != victim && Arrays.hostile(e) && array.covers(e.position()))
                .stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(victim))).limit(Treasure.ringEyeTargets(TreasureItem.quality(eye))).forEach(other -> {
                    if (master != null) other.setLastHurtByPlayer(master, 100);
                    other.damageCooldownTime = 0;
                    Inlay.strike(inlay, level, other, array.masterInside(), () -> other.hurtServer(level, level.damageSources().magic(), damage));
                    Vec3 from = victim.getBoundingBox().getCenter(), way = other.getBoundingBox().getCenter().subtract(from);
                    for (int i = 1; i <= 6; i++) level.sendParticles(trail(inlay), from.x + way.x * i / 6, from.y + way.y * i / 6, from.z + way.z * i / 6, 1, 0, 0, 0, 0);
                });
        }
    };

    @Override protected InterpolationHandler createInterpolationHandler() { return LinearInterpolationHandler.create(this, 1); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) { data.define(CORE, 0); }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
}
