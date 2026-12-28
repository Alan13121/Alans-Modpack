package dev.alan.cultivation.garden;

import java.util.Locale;

/** The three kinds of gourd a vine bears. */
public enum Gourd {
    FIRE, WATER, CATCHING;

    /** A full gourd holds this much; a burst takes some of it, and it comes back by itself. */
    public static final int FULL = 100;
    /** What an empty one still has of its power. */
    public static final float WEAK = 0.35f;

    public String key() { return name().toLowerCase(Locale.ROOT) + "_gourd"; }

    /** Share of its full power that a gourd has when it is filled this far. */
    public static float power(int fill) { return WEAK + (1 - WEAK) * Math.clamp(fill, 0, FULL) / FULL; }
}
