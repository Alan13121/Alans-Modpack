package dev.alan.cultivation.soul;

import dev.alan.cultivation.Targets;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The ghost of any creature: it has that creature's shape, flies through walls and fights for whoever holds its banner. */
public final class SoulEntity extends PathfinderMob {
    public enum Role { SOUL, MAIN, WAR, PARADE }

    private static final EntityDataAccessor<String> KIND = SynchedEntityData.defineId(SoulEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(SoulEntity.class, EntityDataSerializers.INT);
    private static final double SIGHT = 24, LEASH = 40;
    private static final int PARADE_LIFE = 60;

    private @Nullable ServerPlayer master;
    private float damage;
    /** Place in the circle around the master. */
    private int index;
    private int cooldown;
    private @Nullable LivingEntity prey;
    /** Where a marching soul is heading, and whom it ran over already. */
    private Vec3 way = Vec3.ZERO;
    private final Set<Integer> trampled = new HashSet<>();

    public SoulEntity(EntityType<? extends SoulEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    static SoulEntity spawn(ServerPlayer master, EntityType<?> kind, Role role, int index, Vec3 at, double scale, double health, float damage) {
        var soul = new SoulEntity(SoulContent.SOUL, master.level());
        soul.master = master;
        soul.index = index;
        soul.damage = damage;
        soul.entityData.set(KIND, SoulKind.id(kind).toString());
        soul.entityData.set(ROLE, role.ordinal());
        soul.getAttribute(Attributes.SCALE).setBaseValue(scale);
        soul.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        soul.setHealth(soul.getMaxHealth());
        soul.snapTo(at.x, at.y, at.z, master.getYRot(), 0);
        soul.setYHeadRot(master.getYRot());
        master.level().addFreshEntity(soul);
        if (role != Role.PARADE) soul.puff();
        return soul;
    }

    void march(Vec3 way) { this.way = way; }

    public Role role() { return Role.values()[Math.clamp(entityData.get(ROLE), 0, Role.values().length - 1)]; }

    public Optional<EntityType<?>> kind() { return Optional.ofNullable(Identifier.tryParse(entityData.get(KIND))).flatMap(SoulKind::type); }

    public boolean servesPlayer(ServerPlayer player) { return master == player; }
    public @Nullable ServerPlayer master() { return master; }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(KIND, "");
        data.define(ROLE, 0);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (KIND.equals(accessor)) refreshDimensions();
    }

    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        // Asked once by the super constructor, before there is any data.
        return entityData == null ? super.getDefaultDimensions(pose) : kind().map(EntityType::getDimensions).orElseGet(() -> super.getDefaultDimensions(pose));
    }

    @Override public void tick() {
        noPhysics = true;
        super.tick();
    }

