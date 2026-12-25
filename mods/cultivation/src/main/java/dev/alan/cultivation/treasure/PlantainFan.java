package dev.alan.cultivation.treasure;

import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayEye;
import dev.alan.cultivation.array.Arrays;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The plantain fan: one wave and whoever stands in front is far away. */
final class PlantainFan {
    /** Ticks between two gusts in an array. */
    static final int EVERY = 60;
    /** How far in front the wind takes hold, and how wide: the cosine of half the angle. */
    private static final double REACH = 10, WIDTH = 0.5;
    private PlantainFan() {}

    static boolean wave(ServerPlayer player, int quality) {
        ServerLevel level = player.level();
        Vec3 look = player.getLookAngle();
        for (LivingEntity enemy : Aim.inFront(player, REACH, WIDTH)) blow(enemy, enemy.position().subtract(player.position()), look, Treasure.fanDistance(quality));
        for (double d = 1.5; d < REACH; d += 1.5) {
            Vec3 at = player.getEyePosition().add(look.scale(d));
            level.sendParticles(ParticleTypes.CLOUD, at.x, at.y - 0.4, at.z, 5, d * 0.25, 0.3, d * 0.25, 0.08);
            level.sendParticles(ParticleTypes.SMALL_GUST, at.x, at.y - 0.4, at.z, 2, d * 0.25, 0.3, d * 0.25, 0);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 1.5f, 0.7f);
        return true;
    }

    /** @param otherwise where to when there is no telling which way is away */
    private static boolean blow(LivingEntity victim, Vec3 away, Vec3 otherwise, double distance) {
        if (Arrays.boss(victim)) return false;
        Vec3 way = away.horizontal();
        if (way.lengthSqr() < 0.01) way = otherwise.horizontal();
        if (way.lengthSqr() < 1e-6) way = new Vec3(1, 0, 0);
        way = way.normalize().scale(Gust.speed(distance));
        victim.setDeltaMovement(way.x, Gust.lift(distance), way.z);
        // Or the first step would still be slowed down by the ground.
        victim.setOnGround(false);
        victim.syncVelocity = true;
        return true;
    }

    static final ArrayEye EYE = new ArrayEye() {
        @Override public void tick(ArrayBlockEntity array, ItemStack eye) {
            if (!(array.getLevel() instanceof ServerLevel level) || (level.getGameTime() + array.getBlockPos().hashCode()) % EVERY != 0) return;
            Vec3 middle = Vec3.atBottomCenterOf(array.getBlockPos());
            boolean any = false;
            for (Mob enemy : Arrays.enemies(array)) any |= blow(enemy, enemy.position().subtract(middle), Vec3.directionFromRotation(0, level.getRandom().nextFloat() * 360), Treasure.fanEyeDistance(TreasureItem.quality(eye)));
            if (!any) return;
            level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, middle.x, middle.y + 0.6, middle.z, 1, 0, 0, 0, 0);
            level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.BREEZE_SHOOT, SoundSource.BLOCKS, 1f, 0.8f);
        }
    };
}
