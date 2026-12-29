package dev.alan.atlas;

import dev.alan.atlas.map.Surface;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Uncovers the land around a player, for testing. The chunks are generated in the background, a few squares of them at a time. */
final class Reveals {
    /** Chunks to each side: 512x512 blocks altogether. */
    private static final int REACH = 16;
    private static final int SQUARE = 4, AT_ONCE = 4, RENEW = 100;

    private static final class Square {
        final ChunkPos middle;
        final ArrayList<ChunkPos> missing = new ArrayList<>();
        Square(int left, int top) {
            middle = new ChunkPos(left + SQUARE / 2, top + SQUARE / 2);
            for (int z = 0; z < SQUARE; z++) for (int x = 0; x < SQUARE; x++) missing.add(new ChunkPos(left + x, top + z));
        }
    }

    private static final class Job {
        final ServerLevel level;
        final Queue<Square> waiting = new ArrayDeque<>();
        final ArrayList<Square> open = new ArrayList<>();
        final Surface surface = new Surface();
        int age;
        Job(ServerLevel level) { this.level = level; }
    }

    private static final Map<UUID, Job> JOBS = new HashMap<>();
    private Reveals() {}

    static void clear() { JOBS.clear(); }

    static void start(ServerPlayer player) {
        var job = new Job(player.level());
        int left = (player.getBlockX() >> 4) - REACH, top = (player.getBlockZ() >> 4) - REACH;
        for (int z = 0; z < 2 * REACH; z += SQUARE) for (int x = 0; x < 2 * REACH; x += SQUARE) job.waiting.add(new Square(left + x, top + z));
        JOBS.put(player.getUUID(), job);
    }

    static void tick(MinecraftServer server) {
        JOBS.entrySet().removeIf(entry -> {
            var player = server.getPlayerList().getPlayer(entry.getKey());
            var job = entry.getValue();
            return player == null || player.level() != job.level || !step(player, job);
        });
    }

    private static boolean step(ServerPlayer player, Job job) {
        var chunks = job.level.getChunkSource();
        while (job.open.size() < AT_ONCE && !job.waiting.isEmpty()) {
            var square = job.waiting.remove();
            job.open.add(square);
            chunks.addTicketWithRadius(TicketType.PORTAL, square.middle, SQUARE / 2);
        }
        if (++job.age % RENEW == 0) for (var square : job.open) chunks.addTicketWithRadius(TicketType.PORTAL, square.middle, SQUARE / 2);
        job.open.removeIf(square -> {
            square.missing.removeIf(pos -> {
                var chunk = chunks.getChunkNow(pos.x(), pos.z());
                if (chunk == null) return false;
                ServerPlayNetworking.send(player, new AtlasPayloads.Reveal(job.level.dimension(), job.surface.sample(chunk)));
                return true;
            });
            return square.missing.isEmpty();
        });
        return !job.open.isEmpty() || !job.waiting.isEmpty();
    }
}
