package dev.alan.cultivation.sword;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.treasure.Inlay;
import java.util.Comparator;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A sword in the air: the one being ridden, one that hunts, one circling the domain, or the native sword on its flight. A picture of the real sword, never an item. */
public final class SwordEntity extends Entity {
    public enum Role { MOUNT, HUNTER, DOMAIN, NATIVE }

    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(SwordEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(SwordEntity.class, EntityDataSerializers.INT);
    /** Role, index and count packed as {@code role | index << 8 | count << 16}. */
    private static final EntityDataAccessor<Integer> PLACE = SynchedEntityData.defineId(SwordEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STRIKING = SynchedEntityData.defineId(SwordEntity.class, EntityDataSerializers.BOOLEAN);
    /** How many times its usual size it is. */
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(SwordEntity.class, EntityDataSerializers.FLOAT);
    /** What the spirit of the native sword is up to: 0 while it sleeps, 1 when all is quiet, else the id of whoever is after its owner plus 2. */
    private static final EntityDataAccessor<Integer> SPIRIT = SynchedEntityData.defineId(SwordEntity.class, EntityDataSerializers.INT);
    /** An image of the native sword, which has shapes of its own, rather than of any other. */
    private static final EntityDataAccessor<Boolean> BOUND = SynchedEntityData.defineId(SwordEntity.class, EntityDataSerializers.BOOLEAN);
    private static final double SPEED = 1.1;
    /** Ticks a sword flies on after a hit before it turns around. */
    private static final int OVERSHOOT = 5;

    private @Nullable LivingEntity target;
    private int overshoot;
    /** On the client: size and turn around its own length, now and a tick ago. */
    private final SwordSpirit spirit = new SwordSpirit();
    private float size = 1, sizeO = 1, roll, rollO;

    public SwordEntity(EntityType<? extends SwordEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static SwordEntity summon(Entity owner, ItemStack weapon, Role role, int index, int count) {
        var sword = new SwordEntity(CultivationMod.FLYING_SWORD, owner.level());
        sword.entityData.set(ITEM, weapon.copyWithCount(1));
        sword.entityData.set(OWNER, owner.getId());
        sword.entityData.set(BOUND, role == Role.NATIVE);
        sword.entityData.set(PLACE, role.ordinal() | index << 8 | count << 16);
        Vec3 home = sword.home(owner);
        sword.snapTo(home.x, home.y, home.z, owner.getYRot(), owner.getXRot());
        owner.level().addFreshEntity(sword);
        return sword;
    }

    /** Moves under someone else's feet. */
    void follow(Entity owner) { if (entityData.get(OWNER) != owner.getId()) entityData.set(OWNER, owner.getId()); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(ITEM, ItemStack.EMPTY).define(OWNER, 0).define(PLACE, 0).define(STRIKING, false).define(SIZE, 1f).define(SPIRIT, 0).define(BOUND, false);
    }

    public ItemStack item() { return entityData.get(ITEM); }
    /** Whether it is the native sword, or an image of it. */
    public boolean bound() { return entityData.get(BOUND); }
    public Role role() { return Role.values()[entityData.get(PLACE) & 0xFF]; }
    public int index() { return entityData.get(PLACE) >> 8 & 0xFF; }
    public int count() { return entityData.get(PLACE) >> 16 & 0xFF; }
    /** Away from its place, attacking or on the way back; the client then trusts the real position. */
    public boolean striking() { return entityData.get(STRIKING); }
    public @Nullable Entity owner() { return level().getEntity(entityData.get(OWNER)); }

    private Vec3 home(Entity owner) {
        double time = level().getGameTime();
        return switch (role()) {
            case MOUNT -> owner.position();
            case HUNTER -> Formation.waiting(owner.position(), owner instanceof LivingEntity living ? living.yBodyRot : owner.getYRot(), index(), count(), time);
            case DOMAIN -> Formation.circling(owner.position(), index(), count(), time);
            case NATIVE -> Formation.sheathed(owner.position(), owner instanceof LivingEntity living ? living.yBodyRot : owner.getYRot(), time);
        };
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            if (role() == Role.NATIVE && owner() instanceof LivingEntity owner) spirit.tick(this, owner);
            sizeO = size;
            size = entityData.get(SIZE);
            rollO = roll;
            // The giant sword turns while it stands in the sky, and comes down edge first.
            if (size > 1.01f && getXRot() < -80) roll += 6;
            else if (size <= 1.01f) roll = rollO = 0;
            else roll += Math.clamp(Math.round(roll / 180) * 180 - roll, -60, 60);
            return;
        }
        if (role() == Role.MOUNT) {
            // Its rider may also be the body a wandering soul left behind.
            Entity rider = owner();
            ItemStack ridden = SwordFlight.weapon(this);
            if (rider == null || ridden == null) discard();
            else {
                show(ridden);
                entityData.set(BOUND, SwordFlight.bound(this));
                setPos(home(rider));
            }
            return;
        }
        if (!(owner() instanceof ServerPlayer owner) || !SwordArts.serves(owner, this)) {
            discard();
            return;
        }
        // Steered by its owner, not by itself, unless it waits at the back.
        if (role() == Role.NATIVE) {
            if (!striking()) setPos(home(owner));
            return;
        }
        show(SwordArts.look(owner));
        entityData.set(BOUND, NativeSwords.usable(owner));
        if (role() == Role.HUNTER) hunt(level, owner);
        else setPos(home(owner));
    }

    private void show(ItemStack weapon) {
        if (!ItemStack.isSameItemSameComponents(weapon, item())) entityData.set(ITEM, weapon.copyWithCount(1));
    }

    private void hunt(ServerLevel level, ServerPlayer owner) {
        if (overshoot > 0) {
            overshoot--;
            setPos(position().add(getDeltaMovement()));
            return;
        }
        if (target != null && (!Targets.isEnemy(owner, target) || target.level() != level || target.distanceToSqr(owner) > 4 * SwordArts.HUNT_RANGE * SwordArts.HUNT_RANGE))
            target = null;
        // Swords take turns looking around, so a flock costs one search every few ticks.
        if (target == null && (tickCount + index()) % 5 == 0) target = choose(level, owner);
        if (target == null) {
            Vec3 home = home(owner);
            if (!striking() || position().distanceTo(home) <= SPEED * 1.5) {
                setDeltaMovement(Vec3.ZERO);
                setPos(home);
                entityData.set(STRIKING, false);
            } else flyTowards(home);
            return;
        }
        entityData.set(STRIKING, true);
        Vec3 aim = target.getBoundingBox().getCenter();
        flyTowards(aim);
        if (tickCount % 2 == 0) level.sendParticles(Inlay.of(item()) == null ? ParticleTypes.END_ROD : NativeSwords.light(owner), getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        if (target.getBoundingBox().inflate(0.4).contains(position())) {
            if (SwordArts.cut(owner, target, SwordArts.MYRIAD_DAMAGE))
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.35f, 1.5f);
            overshoot = OVERSHOOT;
        }
    }

    private void flyTowards(Vec3 aim) {
        Vec3 way = aim.subtract(position());
        Vec3 step = way.length() <= SPEED ? way : way.normalize().scale(SPEED);
        if (way.lengthSqr() > 1e-4) {
            face(way);
            // Keep full speed for the overshoot even when the last step was a short one.
            setDeltaMovement(way.normalize().scale(SPEED));
        }
        setPos(position().add(step));
    }

    private void face(Vec3 way) {
        setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        setXRot((float) Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance())));
    }

