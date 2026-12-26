package dev.alan.cultivation.secret;

/** What a secret realm is built of, before its element decides which blocks that means ({@link RealmPalette}). */
public enum Matter {
    // The island itself.
    GROUND(Kind.FULL), SOIL(Kind.FULL), ROCK(Kind.FULL), GLOW(Kind.FULL), PATH(Kind.FULL), HERB_SOIL(Kind.FULL),
    // What people built.
    BRIDGE(Kind.FULL), BRIDGE_SLAB(Kind.HALF), RAIL(Kind.WALL), BRICK(Kind.FULL), CARVED(Kind.FULL), PILLAR(Kind.FULL), LANTERN(Kind.WALL),
    GLASS(Kind.WALL),
    // Scenery: swords, trees, ice, lava and rock.
    BLADE(Kind.WALL), HILT(Kind.WALL), GUARD_X(Kind.WALL), GUARD_Z(Kind.WALL), LOG(Kind.WALL), LEAVES(Kind.WALL), VINE(Kind.OPEN), VINE_TIP(Kind.OPEN), ICE(Kind.WALL), BLUE_ICE(Kind.WALL),
    COLUMN(Kind.WALL), WATER(Kind.LIQUID), LAVA(Kind.LIQUID), PLANT(Kind.OPEN);

    private enum Kind { FULL, HALF, WALL, OPEN, LIQUID }

    private final Kind kind;

    Matter(Kind kind) { this.kind = kind; }

    /** Whether one can stand on it. Scenery counts as an obstacle: nobody should have to climb it. */
    public boolean floor() { return kind == Kind.FULL || kind == Kind.HALF; }
    public boolean half() { return kind == Kind.HALF; }
    /** Whether it leaves room for a player. */
    public boolean open() { return kind == Kind.OPEN; }
    public boolean liquid() { return kind == Kind.LIQUID; }
}
