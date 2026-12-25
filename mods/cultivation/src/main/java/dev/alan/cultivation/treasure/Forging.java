package dev.alan.cultivation.treasure;

/** The rules of hammering: how fast the ring closes, what a blow is worth and what comes out in the end. */
public final class Forging {
    public static final int BLOWS = 8, PERFECT = 3, GOOD = 2, POOR = 1, MISSED = 0;
    /** Points for the full grade of the stone, and for one grade less. */
    public static final int FULL = 21, FAIR = 14;
    /** Radius of the ring when it appears and of the spot it closes in on, in pixels of the screen. */
    public static final float START = 40, SPOT = 10;
    private static final int[] CLOSING = {32, 27, 23, 19, 15};
    private static final float PERFECT_GAP = 2.2f, GOOD_GAP = 5, POOR_GAP = 10;
    private Forging() {}

    /** Ticks until the ring lies on the spot. */
    public static int closing(int star) { return CLOSING[Math.clamp(star, 1, CLOSING.length) - 1]; }

    /** The ring goes on shrinking past the spot until nothing is left of it. */
    public static float ring(int star, float age) { return START - (START - SPOT) * age / closing(star); }

    public static boolean gone(int star, float age) { return ring(star, age) <= 0; }

    public static int judge(int star, float age) {
        float gap = Math.abs(ring(star, age) - SPOT);
        return gap <= PERFECT_GAP ? PERFECT : gap <= GOOD_GAP ? GOOD : gap <= POOR_GAP ? POOR : MISSED;
    }

    /** Quality from 1 to 5. */
    public static int quality(int star, int points) { return Math.max(1, star - (points >= FULL ? 0 : points >= FAIR ? 1 : 2)); }
}
