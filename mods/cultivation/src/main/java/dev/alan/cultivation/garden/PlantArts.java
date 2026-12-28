package dev.alan.cultivation.garden;

import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.pet.SpiritPet;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/** What spirit plants do for those around them. A sapling has three tenths of a full-grown plant's power, a great one six. */
public final class PlantArts {
    /** Blocks to the side, for a full-grown plant; the smaller ones reach just as far, but for the maple. */
    public static final int TEA_RANGE = 12, BAMBOO_RANGE = 16, LOTUS_RANGE = 12, MAPLE_RANGE = 24, SOUL_RANGE = 24;
    /** How many times as fast pets recover beside a full-grown soul lotus. */
    public static final int NURSING = 3;
    public static final float BLADE = 10, HEAL = 2;
    /** Seconds under a maple before its warmth stays with someone, for how long, and how far its crown reaches. */
    public static final int WARM_UP = 5, WARMTH = 12000;
    private static final int SHADE = 10, BELOW = 6;
    private PlantArts() {}

    /** Whether something is around a plant: beside it, or anywhere up in it. */
    static boolean near(SpiritRootBlockEntity root, Vec3 at, double range) {
        var pos = root.getBlockPos();
        return at.y > pos.getY() - BELOW && at.y < pos.getY() + root.plant().top() + 2 && Math.hypot(at.x - pos.getX() - 0.5, at.z - pos.getZ() - 0.5) <= range;
    }

    static AABB around(SpiritRootBlockEntity root, double range) {
        var pos = root.getBlockPos();
        return new AABB(pos).inflate(range, 0, range).expandTowards(0, root.plant().top(), 0).expandTowards(0, -BELOW, 0);
    }

    /** How much faster meditation goes next to a tea tree. Only the best one counts. */
    public static double meditation(Player player) {
        double best = 0;
        for (var root : Garden.roots(player.level())) if (root.plant() == Plant.TEA_TREE && near(root, player.position(), TEA_RANGE)) best = Math.max(best, Harvest.strength(root.shown()));
        return 1 + best;
    }

    /** How much a soul lotus does for the spirit pets of whoever is near: 0 without one, 1 for a full-grown one. The pets themselves may be out of this world at the moment. */
    public static double nursing(Player player) {
        double best = 0;
        for (var root : Garden.roots(player.level())) if (root.plant() == Plant.SOUL_LOTUS && near(root, player.position(), SOUL_RANGE)) best = Math.max(best, Harvest.strength(root.shown()));
        return best;
    }

    /** Whether a maple keeps monsters from appearing here. */
    public static boolean barsSpawning(Mob mob) {
        for (var root : Garden.roots(mob.level())) {
            if (root.plant() != Plant.EMBER_MAPLE) continue;
            double range = MAPLE_RANGE * Harvest.strength(root.shown());
            if (range > 0 && Vec3.atCenterOf(root.getBlockPos()).distanceToSqr(mob.position()) <= range * range) return Arrays.hostile(mob);
        }
        return false;
    }

    // --- every second

    static void tick(ServerLevel level, SpiritRootBlockEntity root) {
        if (Harvest.strength(root.shown()) == 0) return;
        switch (root.plant()) {
            case SWORD_BAMBOO -> strike(level, root);
            case EMBER_MAPLE -> warm(level, root);
            default -> {}
        }
    }

