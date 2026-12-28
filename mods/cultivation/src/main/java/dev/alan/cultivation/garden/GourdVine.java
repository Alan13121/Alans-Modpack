package dev.alan.cultivation.garden;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.Random;

/** The shape of a gourd vine: over a trellis when there is one, otherwise stems that wind around each other and spread out into a roof of their own. */
final class GourdVine {
    /** Fewer blocks than this are not worth climbing. */
    static final int LEAST = 4;
    private static final int PLACES = 24;
    /** East, west, south and north in the order in which one comes past them on the way around a post. */
    private static final int[] AROUND = {0, 2, 1, 3};
    private GourdVine() {}

    /** @param trellis places of a trellis around the root, the nearest first */
    static TreeShape shape(PlantStage stage, long seed, IntList trellis) {
        var shape = new TreeShape();
        if (stage == PlantStage.SEED) return shape;
        shape.trunk.add(TreeShape.pack(0, 1, 0));
        if (stage == PlantStage.SEEDLING) return shape;
        shape.trunk.clear();
        var random = new Random(seed);
        double turn = random.nextDouble() * Math.PI * 2;
        random.setSeed(seed * 31 + stage.ordinal());
        if (trellis.size() >= LEAST) climb(shape, stage, seed, trellis);
        else alone(shape, stage, turn, random);
        return shape;
    }

    // --- on a trellis

    private static int covered(PlantStage stage) { return stage == PlantStage.SAPLING ? 26 : stage == PlantStage.GREAT ? 90 : Trellis.MOST; }

    /** The same number for the same place, whatever else changes around it: a vine that spreads keeps the leaves it has. */
    private static int dice(long seed, int x, int y, int z, int salt) {
        long mix = seed * 0x9E3779B97F4A7C15L + x * 341873128712L + z * 132897987541L + y * 42317861L + salt * 0x5DEECE66DL;
        mix = (mix ^ mix >>> 31) * 0xBF58476D1CE4E5B9L;
        return (int) Math.floorMod(mix ^ mix >>> 29, 100L);
    }

