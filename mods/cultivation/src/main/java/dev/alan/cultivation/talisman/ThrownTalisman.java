package dev.alan.cultivation.talisman;

import dev.alan.cultivation.soul.SoulEntity;
import dev.alan.cultivation.spell.TreeSpirit;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A talisman on its way: straight ahead until it meets something to stick to. */
public final class ThrownTalisman extends Entity {
    private static final double SPEED = 3.2, RANGE = 32;
    /** How far past a creature still counts as hitting it. */
    private static final double MARGIN = 0.3;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ThrownTalisman.class, EntityDataSerializers.INT);

    private @Nullable ServerPlayer owner;
    private Vec3 way = Vec3.ZERO;
    private double flown;
    private int quality;
    /** Thrown in creative mode: there is nothing to give back. */
    private boolean free;

    public ThrownTalisman(EntityType<? extends ThrownTalisman> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public Talisman talisman() { return Talisman.values()[Math.clamp(entityData.get(KIND), 0, Talisman.values().length - 1)]; }

    static void launch(ServerPlayer player, Talisman talisman, int quality) {
        var thrown = new ThrownTalisman(TalismanContent.THROWN, player.level());
        thrown.owner = player;
        thrown.way = player.getLookAngle();
        thrown.quality = quality;
        thrown.free = player.hasInfiniteMaterials();
        thrown.entityData.set(KIND, talisman.ordinal());
        Vec3 eye = player.getEyePosition();
        thrown.snapTo(eye.x, eye.y, eye.z, player.getYRot(), player.getXRot());
        player.level().addFreshEntity(thrown);
        player.level().playSound(null, eye.x, eye.y, eye.z, SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.5f, 1.5f);
    }

    /** Whether it stops here. What serves the thrower and is always in the way lets it through, and so does what they ride. */
    private boolean meets(LivingEntity entity) {
        if (!entity.isAlive() || entity == owner || entity.isSpectator() || entity instanceof ArmorStand || entity instanceof Mannequin) return false;
        if (entity instanceof SoulEntity soul && soul.servesPlayer(owner) || entity instanceof TreeSpirit spirit && spirit.servesPlayer(owner)) return false;
        return entity != owner.getVehicle() || talisman().pets();
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (owner == null || owner.isRemoved() || owner.level() != level) {
            drop(level);
            return;
        }
        Vec3 from = position(), to = from.add(way.scale(Math.min(SPEED, RANGE - flown)));
        // Cold stops at the surface of water, but not when it comes from below.
        boolean surface = talisman() == Talisman.FROST && !level.getFluidState(blockPosition()).is(FluidTags.WATER);
        var wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, surface ? ClipContext.Fluid.WATER : ClipContext.Fluid.NONE, this));
        boolean blocked = wall.getType() != HitResult.Type.MISS;
        Vec3 end = blocked ? wall.getLocation() : to;
        LivingEntity met = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1), this::meets)) {
            AABB box = entity.getBoundingBox().inflate(MARGIN);
            double distance = box.contains(from) ? 0 : box.clip(from, end).map(from::distanceToSqr).orElse(Double.MAX_VALUE);
            if (distance >= nearest) continue;
            nearest = distance;
            met = entity;
        }
        if (met != null) finish(TalismanArts.stick(owner, met, talisman(), quality));
        else if (blocked) finish(land(level, wall));
        else {
            setPos(to);
            flown += SPEED;
            level.sendParticles(new DustParticleOptions(talisman().color, 0.7f), to.x, to.y, to.z, 1, 0.05, 0.05, 0.05, 0);
            if (flown >= RANGE) drop(level);
        }
    }

    private @Nullable Component land(ServerLevel level, BlockHitResult hit) {
        Talisman talisman = talisman();
        if (!talisman.element() && talisman != Talisman.PASSAGE) return TalismanArts.misplaced(talisman);
        if (level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER) && level.getBlockState(hit.getBlockPos()).getCollisionShape(level, hit.getBlockPos()).isEmpty()) {
            Blasts.freeze(level, hit.getBlockPos());
            Blasts.set(new Blasts.Blast(level, owner.getUUID(), hit.getLocation().add(0, 0.3, 0), null, talisman, quality, TalismanArts.attack(owner), 1, false));
            return null;
        }
        StuckTalisman.put(level, owner, talisman, quality, hit);
        return null;
    }

    /** @param why what kept it from sticking, or null when it did */
    private void finish(@Nullable Component why) {
        if (why != null) {
            owner.sendOverlayMessage(why);
            if (!free) TalismanArts.giveBack(owner, talisman(), quality);
        }
        discard();
    }

    private void drop(ServerLevel level) {
        if (!free) spawnAtLocation(level, stack());
        discard();
    }

    private ItemStack stack() { return TalismanItem.stack(talisman(), quality, 1); }

    @Override protected InterpolationHandler createInterpolationHandler() { return LinearInterpolationHandler.create(this, 1); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) { data.define(KIND, 0); }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
}
