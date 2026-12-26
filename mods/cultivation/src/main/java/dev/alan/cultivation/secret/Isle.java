package dev.alan.cultivation.secret;

/**
 * One floating island of a secret realm. Coordinates are relative to the middle of the realm's plot. Immutable.
 * @param y      the y of the ground: one stands one block above it
 * @param radius nothing of the ground is further from the middle than this
 * @param parent the island the bridge comes from, or -1 for the entrance
 * @param dx     points away from that bridge along the x axis (-1, 0 or 1); for the entrance towards the first bridge
 * @param dz     the same along the z axis; exactly one of the two is not 0
 */
public record Isle(Kind kind, int x, int y, int z, int radius, int parent, int dx, int dz) {
    public enum Kind {
        ENTRANCE(10), BEAST(14), GARDEN(12), GALLERY(21), THUNDER(16), STELE(17), CAVE(12), PALACE(26);

        /** The usual radius; beast islands are up to two blocks smaller or larger. */
        public final int radius;

        Kind(int radius) { this.radius = radius; }

        static Kind of(Trial trial) {
            return switch (trial) {
                case GALLERY -> GALLERY;
                case THUNDER -> THUNDER;
                case STELE -> STELE;
            };
        }

        public boolean trial() { return this == GALLERY || this == THUNDER || this == STELE; }
    }

    /** Half the length of the gallery, whose corridor runs through the middle of its island. */
    public static final int GALLERY_HALF = 14;

    /** Where the way from the bridge ends: the middle, or the door of the gallery. */
    public int hubX() { return kind == Kind.GALLERY ? x - dx * (GALLERY_HALF + 3) : x; }
    public int hubZ() { return kind == Kind.GALLERY ? z - dz * (GALLERY_HALF + 3) : z; }

    /** A place on this island: so far ahead (away from the bridge) and so far to the right of it. */
    public int ax(int ahead, int right) { return x + dx * ahead - dz * right; }
    public int az(int ahead, int right) { return z + dz * ahead + dx * right; }

    public boolean covers(double px, double pz) { return covers(px, pz, 0); }
    public boolean covers(double px, double pz, double margin) {
        double ox = px - x, oz = pz - z, r = radius + margin;
        return ox * ox + oz * oz <= r * r;
    }
}
