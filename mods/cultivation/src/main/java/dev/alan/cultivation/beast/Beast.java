package dev.alan.cultivation.beast;

import dev.alan.cultivation.Guide;
import dev.alan.cultivation.spell.Element;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariant;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A spirit beast. All five kinds are this one class; the kind comes from the entity type, the grade is kept on the entity.
 * Everything that depends on the grade is set in {@link #setGrade}: that is the place for the beast kings of the secret realm, too.
 */
public class Beast extends Monster {
    private static final EntityDataAccessor<Integer> GRADE = SynchedEntityData.defineId(Beast.class, EntityDataSerializers.INT);
    /** Set while it gets ready for its move: the wolf crouches, the bear stands up, the turtle is in its shell. */
    private static final EntityDataAccessor<Boolean> READYING = SynchedEntityData.defineId(Beast.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(Beast.class, EntityDataSerializers.BOOLEAN);

    /** From how far it notices players by itself, and how far it follows whoever it is after. */
    public static final double NOTICE = 16, FOLLOW = 40;
    /** It is not taken away for being far off before this distance; otherwise it could be gone before anyone finds it. */
    private static final double FAR = 96;
    /** What gets through the shell. */
    public static final float SHELL = 0.3f;

    private static final class Flame {
        Vec3 at, motion;
        int life = 50;

        Flame(Vec3 at, Vec3 motion) {
            this.at = at;
            this.motion = motion;
        }
    }

    private final List<Flame> flames = new ArrayList<>();
    private float pose, lastPose;

    public Beast(EntityType<? extends Beast> type, Level level) {
        super(type, level);
        setGrade(1);
        setHealth(getMaxHealth());
    }

    /** Asked for while the superclass is still being built, so it cannot be a field. */
    public BeastKind kind() { return BeastContent.kind(getType()); }

    /** What a type of beast has when nothing is known about its grade: that of {@link BeastGrade#USUAL}. */
    static AttributeSupplier.Builder attributes(BeastKind kind) {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, BeastGrade.health(BeastGrade.USUAL))
            .add(Attributes.ATTACK_DAMAGE, BeastGrade.attack(BeastGrade.USUAL))
            .add(Attributes.MOVEMENT_SPEED, kind.speed)
            .add(Attributes.FOLLOW_RANGE, FOLLOW)
            .add(Attributes.STEP_HEIGHT, 1)
            .add(Attributes.KNOCKBACK_RESISTANCE, kind == BeastKind.DARKWATER_TURTLE || kind == BeastKind.MOUNTAIN_BEAR ? 0.6 : 0);
    }

    public int grade() { return entityData.get(GRADE); }

    /** Sets the grade and what comes with it. Health is left as it is, except that it cannot exceed the new maximum. */
    public void setGrade(int value) {
        int grade = BeastGrade.clamp(value);
        entityData.set(GRADE, grade);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(BeastGrade.health(grade));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(BeastGrade.attack(grade));
        getAttribute(Attributes.SCALE).setBaseValue(BeastGrade.scale(grade));
        xpReward = BeastGrade.experience(grade);
        if (getHealth() > getMaxHealth()) setHealth(getMaxHealth());
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GRADE, 1);
        builder.define(READYING, false);
        builder.define(CLIMBING, false);
    }

    @Override protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("grade", grade());
    }

    @Override protected void readAdditionalSaveData(ValueInput in) {
        int grade = in.getIntOr("grade", 1);
        // Before the rest, because without saved health (/summon) it starts at the maximum; and after it, because saved attributes may be of another grade (/data).
        setGrade(grade);
        super.readAdditionalSaveData(in);
        setGrade(grade);
    }

    @Override protected Component getTypeName() {
        return Component.translatable("cultivation.beast.name", BeastGrade.name(grade()), super.getTypeName()).withColor(kind().element.color);
    }

    @Override public boolean shouldShowName() { return true; }

    @Override public boolean removeWhenFarAway(double distanceSqr) { return distanceSqr > FAR * FAR; }

    // --- behaviour

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new BeastMove(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Beast.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true) {
            // Asked both for noticing and for losing sight of someone; also by the superclass before it is built.
            @Override protected double getFollowDistance() { return mob.getTarget() == null ? NOTICE : super.getFollowDistance(); }
        });
    }

    @Override protected PathNavigation createNavigation(Level level) {
        return kind() == BeastKind.VINE_SPIDER ? new WallClimberNavigation(this, level) : super.createNavigation(level);
    }

    @Override public boolean onClimbable() { return entityData.get(CLIMBING) || super.onClimbable(); }
    @Override public boolean canBreatheUnderwater() { return kind().element == Element.WATER || super.canBreatheUnderwater(); }

    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            if (kind() == BeastKind.VINE_SPIDER) entityData.set(CLIMBING, horizontalCollision);
            tickFlames(level);
        } else {
            lastPose = pose;
            pose = Mth.clamp(pose + (readying() ? 0.15f : -0.2f), 0, 1);
        }
    }

    public boolean readying() { return entityData.get(READYING); }
    void ready(boolean on) { entityData.set(READYING, on); }

    /** 0 to 1: how far it is into the pose of its move. Client only. */
    public float pose(float partial) { return Mth.lerp(partial, lastPose, pose); }

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean shelled = kind() == BeastKind.DARKWATER_TURTLE && readying() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        return super.hurtServer(level, source, shelled ? damage * SHELL : damage);
    }

    // --- its move

    /** Whom the move may hurt: players, whoever it is fighting and whoever is fighting it, but no bystanders. */
    boolean mayHit(Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && !(living instanceof Beast) && !living.isSpectator() && canAttack(living)
            && (living == getTarget() || living instanceof Player || living instanceof Mob mob && mob.getTarget() == this);
    }

    List<LivingEntity> victims(AABB box) { return level().getEntitiesOfClass(LivingEntity.class, box, this::mayHit); }

    /** Hurts someone for a share of its attack. */
    boolean strike(ServerLevel level, LivingEntity target, float share) {
        var types = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
        var source = kind().element == Element.FIRE ? new DamageSource(types.getOrThrow(DamageTypes.FIREBALL), this, this) : damageSources().mobAttack(this);
        return target.hurtServer(level, source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * share);
    }

    static void push(LivingEntity target, Vec3 motion) {
        target.setDeltaMovement(target.getDeltaMovement().add(motion));
        target.syncVelocity = true;
    }

    DustParticleOptions dust(float size) { return new DustParticleOptions(kind().element.color, size); }

    void throwFlame(Vec3 at, Vec3 motion) { flames.add(new Flame(at, motion)); }

    /** Fox fire drifts after its target. It is drawn with particles and leaves blocks alone. */
    private void tickFlames(ServerLevel level) {
        flames.removeIf(flame -> {
            var target = getTarget();
            double speed = flame.motion.length();
            if (target != null) flame.motion = flame.motion.normalize().scale(0.9).add(target.getBoundingBox().getCenter().subtract(flame.at).normalize().scale(0.1)).normalize().scale(speed);
            Vec3 next = flame.at.add(flame.motion);
            boolean wall = level.clip(new ClipContext(flame.at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
            boolean hit = false;
            if (!wall) for (var victim : victims(new AABB(flame.at, next).inflate(0.4))) {
                strike(level, victim, 1);
                hit = true;
                break;
            }
            flame.at = next;
            level.sendParticles(ParticleTypes.FLAME, next.x, next.y, next.z, 5, 0.12, 0.12, 0.12, 0.01);
            level.sendParticles(dust(1.4f), next.x, next.y, next.z, 2, 0.1, 0.1, 0.1, 0);
            if (!wall && !hit && --flame.life > 0) return false;
            level.sendParticles(ParticleTypes.LAVA, next.x, next.y, next.z, 6, 0.2, 0.2, 0.2, 0);
            level.playSound(null, next.x, next.y, next.z, SoundEvents.FIRECHARGE_USE, getSoundSource(), 0.6f, 1.4f);
            return true;
        });
    }

    // --- death

    @Override protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
        super.dropCustomDeathLoot(level, source, byPlayer);
        spawnAtLocation(level, core());
    }

    /** The core inside, of its own element and grade. */
    public net.minecraft.world.item.ItemStack core() { return InnerCoreItem.stack(kind().element, grade(), 1); }

    @Override public void die(DamageSource source) {
        super.die(source);
        if (grade() >= 4 && source.getEntity() instanceof ServerPlayer player) Guide.grant(player, "ch7/great_beast");
    }

    // --- sounds: those of the animal it looks like

    private static WolfSoundVariant.WolfSoundSet wolf() { return SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.CLASSIC).adultSounds(); }

    @Override protected SoundEvent getAmbientSound() {
        return switch (kind()) {
            case GOLDREND_WOLF -> wolf().growlSound().value();
            case VINE_SPIDER -> SoundEvents.SPIDER_AMBIENT;
            case DARKWATER_TURTLE -> SoundEvents.TURTLE_AMBIENT_LAND;
            case FLAME_FOX -> SoundEvents.FOX_AMBIENT;
            case MOUNTAIN_BEAR -> SoundEvents.POLAR_BEAR_AMBIENT;
        };
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) {
        return switch (kind()) {
            case GOLDREND_WOLF -> wolf().hurtSound().value();
            case VINE_SPIDER -> SoundEvents.SPIDER_HURT;
            case DARKWATER_TURTLE -> SoundEvents.TURTLE_HURT;
            case FLAME_FOX -> SoundEvents.FOX_HURT;
            case MOUNTAIN_BEAR -> SoundEvents.POLAR_BEAR_HURT;
        };
    }

    @Override protected SoundEvent getDeathSound() {
        return switch (kind()) {
            case GOLDREND_WOLF -> wolf().deathSound().value();
            case VINE_SPIDER -> SoundEvents.SPIDER_DEATH;
            case DARKWATER_TURTLE -> SoundEvents.TURTLE_DEATH;
            case FLAME_FOX -> SoundEvents.FOX_DEATH;
            case MOUNTAIN_BEAR -> SoundEvents.POLAR_BEAR_DEATH;
        };
    }

    /** The bigger, the deeper. */
    @Override public float getVoicePitch() { return super.getVoicePitch() * (1.1f - 0.12f * grade()); }

    void warn() {
        SoundEvent sound = switch (kind()) {
            case GOLDREND_WOLF -> wolf().growlSound().value();
            case VINE_SPIDER -> SoundEvents.SPIDER_AMBIENT;
            case DARKWATER_TURTLE -> SoundEvents.SHULKER_CLOSE;
            case FLAME_FOX -> SoundEvents.FOX_AGGRO;
            case MOUNTAIN_BEAR -> SoundEvents.POLAR_BEAR_WARNING;
        };
        playSound(sound, 1.5f, getVoicePitch());
    }
}
