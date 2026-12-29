package dev.alan.atlas.map;

/** From blocks to chunks, to the regions that share a file, and to the tiles of the minimap's texture. */
public final class Coords {
    /** Blocks along one side of a region. */
    public static final int REGION = 512;
    public static final int REGION_CHUNKS = REGION / 16;
    private Coords() {}

    public static int chunk(int block) { return block >> 4; }
    public static int regionOfBlock(int block) { return block >> 9; }
    public static int regionOfChunk(int chunk) { return chunk >> 5; }
    /** Both coordinates of a chunk or a region in one number. */
    public static long key(int x, int z) { return x & 0xFFFFFFFFL | (long) z << 32; }
    public static int keyX(long key) { return (int) key; }
    public static int keyZ(long key) { return (int) (key >> 32); }

    /** A chunk's place in its region, and in the minimap's texture: that wraps around, so the place is the same whichever way one walks. */
    public static int cell(int chunkX, int chunkZ) { return (chunkZ & REGION_CHUNKS - 1) * REGION_CHUNKS + (chunkX & REGION_CHUNKS - 1); }

    /** A coordinate within the texture. Worked out before it becomes a float, which has too few digits far from the origin. */
    public static float wrap(double block) { return (float) ((block - Math.floor(block / REGION) * REGION) / REGION); }
}
