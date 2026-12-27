package dev.alan.cultivation.pet;

import dev.alan.cultivation.Guide;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.beast.BeastBody;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.BeastMove;
import dev.alan.cultivation.beast.BeastVoice;
import dev.alan.cultivation.beast.FoxFire;
import dev.alan.cultivation.beast.KingRules;
import dev.alan.cultivation.soul.SoulKind;
import dev.alan.cultivation.spell.Binding;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.sword.SwordFlight;
import dev.alan.cultivation.talisman.Support;
import dev.alan.cultivation.talisman.TalismanContent;
import dev.alan.cultivation.talisman.TalismanItem;
import dev.alan.cultivation.treasure.FlyingBoat;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A spirit pet that is out: it follows its owner, fights along and carries them. It is only the picture of a {@link Pet} and never saved;
 * {@link Pets} puts it into the world, takes it away and keeps the books.
 */
public final class SpiritPet extends PathfinderMob implements OwnableEntity, BeastBody {
    private static final EntityDataAccessor<Integer> LEVEL = SynchedEntityData.defineId(SpiritPet.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> READYING = SynchedEntityData.defineId(SpiritPet.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(SpiritPet.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(SpiritPet.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> OWNER = SynchedEntityData.defineId(SpiritPet.class, EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);

    /** Ticks without a scratch before it heals, and how long a quarrel is remembered. */
    private static final int CALM = 100, MEMORY = 100;
    /** How far it sees enemies, and how far from its owner it goes after them. */
    private static final double SIGHT = 16, CHASE = 24;
    /** The bear's charge: the speed in blocks per tick from which it counts, ticks until the same one is hit again, and its share of the attack. */
    private static final double RAM_SPEED = 0.15;
    private static final int RAM_REST = 20;
    private static final float RAM = 1;
    /** Ticks the lights of a new grade go on, and between two tries to grow when something is in the way. */
    private static final int EVOLVING = 40, GROW = 10;
    private static final int GOLD = 0xFFD75A;

    private final PetRide ride = new PetRide(this);
    private final FoxFire flames = new FoxFire();
    /** While someone rides it nothing thinks for it, so its move is run by hand. */
    private final BeastMove saddleMove = new BeastMove(this);
    private final Map<Integer, Integer> rammed = new HashMap<>();
    private boolean moving;
    private @Nullable UUID pet;
    private boolean eager, compact;
    private BeastKind borrowed;
    /** The size it has reached: that of its level, unless there was no room to grow yet. */
    private double grown = 1;
    private int evolving;
    /** Whether a giant talisman makes it larger right now. */
    private boolean swollen;
    /** Way through the air since the last step. Client only. */
    private double stride;
    private @Nullable BeastKind casting;
    private int hurtAt = -CALM;
    private Vec3 before = Vec3.ZERO;
    private float pose, lastPose;

    public SpiritPet(EntityType<? extends SpiritPet> type, Level level) {
        super(type, level);
        borrowed = kind();
        if (kind().element != Element.FIRE) return;
        setPathfindingMalus(PathType.LAVA, 0);
        setPathfindingMalus(PathType.FIRE, 0);
        setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 0);
    }

    static AttributeSupplier.Builder attributes(BeastKind kind) {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, BeastGrade.health(1))
            .add(Attributes.ATTACK_DAMAGE, BeastGrade.attack(1))
            .add(Attributes.MOVEMENT_SPEED, kind.speed)
            .add(Attributes.FOLLOW_RANGE, Beast.FOLLOW)
            .add(Attributes.STEP_HEIGHT, PetLevel.step(kind))
            .add(Attributes.KNOCKBACK_RESISTANCE, steady(kind));
    }

    private static double steady(BeastKind kind) { return kind == BeastKind.DARKWATER_TURTLE || kind == BeastKind.MOUNTAIN_BEAR ? 0.6 : 0; }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(LEVEL, 1);
        data.define(FLYING, false);
        data.define(READYING, false);
        data.define(CLIMBING, false);
        data.define(OWNER, Optional.empty());
    }

    // --- whose and which

    /** Makes it look and act like this pet of this player. The health is left alone. */
    void apply(ServerPlayer owner, Pet shown) {
        pet = shown.id();
        eager = shown.eager();
        compact = shown.compact();
        entityData.set(OWNER, Optional.ofNullable(EntityReference.of(owner)));
        borrowed = shown.borrowing();
        setPetLevel(shown.level());
        setCustomName(shown.name().map(name -> (Component) (shown.king() ? Component.translatable("cultivation.pet.king_name", name) : Component.literal(name)).withColor(kind().element.color)).orElse(null));
    }

    @Nullable UUID pet() { return pet; }

    @Override public BeastKind kind() { return PetContent.kind(getType()); }
    @Override public int grade() { return PetLevel.grade(petLevel()); }
    public int petLevel() { return entityData.get(LEVEL); }

    public void setPetLevel(int value) {
        int level = PetLevel.clamp(value);
        entityData.set(LEVEL, level);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(PetLevel.health(level));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(PetLevel.attack(level));
        double full = PetLevel.scale(level);
        // One that only just appears has been given its room already, and a small one grows when it is ridden.
        if (tickCount == 0 || full < grown || compact && !isVehicle()) grown = full;
        else grow();
        measure();
    }

    /** Takes on the size of its level as soon as there is room for it. */
    private void grow() {
        double full = PetLevel.scale(petLevel());
        if (grown >= full) return;
        AABB room = getType().getDimensions().scale((float) full).makeBoundingBox(position()).deflate(1.0e-3);
        if (level().noBlockCollision(this, isVehicle() ? room.expandTowards(0, 1, 0) : room)) grown = full;
    }

    private double size() { return (compact && !isVehicle() ? 1 : grown) * (swollen ? Support.SWELL : 1); }

    /** Grows under a giant talisman as soon as there is room, and shrinks after it. */
    private void swell() {
        boolean giant = hasEffect(TalismanContent.GIANT);
        if (giant == swollen || giant && tickCount % GROW != 0) return;
        if (giant) {
            AABB room = getType().getDimensions().scale((float) (size() * Support.SWELL)).makeBoundingBox(position()).deflate(1.0e-3);
            if (!level().noBlockCollision(this, isVehicle() ? room.expandTowards(0, 1, 0) : room)) return;
        }
        swollen = giant;
        measure();
    }

    /** With someone on its back it always has its full size, and nothing pushes it around. */
    private void measure() {
        double size = size();
        getAttribute(Attributes.SCALE).setBaseValue(size);
        if (getFirstPassenger() instanceof ServerPlayer player) FlyingBoat.view(player, 1 + (kind().width + kind().height) * 0.6 * size);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(isVehicle() ? 1 : steady(kind()));
    }

    @Override public @Nullable EntityReference<LivingEntity> getOwnerReference() { return entityData.get(OWNER).orElse(null); }
    @Nullable ServerPlayer master() { return getOwner() instanceof ServerPlayer player ? player : null; }
    private boolean belongsTo(Player player) { return getOwnerReference() != null && getOwnerReference().matches(player); }

    @Override protected Component getTypeName() {
        var name = Component.translatable("entity.cultivation." + kind().key());
        return (regal() ? Component.translatable("cultivation.pet.king_name", name) : Component.translatable("cultivation.beast.name", BeastGrade.name(grade()), name)).withColor(kind().element.color);
    }

    @Override public boolean shouldShowName() { return true; }

    // --- behaviour

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new BeastMove(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3, true));
        goalSelector.addGoal(3, new PetFollow(this));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override protected PathNavigation createNavigation(Level level) {
        return kind() == BeastKind.VINE_SPIDER ? new WallClimberNavigation(this, level) : super.createNavigation(level);
    }