    /** Leaves its place at the owner's back, over the right shoulder, or is there again. */
    void away(boolean away) {
        if (away && !striking() && owner() instanceof LivingEntity owner) {
            setPos(owner.getEyePosition().add(Vec3.directionFromRotation(0, owner.getYRot() + 90).scale(0.7)));
            setRot(owner.getYRot(), owner.getXRot());
        }
        entityData.set(STRIKING, away);
    }

    /** To this place, with the tip that way. */
    void glide(Vec3 to, Vec3 way) {
        face(way);
        setPos(to);
    }

    /** Held rather than flying: somewhere, turned this way. */
    void pose(Vec3 at, float yaw, float pitch) {
        setPos(at);
        setRot(yaw, pitch);
    }

    /** @param foe whom it warns about, or null */
    void heed(boolean awake, @Nullable LivingEntity foe) { entityData.set(SPIRIT, !awake ? 0 : foe == null ? 1 : foe.getId() + 2); }
    boolean awake() { return entityData.get(SPIRIT) > 0; }
    @Nullable Entity foe() { return entityData.get(SPIRIT) > 1 ? level().getEntity(entityData.get(SPIRIT) - 2) : null; }
    /** Client only. */
    public SwordSpirit spirit() { return spirit; }

    void resize(float size) { entityData.set(SIZE, size); }
    /** How big it is meant to be right now. */
    public float scale() { return entityData.get(SIZE); }
    public float size(float partialTicks) { return Mth.lerp(partialTicks, sizeO, size); }
    public float roll(float partialTicks) { return Mth.lerp(partialTicks, rollO, roll); }

    /** So small a thing would not be drawn beyond 25 blocks; the native sword flies further. */
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return role() == Role.NATIVE ? distance < 128 * 128 : super.shouldRenderAtSqrDistance(distance); }

    /** The nearest few enemies, spread over the flock so it does not all chase the same one. */
    private @Nullable LivingEntity choose(ServerLevel level, ServerPlayer owner) {
        var enemies = level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(SwordArts.HUNT_RANGE),
            e -> Targets.isEnemy(owner, e) && owner.hasLineOfSight(e));
        if (enemies.isEmpty()) return null;
        enemies.sort(Comparator.comparingDouble(owner::distanceToSqr));
        return enemies.get(index() % enemies.size());
    }

    @Override protected InterpolationHandler createInterpolationHandler() { return LinearInterpolationHandler.create(this, 2); }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
}
