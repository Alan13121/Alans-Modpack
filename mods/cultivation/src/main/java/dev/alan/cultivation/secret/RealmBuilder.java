package dev.alan.cultivation.secret;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.grotto.Plot;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Empties one plot and builds a realm on it, a little every tick so that nobody notices. */
final class RealmBuilder {
    /** Chunks from the middle of the plot to its edge, with some to spare: whatever flew or flowed over the border goes too. */
    static final int CHUNKS = RealmLayout.HALF / 16 + 1;
    /** How long one tick may take, in nanoseconds. */
    private static final long BUDGET = 8_000_000;
    private static final int CLEAR = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
    private static final int LAY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    enum Stage { LOAD, CLEAR, LAY, FINISH, DONE }

    private final ServerLevel level;
    private final Plot plot;
    private final SecretRealm realm;
    private final List<LevelChunk> chunks = new ArrayList<>();
    private final CompletableFuture<RealmTerrain> planned;
    private @Nullable RealmTerrain terrain;
    private Stage stage = Stage.LOAD;
    /** Where the current stage goes on: a chunk, and a section or a block in it. */
    private int chunk, inner;
    private boolean dirty;
    private List<LongArrayList> work = List.of();
    private final List<BlockPos> rails = new ArrayList<>();
    // What it took, for whoever wants to know.
    private final long began = System.nanoTime();
    private long spent, longest;
    private int ticks, cleared, laid;
    private final Map<Stage, Long> times = new HashMap<>();

    RealmBuilder(ServerLevel level, SecretRealm realm) {
        this.level = level;
        this.realm = realm;
        this.plot = realm.plot();
        // Pure arithmetic: no need to hold up the game with it.
        planned = CompletableFuture.supplyAsync(() -> realm.terrain(), Util.backgroundExecutor());
    }

    boolean done() { return stage == Stage.DONE; }
    RealmTerrain terrain() { return planned.join(); }

    /** How much is done, from 0 to 1. */
    float progress() {
        float part = work.isEmpty() ? 0 : chunk / (float) Math.max(1, stage == Stage.LAY ? work.size() : chunks.size());
        return switch (stage) {
            case LOAD -> 0;
            case CLEAR -> 0.1f + 0.3f * part;
            case LAY -> 0.4f + 0.55f * part;
            case FINISH -> 0.97f;
            case DONE -> 1;
        };
    }

    /** Keeps the plot loaded for the next moments. */
    static void hold(ServerLevel level, Plot plot, TicketType ticket) { level.getChunkSource().addTicketWithRadius(ticket, ChunkPos.containing(plot.centre()), CHUNKS + 1); }

    void tick() {
        if (done()) return;
        if (ticks++ % 20 == 0) hold(level, plot, SecretContent.TICKET);
        long start = System.nanoTime(), until = start + BUDGET;
        while (stage != Stage.DONE && System.nanoTime() < until) if (!step()) break;
        long took = System.nanoTime() - start;
        spent += took;
        longest = Math.max(longest, took);
        if (done()) CultivationMod.LOG.info("Secret realm {} built in {} ms over {} ticks: {} ms of work, at most {} ms in one tick; {} blocks cleared, {} laid; until {}", plot.index(),
            (System.nanoTime() - began) / 1_000_000, ticks, spent / 1_000_000, longest / 1_000_000, cleared, laid, times);
    }

    private void next(Stage stage) {
        times.put(this.stage, (System.nanoTime() - began) / 1_000_000);
        this.stage = stage;
        chunk = inner = 0;
    }

    /** A small piece of work; false when there is nothing to do but wait. */
    private boolean step() {
        switch (stage) {
            case LOAD -> {
                if (!load()) return false;
                next(Stage.CLEAR);
            }
            case CLEAR -> clear();
            case LAY -> lay();
            case FINISH -> finish();
            case DONE -> { return false; }
        }
        return true;
    }

