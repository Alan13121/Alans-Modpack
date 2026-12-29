package dev.alan.atlas.client;

import dev.alan.atlas.map.CaveBlocks;
import dev.alan.atlas.map.CaveChunk;
import dev.alan.atlas.map.CaveGrid;
import dev.alan.atlas.map.CaveSection;
import dev.alan.atlas.map.Caves;
import dev.alan.atlas.map.Coords;
import dev.alan.atlas.map.WorldKind;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Finds the caves around the player. The main thread only copies the 16x16x16 sections that are new or have changed; what one can walk
 * through, and where one gets to, is worked out in the background.
 */
final class CaveReader {
    private static final int REACH = (CaveGrid.REACH >> 4) + 1;
    private static final int EVERY = 10, MOVED = 4;
    private static final long BUDGET = 300_000;
    /** The nearest first, so that something shows soon. */
    private static final List<SectionPos> AROUND = new ArrayList<>();
    static {
        for (int y = -REACH; y <= REACH; y++) for (int z = -REACH; z <= REACH; z++) for (int x = -REACH; x <= REACH; x++) AROUND.add(SectionPos.of(x, y, z));
        AROUND.sort(Comparator.comparingInt(s -> s.x() * s.x() + s.y() * s.y() + s.z() * s.z()));
    }

    private final MapSession session;
    /** Sections the background thread has as they are now. */
    private final LongOpenHashSet copied = new LongOpenHashSet();
    /** Only for the background thread. */
    private final CaveGrid grid = new CaveGrid();
    private SectionPos middle = SectionPos.of(0, 0, 0);
    private BlockPos flooded = BlockPos.ZERO;
    private boolean fresh, complete;
    private int age;
    private volatile boolean busy;

    CaveReader(MapSession session) { this.session = session; }

    /** Whether everything around has been looked at and drawn, as far as it is loaded. */
    boolean settled() { return complete && !fresh && !busy; }

    void changed(BlockPos pos) {
        if (copied.remove(SectionPos.asLong(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4))) complete = false;
    }

    void changed(int chunkX, int chunkZ) {
        if (copied.removeIf(key -> SectionPos.x(key) == chunkX && SectionPos.z(key) == chunkZ)) complete = false;
    }

    void tick(ClientLevel level, BlockPos at) {
        age++;
        var here = SectionPos.of(at);
        if (!here.equals(middle)) {
            middle = here;
            complete = false;
            copied.removeIf(key -> Math.abs(SectionPos.x(key) - here.x()) > REACH || Math.abs(SectionPos.y(key) - here.y()) > REACH || Math.abs(SectionPos.z(key) - here.z()) > REACH);
            MapWorker.run(() -> grid.keep(here.x(), here.y(), here.z(), REACH));
        }
        // Chunks may still arrive, so look again now and then even if nothing seems to be missing.
        if (!complete || age % 20 == 0) copy(level, here);
        boolean moved = flooded.distManhattan(at) >= MOVED;
        if (busy || age % EVERY != 0 || !fresh && !moved) return;
        fresh = false;
        flooded = at.immutable();
        busy = true;
        MapWorker.run(() -> {
            try {
                flood(at);
            } finally {
                busy = false;
            }
        });
    }

    private void copy(ClientLevel level, SectionPos here) {
        long start = System.nanoTime();
        for (var offset : AROUND) {
            int x = here.x() + offset.x(), y = here.y() + offset.y(), z = here.z() + offset.z();
            long key = SectionPos.asLong(x, y, z);
            if (copied.contains(key) || y < level.getMinSectionY() || y > level.getMaxSectionY()) continue;
            if (!(level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) instanceof LevelChunk chunk) || chunk.isEmpty()) continue;
            var section = chunk.getSection(level.getSectionIndexFromSectionY(y));
            var states = section.hasOnlyAir() ? null : section.getStates().copy();
            int[] sky = session.world.kind == WorldKind.CAVES ? null : CaveChunk.sky(chunk);
            copied.add(key);
            fresh = true;
            MapWorker.run(() -> {
                grid.put(x, y, z, states == null ? CaveSection.AIR : CaveBlocks.reduce(states));
                grid.sky(x, z, sky);
            });
            if (System.nanoTime() - start > BUDGET) {
                MapCost.reading(System.nanoTime() - start);
                return;
            }
        }
        complete = true;
        MapCost.reading(System.nanoTime() - start);
    }

    private void flood(BlockPos at) {
        long start = System.nanoTime();
        var flood = grid.flood(at.getX(), at.getY(), at.getZ());
        // On a slab or on soul sand the feet are inside the block.
        if (flood.cells == 0) flood = grid.flood(at.getX(), at.getY() + 1, at.getZ());
        if (flood.cells == 0) return;
        for (int z = at.getZ() - CaveGrid.REACH >> 4; z <= at.getZ() + CaveGrid.REACH >> 4; z++)
            for (int x = at.getX() - CaveGrid.REACH >> 4; x <= at.getX() + CaveGrid.REACH >> 4; x++) {
                int[] before = session.world.store.floors(x, z), now = flood.over(x, z, before);
                if (now.length == 0 && before == Caves.NONE) continue;
                if (session.world.store.apply(x, z, now)) session.painted(Coords.key(x, z), true);
            }
        MapCost.flooding(System.nanoTime() - start, flood.cells);
    }
}
