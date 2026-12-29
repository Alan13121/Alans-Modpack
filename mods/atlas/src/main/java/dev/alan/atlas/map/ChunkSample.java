package dev.alan.atlas.map;

import java.util.Arrays;

/**
 * A chunk seen from above, taken out of the world on its own thread. Nothing in it changes any more, so another thread may read it.
 *
 * @param columns 256 of {@link Column}, row by row from the north-west
 * @param heights the highest block of each column
 * @param biomes  the ids of the 16 biomes on the surface, one for every 4x4 blocks
 */
public record ChunkSample(int x, int z, byte[] columns, short[] heights, String[] biomes) {
    public static int index(int x, int z) { return (z & 15) << 4 | x & 15; }

    public boolean same(ChunkSample other) {
        return Arrays.equals(columns, other.columns) && Arrays.equals(heights, other.heights) && Arrays.equals(biomes, other.biomes);
    }
}
