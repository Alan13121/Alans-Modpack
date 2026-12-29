package dev.alan.atlas.map;

import org.jspecify.annotations.Nullable;

/** The map of 512x512 blocks, from above and underground. Chunks nobody has seen take no room. Belongs to the map's own thread. */
public final class Region {
    static final int CHUNKS = Coords.REGION_CHUNKS * Coords.REGION_CHUNKS;

    final @Nullable ChunkSample[] surface = new ChunkSample[CHUNKS];
    /** The floors of {@link Caves}, or null. */
    final int @Nullable [][] caves = new int[CHUNKS][];
    private boolean dirty;

    /** Whether something is not in the file yet. */
    public boolean dirty() { return dirty; }
    void saved() { dirty = false; }

    /** Takes over what a chunk looks like now. Returns false if that is what the map says already. */
    public boolean apply(ChunkSample chunk) {
        int at = Coords.cell(chunk.x(), chunk.z());
        if (surface[at] != null && surface[at].same(chunk)) return false;
        surface[at] = chunk;
        return dirty = true;
    }

    public boolean apply(int chunkX, int chunkZ, int[] floors) {
        int at = Coords.cell(chunkX, chunkZ);
        if (java.util.Arrays.equals(floors(chunkX, chunkZ), floors)) return false;
        caves[at] = floors;
        return dirty = true;
    }

    public @Nullable ChunkSample chunk(int chunkX, int chunkZ) { return surface[Coords.cell(chunkX, chunkZ)]; }

    public int[] floors(int chunkX, int chunkZ) {
        int[] floors = caves[Coords.cell(chunkX, chunkZ)];
        return floors == null ? Caves.NONE : floors;
    }

    public byte column(int x, int z) {
        var chunk = chunk(x >> 4, z >> 4);
        return chunk == null ? Column.UNKNOWN : chunk.columns()[ChunkSample.index(x, z)];
    }

    public int height(int x, int z) {
        var chunk = chunk(x >> 4, z >> 4);
        return chunk == null ? 0 : chunk.heights()[ChunkSample.index(x, z)];
    }

    /** The id of the biome there, or null where nobody has been. */
    public @Nullable String biome(int x, int z) {
        var chunk = chunk(x >> 4, z >> 4);
        return chunk == null ? null : chunk.biomes()[(z & 15) >> 2 << 2 | (x & 15) >> 2];
    }

    public boolean empty() {
        for (int i = 0; i < CHUNKS; i++) if (surface[i] != null || caves[i] != null) return false;
        return true;
    }
}
