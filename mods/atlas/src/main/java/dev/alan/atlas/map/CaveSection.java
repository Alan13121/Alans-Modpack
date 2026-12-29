package dev.alan.atlas.map;

/** 16x16x16 blocks, reduced to what matters for walking through them. Made once and never changed. */
public final class CaveSection {
    public static final int SIZE = 4096;
    public static final CaveSection AIR = new CaveSection(new Builder().allOpen());

    private final long[] open, fluid;
    private final byte[] looks;

    private CaveSection(Builder from) {
        open = from.open;
        fluid = from.fluid;
        looks = from.looks;
    }

    public static int index(int x, int y, int z) { return (y & 15) << 8 | (z & 15) << 4 | x & 15; }

    /** Whether somebody can go there, by walking, flying or swimming. */
    boolean open(int at) { return (open[at >> 6] >>> at & 1) != 0; }
    boolean fluid(int at) { return (fluid[at >> 6] >>> at & 1) != 0; }
    byte look(int at) { return looks[at]; }

    public static final class Builder {
        private final long[] open = new long[SIZE / 64], fluid = new long[SIZE / 64];
        private final byte[] looks = new byte[SIZE];

        Builder allOpen() {
            java.util.Arrays.fill(open, -1);
            return this;
        }

        public Builder open(int at) {
            open[at >> 6] |= 1L << at;
            return this;
        }

        /** One can swim in it, and its surface is a floor. */
        public Builder fluid(int at, byte look) {
            fluid[at >> 6] |= 1L << at;
            looks[at] = look;
            return open(at);
        }

        public Builder solid(int at, byte look) {
            looks[at] = look;
            return this;
        }

        public CaveSection build() { return new CaveSection(this); }
    }
}