    private boolean load() {
        if (!planned.isDone()) return false;
        int cx = SectionPos.blockToSectionCoord(plot.x()), cz = SectionPos.blockToSectionCoord(plot.z());
        chunks.clear();
        for (int dx = -CHUNKS; dx < CHUNKS; dx++) for (int dz = -CHUNKS; dz < CHUNKS; dz++) {
            var found = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
            if (found == null || !level.areEntitiesLoaded(ChunkPos.pack(cx + dx, cz + dz))) return false;
            chunks.add(found);
        }
        terrain = planned.join();
        discard();
        return true;
    }

    private AABB box() {
        BlockPos centre = plot.centre();
        int half = CHUNKS * 16;
        return new AABB(centre.getX() - half, level.getMinY() - 64, centre.getZ() - half, centre.getX() + half, level.getMaxY() + 64, centre.getZ() + half);
    }

    private void discard() { for (var entity : level.getEntities((net.minecraft.world.entity.Entity) null, box(), e -> !(e instanceof Player))) entity.discard(); }

    private void clear() {
        if (chunk == chunks.size()) {
            // Fluids may have run on in the meantime.
            if (dirty) {
                dirty = false;
                chunk = 0;
                return;
            }
            discard();
            plan();
            next(Stage.LAY);
            return;
        }
        LevelChunk at = chunks.get(chunk);
        // From above, so that nothing loses what it stands on before it is gone itself.
        int index = at.getSectionsCount() - 1 - inner;
        var section = at.getSection(index);
        if (!section.hasOnlyAir()) {
            dirty = true;
            int x0 = at.getPos().getMinBlockX(), y0 = SectionPos.sectionToBlockCoord(at.getSectionYFromSectionIndex(index)), z0 = at.getPos().getMinBlockZ();
            var pos = new BlockPos.MutableBlockPos();
            var air = Blocks.AIR.defaultBlockState();
            for (int y = 15; y >= 0; y--) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                if (section.getBlockState(x, y, z).isAir()) continue;
                level.setBlock(pos.set(x0 + x, y0 + y, z0 + z), air, CLEAR, 0);
                cleared++;
            }
        }
        if (++inner == at.getSectionsCount()) {
            inner = 0;
            chunk++;
        }
    }

    /** Sorts the blocks by chunk and from below; what flows comes last of all. */
    private void plan() {
        var byChunk = new HashMap<Long, LongArrayList>();
        var fluids = new LongArrayList();
        for (var entry : terrain.grid().long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            if (entry.getValue().liquid()) fluids.add(key);
            else byChunk.computeIfAbsent(ChunkPos.pack(BlockPos.getX(key) >> 4, BlockPos.getZ(key) >> 4), k -> new LongArrayList()).add(key);
        }
        work = new ArrayList<>(byChunk.values());
        for (var list : work) list.sort(java.util.Comparator.comparingInt(BlockPos::getY));
        work.add(fluids);
    }

    private void lay() {
        if (chunk == work.size()) {
            next(Stage.FINISH);
            return;
        }
        var list = work.get(chunk);
        var pos = new BlockPos.MutableBlockPos();
        int until = Math.min(list.size(), inner + 256);
        for (; inner < until; inner++) {
            long key = list.getLong(inner);
            int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
            Matter matter = terrain.grid().get(key);
            var state = RealmPalette.of(realm.element(), matter, pos.set(x, y, z));
            level.setBlock(pos.set(plot.x() + x, y, plot.z() + z), state, LAY, 0);
            if (matter == Matter.RAIL) rails.add(pos.immutable());
            laid++;
        }
        if (inner >= list.size()) {
            inner = 0;
            chunk++;
        }
    }

    private void finish() {
        for (BlockPos rail : rails) level.setBlock(rail, Block.updateFromNeighbourShapes(level.getBlockState(rail), level, rail), LAY, 0);
        Holder<Biome> biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME, CultivationMod.id("secret_realm_" + realm.element().getSerializedName())));
        for (LevelChunk at : chunks) {
            at.fillBiomesFromNoise((x, y, z) -> biome);
            at.markUnsaved();
        }
        level.getChunkSource().chunkMap.resendBiomesForChunks(new ArrayList<ChunkAccess>(chunks));
        RealmPopulation.fill(level, realm, terrain);
        next(Stage.DONE);
    }
}
