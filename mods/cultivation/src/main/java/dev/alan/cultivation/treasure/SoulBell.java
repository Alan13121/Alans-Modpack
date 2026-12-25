package dev.alan.cultivation.treasure;

import dev.alan.cultivation.Targets;
import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayEye;
import dev.alan.cultivation.array.Arrays;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The soul-stilling bell: its toll throws enemies back and holds them. */
final class SoulBell {
    /** Ticks between two tolls in an array. */
    static final int EVERY = 160;
    private static final double PUSH = 1.1;
    private SoulBell() {}

    static boolean ring(ServerPlayer player, int quality) {
        ServerLevel level = player.level();
        double range = Treasure.bellRange(quality);
        Vec3 at = player.position();
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(range), m -> m.distanceToSqr(player) <= range * range && Targets.isEnemy(player, m))) {
            if (!Stun.hold(mob, Treasure.bellStun(quality))) continue;
            Vec3 away = mob.position().subtract(at).horizontal();
            away = away.lengthSqr() < 1e-4 ? player.getLookAngle().horizontal().normalize() : away.normalize();
            mob.setDeltaMovement(away.x * PUSH, 0.3, away.z * PUSH);
            mob.syncVelocity = true;
        }
        toll(level, at.add(0, 0.2, 0), range);
        return true;
    }

    private static void toll(ServerLevel level, Vec3 at, double range) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 2f, 0.6f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1f, 0.8f);
        var dust = new DustParticleOptions(0xF0D070, 1.5f);
        for (double r = range / 3; r <= range + 0.01; r += range / 3)
            for (int i = 0, n = (int) (r * 5); i < n; i++) {
                double angle = Math.PI * 2 * i / n;
                level.sendParticles(dust, at.x + Math.cos(angle) * r, at.y, at.z + Math.sin(angle) * r, 1, 0, 0.05, 0, 0);
            }
    }

    static final ArrayEye EYE = new ArrayEye() {
        @Override public void tick(ArrayBlockEntity array, ItemStack eye) {
            if (!(array.getLevel() instanceof ServerLevel level) || (level.getGameTime() + array.getBlockPos().hashCode()) % EVERY != 0) return;
            boolean any = false;
            for (Mob enemy : Arrays.enemies(array)) any |= Stun.hold(enemy, Treasure.bellStun(TreasureItem.quality(eye)));
            if (any) toll(level, Vec3.atBottomCenterOf(array.getBlockPos()).add(0, 0.3, 0), array.radius());
        }
    };
}