    private static void climb(TreeShape shape, PlantStage stage, long seed, IntList trellis) {
        var frame = new IntOpenHashSet(trellis);
        int most = Math.min(covered(stage), trellis.size());
        // The stem goes up beside the frame, as far as something of it is next to the root.
        int up = 1;
        for (int i = 0; i < most; i++) {
            int x = TreeShape.x(trellis.getInt(i)), z = TreeShape.z(trellis.getInt(i));
            if (Math.max(Math.abs(x), Math.abs(z)) <= 1) up = Math.max(up, TreeShape.y(trellis.getInt(i)));
        }
        for (int y = 1; y <= up && !frame.contains(TreeShape.pack(0, y, 0)); y++) {
            shape.put(0, y, 0, TreeShape.Part.PETAL);
            if (y == 1) shape.trunk.add(TreeShape.pack(0, y, 0));
        }
        // Room for gourds under its beams comes first, never for two side by side.
        var hanging = new IntArrayList();
        for (int i = 0; i < most; i++) {
            int place = trellis.getInt(i), x = TreeShape.x(place), y = TreeShape.y(place), z = TreeShape.z(place);
            if (y >= 3 && !frame.contains(TreeShape.pack(x, y - 1, z)) && !frame.contains(TreeShape.pack(x, y - 2, z)) && (x != 0 || z != 0)) hanging.add(TreeShape.pack(x, y - 1, z));
        }
        hanging.sort((int a, int b) -> Integer.compare(dice(seed, TreeShape.x(a), TreeShape.y(a), TreeShape.z(a), 8), dice(seed, TreeShape.x(b), TreeShape.y(b), TreeShape.z(b), 8)));
        int room = Math.min(PLACES, 1 + hanging.size() / 4);
        for (int under : hanging) {
            boolean apart = shape.fruit.size() < room;
            for (int other : shape.fruit) if (Math.abs(TreeShape.x(other) - TreeShape.x(under)) + Math.abs(TreeShape.z(other) - TreeShape.z(under)) < 2) apart = false;
            if (apart) shape.fruit.add(under);
        }
        var kept = new IntOpenHashSet(frame);
        kept.addAll(shape.fruit);
        for (int i = 0; i < most; i++) {
            int place = trellis.getInt(i), x = TreeShape.x(place), y = TreeShape.y(place), z = TreeShape.z(place);
            // Thinner towards the end of what it has reached.
            double dense = i < most * 0.7 || most == trellis.size() ? 1 : 0.55;
            boolean above = frame.contains(TreeShape.pack(x, y + 1, z)), below = y == 0 || frame.contains(TreeShape.pack(x, y - 1, z));
            if (!above && dice(seed, x, y, z, 1) < 88 * dense) leaf(shape, kept, seed, x, y + 1, z);
            for (int side = 0; side < 4; side++) {
                int sx = x + (side == 0 ? 1 : side == 1 ? -1 : 0), sz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
                // Around a post they wind upwards; from a beam they hang over its edge here and there.
                boolean grows = above || below ? AROUND[side] == Math.floorMod(y + (int) (seed & 3), 4) && dice(seed, x, y, z, 2) < 94 * dense || dice(seed, x, y, z, 2 + side) < 22 * dense : dice(seed, x, y, z, 2 + side) < 42 * dense;
                if (grows && !kept.contains(TreeShape.pack(sx, y, sz))) shape.put(sx, y, sz, TreeShape.Part.PETAL);
            }
            if (below || dice(seed, x, y, z, 7) >= 24 * dense) continue;
            for (int down = 1; down <= 1 + dice(seed, x, y, z, 6) % 2 && y - down > 0 && !kept.contains(TreeShape.pack(x, y - down, z)); down++) shape.put(x, y - down, z, TreeShape.Part.PETAL);
        }
        // From a trellis without a roof, such as a row of posts, they hang from the leaves.
        if (shape.fruit.size() < 6) shape.hangFruit(PLACES, new Random(seed), frame::contains);
    }

    private static void leaf(TreeShape shape, IntOpenHashSet frame, long seed, int x, int y, int z) {
        if (y > 0 && !frame.contains(TreeShape.pack(x, y, z))) shape.put(x, y, z, dice(seed, x, y, z, 9) < 14 ? TreeShape.Part.GLOW : TreeShape.Part.LEAVES);
    }

    // --- without one

