package dev.alan.cultivation.alchemy;

import java.util.Locale;

/** What a brew is built on. The better the herb, the better the best pill it can become. */
public enum Herb {
    SPIRIT_GRASS(3), BLOOD_GINSENG(6), THUNDER_BLOSSOM(9);

    public final int limit;

    Herb(int limit) { this.limit = limit; }

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
