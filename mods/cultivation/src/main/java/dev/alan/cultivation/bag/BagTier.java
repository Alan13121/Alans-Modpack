package dev.alan.cultivation.bag;

import dev.alan.cultivation.array.SpiritStone;

/** The five grades of storage bag, one for each grade of spirit stone. */
public enum BagTier {
    LOW(27), MID(54), HIGH(108), SUPREME(216), IMMORTAL(432);

    /** What the best bag holds; every bag has this much room saved, so an upgrade only opens more of it. */
    public static final int MAX_SIZE = 432;
    public final int size;

    BagTier(int size) { this.size = size; }

    /** The spirit stone of the same grade. */
    public SpiritStone stone() { return SpiritStone.values()[ordinal()]; }
    public String key() { return name().toLowerCase(java.util.Locale.ROOT) + "_storage_bag"; }
}