    @Override protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (master == null || master.isRemoved() || !master.isAlive() || master.level() != level) {
            discard();
            return;
        }
        if (cooldown > 0) cooldown--;
        if (role() == Role.PARADE) {
            parade(level);
            return;
        }
        if (distanceToSqr(master) > LEASH * LEASH) follow(home());
        if (tickCount % 10 == index % 10 || prey != null && !valid(prey)) prey = findPrey(level);
        if (prey == null) {
            fly(home().subtract(position()), 0.12, 0.7);
            face(prey == null && getDeltaMovement().horizontalDistanceSqr() < 0.01 ? master.getLookAngle() : getDeltaMovement());
            return;
        }
        Vec3 to = prey.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter());
        face(to);
        boolean reached = getBoundingBox().inflate(role() == Role.WAR ? 2 : 0.5).intersects(prey.getBoundingBox());
        if (!reached) fly(to, 0.3, role() == Role.WAR ? 0.9 : 0.75);
        else {
            // Hangs around its victim between two blows instead of sitting inside it.
            if (cooldown > 0) setDeltaMovement(getDeltaMovement().scale(0.8));
            else strike(level, prey);
        }
    }

    private boolean valid(LivingEntity target) {
        return target.isAlive() && target.level() == level() && Targets.canHit(master, target) && target.distanceToSqr(master) < (SIGHT + 8) * (SIGHT + 8);
    }

    /** What the master is fighting comes first, then whoever is close to this soul. */
    private @Nullable LivingEntity findPrey(ServerLevel level) {
        LivingEntity fought = master.getLastHurtMob();
        if (fought != null && master.tickCount - master.getLastHurtMobTimestamp() < 100 && valid(fought)) return fought;
        if (prey != null && valid(prey) && Targets.isEnemy(master, prey)) return prey;
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, master.getBoundingBox().inflate(SIGHT), e -> Targets.isEnemy(master, e))) {
            // A little chance spreads the host over several enemies.
            double distance = distanceToSqr(other) * (0.5 + random.nextDouble());
            if (distance >= nearest) continue;
            nearest = distance;
            best = other;
        }
        return best;
    }

    private void strike(ServerLevel level, LivingEntity target) {
        cooldown = role() == Role.WAR ? 16 : 14;
        swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
        if (role() != Role.WAR) {
            harm(level, target, damage);
            setDeltaMovement(getDeltaMovement().scale(-0.4).add(0, 0.12, 0));
            return;
        }
        Vec3 at = target.position();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(4, 2, 4), e -> e == target || Targets.isEnemy(master, e))) {
            harm(level, victim, damage);
            victim.push((victim.getX() - getX()) * 0.12, 0.35, (victim.getZ() - getZ()) * 0.12);
            victim.syncVelocity = true;
        }
        level.sendParticles(ParticleTypes.SCULK_SOUL, at.x, at.y + 0.5, at.z, 40, 2, 0.4, 2, 0.05);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 3, 1.2, 0.2, 1.2, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.PLAYERS, 1.5f, 0.6f);
    }

    /** The master gets the credit, and with it the soul, the drops and the experience; the anger goes to the ghost. */
    private void harm(ServerLevel level, LivingEntity victim, float amount) {
        victim.setLastHurtByPlayer(master, 100);
        victim.damageCooldownTime = 0;
        victim.hurtServer(level, damageSources().mobAttack(this), amount);
        level.sendParticles(ParticleTypes.SOUL, victim.getX(), victim.getY() + victim.getBbHeight() / 2, victim.getZ(), 2, 0.2, 0.2, 0.2, 0.02);
    }

    private void parade(ServerLevel level) {
        if (tickCount > PARADE_LIFE) {
            discard();
            return;
        }
        if (prey != null && (!prey.isAlive() || trampled.contains(prey.getId()))) prey = null;
        if (prey == null && tickCount % 4 == 0) {
            var near = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(16), e -> Targets.isEnemy(master, e) && !trampled.contains(e.getId()));
            if (!near.isEmpty()) prey = near.get(random.nextInt(near.size()));
        }
        // Nobody to run over: spiral outwards.
        if (prey != null) way = way.lerp(prey.getBoundingBox().getCenter().subtract(position()).normalize(), 0.25).normalize();
        else way = way.yRot(0.06f);
        setDeltaMovement(way.scale(0.75));
        face(way);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4), e -> Targets.isEnemy(master, e)))
            if (trampled.add(victim.getId())) harm(level, victim, damage);
        if (tickCount % 3 == 0) level.sendParticles(ParticleTypes.SOUL, getX(), getY() + getBbHeight() / 2, getZ(), 1, 0.1, 0.1, 0.1, 0.01);
    }

    /** Where it floats while there is nothing to do. */
    private Vec3 home() {
        Role role = role();
        double angle = index * 2.399963 + tickCount * 0.008, radius = role == Role.WAR ? 6 : role == Role.MAIN ? 6 : 8;
        // The giant stands behind its master, everyone else circles far enough out to leave the view free.
        if (role == Role.WAR) angle = Math.toRadians(master.getYRot() - 90);
        return master.position().add(Math.cos(angle) * radius, (role == Role.WAR ? 0.5 : 0.8 + index % 3 * 0.6) + Mth.sin((tickCount + index * 13) * 0.08f) * 0.25, Math.sin(angle) * radius);
    }

    private void fly(Vec3 to, double pull, double speed) {
        double far = to.length();
        Vec3 wanted = far < 0.3 ? Vec3.ZERO : to.scale(Math.min(speed, far * 0.25) / far);
        setDeltaMovement(getDeltaMovement().lerp(wanted, pull));
    }

    private void face(Vec3 to) {
        if (to.horizontalDistanceSqr() < 1e-4) return;
        float yaw = Mth.rotLerp(0.35f, getYRot(), (float) Math.toDegrees(Math.atan2(-to.x, to.z)));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private void follow(Vec3 at) { teleportTo(at.x, at.y, at.z); }

    void puff() {
        if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.SOUL, getX(), getY() + getBbHeight() / 2, getZ(), 12, getBbWidth() / 3, getBbHeight() / 3, getBbWidth() / 3, 0.02);
    }

    void leave() {
        puff();
        discard();
    }

    /** No corpse: it goes back into the banner. {@link #isRemoved()} with {@link RemovalReason#KILLED} tells the banner it fell. */
    @Override public void die(DamageSource source) {
        puff();
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1f, 1.3f);
        remove(RemovalReason.KILLED);
    }

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (role() == Role.PARADE || source.getEntity() == master && master != null) return false;
        return super.hurtServer(level, source, amount);
    }

    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(net.minecraft.world.entity.Entity other) {}
    @Override public boolean shouldBeSaved() { return false; }
    @Override public void checkDespawn() {}
    @Override protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SOUL_ESCAPE.value(); }
}
