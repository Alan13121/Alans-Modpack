package dev.alan.atlas.map;

import java.util.Arrays;

/**
 * The floors of caves. A chunk's are one sorted list of numbers: which of the 256 columns, how high, and what it looks like
 * ({@link Column}). So a column can have any number of floors above each other, and every height can be looked at later.
 */
public final class Caves {
    /** The view that is no cave view: the world from above. */
    public static final int SURFACE = Integer.MIN_VALUE;
    public static final int[] NONE = {};
    /** Looking at a height shows floors from this far below to this far above. */
    public static final int BELOW = 48, ABOVE = 24;
    private static final int STEP = 8, LAZY = 6, Y_OFFSET = 2048;
    private Caves() {}

    public static int floor(int column, int y, byte look) { return column << 20 | y + Y_OFFSET << 8 | look & 0xFF; }
    public static int column(int floor) { return floor >> 20; }
    public static int y(int floor) { return (floor >> 8 & 0xFFF) - Y_OFFSET; }
    public static byte look(int floor) { return (byte) floor; }

    /** The height to look at for somebody at y. It moves in steps, and not back and forth on uneven ground: every step means painting anew. */
    public static int view(int before, int y) { return before != SURFACE && Math.abs(y - before) <= LAZY ? before : step(y); }

    /** The nearest height the slider stops at. */
    public static int step(int y) { return Math.floorDiv(y + STEP / 2, STEP) * STEP; }

    /**
     * For each column of a chunk the floor to show, or -1. The nearest one, where being above counts double: a bridge overhead is not
     * what one stands on.
     */
    public static int[] pick(int[] floors, int view) {
        var picked = new int[256];
        Arrays.fill(picked, -1);
        for (int floor : floors) {
            int cost = cost(y(floor), view), column = column(floor);
            if (cost != Integer.MAX_VALUE && (picked[column] < 0 || cost < cost(y(picked[column]), view))) picked[column] = floor;
        }
        return picked;
    }

    private static int cost(int y, int view) {
        int up = y - view;
        return up > ABOVE || up < -BELOW ? Integer.MAX_VALUE : up > 0 ? up * 2 : -up;
    }

    /** Dark the further it is from the height looked at: 1 near it, and never quite black. */
    public static float light(int y, int view) {
        int away = Math.max(0, Math.abs(y - view) - STEP / 2 - 1);
        return Math.max(0.35f, 1 - away * (y > view ? 0.035f : 0.018f));
    }

    /** Puts two sorted lists together. Where both know the same floor, what is newer counts. */
    static int[] merge(int[] newer, int[] older) {
        var merged = new int[newer.length + older.length];
        int size = 0, a = 0, b = 0;
        while (a < newer.length || b < older.length) {
            if (b == older.length || a < newer.length && newer[a] >> 8 <= older[b] >> 8) {
                if (b < older.length && newer[a] >> 8 == older[b] >> 8) b++;
                merged[size++] = newer[a++];
            } else merged[size++] = older[b++];
        }
        return Arrays.copyOf(merged, size);
    }
}