    @Override public boolean onClimbable() { return entityData.get(CLIMBING) || super.onClimbable(); }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            lastPose = pose;
            pose = Mth.clamp(pose + (readying() ? 0.15f : -0.2f), 0, 1);
            shine();
            return;
        }
        var master = master();
        // One nobody knows about: it came back with a save, or its owner is gone.
        if (tickCount > 2 && (master == null || !Pets.keeps(master, this))) {
            ejectPassengers();
            discard();
            return;
        }
        if (isRemoved() || master == null) return;
        if (kind() == BeastKind.VINE_SPIDER) entityData.set(CLIMBING, horizontalCollision && !isVehicle());
        flames.tick(level, this);
        if (tickCount % 5 == 0 || getTarget() != null && !valid(master, getTarget())) setTarget(choose(level, master));
        if (tickCount % 20 == 0 && tickCount - hurtAt > CALM) heal(getMaxHealth() * Pet.OUTSIDE);
        if (grown < PetLevel.scale(petLevel()) && tickCount % GROW == 0) {
            grow();
            measure();
        }
        Support.wear(this);
        swell();
        if (evolving > 0) unfold(level);
        if (isVehicle()) carry(level, master);
        before = position();
    }

    /** Where it treads on air, and the light around a king. Client only: the rider's own screen knows best where it is. */
    private void shine() {
        var dust = new DustParticleOptions(kind().element.color, 1.1f);
        if (regal() && random.nextInt(3) == 0) level().addParticle(dust, getRandomX(0.7), getRandomY(), getRandomZ(0.7), 0, 0, 0);
        if (!flying()) {
            stride = 0;
            return;
        }
        stride += position().distanceTo(new Vec3(xo, yo, zo));
        double wide = getBbWidth() * 0.6;
        if (stride < 1 + wide) return;
        stride = 0;
        for (int i = 0; i < 18; i++) {
            double angle = i * Math.PI / 9;
            level().addParticle(dust, getX() + Math.cos(angle) * wide, getY() - 0.05, getZ() + Math.sin(angle) * wide, 0, 0, 0);
        }
    }

    /** Shows everybody that it has reached a new grade. */
    void evolve() {
        evolving = EVOLVING;
        if (!(level() instanceof ServerLevel level)) return;
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, getSoundSource(), 1.5f, 1.3f);
        warn();
        level.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 20, getBbWidth() / 2, 0.3, getBbWidth() / 2, 0.05);
    }

    /** Rings of light that rise around it. */
    private void unfold(ServerLevel level) {
        double share = 1 - (double) evolving-- / EVOLVING, wide = 0.4 + getBbWidth() * 0.7, y = getY() + share * (getBbHeight() + 0.6);
        var dust = new DustParticleOptions(regal() && evolving % 2 == 0 ? GOLD : kind().element.color, 1.8f);
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6 + share * 6;
            level.sendParticles(dust, getX() + Math.cos(angle) * wide, y, getZ() + Math.sin(angle) * wide, 1, 0, 0, 0, 0);
        }
        if (evolving > 0) return;
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY(0.6), getZ(), 60, getBbWidth() / 3, getBbHeight() / 3, getBbWidth() / 3, 0.4);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, getSoundSource(), 1.5f, regal() ? 0.7f : 1.1f);
    }

    /** What it does by itself under a rider. */
    private void carry(ServerLevel level, ServerPlayer master) {
        getSensing().tick();
        if (moving) {
            if (saddleMove.canContinueToUse()) saddleMove.tick();
            else endMove();
        } else if (saddleMove.canUse()) {
            moving = true;
            saddleMove.start();
        }
        if (kind() == BeastKind.FLAME_FOX) master.clearFire();
        if (kind() == BeastKind.DARKWATER_TURTLE) Pets.breathe(master);
        if (kind() == BeastKind.MOUNTAIN_BEAR && master.isSprinting()) ram(level);
    }

    /** Ends the move that is run by hand. */
    private void endMove() {
        if (!moving) return;
        moving = false;
        saddleMove.stop();
    }

    /** Whoever is in the way of a running bear is thrown aside. */
    private void ram(ServerLevel level) {
        Vec3 motion = position().subtract(before).multiply(1, 0, 1);
        if (motion.length() < RAM_SPEED) return;
        Vec3 way = motion.normalize();
        for (var victim : victims(getBoundingBox().inflate(0.4, 0, 0.4).move(way.scale(0.8)))) {
            if (tickCount - rammed.getOrDefault(victim.getId(), -RAM_REST) < RAM_REST) continue;
            rammed.put(victim.getId(), tickCount);
            if (!strike(level, victim, RAM, false)) continue;
            Vec3 aside = victim.position().subtract(position()).multiply(1, 0, 1);
            aside = aside.lengthSqr() < 1.0e-4 ? way : aside.normalize();
            BeastBody.push(victim, way.scale(0.5).add(aside.scale(0.8)).add(0, 0.45, 0));
            level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.5), victim.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
            playSound(SoundEvents.RAVAGER_ATTACK, 1, 0.8f);
        }
        rammed.values().removeIf(at -> tickCount - at >= RAM_REST);
    }

    // --- friend and foe

    /** Never a player, never a resident of a city, never what serves the same master. */
    private static boolean allowed(ServerPlayer master, Entity entity) { return !(entity instanceof Player) && !Targets.isSpared(entity) && Targets.canHit(master, entity); }

    private boolean valid(ServerPlayer master, LivingEntity target) {
        return allowed(master, target) && target.level() == level() && target.distanceToSqr(master) <= CHASE * CHASE;
    }

    /** Someone who is after its master or after itself. */
    private boolean attacks(LivingEntity other, ServerPlayer master) {
        return other instanceof Mob mob && (mob.getTarget() == master || mob.getTarget() == this)
            || master.getLastHurtByMob() == other && master.tickCount - master.getLastHurtByMobTimestamp() < MEMORY
            || getLastHurtByMob() == other && tickCount - getLastHurtByMobTimestamp() < MEMORY;
    }

    private @Nullable LivingEntity choose(ServerLevel level, ServerPlayer master) {
        LivingEntity fought = master.getLastHurtMob();
        if (fought != null && master.tickCount - master.getLastHurtMobTimestamp() < MEMORY && valid(master, fought)) return fought;
        LivingEntity now = getTarget();
        boolean ridden = isVehicle();
        if (!ridden && now != null && valid(master, now) && (eager || attacks(now, master))) return now;
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        LivingEntity attacker = null, found = null;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SIGHT), e -> e != this && valid(master, e))) {
            boolean attacks = attacks(other, master);
            if (!attacks && !(eager && Targets.isEnemy(master, other)) || !hasLineOfSight(other)) continue;
            double distance = distanceToSqr(other);
            if (attacks && (attacker == null || distance < distanceToSqr(attacker))) attacker = other;
            if (eager && (!ridden || other.position().subtract(position()).dot(ahead) > 0) && (found == null || distance < distanceToSqr(found))) found = other;
        }
        // Under a rider an eager one takes whoever is in front, any other time attackers come first.
        return ridden && found != null || attacker == null ? found : attacker;
    }

    @Override public boolean canAttack(LivingEntity target) { return !(target instanceof Player) && super.canAttack(target); }

    @Override public boolean mayHit(Entity entity) {
        var master = master();
        return master != null && entity instanceof LivingEntity living && allowed(master, living) && (living == getTarget() || Targets.isEnemy(master, living) || attacks(living, master));
    }

    /** The master gets the credit, and with it the soul, the drops and the experience; the anger goes to the pet. */
    private void credit(LivingEntity victim) {
        var master = master();
        if (master != null) victim.setLastHurtByPlayer(master, 100);
        victim.damageCooldownTime = 0;
    }

    @Override public boolean harm(ServerLevel level, LivingEntity target, DamageSource source, float amount) {
        credit(target);
        return BeastBody.super.harm(level, target, source, amount);
    }

    @Override public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (!mayHit(target)) return false;
        credit((LivingEntity) target);
        return super.doHurtTarget(level, target);
    }

    @Override public void bind(LivingEntity target, int ticks) {
        if (!SoulKind.boss(target) && !(target instanceof Beast beast && beast.isKing())) Binding.hold(target, ticks);
    }

    // --- its move

    @Override public BeastKind casting() { return casting == null ? kind() : casting; }
    @Override public void cast(BeastKind kind) { casting = kind; }
    @Override public int rest() { return (BeastMove.REST + random.nextInt(BeastMove.REST_MORE)) / (PetSkill.SWIFT.known(petLevel()) ? 2 : 1); }
    @Override public boolean honed() { return PetSkill.HONED.known(petLevel()); }
    @Override public boolean regal() { return PetLevel.king(petLevel()); }
    @Override public @Nullable BeastKind borrowed() { return regal() ? borrowed : null; }
    @Override public double farther() { return regal() ? KingRules.FARTHER : 0; }
    @Override public boolean aloft() { return flying(); }
    @Override public boolean planted() { return isVehicle(); }
    @Override public FoxFire flames() { return flames; }
    @Override public boolean readying() { return entityData.get(READYING); }
    @Override public void ready(boolean on) { entityData.set(READYING, on); }
    @Override public float pose(float partial) { return Mth.lerp(partial, lastPose, pose); }

    // --- harm

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // The void does not take it; whoever looks after it brings it back.
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FALL)) return false;
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            var master = master();
            if (master != null && (source.getEntity() == master || Targets.behind(source) == master)) return false;
            if (kind() == BeastKind.DARKWATER_TURTLE && readying()) damage *= Beast.SHELL;
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) hurtAt = tickCount;
        return hurt;
    }

    /** No corpse: it goes back to rest. */
    @Override public void die(DamageSource source) {
        if (isRemoved()) return;
        playSound(getDeathSound(), 1, getVoicePitch());
        Pets.puff(this);
        var master = master();
        if (master != null) Pets.fell(master, this);
        remove(RemovalReason.KILLED);
    }

    @Override public boolean causeFallDamage(double distance, float modifier, DamageSource source) { return false; }
    @Override public boolean canBreatheUnderwater() { return true; }

    // --- riding

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!belongsTo(player)) return InteractionResult.PASS;
        // A talisman is thrown, whichever hand holds it.
        if (player.getItemInHand(hand).getItem() instanceof TalismanItem || hand == InteractionHand.MAIN_HAND && player.getOffhandItem().getItem() instanceof TalismanItem) return InteractionResult.PASS;
        // Before anything else, and never passed on: the core would end up in the wrong stomach.
        InteractionHand full = PetFeeding.hand(player, hand);
        if (full != null) {
            PetFeeding.busy(player);
            if (player instanceof ServerPlayer server) PetFeeding.feed(server, this, server.getItemInHand(full));
            return InteractionResult.SUCCESS;
        }
        if (PetFeeding.still(player)) return InteractionResult.SUCCESS;
        if (player.isSecondaryUseActive() || player.isPassenger() || isVehicle()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            if (ShapeshiftLink.transformed(server)) server.sendOverlayMessage(Component.translatable("cultivation.message.human_only"));
            else mount(server);
        }
        return InteractionResult.SUCCESS;
    }

    private void mount(ServerPlayer player) {
        SwordFlight.end(player);
        if (!player.startRiding(this)) return;
        playSound(SoundEvents.HORSE_SADDLE.value(), 0.7f, 1);
        Guide.grant(player, "ch7/ride_pet");
    }

    @Override protected boolean canAddPassenger(Entity passenger) { return passenger instanceof Player player && belongsTo(player) && !isVehicle(); }
    @Override public @Nullable LivingEntity getControllingPassenger() { return getFirstPassenger() instanceof Player pilot ? pilot : null; }

    @Override protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        ride.forget();
        if (!(passenger instanceof ServerPlayer player)) return;
        // From here on nobody thinks for it, and what it was doing would go on afterwards.
        goalSelector.getAvailableGoals().forEach(WrappedGoal::stop);
        getNavigation().stop();
        measure();
    }

    @Override protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        ride.forget();
        if (!(passenger instanceof ServerPlayer player)) return;
        endMove();
        fly(false);
        measure();
        FlyingBoat.view(player, 0);
        Pets.left(player, this);
    }

    /** Where it stands itself: there is always room there. */
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) { return position(); }

    /** Whether it treads on air. Where its rider is at home the reins say so, and everybody else hears of it. */
    public boolean flying() { return level().isClientSide() && isLocalInstanceAuthoritative() ? ride.flying() : entityData.get(FLYING); }
    void fly(boolean on) { entityData.set(FLYING, on && isVehicle() && PetSkill.FLIGHT.known(petLevel())); }
    @Override public boolean isFlyingVehicle() { return flying(); }
    /** Sneaking steers it down in the air, and only lets its rider off once it is on the ground. */
    public static boolean keepsAboard(Player player) { return player.getVehicle() instanceof SpiritPet pet && pet.flying() && !pet.onGround(); }

    /** Whether it holds on to a wall. Only known where its rider is at home. */
    public boolean clinging() { return ride.clinging(); }

    @Override protected void tickRidden(Player pilot, Vec3 input) {
        super.tickRidden(pilot, input);
        setRot(pilot.getYRot(), pilot.getXRot() * 0.5f);
        yRotO = yBodyRot = yHeadRot = getYRot();
    }

    @Override public void travel(Vec3 input) {
        if (getControllingPassenger() instanceof Player pilot) ride.steer(pilot);
        else super.travel(input);
    }

    @Override public boolean canStandOnFluid(FluidState fluid) { return kind().element == Element.FIRE && fluid.is(FluidTags.LAVA); }
    @Override public VoxelShape getLiquidCollisionShape() { return Block.column(16, 0, 14.4); }
    @Override public boolean isPushedByFluid() { return !isVehicle() && kind().element != Element.WATER; }
    @Override public boolean canSprint() { return true; }
    /** Portals take the two of them together; alone it waits to be brought along. */
    @Override public boolean canUsePortal(boolean ignorePassenger) { return isVehicle() && super.canUsePortal(ignorePassenger); }

    // --- the entity itself

    @Override public boolean shouldBeSaved() { return false; }
    @Override public void checkDespawn() {}
    @Override public boolean canBeLeashed() { return false; }
    @Override protected boolean shouldDropLoot(ServerLevel level) { return false; }

    /** Needed even though it is never saved: it is written down on the way through a portal, and with its rider. */
    @Override protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putInt("level", petLevel());
        out.storeNullable("pet", UUIDUtil.CODEC, pet);
        entityData.get(OWNER).ifPresent(owner -> out.store("owner", UUIDUtil.CODEC, owner.getUUID()));
    }

    @Override protected void readAdditionalSaveData(ValueInput in) {
        setPetLevel(in.getIntOr("level", 1));
        super.readAdditionalSaveData(in);
        pet = in.read("pet", UUIDUtil.CODEC).orElse(null);
        entityData.set(OWNER, in.read("owner", UUIDUtil.CODEC).map(EntityReference::of));
    }

    @Override protected SoundEvent getAmbientSound() { return BeastVoice.ambient(kind()); }
    @Override public int getAmbientSoundInterval() { return 240; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return BeastVoice.hurt(kind()); }
    @Override protected SoundEvent getDeathSound() { return BeastVoice.death(kind()); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * BeastVoice.depth(grade()); }

    /** How much room it takes up when nobody rides it. */
    static AABB room(Pet pet, Vec3 at, boolean ridden) { return PetContent.TYPES.get(pet.kind()).getDimensions().scale((float) pet.size(ridden)).makeBoundingBox(at); }
}
