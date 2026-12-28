package dev.alan.cultivation.garden;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.Random;

/** Which block goes where around a spirit root, in steps away from it. The root itself is never part of it. Knows nothing about any world. */
public final class TreeShape {
    public enum Part { LOG_X, LOG_Y, LOG_Z, LEAVES, GLOW, PETAL;
        public boolean wood() { return this == LOG_X || this == LOG_Y || this == LOG_Z; }
    }

    /** Nothing reaches further sideways than this, or higher than {@link #TOP}, but for the jianmu; ask {@link Plant#reach()} and {@link Plant#top()}. */
    public static final int REACH = 18, TOP = 27;

    public final Int2ObjectOpenHashMap<Part> parts = new Int2ObjectOpenHashMap<>();
    /** Places the plant cannot do without: when one of them is taken, it stays as small as it is. */
    public final IntSet trunk = new IntOpenHashSet();
    /** Places right under the leaves where fruit may hang. They are not part of the plant until something grows there. */
    public final IntArrayList fruit = new IntArrayList();

    /** Blocks from the ground to its highest one. */
    public int height() {
        int high = 0;
        for (int place : parts.keySet()) high = Math.max(high, y(place) + 1);
        return high;
    }

    // --- places packed into a number; sorted, they run from the ground up

    public static int pack(int x, int y, int z) { return y << 12 | (x + 32) << 6 | z + 32; }
    public static int x(int place) { return (place >> 6 & 63) - 32; }
    public static int y(int place) { return place >> 12; }
    public static int z(int place) { return (place & 63) - 32; }

    // --- drawing

    void wood(int x, int y, int z, Part part) {
        if (y >= 0 && (x != 0 || y != 0 || z != 0)) parts.put(pack(x, y, z), part);
    }

    void trunk(int x, int y, int z) {
        wood(x, y, z, Part.LOG_Y);
        if (x != 0 || y != 0 || z != 0) trunk.add(pack(x, y, z));
    }

    /** Leaves never take the place of wood, and never lie on the ground. */
    void leaf(int x, int y, int z) { if (y > 0) parts.putIfAbsent(pack(x, y, z), Part.LEAVES); }

    /** Whatever goes here unless something else already does; never the root's own place. */
    void put(int x, int y, int z, Part part) { if (y >= 0 && (x != 0 || y != 0 || z != 0)) parts.putIfAbsent(pack(x, y, z), part); }

    /** Looks for places under the leaves, the lowest first and never two next to each other. */
    void hangFruit(int most, Random random) { hangFruit(most, random, place -> false); }

    /** @param taken places that belong to somebody else */
    void hangFruit(int most, Random random, java.util.function.IntPredicate taken) {
        int[] all = parts.keySet().toIntArray();
        java.util.Arrays.sort(all);
        var order = new java.util.ArrayList<Integer>();
        for (int place : all) if (parts.get(place) == Part.LEAVES && y(place) > 2) order.add(pack(x(place), y(place) - 1, z(place)));
        java.util.Collections.shuffle(order, random);
        order.sort(java.util.Comparator.comparingInt(TreeShape::y));
        for (int place : order) {
            if (fruit.size() >= most) return;
            if (taken.test(place) || parts.containsKey(place) || parts.containsKey(pack(x(place), y(place) - 1, z(place)))) continue;
            boolean apart = true;
            for (int other : fruit) if (Math.abs(x(other) - x(place)) + Math.abs(z(other) - z(place)) < 4) apart = false;
            if (apart) fruit.add(place);
        }
    }

    /** A branch from one place to another. A half width of 1 and more makes it a walkway with a ridge underneath. */
    void branch(double x0, double y0, double z0, double x1, double y1, double z1, double half) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, flat = Math.hypot(dx, dz);
        Part part = Math.abs(dy) > flat ? Part.LOG_Y : Math.abs(dx) >= Math.abs(dz) ? Part.LOG_X : Part.LOG_Z;
        int steps = Math.max(1, (int) Math.ceil(Math.max(flat, Math.abs(dy)) * 3)), wide = (int) Math.ceil(half);
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps, x = x0 + dx * t, z = z0 + dz * t;
            int cx = (int) Math.round(x), cy = (int) Math.round(y0 + dy * t), cz = (int) Math.round(z);
            wood(cx, cy, cz, part);
            if (half < 1) continue;
            for (int a = -wide; a <= wide; a++) for (int b = -wide; b <= wide; b++) if (Math.hypot(cx + a - x, cz + b - z) <= half) wood(cx + a, cy, cz + b, part);
            wood(cx, cy - 1, cz, part);
        }
    }

    /** A cloud of leaves: round and lobed, flat underneath, with a soft top. */
    void cloud(double x, int y, double z, double radius, int layers, Random random) {
        double lobes = random.nextDouble() * 6.283, small = random.nextDouble() * 6.283;
        int reach = (int) Math.ceil(radius * 1.25);
        int cx = (int) Math.round(x), cz = (int) Math.round(z);
        for (int layer = 0; layer < layers; layer++) {
            // Widest near the bottom, then drawing in like a dome.
            double up = layer / (layers - 0.3), wide = layer == 0 ? 0.9 : Math.sqrt(1 - up * up);
            for (int a = -reach; a <= reach; a++) for (int b = -reach; b <= reach; b++) {
                double angle = Math.atan2(b, a), edge = radius * wide * (1 + 0.13 * Math.sin(3 * angle + lobes) + 0.08 * Math.sin(5 * angle + small));
                double from = Math.hypot(cx + a - x, cz + b - z);
                if (from > edge) continue;
                leaf(cx + a, y + layer, cz + b);
                // A few tufts hang down from the rim.
                if (layer == 0 && from > edge - 1.2 && random.nextInt(6) == 0) leaf(cx + a, y - 1, cz + b);
            }
        }
    }

    /** Lets all of its leaves glow. */
    void light() { parts.replaceAll((place, part) -> part == Part.LEAVES ? Part.GLOW : part); }

    /** Lets some of the outermost leaves glow. */
    void glow(double share, Random random) {
        for (int place : parts.keySet().toIntArray()) {
            if (parts.get(place) != Part.LEAVES) continue;
            int x = x(place), y = y(place), z = z(place);
            boolean outside = !parts.containsKey(pack(x + 1, y, z)) || !parts.containsKey(pack(x - 1, y, z)) || !parts.containsKey(pack(x, y, z + 1)) || !parts.containsKey(pack(x, y, z - 1));
            if (outside && random.nextDouble() < share) parts.put(place, Part.GLOW);
        }
    }
}
