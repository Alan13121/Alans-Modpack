package dev.alan.cultivation.talisman;

import dev.alan.cultivation.Guide;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.spell.Binding;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What happens when an element talisman goes off. Only enemies are hurt, and no block breaks. */
final class Blasts {
    /**
     * @param on     who it was stuck on, or null when it was on a block
     * @param sheets how many of the same kind go off together
     * @param times  how much harder a combination strikes
     * @param least  how far it reaches at least
     */
    record Blast(ServerLevel level, @Nullable UUID owner, Vec3 at, @Nullable LivingEntity on, Talisman talisman, int quality, float attack, int sheets, boolean trap, float times, double least) {
        Blast(ServerLevel level, @Nullable UUID owner, Vec3 at, @Nullable LivingEntity on, Talisman talisman, int quality, float attack, int sheets, boolean trap) { this(level, owner, at, on, talisman, quality, attack, sheets, trap, 1, 0); }
        Blast with(float times, double least) { return new Blast(level, owner, at, on, talisman, quality, attack, sheets, trap, times, least); }
        float damage() { return times * talisman.damage(quality, attack, sheets); }
        double reach() { return Math.max(least, talisman.reach(sheets)); }
        /** Whoever threw it, wherever they are now. */
        @Nullable ServerPlayer player() { return Blasts.player(level, owner); }
    }

    private static final int BLADES = 12, LEAPS = 4, VINES = 60, COLD = 100, FIRE = 5;
    private static final double BLADE_SPEED = 1.5, LIFT = 0.95;
    /** Ticks after the throw before touching the ground counts, and after which nobody comes down any more. */
    private static final int LANDS = 11, GONE = 100;

    /** What goes on for a while; false when it is over. */
    private static final List<BooleanSupplier> RUNNING = new ArrayList<>();
    /** Whether the harm that is being done right now comes from a trap: that does not show where its owner is. */
    private static boolean unseen;
    private Blasts() {}

    static void clear() { RUNNING.clear(); }
    static boolean unseen() { return unseen; }

    /** Whatever this harms does not show where the player is. */
    static void quietly(Runnable harm) {
        boolean before = unseen;
        unseen = true;
        try {
            harm.run();
        } finally {
            unseen = before;
        }
    }

    static void run(BooleanSupplier step) { RUNNING.add(step); }

    static void tick() {
        for (var step : List.copyOf(RUNNING)) if (!step.getAsBoolean()) RUNNING.remove(step);
    }

    static @Nullable ServerPlayer player(ServerLevel level, @Nullable UUID id) { return id == null ? null : level.getServer().getPlayerList().getPlayer(id); }

    /** Whom the talismans of this player are for. When they are offline, whoever is an enemy of everybody. */
    static boolean enemy(ServerLevel level, @Nullable UUID owner, LivingEntity entity) {
        if (!entity.isAlive() || Arrays.imprisoned(entity)) return false;
        var player = player(level, owner);
        return player != null ? Targets.isEnemy(player, entity) : entity instanceof Mob mob && Targets.isHostile(mob);
    }

    /** Whom one may stick on directly: also monsters that leave everyone alone until they are bothered. */
    static boolean fair(ServerPlayer player, LivingEntity entity) {
        return Targets.isEnemy(player, entity) || entity instanceof Enemy && Targets.canHit(player, entity) && !Targets.isSpared(entity);
    }

    static boolean harms(Blast blast, LivingEntity entity) { return entity == blast.on ? entity.isAlive() && !Arrays.imprisoned(entity) : enemy(blast.level, blast.owner, entity); }

    static List<LivingEntity> victims(Blast blast) {
        double reach = blast.reach();
        return blast.level.getEntitiesOfClass(LivingEntity.class, new AABB(blast.at, blast.at).inflate(reach), e -> e.getBoundingBox().distanceToSqr(blast.at) <= reach * reach && harms(blast, e));
    }

    // --- going off

    static void set(Blast blast) {
        switch (blast.talisman) {
            case BLADES -> blades(blast);
            case VINE -> vine(blast);
            case FROST -> frost(blast);
            case FLAME -> flame(blast);
            case MOUNTAIN -> mountain(blast);
            case THUNDER -> thunder(blast);
            default -> { return; }
        }
        follow(blast);
    }

    /** What comes after every one of them. */
    static void follow(Blast blast) {
        TalismanArts.chain(blast);
        var player = blast.player();
        if (player != null && blast.sheets >= 5) Guide.grant(player, "ch7/talisman_stack");
    }

