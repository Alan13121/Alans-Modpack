package dev.alan.atlas.map;

/** What a block column looks like from above, in one byte: the map colour in the lower six bits, how deep the water is in the upper two. */
public final class Column {
    /** Nobody has been there. */
    public static final byte UNKNOWN = 0;
    /** Somebody has, and there is nothing: below the islands of the End. */
    public static final byte VOID = 1 << 6;
    /** Water deeper than this looks the same. */
    public static final int DEEPEST = 10;
    /** The ground of a flooded cave: water, whatever lies below it. */
    static final byte DROWNED = of(12, DEEPEST);
    private Column() {}

    public static byte of(int mapColor, int waterDepth) {
        return mapColor == 0 ? VOID : (byte) (mapColor & 63 | step(waterDepth) << 6);
    }

    public static int color(byte column) { return column & 63; }
    public static int depth(byte column) { return (column & 0xFF) >> 6; }

    private static int step(int waterDepth) { return waterDepth <= 2 ? 0 : waterDepth <= 5 ? 1 : waterDepth < DEEPEST ? 2 : 3; }
}
