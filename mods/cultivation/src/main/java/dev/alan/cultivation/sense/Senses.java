package dev.alan.cultivation.sense;

/** How far the spirit sense reaches, and when its wave gets where. Only numbers, so that both sides and the unit tests can ask. */
public final class Senses {
    /** The five realms all paths are measured by. */
    public static final int QI = 0, FOUNDATION = 1, CORE = 2, NASCENT = 3, DEITY = 4;
    private static final int[] RANGE = {32, 48, 64, 96, 128};
    /** Ticks the wave takes to its furthest point, and ticks that what it has touched stays lit. */
    public static final int WAVE = 30, STAYS = 200;
    private Senses() {}

    /** @param grades whether the path has the nine grades of alchemists: two each count as one realm, but the first stands alone */
    public static int tier(int realm, boolean grades) { return Math.clamp(grades ? (realm + 1) / 2 : realm, QI, DEITY); }

    /** In blocks, in every direction. @param soul whether it is a soul cultivator, who has always seen further */
    public static int range(int tier, boolean soul) {
        int range = RANGE[Math.clamp(tier, QI, DEITY)];
        return soul ? range * 3 / 2 : range;
    }

    /** Ticks until the wave is this far out. */
    public static int arrival(double distance, int range) { return (int) Math.ceil(Math.max(0, distance) / range * WAVE); }

    /** How far out the wave is after so many ticks. */
    public static double front(double ticks, int range) { return Math.clamp(ticks / WAVE, 0, 1) * range; }

    /** How many of all sections have to be looked through by the end of a tick: evenly, which is always ahead of the wave, and finished a little before it. */
    public static int due(int tick, int all) { return (int) Math.min(all, (long) all * (tick + 1) / (WAVE - 2)); }
}