    /** The usual moment of safety after a hit stays: throwing them one by one does less than five at once. @return what it took */
    static float hurt(Blast blast, LivingEntity victim, float amount) {
        var player = blast.player();
        if (player != null) victim.setLastHurtByPlayer(player, 100);
        var sources = blast.level.damageSources();
        float before = victim.getHealth() + victim.getAbsorptionAmount();
        boolean quiet = unseen;
        unseen |= blast.trap;
        try {
            victim.hurtServer(blast.level, player != null && player.level() == blast.level ? sources.indirectMagic(player, player) : sources.magic(), amount);
        } finally {
            unseen = quiet;
        }
        if (blast.trap && player != null && victim.isDeadOrDying()) Guide.grant(player, "ch7/talisman_trap");
        return Math.max(0, before - victim.getHealth() - victim.getAbsorptionAmount());
    }

    static void sound(Blast blast, SoundEvent sound, float volume, float pitch) { blast.level.playSound(null, blast.at.x, blast.at.y, blast.at.z, sound, SoundSource.PLAYERS, volume, pitch); }

    static void particles(Blast blast, ParticleOptions particle, int count, double spread, double height, double speed) {
        blast.level.sendParticles(particle, blast.at.x, blast.at.y, blast.at.z, count, spread, height, spread, speed);
    }

