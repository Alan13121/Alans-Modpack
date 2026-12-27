package dev.alan.cultivation.talisman;

import dev.alan.cultivation.soul.SoulEntity;
import dev.alan.cultivation.secret.SecretRealms;
import dev.alan.cultivation.spell.TreeSpirit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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

/** A talisman on its way: straight ahead until it meets something to stick to, or after one enemy as part of a volley. */
public final class ThrownTalisman extends Entity {
    private static final double SPEED = 3.2, RANGE = 32;
    /** How far past a creature still counts as hitting it. */
    private static final double MARGIN = 0.3;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ThrownTalisman.class, EntityDataSerializers.INT);

    /** How fast one of a volley is, and after how many ticks it gives up. */
    private static final double SEEKING = 2;
    private static final int TIRED = 200;
    /** All that are on their way. They are not saved, so whoever leaves must get theirs back first. */
    private static final Set<ThrownTalisman> FLYING = new HashSet<>();

    /** Whom it is after, or null when it just flies ahead. */
    private @Nullable LivingEntity target;
    private boolean seeking;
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

    static void clear() { FLYING.clear(); }

    private static ThrownTalisman of(ServerPlayer player, Talisman talisman, int quality) {
        var thrown = new ThrownTalisman(TalismanContent.THROWN, player.level());
        thrown.owner = player;
        thrown.way = player.getLookAngle();
        thrown.quality = quality;
        thrown.free = player.hasInfiniteMaterials();
        thrown.entityData.set(KIND, talisman.ordinal());
        return thrown;
    }

    static void launch(ServerPlayer player, Talisman talisman, int quality) {
        var thrown = of(player, talisman, quality);
        Vec3 eye = player.getEyePosition();
        thrown.snapTo(eye.x, eye.y, eye.z, player.getYRot(), player.getXRot());
        player.level().addFreshEntity(thrown);
        player.level().playSound(null, eye.x, eye.y, eye.z, SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.5f, 1.5f);
    }

    /** One of many, from where it circled. */
    static void seek(ServerPlayer player, Talisman talisman, int quality, Vec3 from, LivingEntity target) {
        var thrown = of(player, talisman, quality);
        thrown.seeking = true;
        thrown.target = target;
        // Outwards and up at first, so that they fan out.
        thrown.way = from.subtract(player.position()).multiply(1, 0, 1).normalize().add(0, 0.7, 0).normalize();
        thrown.snapTo(from.x, from.y, from.z, player.getYRot(), 0);
        player.level().addFreshEntity(thrown);
    }

    /** Everything this player has in the air returns, before they are saved. */
    static void recall(ServerPlayer player) {
        for (var thrown : List.copyOf(FLYING)) if (thrown.owner == player && !thrown.isRemoved()) thrown.giveBack();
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
            giveBack();
            return;
        }
        if (seeking) {
            follow(level);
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

    /** Nothing is in its way. When its enemy is gone it looks for another one. */
    private void follow(ServerLevel level) {
        if (target == null || target.isRemoved() || !Blasts.enemy(level, owner.getUUID(), target)) {
            var others = Volley.targets(level, owner, position());
            target = others.isEmpty() ? null : others.getFirst();
        }
        if (target == null || tickCount > TIRED) {
            giveBack();
            return;
        }
        Vec3 from = position(), to = target.getBoundingBox().getCenter().subtract(from);
        double turn = Math.min(1, 0.15 + tickCount * 0.12);
        way = to.lengthSqr() < 1.0e-6 ? way : way.scale(1 - turn).add(to.normalize().scale(turn)).normalize();
        double step = Math.min(SEEKING, 0.4 + tickCount * 0.25);
        AABB box = target.getBoundingBox().inflate(MARGIN);
        if (tickCount > 2 && (box.contains(from) || box.clip(from, from.add(way.scale(step))).isPresent())) {
            finish(TalismanArts.stick(owner, target, talisman(), quality));
            return;
        }
        Vec3 next = from.add(way.scale(step));
        setPos(next);
        level.sendParticles(new DustParticleOptions(talisman().color, 0.7f), next.x, next.y, next.z, 1, 0.05, 0.05, 0.05, 0);
    }

    private @Nullable Component land(ServerLevel level, BlockHitResult hit) {
        Talisman talisman = talisman();
        var partner = StuckTalisman.partner(level, owner, talisman, hit);
        if (partner != null) {
            if (partner.talisman() == Talisman.PASSAGE && SecretRealms.trying(owner)) return TalismanArts.refused("trial", talisman);
            partner.combine(level, owner, talisman, quality);
            return null;
        }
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

    /** To its owner, wherever they are, whatever body they have by now. Otherwise it stays here. */
    private void giveBack() {
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        var player = owner == null ? null : !owner.isRemoved() && owner.isAlive() ? owner : Blasts.player(level, owner.getUUID());
        if (free) discard();
        else if (player == null || !player.isAlive()) drop(level);
        else {
            discard();
            TalismanArts.giveBack(player, talisman(), quality);
        }
    }

    private void drop(ServerLevel level) {
        if (!free) spawnAtLocation(level, stack());
        discard();
    }

    private ItemStack stack() { return TalismanItem.stack(talisman(), quality, 1); }

    static void loaded(Entity entity) { if (entity instanceof ThrownTalisman thrown) FLYING.add(thrown); }
    static void unloaded(Entity entity) { if (entity instanceof ThrownTalisman thrown) FLYING.remove(thrown); }

    @Override protected InterpolationHandler createInterpolationHandler() { return LinearInterpolationHandler.create(this, 1); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) { data.define(KIND, 0); }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
}
