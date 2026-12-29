package dev.alan.atlas;

import dev.alan.atlas.api.AtlasPlugin;
import dev.alan.atlas.api.Companion;
import dev.alan.atlas.map.CaveChunk;
import dev.alan.atlas.map.ChunkSample;
import dev.alan.atlas.map.Surface;
import dev.alan.atlas.map.WorldKind;
import dev.alan.atlas.mixin.EntityManagerAccessor;
import dev.alan.atlas.mixin.ServerLevelAccessor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Looking at a distant part of the same world on the large map, for players another mod allows it to. Chunks that are loaded anyway are looked at as they are;
 * all others are taken from memory or read from the save and never become part of the world, see {@link StoredChunk}. So there is nothing that would have to be let go again.
 */
public final class FarSight {
    /** Chunks to each side of the middle, 25 altogether. */
    public static final int REACH = 2;
    /** Ticks between two looks, and ticks without a word from the client after which it is over. */
    private static final int EVERY = 20, SILENT = 60;
    /** A chunk just unloaded may take a moment to be written, so it is read again a few times. */
    private static final int READS = 3;
    private static final int MOST = 300;

    private static final class Piece {
        final ChunkPos pos;
        int left = READS;
        boolean live, known, busy;
        @Nullable ChunkSample surface;
        int @Nullable [] floors;
        List<Entity> stored = List.of();
        Piece(ChunkPos pos) { this.pos = pos; }
    }

    private static final class View {
        final ServerLevel level;
        final ChunkPos middle;
        final AtlasPlugin.Farsight by;
        final List<Piece> pieces = new ArrayList<>();
        final Surface surface = new Surface();
        final boolean caves;
        int age, heard;
        boolean begun;

        View(ServerLevel level, ChunkPos middle, AtlasPlugin.Farsight by) {
            this.level = level;
            this.middle = middle;
            this.by = by;
            var id = level.dimension().identifier();
            caves = WorldKind.of(id.getNamespace(), id.getPath(), level.dimensionType().hasCeiling()) == WorldKind.CAVES;
            for (int z = -REACH; z <= REACH; z++) for (int x = -REACH; x <= REACH; x++) pieces.add(new Piece(new ChunkPos(middle.x() + x, middle.z() + z)));
            pieces.sort(Comparator.comparingInt(p -> Math.abs(p.pos.x() - middle.x()) + Math.abs(p.pos.z() - middle.z())));
        }
    }

    private static final Map<UUID, View> VIEWS = new HashMap<>();
    private FarSight() {}

    static void clear() { VIEWS.clear(); }
    static void leaves(ServerPlayer player) { VIEWS.remove(player.getUUID()); }

    /** For the game tests: how many are looking somewhere. */
    public static int looking() { return VIEWS.size(); }

    private static AtlasPlugin.@Nullable Farsight allows(ServerPlayer player, ChunkPos chunk) {
        for (var sight : Plugins.get().farsights) if (sight.may(player, chunk)) return sight;
        return null;
    }

    /** The client says every second what it looks at, and once that it has stopped. */
    static void look(ServerPlayer player, AtlasPayloads.Look look) {
        if (look.chunk().isEmpty()) {
            VIEWS.remove(player.getUUID());
            return;
        }
        var middle = look.chunk().get();
        var view = VIEWS.get(player.getUUID());
        if (view != null && view.level == player.level() && view.middle.equals(middle)) {
            view.heard = view.age;
            return;
        }
        VIEWS.remove(player.getUUID());
        var by = player.isAlive() && player.level().dimension().equals(look.dimension()) ? allows(player, middle) : null;
        if (by == null) over(player);
        else VIEWS.put(player.getUUID(), new View(player.level(), middle, by));
    }

    private static void over(ServerPlayer player) { ServerPlayNetworking.send(player, new AtlasPayloads.LookOver()); }

    static void tick(MinecraftServer server) {
        if (VIEWS.isEmpty()) return;
        for (var entry : List.copyOf(VIEWS.entrySet())) {
            var player = server.getPlayerList().getPlayer(entry.getKey());
            var view = entry.getValue();
            if (player != null && player.isAlive() && player.level() == view.level && view.age - view.heard < SILENT && (view.age % EVERY != 0 || view.by.may(player, view.middle))) step(player, view);
            else {
                VIEWS.remove(entry.getKey());
                if (player != null) over(player);
            }
        }
    }

    private static void step(ServerPlayer player, View view) {
        int count = view.pieces.size();
        for (int i = 0; i < count; i++) {
            // The middle comes first, and then each has its turn once a second.
            int turn = i * EVERY / count;
            if (view.age >= turn && (view.age - turn) % EVERY == 0) look(player, view, view.pieces.get(i));
        }
        if (view.age % EVERY == EVERY / 2) creatures(player, view);
        view.age++;
    }

