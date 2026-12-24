package dev.alan.cultivation.array;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** What the seven kinds of array do while they run. */
final class ArrayEffects {
    /** Ticks before a trapped creature may try the edge again. */
    private static final int RETRY = 100;
    /** Crops grow this far above and below a gathering array; the area is as wide as the array. */
    private static final int CROP_HEIGHT = 8;
    private ArrayEffects() {}

    static void tick(ServerLevel level, ArrayBlockEntity array, long time) {
        switch (array.type()) {
            case DEFENSE -> defend(level, array);
            case KILLING -> { if (time % 20 == 0) kill(level, array); }
            case TRAPPING -> trap(level, array);
            case ILLUSION -> { if (time % 40 == 0) delude(level, array); }
            case GATHERING -> grow(level, array);
            case TELEPORT -> ArrayTravel.tick(level, array, time);
            case SEALING -> seal(level, array);
        }
        ArrayEye eye = ArrayEye.of(array.eye());
        if (eye == null || time % 20 != 0 || array.type() == ArrayType.KILLING) return;
        for (Mob enemy : enemies(level, array)) eye.affect(array, array.eye(), enemy);
    }

    private static List<Mob> enemies(ServerLevel level, ArrayBlockEntity array) {
        return level.getEntitiesOfClass(Mob.class, array.box(), mob -> Arrays.hostile(mob) && array.covers(mob.position()));
    }

    // --- walls

    private static void defend(ServerLevel level, ArrayBlockEntity array) {
        int star = array.star();
        for (Entity entity : level.getEntities((Entity) null, array.box().inflate(4), e -> e instanceof Mob || e instanceof Projectile)) {
            if (array.covers(entity.oldPosition())) continue;
            if (entity instanceof Projectile projectile) {
                // It has to be stopped before it is through: some fly several blocks in one tick.
                if (star >= ArrayType.STOPS_PROJECTILES && Arrays.hostile(projectile.getOwner()) && (array.covers(entity.position()) || array.covers(entity.position().add(entity.getDeltaMovement())))) {
                    level.sendParticles(ParticleTypes.ENCHANTED_HIT, entity.getX(), entity.getY(), entity.getZ(), 8, 0.2, 0.2, 0.2, 0.1);
                    projectile.discard();
                }
            } else if (array.covers(entity.position()) && !entity.isPassenger() && Arrays.hostile(entity) && (star >= ArrayType.BOSSES || !Arrays.boss(entity))) {
                turnBack(level, array, (Mob) entity, 0.35);
            }
        }
    }

    private static void trap(ServerLevel level, ArrayBlockEntity array) {
        long now = level.getGameTime();
        for (Mob mob : level.getEntitiesOfClass(Mob.class, array.box().inflate(4), m -> !m.isPassenger() && Arrays.hostile(m))) {
            boolean was = array.covers(mob.oldPosition()), is = array.covers(mob.position());
            if (is && !was) array.escaped.remove(mob.getUUID());
            if (is || !was || array.escaped.contains(mob.getUUID()) || array.star() < ArrayType.BOSSES && Arrays.boss(mob)) continue;
            if (now >= array.tries.getOrDefault(mob.getUUID(), 0L)) {
                if (level.getRandom().nextDouble() < ArrayType.escape(array.star())) {
                    array.tries.remove(mob.getUUID());
                    array.escaped.add(mob.getUUID());
                    continue;
                }
                array.tries.put(mob.getUUID(), now + RETRY);
            }
            turnBack(level, array, mob, -0.35);
        }
    }

    /** Puts a creature back where it was a tick ago and pushes it away from the array, or towards it when negative. */
    private static void turnBack(ServerLevel level, ArrayBlockEntity array, Mob mob, double push) {
        Vec3 at = mob.position(), away = new Vec3(at.x - array.getBlockPos().getX() - 0.5, 0, at.z - array.getBlockPos().getZ() - 0.5).normalize().scale(push);
        level.sendParticles(new DustParticleOptions(array.type().color, 1.4f), at.x, at.y + mob.getBbHeight() / 2, at.z, 6, 0.3, mob.getBbHeight() / 3, 0.3, 0);
        mob.setPos(mob.oldPosition());
        mob.setDeltaMovement(away.x, Math.min(mob.getDeltaMovement().y, 0.1), away.z);
        mob.syncVelocity = true;
        mob.getNavigation().stop();
    }

    // --- harm

