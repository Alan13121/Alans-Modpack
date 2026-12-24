package dev.alan.cultivation.spell;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.spell.SpellEntity.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What every spell does, and the ground other paths build their own moves on. Nothing here breaks or replaces a block, except that tides put out fire. */
public final class Spells {
    /** Damage of a spell at 100%, by realm. */
    private static final float[] POWER = {4, 6, 10, 18, 32};
    public static final double RANGE = 32;

    /**
     * One use of a spell.
     * @param aim    where the player looks: a creature, a block, or the end of the range
     * @param target the creature under the crosshair; it is hit whatever it is
     */
    public record Cast(ServerPlayer player, ServerLevel level, float power, float size, Vec3 look, Vec3 aim, @Nullable LivingEntity target) {
        /** Area effects spare bystanders: only enemies, and what was aimed at. */
        public boolean harms(Entity entity) { return entity == target && Targets.canHit(player, entity) || Targets.isEnemy(player, entity); }

        public boolean over() { return player.isRemoved() || player.level() != level; }

        public void hurt(LivingEntity victim, float share) {
            // Many small hits may land in the same moment; none of them should be swallowed by the hurt cooldown.
            victim.damageCooldownTime = 0;
            victim.hurtServer(level, level.damageSources().indirectMagic(player, player), power * share);
        }

        public List<LivingEntity> around(Vec3 centre, double radius) {
            var box = new AABB(centre, centre).inflate(radius, radius + 1, radius);
            return level.getEntitiesOfClass(LivingEntity.class, box, e -> harms(e) && e.position().subtract(centre).horizontalDistance() <= radius + e.getBbWidth() / 2);
        }

