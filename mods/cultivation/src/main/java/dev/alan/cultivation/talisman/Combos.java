package dev.alan.cultivation.talisman;

import dev.alan.cultivation.Guide;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.treasure.Stun;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/** What happens when a combination goes off. Bosses are only hurt by them. */
final class Combos {
    /** How far enemies are pulled together, frozen and charmed by one another. */
    static final double PULL = 8, FREEZE = 6, SEED = 6;
    /** Ticks of pulling, and in the ice. */
    static final int GATHER = 12, ICE = 100;
    static final int SEEDS = 4;
    private static final int CHASERS = 12, BITES = 3, CHASE = 100, AGAIN = 10;
    private static final double SIGHT = 16, CHASER_SPEED = 0.9;
    private static final double SHOT = 1.6;
    /** Ticks a flying stone keeps its speed, and the least before the second blow, when the first has worn off. */
    private static final int SHOT_TICKS = 10, LANDS = 11, GONE = 100;
    private Combos() {}

    /**
     * @param blast who, where and how strong; its talisman is the first of the two
     * @param first who it was stuck on, or who walked into it
     * @param way   which way a stone flies
     */
    static void set(Combo combo, Blasts.Blast blast, LivingEntity first, Vec3 way) {
        Blasts.Blast more = switch (combo) {
            case IMPLOSION -> blast.with(2, PULL);
            case ICE_TOMB -> blast.with(1, FREEZE);
            default -> blast;
        };
        switch (combo) {
            case IMPLOSION -> implosion(more);
            case ICE_TOMB -> tomb(more);
            case HEART_SEED -> seed(blast, first);
            case SOUL_CHASE -> chase(blast);
            case FLYING_STONE -> stone(blast, first, way);
            case THRALL_KING -> thrall(blast, (Mob) first);
            case STRAW_MAN -> {
                var player = blast.player();
                if (player != null) StrawMen.stand(player, blast, first);
            }
            case INTO_THE_JAR -> {}
        }
        if (combo != Combo.HEART_SEED && blast.talisman().five() && combo != Combo.IMPLOSION) Blasts.follow(more);
        tried(blast.player(), combo);
    }

