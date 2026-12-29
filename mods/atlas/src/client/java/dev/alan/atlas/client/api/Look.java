package dev.alan.atlas.client.api;

import dev.alan.atlas.map.Sign;

/** What an enemy looks like on the map. @param color without alpha */
public record Look(Sign sign, int color) {
    /** Any monster. */
    public static final Look ENEMY = new Look(Sign.DOT, 0xE0241C);
    /** Looks like a monster, but is none. */
    public static final Look HARMLESS = new Look(Sign.DOT, 0);
}