    /** One blade flies at the nearest enemy that a leaf can see. Nobody has to be there for it. */
    private static void strike(ServerLevel level, SpiritRootBlockEntity root) {
        var middle = Vec3.atCenterOf(root.getBlockPos());
        List<Mob> enemies = level.getEntitiesOfClass(Mob.class, around(root, BAMBOO_RANGE), m -> Arrays.hostile(m) && near(root, m.position(), BAMBOO_RANGE));
        if (enemies.isEmpty()) return;
        enemies.sort(Comparator.comparingDouble(m -> m.distanceToSqr(middle)));
        for (Mob enemy : enemies.subList(0, Math.min(4, enemies.size()))) {
            Vec3 goal = enemy.getBoundingBox().getCenter(), from = aim(level, root, goal);
            if (from == null) continue;
            Vec3 way = goal.subtract(from);
            int steps = (int) Math.ceil(way.length() * 3);
            for (int i = 0; i <= steps; i++) {
                Vec3 at = from.add(way.scale(i / (double) steps));
                level.sendParticles(new DustParticleOptions(i % 3 == 0 ? 0xFFFFFF : 0xBFD8DC, 0.9f), at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, goal.x, goal.y, goal.z, 1, 0, 0, 0, 0);
            level.playSound(null, goal.x, goal.y, goal.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.BLOCKS, 0.5f, 1.7f);
            var planter = root.planter() == null ? null : level.getServer().getPlayerList().getPlayer(root.planter());
            if (planter != null) enemy.setLastHurtByPlayer(planter, 100);
            enemy.damageCooldownTime = 0;
            enemy.hurtServer(level, level.damageSources().magic(), (float) (BLADE * Harvest.strength(root.shown())));
            return;
        }
    }

    /** Where a blade can start without hitting a wall on its way, or null. */
    private static @Nullable Vec3 aim(ServerLevel level, SpiritRootBlockEntity root, Vec3 goal) {
        for (int i = 0; i < 6; i++) {
            Vec3 from = root.leaf(level.getRandom());
            if (from != null && level.clip(new ClipContext(from, goal, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS) return from;
        }
        return null;
    }

    private static void warm(ServerLevel level, SpiritRootBlockEntity root) {
        double strength = Harvest.strength(root.shown());
        int full = (int) (WARMTH * strength);
        var before = Map.copyOf(root.standing);
        root.standing.clear();
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || !near(root, player.position(), Math.max(3, SHADE * strength))) continue;
            int seconds = before.getOrDefault(player.getUUID(), 0) + 1;
            root.standing.put(player.getUUID(), seconds);
            var has = player.getEffect(MobEffects.FIRE_RESISTANCE);
            // Renewed now and then, not every second.
            if (seconds >= WARM_UP && (has == null || !has.isInfiniteDuration() && has.getDuration() < full - 200)) {
                player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, full));
                level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1, player.getZ(), 12, 0.4, 0.6, 0.4, 0.01);
            }
        }
    }

    /** Lotuses heal and cleanse. Whoever stands among several gets only what the best of them gives. */
    static void soothe(ServerLevel level, Collection<SpiritRootBlockEntity> roots) {
        Map<LivingEntity, Double> best = null;
        for (var root : roots) {
            double strength = Harvest.strength(root.shown());
            if (root.plant() != Plant.MOON_LOTUS || strength == 0) continue;
            if (best == null) best = new HashMap<>();
            for (LivingEntity friend : level.getEntitiesOfClass(LivingEntity.class, around(root, LOTUS_RANGE), e -> friend(e) && near(root, e.position(), LOTUS_RANGE))) best.merge(friend, strength, Math::max);
        }
        if (best != null) best.forEach((friend, strength) -> {
            boolean helped = friend.getHealth() < friend.getMaxHealth();
            if (helped) friend.heal((float) (HEAL * strength));
            for (MobEffectInstance effect : List.copyOf(friend.getActiveEffects()))
                if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) helped |= friend.removeEffect(effect.getEffect());
            if (helped) level.sendParticles(new DustParticleOptions(0xCFE4FF, 1), friend.getX(), friend.getY() + friend.getBbHeight() * 0.6, friend.getZ(), 6, 0.35, 0.5, 0.35, 0);
        });
    }

    /** Players, spirit pets, and whatever has been tamed. */
    private static boolean friend(LivingEntity entity) {
        return entity.isAlive() && (entity instanceof Player player ? !player.isSpectator() : entity instanceof SpiritPet || entity instanceof OwnableEntity pet && pet.getOwnerReference() != null);
    }
}
