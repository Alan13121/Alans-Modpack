package dev.alan.cultivation.beast;

import dev.alan.cultivation.garden.SeedSources;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.secret.SecretRealms;
import dev.alan.cultivation.spell.Binding;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.talisman.Charms;
import dev.alan.cultivation.talisman.Quell;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A spirit beast. All five kinds are this one class; the kind comes from the entity type, the grade is kept on the entity.
 * Everything that depends on the grade is set in {@link #setGrade}. A beast king is one of them with a {@link King} attached.
 */
public class Beast extends Monster implements BeastBody {
    private static final EntityDataAccessor<Integer> GRADE = SynchedEntityData.defineId(Beast.class, EntityDataSerializers.INT);
    /** Set while it gets ready for its move: the wolf crouches, the bear stands up, the turtle is in its shell. */
    private static final EntityDataAccessor<Boolean> READYING = SynchedEntityData.defineId(Beast.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(Beast.class, EntityDataSerializers.BOOLEAN);

    /** From how far it notices players by itself, and how far it follows whoever it is after. */
    public static final double NOTICE = 16, FOLLOW = 40;
    /** From how far it notices players while it is after something else. */
    private static final double DISTRACTED = 5;
    /** It is not taken away for being far off before this distance; otherwise it could be gone before anyone finds it. */
    private static final double FAR = 96;
    /** Kings rest less, enraged ones hardly at all; their moves reach further. */
    private static final int KING_REST = 70, ENRAGED_REST = 25;
    /** What gets through the shell. */
    public static final float SHELL = 0.3f;

    private static final EntityDataAccessor<Boolean> KING = SynchedEntityData.defineId(Beast.class, EntityDataSerializers.BOOLEAN);

    private final FoxFire flames = new FoxFire();
    /** Server only; null for ordinary beasts. */
    private @Nullable King king;
    /** Belongs to a trial or to the palace of a realm: it is put there again when it is needed, so it is neither saved nor worth a core. */
    private boolean conjured;
    /** What it has been sent to break, or null. */
    private @Nullable BlockPos siege;
    /** Whose move it is making: its own kind, or the one a king borrowed from. */
    private @Nullable BeastKind casting;
    /** While a hit lands that must not kill it. */
    private boolean spared;
    private float pose, lastPose;

    public Beast(EntityType<? extends Beast> type, Level level) {
        super(type, level);
        setGrade(1);
        setHealth(getMaxHealth());
    }

    /** Asked for while the superclass is still being built, so it cannot be a field. */
    @Override public BeastKind kind() { return BeastContent.kind(getType()); }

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

    @Override public int grade() { return entityData.get(GRADE); }

    /** Sets the grade and what comes with it. Health is left as it is, except that it cannot exceed the new maximum. */
    public void setGrade(int value) {
        int grade = BeastGrade.clamp(value);
        entityData.set(GRADE, grade);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(BeastGrade.health(grade));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(BeastGrade.attack(grade));
        getAttribute(Attributes.SCALE).setBaseValue(BeastGrade.scale(grade));
        xpReward = BeastGrade.experience(grade);
        if (king != null) {
            king.measure();
            xpReward *= 5;
        }
        if (getHealth() > getMaxHealth()) setHealth(getMaxHealth());
    }

    // --- kings

    /** Makes this beast the king of the hall it stands in. */
    public void crown(BeastKind borrowed) { crown(borrowed, position()); }

    private void crown(BeastKind borrowed, Vec3 throne) {
        king = new King(this, borrowed, throne);
        entityData.set(KING, true);
        setGrade(grade());
        setHealth(getMaxHealth());
        setPersistenceRequired();
    }

    /** Known on both sides. */
    public boolean isKing() { return entityData.get(KING); }
    public @Nullable King king() { return king; }

    /** Not to be saved, and without a core. */
    public void conjure() {
        conjured = true;
        setPersistenceRequired();
    }

    public boolean conjured() { return conjured; }
    @Override public boolean shouldBeSaved() { return !conjured && super.shouldBeSaved(); }

    @Override public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (king != null) king.removed();
    }

    /** Sends it against a block: it goes there and bites, and only minds players who are close or hurt it. */
    public void besiege(BlockPos what, Consumer<Beast> bite) {
        siege = what;
        goalSelector.addGoal(3, new Siege(this, what, bite));
    }

    @Override public BeastKind casting() { return casting == null ? kind() : casting; }
    @Override public void cast(BeastKind kind) { casting = kind; }
    @Override public @Nullable BeastKind borrowed() { return king == null ? null : king.borrowed(); }
    @Override public int rest() { return king == null ? BeastMove.REST + random.nextInt(BeastMove.REST_MORE) : king.enraged() ? ENRAGED_REST : KING_REST; }
    @Override public double farther() { return king == null ? 0 : KingRules.FARTHER; }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GRADE, 1);
        builder.define(READYING, false);
        builder.define(CLIMBING, false);
        builder.define(KING, false);
    }

    @Override protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("grade", grade());
        if (king == null) return;
        out.store("king", BeastKind.CODEC, king.borrowed());
        out.store("throne", Vec3.CODEC, king.throne());
    }

    @Override protected void readAdditionalSaveData(ValueInput in) {
        int grade = in.getIntOr("grade", 1);
        // Before the rest, because without saved health (/summon) it starts at the maximum; and after it, because saved attributes may be of another grade (/data).
        setGrade(grade);
        super.readAdditionalSaveData(in);
        float health = getHealth();
        setGrade(grade);
        in.read("king", BeastKind.CODEC).ifPresent(borrowed -> {
            crown(borrowed, in.read("throne", Vec3.CODEC).orElse(position()));
            setHealth(health);
        });
    }

    @Override protected Component getTypeName() {
        return Component.translatable(isKing() ? "cultivation.beast.king" : "cultivation.beast.name", BeastGrade.name(grade()), super.getTypeName()).withColor(kind().element.color);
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
            @Override protected double getFollowDistance() { return mob.getTarget() == null ? siege == null ? NOTICE : DISTRACTED : super.getFollowDistance(); }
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
            flames.tick(level, this);
            if (king != null && isAlive()) king.tick(level);
            // Whoever is pushed off an island of a secret realm climbs back up.
            if (getY() < SecretRealms.ABYSS && SecretRealms.in(level) && hasHome()) {
                setDeltaMovement(Vec3.ZERO);
                resetFallDistance();
                teleportTo(getHomePosition().getX() + 0.5, getHomePosition().getY(), getHomePosition().getZ() + 0.5);
            }
        } else {
            lastPose = pose;
            pose = Mth.clamp(pose + (readying() ? 0.15f : -0.2f), 0, 1);
        }
    }

    @Override public boolean readying() { return entityData.get(READYING); }
    @Override public void ready(boolean on) { entityData.set(READYING, on); }

    @Override public float pose(float partial) { return Mth.lerp(partial, lastPose, pose); }

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        spared = !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && Pets.spares(this, source);
        try {
            return hurt(level, source, damage);
        } finally {
            spared = false;
        }
    }

    /** Whoever carries the ring to tame it leaves it a last breath. */
    @Override public void setHealth(float health) { super.setHealth(spared ? Math.max(health, Math.min(1, getHealth())) : health); }

    private boolean hurt(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, damage);
        if (kind() == BeastKind.DARKWATER_TURTLE && casting() == BeastKind.DARKWATER_TURTLE && readying()) damage *= SHELL;
        damage *= Quell.wounds(this);
        if (king == null) return super.hurtServer(level, source, damage);
        boolean hurt = super.hurtServer(level, source, king.limit(damage));
        // Also whoever sent a sword, a soul or a pet.
        if (hurt && source.getEntity() instanceof ServerPlayer player) king.hurtBy(player);
        else if (hurt && source.getEntity() != null && getLastHurtByPlayer() instanceof ServerPlayer player && lastHurtByPlayerMemoryTime > 95) king.hurtBy(player);
        return hurt;
    }

    /** A king stays with whoever is in its hall. */
    @Override public boolean canAttack(LivingEntity target) { return super.canAttack(target) && (king == null || king.inHall(target.position())); }

    // --- its move

    /** Whom the move may hurt: players, whoever it is fighting and whoever is fighting it, but no bystanders. */
    @Override public boolean mayHit(Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && (!(living instanceof Beast) || Charms.charmed(this)) && !living.isSpectator() && canAttack(living)
            && (living == getTarget() || living instanceof Player || living instanceof Mob mob && mob.getTarget() == this);
    }

    @Override public void bind(LivingEntity target, int ticks) { Binding.hold(target, ticks); }
    @Override public FoxFire flames() { return flames; }

    /** Breaks off whatever it is about to do, a move included. */
    public void interrupt() {
        for (var goal : goalSelector.getAvailableGoals()) if (goal.isRunning()) goal.stop();
    }

    // --- death

    @Override protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
        super.dropCustomDeathLoot(level, source, byPlayer);
        if (king == null) spawnAtLocation(level, core());
        if (king == null && !conjured) spawnAtLocation(level, SeedSources.fromBeast(kind(), grade(), random));
    }

    /** The core inside, of its own element and grade. */
    public net.minecraft.world.item.ItemStack core() { return conjured ? net.minecraft.world.item.ItemStack.EMPTY : InnerCoreItem.stack(kind().element, grade(), 1); }

    @Override public void die(DamageSource source) {
        boolean dying = !isRemoved() && !dead;
        super.die(source);
        if (dying && dead && king != null && level() instanceof ServerLevel level) {
            king.die(level);
            if (conjured) SecretRealms.kingFell(level, this);
        }
        if (grade() >= 4 && source.getEntity() instanceof ServerPlayer player) Guide.grant(player, "ch7/great_beast");
    }

    // --- sounds: those of the animal it looks like

    @Override protected SoundEvent getAmbientSound() { return BeastVoice.ambient(kind()); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return BeastVoice.hurt(kind()); }
    @Override protected SoundEvent getDeathSound() { return BeastVoice.death(kind()); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * BeastVoice.depth(grade()); }
}