        /** @param direct ids of creatures the projectile itself ran into; they are hit even if they are no enemies */
        public void blast(Vec3 centre, float radius, float share, int fire, Set<Integer> direct) {
            var box = new AABB(centre, centre).inflate(radius);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, box,
                e -> harms(e) || direct.contains(e.getId()) && Targets.canHit(player, e))) {
                hurt(victim, share);
                victim.igniteForSeconds(fire);
            }
        }

        public void sound(SoundEvent sound, float volume, float pitch) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
        }

        public void particles(ParticleOptions particle, Vec3 at, int count, double spread, double height, double speed) {
            level.sendParticles(particle, at.x, at.y, at.z, count, spread, height, spread, speed);
        }
    }

    /** Something that goes on for a while; called with 0, 1, 2... until it returns false. */
    private record Running(Cast cast, @Nullable Spell spell, IntPredicate step, int[] age) {}

    private static final List<Running> RUNNING = new ArrayList<>();
    private Spells() {}

    public static float power(int realm) { return POWER[Math.clamp(realm, 0, POWER.length - 1)]; }

    static void clear() {
        RUNNING.clear();
        Binding.clear();
    }

    static void tick() {
        for (Running running : List.copyOf(RUNNING))
            if (running.cast.over() || !running.step.test(running.age[0]++)) RUNNING.remove(running);
        Binding.tick();
    }

    /** Lets something go on for a while; {@code step} is called with 0, 1, 2... until it returns false. */
    public static void run(Cast cast, @Nullable Spell spell, IntPredicate step) { RUNNING.add(new Running(cast, spell, step, new int[1])); }

    static void cast(ServerPlayer player, Spell spell) {
        float share = dev.alan.cultivation.demon.DemonArts.share(player);
        boolean giant = GiantForm.active(player);
        cast(aim(player, power(Cultivations.progress(player).realm()) * share * (giant ? GiantForm.POWER : 1), giant ? GiantForm.SIZE : 1, RANGE), spell);
    }

    /** What the player looks at right now, as the start of a move. */
    public static Cast aim(ServerPlayer player, float power, float size, double range) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle(), end = eye.add(look.scale(range * size));
        var wall = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        var seen = ProjectileUtil.getEntityHitResult(player, eye, wall.getLocation(), new AABB(eye, wall.getLocation()).inflate(1),
            e -> Targets.canHit(player, e), eye.distanceToSqr(wall.getLocation()));
        var target = seen != null && seen.getEntity() instanceof LivingEntity living ? living : null;
        return new Cast(player, player.level(), power, size, look, target == null ? wall.getLocation() : target.position(), target);
    }

    public static void cast(Cast cast, Spell spell) {
        switch (spell) {
            case GOLDEN_NEEDLES -> needles(cast);
            case VINES -> vines(cast);
            case TIDE -> tide(cast);
            case FIREBALL -> {
                shoot(cast, Kind.FIREBALL, cast.size);
                cast.sound(SoundEvents.FIRECHARGE_USE, 1f, 0.8f);
            }
            case STONE_WALL -> wall(cast);
            case LEAF_BLADES -> leaves(cast);
            case ICE_LANCE -> {
                shoot(cast, Kind.ICE_LANCE, cast.size);
                cast.sound(SoundEvents.PLAYER_HURT_FREEZE, 1f, 1.4f);
            }
            case MOLTEN_RAIN -> moltenRain(cast);
            case EARTH_SPIKES -> spikes(cast);
            case HEALING_RAIN -> healingRain(cast);
            case FIRE_PHOENIX -> {
                shoot(cast, Kind.PHOENIX, cast.size);
                cast.sound(SoundEvents.ENDER_DRAGON_FLAP, 1f, 1.5f);
                cast.sound(SoundEvents.BLAZE_SHOOT, 0.8f, 0.7f);
            }
            case TREE_SPIRIT -> {
                TreeSpirit.summon(cast.player, floor(cast, cast.player.position().add(flat(cast).scale(2 * cast.size))), cast.power);
                cast.sound(SoundEvents.GRASS_BREAK, 1.5f, 0.6f);
            }
            case STEAM_BURST -> steam(cast);
            case SWAMP -> swamp(cast);
            case METEOR -> {
                Vec3 from = cast.aim.add(cast.look.x * -8, 26, cast.look.z * -8);
                SpellEntity.spawn(cast, Kind.METEOR, from, cast.aim.subtract(from).normalize(), 1.6f * cast.size, 0);
                cast.sound(SoundEvents.BLAZE_SHOOT, 1.5f, 0.4f);
            }
        }
    }

    private static SpellEntity shoot(Cast cast, Kind kind, float size) {
        return SpellEntity.spawn(cast, kind, cast.player.getEyePosition().add(0, -0.2, 0).add(cast.look.scale(0.6 * cast.size)), cast.look, size, 0);
    }

    /** Where the player faces, along the ground. */
    public static Vec3 flat(Cast cast) { return Vec3.directionFromRotation(0, cast.player.getYRot()); }

    /** The floor a few blocks up or down from a point; the point itself when there is none. */
    public static Vec3 floor(Cast cast, Vec3 at) {
        for (int dy = 3; dy >= -8; dy--) {
            var pos = BlockPos.containing(at.x, at.y + dy, at.z);
            var below = pos.below();
            double top = cast.level.getBlockState(below).getCollisionShape(cast.level, below).max(Direction.Axis.Y);
            if (top > 0 && cast.level.getBlockState(pos).getCollisionShape(cast.level, pos).isEmpty()) return new Vec3(at.x, below.getY() + top, at.z);
        }
        return at;
    }

    // --- single elements

    private static void needles(Cast cast) {
        Vec3 side = flat(cast).cross(new Vec3(0, 1, 0)).normalize();
        Vec3 start = cast.player.getEyePosition().add(0, -0.3, 0).add(cast.look.scale(0.5));
        for (int i = -3; i <= 3; i++) SpellEntity.spawn(cast, Kind.NEEDLE, start.add(side.scale(i * 0.4 * cast.size)), cast.look, cast.size, i + 3);
        cast.sound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1f, 1.8f);
    }

    private static void vines(Cast cast) {
        Vec3 centre = floor(cast, cast.aim);
        var caught = cast.around(centre, 4 * cast.size);
        for (LivingEntity victim : caught) {
            cast.hurt(victim, 0.6f);
            Binding.hold(victim, 80);
            SpellEntity.spawn(cast, Kind.VINE, victim.position(), new Vec3(0, 0, 1), Math.max(victim.getBbWidth(), victim.getBbHeight() / 2) * 1.3f, 0);
        }
        cast.player.heal(cast.power * (0.3f + 0.1f * caught.size()));
        cast.particles(ParticleTypes.HAPPY_VILLAGER, centre.add(0, 0.5, 0), 30, 2 * cast.size, 0.4, 0);
        cast.particles(ParticleTypes.HEART, cast.player.position().add(0, 0.2, 0), 5, 0.7, 0.1, 0);
        cast.sound(SoundEvents.GRASS_BREAK, 1.2f, 0.7f);
    }

    private static void tide(Cast cast) {
        Vec3 way = flat(cast), side = way.cross(new Vec3(0, 1, 0)).normalize(), start = cast.player.position();
        double half = 3 * cast.size;
        var pushed = new java.util.HashSet<Integer>();
        cast.player.clearFire();
        cast.sound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1f, 0.8f);
        run(cast, Spell.TIDE, age -> {
            Vec3 front = floor(cast, start.add(way.scale(1 + age * 0.8 * cast.size)));
            for (double x = -half; x <= half; x += 0.5) {
                Vec3 at = front.add(side.scale(x));
                double crest = 1.3 * cast.size * (1 - Math.abs(x) / half * 0.5);
                cast.level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.2, at.z, 6, 0.2, 0.2, 0.2, 0.1);
                cast.level.sendParticles(ParticleTypes.FALLING_WATER, at.x, at.y + crest, at.z, 4, 0.2, 0.2, 0.2, 0);
                cast.level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + crest, at.z, 1, 0.1, 0.05, 0.1, 0.01);
                var pos = BlockPos.containing(at.x, at.y + 0.2, at.z);
                for (BlockPos near : BlockPos.betweenClosed(pos.offset(0, -1, 0), pos.offset(0, 2, 0)))
                    if (cast.level.getBlockState(near).getBlock() instanceof BaseFireBlock) cast.level.removeBlock(near, false);
            }
            for (LivingEntity wet : cast.level.getEntitiesOfClass(LivingEntity.class, new AABB(front, front).inflate(half + 1, 2 * cast.size, half + 1))) {
                Vec3 offset = wet.position().subtract(front);
                if (Math.abs(offset.dot(way)) > 1.3 || Math.abs(offset.dot(side)) > half) continue;
                wet.clearFire();
                if (!cast.harms(wet)) continue;
                if (pushed.add(wet.getId())) cast.hurt(wet, 0.6f);
                wet.setDeltaMovement(way.x * 0.9, 0.25, way.z * 0.9);
                wet.syncVelocity = true;
            }
            return age < 14;
        });
    }

    private static void wall(Cast cast) {
        Vec3 way = flat(cast), side = way.cross(new Vec3(0, 1, 0)).normalize();
        double distance = cast.size > 1 ? 5 : 2.5;
        int half = Math.round(2 * cast.size), height = Math.round(3 * cast.size);
        // Neighbouring columns may round to the same block on a diagonal, so walk in half steps and let the set sort it out.
        var columns = new java.util.LinkedHashSet<BlockPos>();
        for (double x = -half; x <= half; x += 0.5) {
            Vec3 foot = cast.player.position().add(way.scale(distance)).add(side.scale(x));
            columns.add(BlockPos.containing(foot.x, floor(cast, foot).y + 0.01, foot.z));
        }
        var stone = CultivationMod.CONJURED_STONE.defaultBlockState();
        for (BlockPos foot : columns) {
            for (int y = 0; y < height; y++) {
                BlockPos pos = foot.above(y);
                if (!cast.level.getBlockState(pos).isAir()) break;
                if (cast.level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) cast.level.setBlockAndUpdate(pos, stone);
            }
        }
        cast.sound(SoundEvents.STONE_PLACE, 1.5f, 0.5f);
    }

    // --- combinations

    private static final int LEAVES = 8;
    static final double LEAF_RADIUS = 2.4;

    private static void leaves(Cast cast) {
        // Casting again starts the same ring over instead of stacking a second one.
        RUNNING.removeIf(r -> r.spell == Spell.LEAF_BLADES && r.cast.player == cast.player);
        cast.level.getEntities(CultivationMod.SPELL_ENTITY, e -> e.kind() == Kind.LEAF && e.owner() == cast.player).forEach(Entity::discard);
        for (int i = 0; i < LEAVES; i++) SpellEntity.spawn(cast, Kind.LEAF, cast.player.position(), new Vec3(0, 0, 1), cast.size, i);
        cast.sound(SoundEvents.GRASS_BREAK, 1f, 1.5f);
        run(cast, Spell.LEAF_BLADES, age -> {
            if (age % 5 == 0) for (LivingEntity victim : cast.around(cast.player.position(), (LEAF_RADIUS + 0.6) * cast.size)) {
                cast.hurt(victim, 0.35f);
                cast.particles(ParticleTypes.SWEEP_ATTACK, victim.getBoundingBox().getCenter(), 1, 0.2, 0.2, 0);
            }
            return age < Kind.LEAF.life;
        });
    }

    private static void moltenRain(Cast cast) {
        Vec3 centre = floor(cast, cast.aim);
        double radius = 4.5 * cast.size;
        cast.sound(SoundEvents.FIRECHARGE_USE, 1f, 0.5f);
        run(cast, Spell.MOLTEN_RAIN, age -> {
            var random = cast.level.getRandom();
            double angle = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * radius;
            Vec3 land = centre.add(Math.cos(angle) * r, 0, Math.sin(angle) * r);
            // Under a roof the drops form right below it.
            var sky = cast.level.clip(new ClipContext(centre.add(0, 1, 0), centre.add(0, 14, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, cast.player));
            SpellEntity.spawn(cast, Kind.MOLTEN, new Vec3(land.x, sky.getLocation().y - 0.5, land.z), new Vec3(0, -1, 0), cast.size, age);
            return age < 40;
        });
    }

    private static void spikes(Cast cast) {
        Vec3 way = flat(cast), start = cast.player.position();
        var hurt = new java.util.HashSet<Integer>();
        run(cast, Spell.EARTH_SPIKES, age -> {
            Vec3 at = floor(cast, start.add(way.scale((1.6 + age * 1.1) * cast.size)));
            SpellEntity.spawn(cast, Kind.SPIKE, at, way, (1.4f + age % 3 * 0.25f) * cast.size, age);
            cast.level.playSound(null, at.x, at.y, at.z, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.8f, 0.7f);
            for (LivingEntity victim : cast.around(at, 1.2 * cast.size)) {
                if (!hurt.add(victim.getId())) continue;
                cast.hurt(victim, 1.4f);
                victim.setDeltaMovement(victim.getDeltaMovement().x, 0.6, victim.getDeltaMovement().z);
                victim.syncVelocity = true;
            }
            return age < 11;
        });
    }

    private static void healingRain(Cast cast) {
        // Aimed at open country or an enemy it would help nobody: it falls around the caster and follows.
        double radius = 5 * cast.size;
        RUNNING.removeIf(r -> r.spell == Spell.HEALING_RAIN && r.cast.player == cast.player);
        cast.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1f);
        run(cast, Spell.HEALING_RAIN, age -> {
            Vec3 at = cast.player.position();
            cast.particles(ParticleTypes.FALLING_WATER, at.add(0, 4 * cast.size, 0), 14, radius / 2, 0.3, 0);
            if (age % 5 == 0) cast.particles(ParticleTypes.HAPPY_VILLAGER, at.add(0, 0.6, 0), 6, radius / 2, 0.4, 0);
            if (age % 10 == 0) for (LivingEntity friend : cast.level.getEntitiesOfClass(LivingEntity.class, cast.player.getBoundingBox().inflate(radius, 3, radius),
                e -> e.isAlive() && !Targets.isEnemy(cast.player, e))) friend.heal(cast.power * 0.1f);
            return age < 160;
        });
    }

    private static void steam(Cast cast) {
        Vec3 at = cast.player.position();
        for (LivingEntity victim : cast.around(at, 5 * cast.size)) {
            cast.hurt(victim, 1);
            Vec3 away = victim.position().subtract(at).multiply(1, 0, 1).normalize();
            victim.setDeltaMovement(away.x * 1.6, 0.5, away.z * 1.6);
            victim.syncVelocity = true;
        }
        cast.particles(ParticleTypes.CLOUD, at.add(0, 0.3, 0), 120, 1.2 * cast.size, 0.3, 0.25);
        cast.particles(ParticleTypes.EXPLOSION, at, 2, 0.5, 0.1, 0);
        SpellArts.launch(cast.player, 1.7);
        cast.sound(SoundEvents.LAVA_EXTINGUISH, 1.5f, 0.6f);
        cast.sound(SoundEvents.WIND_CHARGE_BURST.value(), 1f, 0.8f);
    }

    private static void swamp(Cast cast) {
        Vec3 centre = floor(cast, cast.aim);
        double radius = 4.5 * cast.size;
        SpellEntity.spawn(cast, Kind.MUD, centre.add(0, 0.03, 0), new Vec3(0, 0, 1), (float) radius, 0);
        cast.level.playSound(null, centre.x, centre.y, centre.z, SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, 1f, 0.5f);
        run(cast, Spell.SWAMP, age -> {
            if (age % 5 == 0) {
                for (LivingEntity victim : cast.around(centre, radius)) {
                    Binding.hold(victim, 10);
                    if (age % 20 == 0) cast.hurt(victim, 0.15f);
                }
                cast.particles(ParticleTypes.BUBBLE_POP, centre.add(0, 0.15, 0), 5, radius / 2, 0.05, 0);
            }
            return age < Kind.MUD.life;
        });
    }
}