    /** Level with the ground, through everyone, until a wall. */
    private static void blades(Blast blast) {
        var struck = new HashSet<LivingEntity>();
        var ways = new ArrayList<Vec3>();
        for (int i = 0; i < BLADES; i++) ways.add(Vec3.directionFromRotation(0, i * 360f / BLADES));
        double[] gone = {0};
        var dust = new DustParticleOptions(blast.talisman.color, 1.1f);
        sound(blast, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7f, 1.8f);
        sound(blast, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2f, 1.5f);
        BooleanSupplier step = () -> {
            double from = gone[0], to = Math.min(blast.reach(), from + BLADE_SPEED);
            gone[0] = to;
            for (var all = ways.iterator(); all.hasNext(); ) {
                Vec3 way = all.next(), start = blast.at.add(way.scale(from)), end = blast.at.add(way.scale(to));
                var wall = blast.level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                if (wall.getType() != HitResult.Type.MISS) {
                    end = wall.getLocation();
                    all.remove();
                }
                for (LivingEntity victim : blast.level.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(0.5, 1.2, 0.5), e -> !struck.contains(e) && harms(blast, e))) {
                    // A blade is as high as a man, but thin.
                    AABB box = victim.getBoundingBox().inflate(0.25, 1, 0.25);
                    if (!box.contains(start) && box.clip(start, end).isEmpty()) continue;
                    struck.add(victim);
                    hurt(blast, victim, blast.damage());
                    blast.level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 8, 0.2, 0.3, 0.2, 0.2);
                }
                for (int i = 0; i < 6; i++) {
                    Vec3 at = start.lerp(end, i / 6.0);
                    blast.level.sendParticles(dust, at.x, at.y, at.z, 1, 0, 0.12, 0, 0);
                }
                blast.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 1, 0, 0, 0, 0);
            }
            return !ways.isEmpty() && gone[0] < blast.reach();
        };
        // The first piece at once, or a trap would be too slow for its own victim.
        if (step.getAsBoolean()) RUNNING.add(step);
    }

    private static void vine(Blast blast) {
        float drunk = 0;
        for (LivingEntity victim : victims(blast)) {
            drunk += hurt(blast, victim, blast.damage());
            if (!Arrays.boss(victim)) Binding.hold(victim, VINES);
            for (int i = 0; i < 16; i++) {
                double angle = i * 0.9, r = victim.getBbWidth() * 0.6 + 0.15;
                blast.level.sendParticles(new DustParticleOptions(blast.talisman.color, 1.3f), victim.getX() + Math.cos(angle) * r, victim.getY() + victim.getBbHeight() * i / 20, victim.getZ() + Math.sin(angle) * r, 1, 0, 0, 0, 0);
            }
        }
        var player = blast.player();
        if (drunk > 0 && player != null && player.isAlive()) {
            player.heal(drunk / 2);
            player.level().sendParticles(ParticleTypes.HEART, player.getX(), player.getY(1.1), player.getZ(), 4, 0.4, 0.2, 0.4, 0);
        }
        particles(blast, ParticleTypes.HAPPY_VILLAGER, 40, blast.reach() / 2.5, 0.4, 0);
        sound(blast, SoundEvents.GRASS_BREAK, 1.6f, 0.6f);
    }

    private static void frost(Blast blast) {
        for (LivingEntity victim : victims(blast)) {
            hurt(blast, victim, blast.damage());
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, COLD, 2), blast.player());
        }
        particles(blast, ParticleTypes.SNOWFLAKE, 110, blast.reach() / 3, 0.6, 0.12);
        particles(blast, ParticleTypes.CLOUD, 25, blast.reach() / 3, 0.2, 0.03);
        sound(blast, SoundEvents.PLAYER_HURT_FREEZE, 1.5f, 0.8f);
        sound(blast, SoundEvents.GLASS_BREAK, 0.8f, 1.4f);
    }

    /** Nine by nine, of the kind that melts again in the light. */
    static void freeze(ServerLevel level, BlockPos middle) {
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-4, 0, -4), middle.offset(4, 0, 4)))
            if (level.getBlockState(pos).is(Blocks.WATER) && level.getFluidState(pos).isSource() && level.getBlockState(pos.above()).isAir())
                level.setBlockAndUpdate(pos, Blocks.FROSTED_ICE.defaultBlockState());
    }

    static void flame(Blast blast) {
        for (LivingEntity victim : victims(blast)) {
            hurt(blast, victim, blast.damage());
            victim.igniteForSeconds(FIRE);
        }
        particles(blast, ParticleTypes.EXPLOSION, 4 + blast.sheets * 2, blast.reach() / 4, 0.4, 0);
        particles(blast, ParticleTypes.FLAME, 70, blast.reach() / 4, 0.5, 0.12);
        particles(blast, ParticleTypes.LAVA, 10, 0.5, 0.2, 0);
        sound(blast, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, Math.max(0.6f, 1.2f - blast.sheets * 0.08f));
    }

    private static void mountain(Blast blast) {
        long now = blast.level.getGameTime();
        for (LivingEntity victim : victims(blast)) {
            hurt(blast, victim, blast.damage());
            if (!victim.isAlive()) continue;
            if (!Arrays.boss(victim)) {
                victim.setDeltaMovement(victim.getDeltaMovement().x * 0.3, LIFT, victim.getDeltaMovement().z * 0.3);
                victim.syncVelocity = true;
            }
            RUNNING.add(() -> {
                long age = blast.level.getGameTime() - now;
                if (!victim.isAlive() || victim.level() != blast.level || age > GONE) return false;
                // The second blow is all there is to the landing.
                victim.resetFallDistance();
                if (age < LANDS || !victim.onGround() && !victim.isInWater()) return true;
                if (harms(blast, victim)) hurt(blast, victim, blast.damage());
                blast.level.sendParticles(ParticleTypes.POOF, victim.getX(), victim.getY() + 0.1, victim.getZ(), 12, 0.4, 0.05, 0.4, 0.05);
                blast.level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 1, 0.5f);
                return false;
            });
        }
        particles(blast, new DustParticleOptions(blast.talisman.color, 1.8f), 90, blast.reach() / 2.5, 0.3, 0);
        particles(blast, ParticleTypes.POOF, 30, blast.reach() / 3, 0.1, 0.1);
        sound(blast, SoundEvents.STONE_BREAK, 2, 0.4f);
        sound(blast, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 0.5f);
    }

    /** Down on whoever is nearest, and from there to others. Ordinary magic: heaven has nothing to do with it. */
    private static void thunder(Blast blast) {
        var near = new ArrayList<>(victims(blast));
        near.sort(Comparator.comparing((LivingEntity e) -> e != blast.on).thenComparing(e -> e.getBoundingBox().distanceToSqr(blast.at)));
        LivingEntity first = near.isEmpty() ? null : near.removeFirst();
        Bolt.strike(blast.level, first == null ? blast.at : first.position());
        particles(blast, ParticleTypes.ELECTRIC_SPARK, 60, 0.6, 1, 0.4);
        if (first == null) return;
        Vec3 from = first.getBoundingBox().getCenter();
        hurt(blast, first, blast.damage());
        for (LivingEntity victim : near.subList(0, Math.min(LEAPS, near.size()))) {
            Vec3 to = victim.getBoundingBox().getCenter(), last = from;
            var random = blast.level.getRandom();
            for (int i = 1; i <= 5; i++) {
                Vec3 next = from.lerp(to, i / 5.0);
                if (i < 5) next = next.add(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5);
                Combos.thread(blast.level, last, next, new DustParticleOptions(blast.talisman.color, 1.2f));
                last = next;
            }
            hurt(blast, victim, blast.damage());
            blast.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 15, 0.3, 0.4, 0.3, 0.2);
        }
    }
}
