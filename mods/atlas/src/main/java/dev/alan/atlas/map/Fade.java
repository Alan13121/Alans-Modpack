package dev.alan.atlas.map;

/** How long an enemy stays on the map after it was last seen. */
public final class Fade {
    /** Ticks until it is gone, and ticks it stays as it was: with many enemies around, not every one is looked for in every tick. */
    public static final int GONE = 60, STAYS = 10;
    private Fade() {}

    public static float alpha(long ticks) { return ticks <= STAYS ? 1 : Math.max(0, (float) (GONE - ticks) / (GONE - STAYS)); }
}