    private static void kill(ServerLevel level, ArrayBlockEntity array) {
        int star = array.star();
        var victims = enemies(level, array);
        if (victims.isEmpty()) return;
        victims.sort(Comparator.comparingDouble(m -> m.distanceToSqr(Vec3.atCenterOf(array.getBlockPos()))));
        var master = array.master();
        ArrayEye eye = ArrayEye.of(array.eye());
        for (Mob victim : victims.subList(0, Math.min(victims.size(), ArrayType.victims(star)))) {
            float damage = eye == null ? ArrayType.damage(star) : eye.modifyDamage(array, array.eye(), victim, ArrayType.damage(star));
            double x = victim.getX(), y = victim.getY() + victim.getBbHeight() / 2, z = victim.getZ();
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, x, y, z, 2, 0.4, 0.3, 0.4, 0);
            if (star >= 2) {
                victim.igniteForSeconds(3);
                level.sendParticles(ParticleTypes.FLAME, x, victim.getY() + 0.1, z, 10, 0.3, 0.1, 0.3, 0.04);
            }
            if (star >= 5) level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, 30, 0.2, 0.6, 0.2, 0.15);
            // What the array kills counts for whoever set it up.
            if (master != null) victim.setLastHurtByPlayer(master, 100);
            victim.damageCooldownTime = 0;
            victim.hurtServer(level, level.damageSources().magic(), damage);
            if (eye != null) eye.affect(array, array.eye(), victim);
        }
        Mob first = victims.getFirst();
        level.playSound(null, first.getX(), first.getY(), first.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.BLOCKS, 0.6f, 1.2f);
        if (star < 3) return;
        Mob struck = victims.get(level.getRandom().nextInt(victims.size()));
        var bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (bolt == null) return;
        // Only for show; the damage is part of the array's.
        bolt.setVisualOnly(true);
        bolt.snapTo(struck.getX(), struck.getY(), struck.getZ());
        level.addFreshEntity(bolt);
    }

    // --- minds

    /** That nobody recognises a player any more is up to {@link Arrays#mayAttack}; this is what they do instead. */
    private static void delude(ServerLevel level, ArrayBlockEntity array) {
        int star = array.star();
        var random = level.getRandom();
        var dazed = enemies(level, array);
        if (star < ArrayType.BOSSES) dazed.removeIf(Arrays::boss);
        for (Mob mob : dazed) {
            level.sendParticles(ParticleTypes.WITCH, mob.getX(), mob.getY() + mob.getBbHeight() + 0.2, mob.getZ(), 4, 0.25, 0.1, 0.25, 0);
            if (mob.getTarget() == null) mob.setTarget(null);
            if (star >= ArrayType.FRENZY || star >= ArrayType.QUARREL && random.nextInt(4) == 0) {
                Mob rival = null;
                for (Mob other : dazed) if (other != mob && other.isAlive() && (rival == null || other.distanceToSqr(mob) < rival.distanceToSqr(mob))) rival = other;
                if (rival != null) {
                    mob.setTarget(rival);
                    continue;
                }
            }
            if (star >= ArrayType.WANDER && mob.getTarget() == null)
                mob.getNavigation().moveTo(mob.getX() + random.nextInt(17) - 8, mob.getY(), mob.getZ() + random.nextInt(17) - 8, 1);
        }
    }

    // --- growth

    private static void grow(ServerLevel level, ArrayBlockEntity array) {
        int r = array.radius(), side = 2 * r + 1, height = 2 * CROP_HEIGHT + 1;
        int speed = level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED);
        // As many extra random ticks as it takes to reach the promised speed.
        double picks = (ArrayType.gather(array.star()) - 1) * speed * side * side * height / 4096.0;
        var random = level.getRandom();
        int count = (int) picks + (random.nextDouble() < picks % 1 ? 1 : 0);
        BlockPos middle = array.getBlockPos();
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < count; i++) {
            pos.set(middle.getX() + random.nextInt(side) - r, middle.getY() + random.nextInt(height) - CROP_HEIGHT, middle.getZ() + random.nextInt(side) - r);
            if (!level.isLoaded(pos) || !array.covers(pos.getX() + 0.5, middle.getY(), pos.getZ() + 0.5)) continue;
            var state = level.getBlockState(pos);
            if (state.isRandomlyTicking() && state.is(Arrays.GROWS)) state.randomTick(level, pos.immutable(), random);
        }
    }

    // --- seals

    private static void seal(ServerLevel level, ArrayBlockEntity array) {
        int star = array.star();
        var enemies = enemies(level, array);
        enemies.removeIf(m -> star < ArrayType.BOSSES && Arrays.boss(m) || star < ArrayType.SEALS_MIGHTY && Arrays.mighty(m));
        var held = new ArrayList<Mob>();
        for (Mob mob : enemies) if (array.held.containsKey(mob.getUUID())) held.add(mob);
        array.held.keySet().removeIf(id -> held.stream().noneMatch(m -> m.getUUID().equals(id)));
        enemies.removeAll(held);
        // Strong ones first: they are what the seal is for.
        enemies.sort(Comparator.<Mob>comparingDouble(m -> -m.getMaxHealth()).thenComparingDouble(m -> m.distanceToSqr(Vec3.atCenterOf(array.getBlockPos()))));
        for (Mob mob : enemies) {
            if (held.size() >= ArrayType.sealed(star)) break;
            if (Arrays.sealed(mob)) continue;
            array.held.put(mob.getUUID(), mob.position());
            held.add(mob);
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.2f, 0.6f);
        }
        for (Mob mob : held) {
            Arrays.seal(mob);
            mob.setDeltaMovement(0, Math.min(mob.getDeltaMovement().y, 0), 0);
            if (mob instanceof Creeper creeper) creeper.setSwellDir(-1);
            // Dragons and withers move by rules of their own, others get pushed: hold them all where they were. Falling is allowed.
            Vec3 at = array.held.get(mob.getUUID()), hold = mob instanceof EnderDragon || mob.getY() >= at.y ? at : new Vec3(at.x, mob.getY(), at.z);
            array.held.put(mob.getUUID(), hold);
            if (!mob.position().equals(hold)) mob.setPos(hold);
            if (mob.tickCount % 4 != 0) continue;
            double angle = mob.tickCount * 0.2, w = mob.getBbWidth() * 0.8 + 0.3;
            for (int i = 0; i < 3; i++) level.sendParticles(new DustParticleOptions(array.type().color, 1), mob.getX() + Math.cos(angle + i * 2.1) * w,
                mob.getY() + mob.getBbHeight() * (0.2 + i * 0.3), mob.getZ() + Math.sin(angle + i * 2.1) * w, 1, 0, 0, 0, 0);
        }
    }
}