    static void tried(@Nullable ServerPlayer player, Combo combo) {
        if (player == null) return;
        var before = player.getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY);
        var book = before.tried(combo);
        if (book != before) player.setAttached(TalismanContent.BOOK, book);
        Guide.grant(player, "ch7/talisman_combo");
        if (book.combos().size() == Combo.values().length) Guide.grant(player, "ch7/all_combos");
    }

    private static boolean free(LivingEntity one) { return !Arrays.boss(one); }

    // --- flame and binding

    private static void implosion(Blasts.Blast blast) {
        long start = blast.level().getGameTime();
        Blasts.sound(blast, SoundEvents.BEACON_DEACTIVATE, 1.5f, 1.6f);
        Blasts.run(() -> {
            long age = blast.level().getGameTime() - start;
            if (age >= GATHER) {
                Blasts.flame(blast);
                Blasts.follow(blast);
                return false;
            }
            for (LivingEntity victim : Blasts.victims(blast)) {
                if (!free(victim)) continue;
                Vec3 to = blast.at().subtract(victim.getBoundingBox().getCenter());
                double far = to.length();
                // Fast enough to be there in time, without shooting past it.
                victim.setDeltaMovement(far < 0.6 ? Vec3.ZERO : to.scale(Math.min(1.3, far * 0.3) / far));
                victim.resetFallDistance();
                victim.syncVelocity = true;
            }
            double r = PULL * (1 - age / (double) GATHER);
            for (int i = 0; i < 24; i++) {
                double angle = i * Math.PI / 12 + age * 0.25;
                blast.level().sendParticles(new DustParticleOptions(i % 2 == 0 ? Talisman.FLAME.color : Talisman.BINDING.color, 1.5f), blast.at().x + Math.cos(angle) * r, blast.at().y + Math.sin(angle * 2) * 0.4, blast.at().z + Math.sin(angle) * r, 1, 0, 0, 0, 0);
            }
            return true;
        });
    }

    // --- frost and binding

    private static void tomb(Blasts.Blast blast) {
        long start = blast.level().getGameTime();
        for (LivingEntity victim : Blasts.victims(blast)) {
            Blasts.hurt(blast, victim, blast.damage());
            if (!victim.isAlive()) continue;
            Display.BlockDisplay ice = null;
            if (victim instanceof Mob mob && free(victim)) {
                Stun.hold(mob, ICE);
                // The blow itself must not throw anyone about inside the ice.
                mob.setDeltaMovement(Vec3.ZERO);
                ice = ice(blast.level(), victim);
            }
            var block = ice;
            Blasts.run(() -> {
                boolean here = victim.isAlive() && !victim.isRemoved() && victim.level() == blast.level();
                if (here && blast.level().getGameTime() - start < ICE) {
                    if (block != null) {
                        if (block.position().distanceToSqr(victim.position()) > 1.0e-4) block.setPos(victim.position());
                    }
                    return true;
                }
                if (block != null) {
                    block.discard();
                    blast.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), victim.getX(), victim.getY(0.5), victim.getZ(), 40, victim.getBbWidth() / 2, victim.getBbHeight() / 3, victim.getBbWidth() / 2, 0.1);
                    blast.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 1, 0.8f);
                }
                if (here && Blasts.harms(blast, victim)) Blasts.hurt(blast, victim, blast.damage());
                return false;
            });
        }
        Blasts.particles(blast, ParticleTypes.SNOWFLAKE, 160, FREEZE / 3, 0.8, 0.15);
        Blasts.sound(blast, SoundEvents.PLAYER_HURT_FREEZE, 1.8f, 0.6f);
        Blasts.sound(blast, SoundEvents.GLASS_PLACE, 1.5f, 0.6f);
    }

    private static final double MARGIN = 0.12;

    /** A block of ice around someone, only to be seen. */
    private static Display.BlockDisplay ice(ServerLevel level, LivingEntity one) {
        var ice = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level) {
            /** It must not outlast the cold, whatever happens to the server. */
            @Override public boolean shouldBeSaved() { return false; }
        };
        AABB box = one.getBoundingBox().inflate(MARGIN);
        var data = new CompoundTag();
        data.putInt("teleport_duration", 1);
        var transformation = new CompoundTag();
        transformation.put("left_rotation", floats(0, 0, 0, 1));
        transformation.put("right_rotation", floats(0, 0, 0, 1));
        transformation.put("translation", floats((float) -box.getXsize() / 2, (float) -MARGIN, (float) -box.getZsize() / 2));
        transformation.put("scale", floats((float) box.getXsize(), (float) box.getYsize(), (float) box.getZsize()));
        data.put("transformation", transformation);
        ice.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data));
        ice.setBlockState(Blocks.ICE.defaultBlockState());
        // At the feet and not at the corner of the ice: that one is inside the ground, where it is dark.
        ice.setPos(one.position());
        level.addFreshEntity(ice);
        return ice;
    }

    private static ListTag floats(float... values) {
        var list = new ListTag();
        for (float value : values) list.add(FloatTag.valueOf(value));
        return list;
    }

    // --- vine and charm

    private static void seed(Blasts.Blast blast, LivingEntity first) {
        if (!(first instanceof Mob root) || blast.owner() == null) return;
        int ticks = Talisman.CHARM.seconds(blast.quality()) * 20;
        var near = new ArrayList<Mob>();
        for (Mob mob : blast.level().getEntitiesOfClass(Mob.class, root.getBoundingBox().inflate(SEED), m -> m != root && free(m) && Blasts.enemy(blast.level(), blast.owner(), m) && m.distanceToSqr(root) <= SEED * SEED)) near.add(mob);
        near.sort(Comparator.comparingDouble(m -> m.distanceToSqr(root)));
        TalismanArts.enthral(root, blast, ticks, false);
        for (Mob mob : near.subList(0, Math.min(SEEDS, near.size()))) {
            TalismanArts.enthral(mob, blast, ticks, false);
            thread(blast.level(), root.getBoundingBox().getCenter(), mob.getBoundingBox().getCenter(), new DustParticleOptions(Talisman.VINE.color, 1.1f));
        }
        Blasts.particles(blast, ParticleTypes.HEART, 12, 1, 0.8, 0);
        Blasts.sound(blast, SoundEvents.GRASS_BREAK, 1.5f, 0.6f);
        Blasts.sound(blast, SoundEvents.EVOKER_CAST_SPELL, 1, 1.4f);
    }

    static void thread(ServerLevel level, Vec3 from, Vec3 to, net.minecraft.core.particles.ParticleOptions particle) {
        int steps = Math.max(2, (int) (from.distanceTo(to) * 4));
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps);
            level.sendParticles(particle, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0);
        }
    }

    // --- giant and charm

    private static void thrall(Blasts.Blast blast, Mob mob) {
        TalismanArts.enthral(mob, blast, Talisman.CHARM.seconds(blast.quality()) * 20, true);
        Blasts.particles(blast, new DustParticleOptions(Talisman.GIANT.color, 1.8f), 50, 0.6, 0.9, 0);
        Blasts.sound(blast, SoundEvents.RAVAGER_ROAR, 1, 0.8f);
    }

    // --- blades and swiftness

    /** One blade that looks for its own way. */
    private static final class Chaser {
        Vec3 at, way;
        @Nullable LivingEntity prey;
        final Set<LivingEntity> struck = new HashSet<>();
        int bites = BITES, wait = 3;

        Chaser(Vec3 at, Vec3 way) {
            this.at = at;
            this.way = way;
        }
    }

    private static boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    private static void chase(Blasts.Blast blast) {
        var all = new ArrayList<Chaser>();
        for (int i = 0; i < CHASERS; i++) all.add(new Chaser(blast.at(), Vec3.directionFromRotation(-15, i * 360f / CHASERS)));
        long start = blast.level().getGameTime();
        var dust = new DustParticleOptions(blast.talisman().color, 1.1f);
        Blasts.sound(blast, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8f, 1.8f);
        Blasts.sound(blast, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2f, 1.5f);
        Blasts.run(() -> {
            var level = blast.level();
            var prey = level.getEntitiesOfClass(LivingEntity.class, new AABB(blast.at(), blast.at()).inflate(SIGHT), e -> e.getBoundingBox().distanceToSqr(blast.at()) <= SIGHT * SIGHT && Blasts.harms(blast, e));
            var chased = new HashMap<LivingEntity, Integer>();
            for (Chaser one : all) if (one.prey != null) chased.merge(one.prey, 1, Integer::sum);
            for (Chaser one : List.copyOf(all)) {
                if (one.wait > 0) one.wait--;
                else {
                    if (one.prey == null || !prey.contains(one.prey)) {
                        one.prey = next(level, one, prey, chased);
                        if (one.prey != null) chased.merge(one.prey, 1, Integer::sum);
                    }
                    if (one.prey != null) {
                        Vec3 to = one.prey.getBoundingBox().getCenter().subtract(one.at);
                        if (to.lengthSqr() > 1.0e-4) one.way = one.way.scale(0.35).add(to.normalize().scale(0.65)).normalize();
                    }
                }
                Vec3 from = one.at, to = from.add(one.way.scale(CHASER_SPEED));
                if (clear(level, from, to)) one.at = to;
                else {
                    // It glances off and looks for another way.
                    one.way = one.way.scale(-1);
                    one.prey = null;
                }
                for (int i = 0; i < 4; i++) {
                    Vec3 at = from.lerp(one.at, i / 4.0);
                    level.sendParticles(dust, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                }
                if (one.wait > 0 || one.prey == null || !one.prey.getBoundingBox().inflate(0.4).contains(one.at) && one.prey.getBoundingBox().inflate(0.4).clip(from, one.at).isEmpty()) continue;
                Blasts.hurt(blast, one.prey, blast.damage());
                level.sendParticles(ParticleTypes.CRIT, one.prey.getX(), one.prey.getY(0.6), one.prey.getZ(), 6, 0.2, 0.3, 0.2, 0.2);
                one.struck.add(one.prey);
                one.prey = null;
                one.wait = prey.stream().allMatch(e -> one.struck.contains(e) || !e.isAlive()) ? AGAIN : 0;
                if (--one.bites == 0) all.remove(one);
            }
            return !all.isEmpty() && level.getGameTime() - start < CHASE;
        });
    }

    /** Someone it has not struck yet, whom few others are after, and near. */
    private static @Nullable LivingEntity next(ServerLevel level, Chaser one, List<LivingEntity> prey, Map<LivingEntity, Integer> chased) {
        return prey.stream().filter(e -> e.isAlive() && clear(level, one.at, e.getBoundingBox().getCenter()))
            .min(Comparator.<LivingEntity, Boolean>comparing(one.struck::contains).thenComparing(e -> chased.getOrDefault(e, 0)).thenComparing(e -> e.getBoundingBox().distanceToSqr(one.at))).orElse(null);
    }

    // --- mountain and swiftness

    private static void stone(Blasts.Blast blast, LivingEntity victim, Vec3 way) {
        Blasts.hurt(blast, victim, blast.damage());
        Vec3 level = new Vec3(way.x, 0, way.z), flat = level.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : level.normalize();
        long start = blast.level().getGameTime();
        boolean flies = free(victim);
        var struck = new HashSet<LivingEntity>();
        struck.add(victim);
        if (flies && victim.isAlive()) {
            victim.stopRiding();
            victim.setDeltaMovement(flat.x * SHOT, 0.42, flat.z * SHOT);
            victim.syncVelocity = true;
        }
        Blasts.particles(blast, ParticleTypes.EXPLOSION, 3, 0.4, 0.3, 0);
        Blasts.sound(blast, SoundEvents.GENERIC_EXPLODE.value(), 1, 0.7f);
        Blasts.sound(blast, SoundEvents.STONE_BREAK, 2, 0.4f);
        boolean[] stopped = {!flies};
        Blasts.run(() -> {
            long age = blast.level().getGameTime() - start;
            if (victim.isRemoved() || victim.level() != blast.level() || age > GONE) return false;
            victim.resetFallDistance();
            if (!stopped[0]) {
                for (LivingEntity other : blast.level().getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(0.6).expandTowards(victim.getDeltaMovement()), e -> !struck.contains(e) && Blasts.harms(blast, e))) {
                    struck.add(other);
                    Blasts.hurt(blast, other, blast.damage());
                    if (free(other)) {
                        other.push(flat.x * 0.5, 0.35, flat.z * 0.5);
                        other.syncVelocity = true;
                    }
                }
                stopped[0] = victim.horizontalCollision || age > 3 && victim.onGround() || victim.isInWater();
                if (!stopped[0] && age < SHOT_TICKS && victim.isAlive()) {
                    victim.setDeltaMovement(flat.x * SHOT, victim.getDeltaMovement().y, flat.z * SHOT);
                    victim.syncVelocity = true;
                }
                blast.level().sendParticles(new DustParticleOptions(blast.talisman().color, 1.8f), victim.getX(), victim.getY(0.5), victim.getZ(), 6, 0.3, 0.4, 0.3, 0);
                blast.level().sendParticles(ParticleTypes.CLOUD, victim.getX(), victim.getY(0.5), victim.getZ(), 2, 0.2, 0.3, 0.2, 0.02);
            }
            if (!stopped[0] || age < LANDS) return true;
            if (Blasts.harms(blast, victim)) Blasts.hurt(blast, victim, blast.damage());
            blast.level().sendParticles(ParticleTypes.POOF, victim.getX(), victim.getY() + 0.1, victim.getZ(), 16, 0.4, 0.1, 0.4, 0.05);
            blast.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.STONE_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 1.4f, 0.5f);
            return false;
        });
    }
}
