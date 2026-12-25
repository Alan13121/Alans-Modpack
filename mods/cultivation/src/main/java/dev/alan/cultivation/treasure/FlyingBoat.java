package dev.alan.cultivation.treasure;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.SafeFall;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The flying boat: moves like creative flight at twice the speed, with room for one more. Gone as soon as its owner gets off. */
public final class FlyingBoat extends Entity {
    /** Sword flight has the same: twice the creative speed, and the same drag. */
    private static final double SPEED = 0.1 * 0.98, DRAG = 0.91, DRAG_UP = 0.6;
    /** How much further away the camera is than usual, in blocks. */
    private static final double VIEW = 4;
    private static final Identifier VIEW_ID = CultivationMod.id("flying_boat_view");
    /** A held mouse button uses the item again and again; only the first counts. */
    private static final int REPEAT = 8;
    private static final Map<UUID, Long> USED = new HashMap<>();

    private @Nullable UUID owner;

    public FlyingBoat(EntityType<? extends FlyingBoat> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    static void clear() { USED.clear(); }

    static boolean toggle(ServerPlayer player) {
        long now = player.level().getGameTime();
        Long last = USED.put(player.getUUID(), now);
        if (last != null && now >= last && now - last < REPEAT) return false;
        if (player.getVehicle() instanceof FlyingBoat boat && player.getUUID().equals(boat.owner)) {
            sound(player, 0.8f);
            boat.discard();
            return true;
        }
        player.stopRiding();
        var boat = new FlyingBoat(TreasureContent.BOAT_ENTITY, player.level());
        boat.owner = player.getUUID();
        boat.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
        player.level().addFreshEntity(boat);
        if (!player.startRiding(boat, true, true)) {
            boat.discard();
            return false;
        }
        sound(player, 1.3f);
        return true;
    }

    private static void sound(ServerPlayer player, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1f, pitch);
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.2, player.getZ(), 16, 0.7, 0.1, 0.7, 0.03);
    }

    /** Sneaking lowers the boat, and only lets its pilot out once it is on the ground. */
    public static boolean keepsAboard(Player player) {
        return player.getVehicle() instanceof FlyingBoat boat && boat.getControllingPassenger() == player && !boat.onGround();
    }

    @Override public void tick() {
        super.tick();
        if (isLocalInstanceAuthoritative()) {
            if (level().isClientSide() && getControllingPassenger() instanceof Player pilot) steer(pilot);
        } else setDeltaMovement(Vec3.ZERO);
        if (!(level() instanceof ServerLevel level)) return;
        if (!(getFirstPassenger() instanceof ServerPlayer pilot) || !pilot.getUUID().equals(owner)) {
            // After loading, the pilot may take a moment to sit down.
            if (tickCount > 5 || !getPassengers().isEmpty()) discard();
            return;
        }
        if (tickCount == 3) pilot.sendOverlayMessage(Component.translatable("cultivation.boat.hint"));
        if (tickCount % 3 == 0) level.sendParticles(ParticleTypes.CLOUD, getX(), getY() - 0.1, getZ(), 1, 0.4, 0, 0.4, 0.005);
    }

    private void steer(Player pilot) {
        setYRot(pilot.getYRot());
        double push = SPEED * (pilot.isSprinting() ? 2 : 1), side = pilot.xxa, ahead = pilot.zza, length = Math.sqrt(side * side + ahead * ahead);
        if (length > 1) {
            side /= length;
            ahead /= length;
        }
        double sin = Mth.sin(getYRot() * Mth.DEG_TO_RAD), cos = Mth.cos(getYRot() * Mth.DEG_TO_RAD);
        int up = (pilot.isJumping() ? 1 : 0) - (pilot.isShiftKeyDown() ? 1 : 0);
        setDeltaMovement(getDeltaMovement().add((side * cos - ahead * sin) * push, up * push * 3, (ahead * cos + side * sin) * push));
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().multiply(DRAG, DRAG_UP, DRAG));
    }

    // --- who sits where

    @Override public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (player.isSecondaryUseActive() || player.isPassenger() || !canAddPassenger(player)) return InteractionResult.PASS;
        if (!level().isClientSide()) player.startRiding(this);
        return InteractionResult.SUCCESS;
    }

    @Override protected boolean canAddPassenger(Entity passenger) { return passenger instanceof Player && getPassengers().size() < 2; }
    @Override public @Nullable LivingEntity getControllingPassenger() { return getFirstPassenger() instanceof Player pilot ? pilot : null; }

    @Override protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        double along = getPassengers().size() < 2 ? 0 : getPassengers().indexOf(passenger) == 0 ? 0.45 : -0.55;
        return new Vec3(0, 0.2, along).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override protected void positionRider(Entity passenger, MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof LivingEntity living) living.setYBodyRot(getYRot());
    }

    @Override protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (passenger instanceof ServerPlayer player) view(player, true);
    }

    @Override protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!(passenger instanceof ServerPlayer player)) return;
        view(player, false);
        SafeFall.grant(player);
    }

    private static void view(ServerPlayer player, boolean far) {
        var distance = player.getAttribute(Attributes.CAMERA_DISTANCE);
        if (distance == null) return;
        distance.removeModifier(VIEW_ID);
        if (far) distance.addTransientModifier(new AttributeModifier(VIEW_ID, VIEW, AttributeModifier.Operation.ADD_VALUE));
    }

    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) { return position(); }

    // --- the boat itself

    @Override public boolean canSprint() { return true; }
    @Override public boolean isFlyingVehicle() { return true; }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public float maxUpStep() { return 1; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected InterpolationHandler createInterpolationHandler() { return LinearInterpolationHandler.create(this, 3); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {}
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) { owner = input.read("owner", UUIDUtil.CODEC).orElse(null); }
    /** Needed even though the boat is never saved: it is written down on the way to another dimension and with its pilot. */
    @Override protected void addAdditionalSaveData(ValueOutput output) { output.storeNullable("owner", UUIDUtil.CODEC, owner); }
}
