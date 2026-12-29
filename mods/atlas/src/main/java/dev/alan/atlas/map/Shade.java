package dev.alan.atlas.map;

/** The colours of the map: slopes facing the north-west are lit, the others lie in the shade, and deep water is dark. */
public final class Shade {
    /** Silk that nothing is painted on yet. */
    public static final int SILK = 0xFFE4D8BC;
    private static final int EMPTY = 0xFFB9BDC4;
    private static final float FLAT = 0.90f, PER_BLOCK = 0.055f, DARKEST = 0.62f, BRIGHTEST = 1.10f;
    private static final float[] WATER = {1f, 0.88f, 0.76f, 0.66f};
    private Shade() {}

    /** @param rise how much higher the column is than its northern and western neighbours, added up */
    public static float light(int rise) { return Math.clamp(FLAT + rise * PER_BLOCK, DARKEST, BRIGHTEST); }

    /** @param rgb the map colour of the column's block */
    public static int argb(byte column, int rgb, int rise, int x, int z) {
        if (column == Column.UNKNOWN) return silk(x, z);
        if (column == Column.VOID) return EMPTY;
        int depth = Column.depth(column);
        return scale(rgb, depth > 0 ? WATER[depth] : light(rise));
    }

    /** Rock nobody has got through, and the outline of the caves in it. */
    public static final int ROCK = 0xFF2C2620;
    static final int OUTLINE = 0xFF6B5D4A;

    static int rock(int x, int z) { return ((x >> 1) + (z >> 1) & 1) == 0 ? ROCK : scale(ROCK, 0.92f); }

    /** @param light from {@link Caves#light} */
    static int cave(byte look, int rgb, int rise, float light) {
        int depth = Column.depth(look);
        return scale(rgb, light * (depth > 0 ? WATER[depth] : light(Math.clamp(rise, -3, 3))));
    }

    /** A faint weave, so that an empty map does not look like a hole. */
    static int silk(int x, int z) { return ((x >> 1) + (z >> 1) & 1) == 0 ? SILK : scale(SILK, 0.975f); }

    static int scale(int rgb, float by) {
        return 0xFF000000 | channel(rgb >> 16, by) << 16 | channel(rgb >> 8, by) << 8 | channel(rgb, by);
    }

    private static int channel(int value, float by) { return Math.min(255, Math.round((value & 255) * by)); }
}
