package dev.alan.cultivation.secret;

import dev.alan.cultivation.tribulation.Tribulations;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** The thunder pool: everybody who touches the stele has their own ten strikes to get through. */
final class Pool extends RealmTrial {
    private final Map<UUID, ThunderPool> running = new HashMap<>();

    Pool(RealmLife life, Isle isle) { super(life, isle); }

    private boolean inRing(Vec3 at) {
        Vec3 middle = at(0, 0, 0);
        double dx = at.x - middle.x, dz = at.z - middle.z;
        return dx * dx + dz * dz <= (RealmTerrain.POOL + 0.5) * (RealmTerrain.POOL + 0.5) && at.y > middle.y - 1 && at.y < middle.y + 10;
    }

    @Override void start(ServerPlayer player) {
        if (running.containsKey(player.getUUID()) || Tribulations.active(player)) return;
        var pool = new ThunderPool(player, grade, this::inRing);
        running.put(player.getUUID(), pool);
        pool.begin();
        player.sendSystemMessage(Component.translatable("cultivation.trial.thunder.rules", ThunderPool.STRIKES));
    }

    @Override boolean holds(ServerPlayer player) { return running.containsKey(player.getUUID()); }

    @Override void tick() {
        if (!running.isEmpty() && level.getGameTime() % 4 == 0) for (int i = 0; i < 40; i++) {
            double angle = Math.PI * 2 * i / 40;
            Vec3 at = at(Math.cos(angle) * (RealmTerrain.POOL + 0.5), Math.sin(angle) * (RealmTerrain.POOL + 0.5), 0.2);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 1, 0, 0.1, 0, 0);
        }
        for (var pool : List.copyOf(running.values())) {
            boolean goesOn = pool.tick();
            if (goesOn && !pool.finished()) continue;
            running.remove(pool.player().getUUID());
            if (goesOn) {
                pool.end();
                life.passed(pool.player());
                return;
            }
            pool.lose();
            if (pool.player().isAlive()) failed(pool.player());
        }
    }

    @Override void end() {
        running.values().forEach(ThunderPool::lose);
        running.clear();
    }
}