    private static void look(ServerPlayer player, View view, Piece piece) {
        if (piece.busy) return;
        // Somebody else's land may begin in the middle of what is in sight.
        if (!view.by.may(player, piece.pos)) {
            piece.known = false;
            return;
        }
        var chunk = view.level.getChunkSource().getChunkNow(piece.pos.x(), piece.pos.z());
        piece.live = chunk != null;
        if (piece.live) {
            piece.known = true;
            piece.left = READS;
            piece.stored = List.of();
        } else {
            if (piece.left == 0) return;
            piece.left--;
            chunk = remembered(view.level, piece.pos);
        }
        if (chunk != null) {
            if (!view.caves) surface(player, view, piece, view.surface.sample(chunk));
            var copy = new CaveChunk.Copy(chunk, chunk.getMinY(), chunk.getMaxY(), !view.caves);
            piece.busy = true;
            Util.backgroundExecutor().execute(() -> {
                int[] floors = null;
                try {
                    floors = copy.reduce().floors((x, y, z) -> true);
                } finally {
                    back(player, view, piece, null, floors);
                }
            });
            return;
        }
        piece.busy = true;
        StoredChunk.read(view.level, piece.pos).thenApplyAsync(found -> found.map(saved ->
            new Read(view.caves ? null : new Surface().sample(saved.ground()), saved.caves(!view.caves).floors((x, y, z) -> true))), Util.backgroundExecutor()).whenComplete((read, failed) -> {
                if (failed != null) AtlasMod.LOG.warn("Cannot look at chunk {}", piece.pos, failed);
                var found = failed != null ? null : read.orElse(null);
                back(player, view, piece, found == null ? null : found.surface, found == null ? null : found.floors);
            });
    }

    /** Around what is loaded the game keeps chunks in memory that are no longer part of the world, and does not write them for a long time: the save knows only what was there before. */
    private static @Nullable LevelChunk remembered(ServerLevel level, ChunkPos pos) {
        var holder = level.getChunkSource().chunkMap.getUpdatingChunkIfPresent(pos.pack());
        return holder != null && holder.getLatestChunk() instanceof LevelChunk chunk ? chunk : null;
    }

    private record Read(@Nullable ChunkSample surface, int[] floors) {}

    /** From the background to the server's thread. */
    private static void back(ServerPlayer player, View view, Piece piece, @Nullable ChunkSample surface, int @Nullable [] floors) {
        view.level.getServer().execute(() -> {
            piece.busy = false;
            if (VIEWS.get(player.getUUID()) != view || floors == null) return;
            if (surface != null) surface(player, view, piece, surface);
            if (!Arrays.equals(piece.floors, floors)) ServerPlayNetworking.send(player, new AtlasPayloads.Floors(view.level.dimension(), piece.pos.x(), piece.pos.z(), floors));
            piece.floors = floors;
            if (!view.begun) {
                view.begun = true;
                view.by.began(player);
            }
            if (piece.live) return;
            piece.known = true;
            storage(view.level).loadEntities(piece.pos).thenAcceptAsync(found -> {
                if (piece.live) return;
                piece.stored = found.getEntities().flatMap(Entity::getSelfAndPassengers).filter(e -> e instanceof LivingEntity).toList();
            }, view.level.getServer());
        });
    }

    @SuppressWarnings("unchecked")
    private static EntityPersistentStorage<Entity> storage(ServerLevel level) { return ((EntityManagerAccessor<Entity>) ((ServerLevelAccessor) level).atlas$entities()).atlas$storage(); }

    private static void surface(ServerPlayer player, View view, Piece piece, ChunkSample now) {
        if (piece.surface == null || !now.same(piece.surface)) ServerPlayNetworking.send(player, new AtlasPayloads.Reveal(view.level.dimension(), now));
        piece.surface = now;
    }

    private static void creatures(ServerPlayer player, View view) {
        var out = new ArrayList<Companion>();
        for (var piece : view.pieces) {
            if (!piece.known) continue;
            int x = piece.pos.getMinBlockX(), z = piece.pos.getMinBlockZ();
            List<? extends Entity> there = piece.live ? view.level.getEntitiesOfClass(LivingEntity.class, new AABB(x, view.level.getMinY() - 64, z, x + 16, view.level.getMaxY() + 256, z + 16),
                e -> e.getBlockX() >> 4 == piece.pos.x() && e.getBlockZ() >> 4 == piece.pos.z()) : piece.stored;
            for (Entity entity : there) {
                var seen = entity == player || out.size() >= MOST ? null : view.by.seen(player, entity);
                if (seen != null) out.add(seen);
            }
        }
        ServerPlayNetworking.send(player, new AtlasPayloads.Seen(view.middle, out));
    }
}