    private static void alone(TreeShape shape, PlantStage stage, double turn, Random random) {
        boolean small = stage == PlantStage.SAPLING, full = stage == PlantStage.ANCIENT;
        int top = small ? 4 : full ? 9 : 6, stems = small ? 1 : full ? 3 : 2, ribs = small ? 3 : full ? 7 : 5;
        double wide = small ? 1.8 : full ? 7 : 4.2;
        for (int stem = 0; stem < stems; stem++) {
            double start = turn + stem * Math.PI * 2 / stems;
            int[] at = null;
            for (int y = 0; y <= top; y++) for (int part = 0; part < 5; part++) {
                // Apart at the ground, where they go straight up so that the root can be reached, close in the middle, and apart again under the roof.
                double t = y < 2 ? 0 : Math.min(1, (y - 2 + part / 5.0) / (top - 2)), out = stems == 1 ? 0 : (full ? 1.2 : 0.9) * (0.55 + 0.45 * Math.cos(t * Math.PI * 2)), angle = start + t * Math.PI * (full ? 2 : 1.4);
                at = step(shape, at, (int) Math.round(Math.cos(angle) * out), y, (int) Math.round(Math.sin(angle) * out));
            }
            step(shape, at, 0, top, 0);
        }
        // Young shoots along the old wood, out of the way of whoever wants to get at the root.
        if (stems > 1) for (int place : shape.parts.keySet().toIntArray()) for (int side = 0; side < 4; side++) {
            int x = TreeShape.x(place) + (side == 0 ? 1 : side == 1 ? -1 : 0), y = TreeShape.y(place), z = TreeShape.z(place) + (side == 2 ? 1 : side == 3 ? -1 : 0);
            if (y > 1 && y < top && random.nextInt(100) < 34) shape.put(x, y, z, TreeShape.Part.PETAL);
        }
        for (int y = 1; y <= 2; y++) if (stems == 1) shape.trunk.add(TreeShape.pack(0, y, 0));
        if (stems > 1) shape.trunk.add(TreeShape.pack(0, 1, 0));
        // Ribs that bow down towards their ends, with leaves on top and strands below.
        for (int rib = 0; rib < ribs; rib++) {
            double angle = turn + rib * Math.PI * 2 / ribs + (random.nextDouble() - 0.5) * 0.3, length = wide * (0.85 + random.nextDouble() * 0.15);
            int[] at = {0, top, 0};
            for (double out = 0; out <= length; out += 0.25) {
                double t = out / length;
                at = step(shape, at, (int) Math.round(Math.cos(angle) * out), top + (int) Math.round(Math.sin(t * Math.PI * 0.8) * 1.4 - t * t * (small ? 1 : 2.4)), (int) Math.round(Math.sin(angle) * out));
            }
            shape.cloud(at[0], at[1], at[2], small ? 1.1 : full ? 2.3 : 1.7, small ? 1 : 2, random);
        }
        int reach = (int) Math.ceil(wide);
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            double t = Math.hypot(x, z) / wide;
            if (t > 1 || random.nextInt(100) >= 82) continue;
            shape.leaf(x, top + 1 + (int) Math.round(Math.sin(t * Math.PI * 0.8) * 1.4 - t * t * (small ? 1 : 2.4)), z);
        }
        shape.leaf(0, top + 1, 0);
        shape.glow(0.14, random);
        if (!small) for (int place : shape.parts.keySet().toIntArray()) {
            int x = TreeShape.x(place), y = TreeShape.y(place), z = TreeShape.z(place);
            if (y < top - 1 || shape.parts.get(place).wood() || shape.parts.containsKey(TreeShape.pack(x, y - 1, z)) || random.nextInt(100) >= (Math.hypot(x, z) > wide * 0.8 ? 26 : 9)) continue;
            for (int down = 1, length = 1 + random.nextInt(full ? 5 : 3); down <= length && y - down > 1; down++) shape.put(x, y - down, z, TreeShape.Part.PETAL);
        }
        single(shape);
        shape.hangFruit(PLACES, random);
    }

    /** Goes from one block to the next without cutting a corner, so that a thin stem never has a gap. */
    private static int[] step(TreeShape shape, int[] from, int x, int y, int z) {
        if (from == null) from = new int[] {x, y, z};
        int[] at = from.clone(), goal = {x, y, z};
        if (java.util.Arrays.equals(at, goal)) mark(shape, at, TreeShape.Part.LOG_Y);
        for (int axis : new int[] {0, 2, 1}) while (at[axis] != goal[axis]) {
            at[axis] += Integer.signum(goal[axis] - at[axis]);
            mark(shape, at, axis == 0 ? TreeShape.Part.LOG_X : axis == 1 ? TreeShape.Part.LOG_Y : TreeShape.Part.LOG_Z);
        }
        return at;
    }

    private static void mark(TreeShape shape, int[] at, TreeShape.Part part) { shape.put(at[0], at[1], at[2], part); }

    /** Drops what hangs on nothing. */
    private static void single(TreeShape shape) {
        for (int place : shape.parts.keySet().toIntArray()) {
            boolean held = TreeShape.y(place) == 0;
            for (int a = -1; a <= 1 && !held; a++) for (int b = -1; b <= 1 && !held; b++) for (int c = -1; c <= 1 && !held; c++)
                held = (a != 0 || b != 0 || c != 0) && TreeShape.y(place) + b >= 0 && shape.parts.containsKey(TreeShape.pack(TreeShape.x(place) + a, TreeShape.y(place) + b, TreeShape.z(place) + c));
            if (!held) shape.parts.remove(place);
        }
    }
}
