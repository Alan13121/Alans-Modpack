package dev.alan.cultivation.garden;

import java.util.Random;

/**
 * The shape of the jianmu, the tree that reaches heaven: a bare trunk with light winding up around it, nine boughs in three tiers whose ends hang down,
 * nine roots, and a crown that opens around a deck to stand on.
 */
final class Jianmu {
    /** Nothing of it reaches further sideways than this, or higher. */
    static final int REACH = 30, TOP = 84;
    private Jianmu() {}

    /** @param foot, middle, neck how thick the trunk is at the ground, a little above it, and under the crown
     *  @param tiers where the boughs of each tier leave the trunk, how long they are, and how large the cloud at their end is
     *  @param deck how far the deck reaches, @param arms how many hold up the crown around it, and how far out */
    private record Size(int top, double foot, double middle, double neck, double[] tiers, double[] lengths, double[] clouds, int layers, double skirt, double deck, int arms, double out, int lift, double cloud, double roots, int tassel) {}

    private static final Size GREAT = new Size(33, 2.4, 1.7, 1.2, new double[] {16, 21.5, 26.5}, new double[] {9, 7.6, 6.2}, new double[] {3.7, 3.4, 3}, 3, 4.4, 2.6, 4, 4.6, 3, 2.6, 5.4, 4),
        ANCIENT = new Size(70, 4.6, 3.2, 2, new double[] {35, 47, 58}, new double[] {18.5, 16, 13}, new double[] {7.2, 6.6, 5.8}, 4, 9, 4.6, 5, 8.6, 5, 4.1, 11, 8);

    static TreeShape shape(PlantStage stage, long seed) {
        var shape = new TreeShape();
        var random = new Random(seed);
        double turn = random.nextDouble() * Math.PI * 2;
        int side = random.nextInt(4);
        random.setSeed(seed * 31 + stage.ordinal());
        switch (stage) {
            case SEED -> {}
            case SEEDLING -> shape.trunk.add(TreeShape.pack(0, 1, 0));
            case SAPLING -> sapling(shape, turn, random);
            case GREAT -> tree(shape, GREAT, turn, side, random);
            case ANCIENT -> tree(shape, ANCIENT, turn, side, random);
        }
        shape.glow(stage == PlantStage.SAPLING ? 0.1 : 0.07, random);
        return shape;
    }

    /** Where one stands on top of it, in steps up from the root; the deck is right above the root's own column. Zero for one that has no deck yet. */
    static int landing(PlantStage stage) { return stage == PlantStage.GREAT ? GREAT.top + 1 : stage == PlantStage.ANCIENT ? ANCIENT.top + 1 : 0; }

    private static void sapling(TreeShape shape, double turn, Random random) {
        for (int y = 1; y <= 8; y++) shape.trunk(0, y, 0);
        for (int i = 0; i < 6; i++) {
            double angle = turn + i * Math.PI * 2 / 3 + (i / 3) * 1.05, length = i < 3 ? 3 : 2.3;
            double x = Math.cos(angle) * length, z = Math.sin(angle) * length;
            int y = i < 3 ? 4 : 7;
            shape.branch(0, y, 0, x, y, z, 0);
            shape.cloud(x, y, z, 1.5, 2, random);
            tassels(shape, x, y, z, 1.4, 1, 2, random);
        }
        shape.cloud(0, 9, 0, 1.9, 2, random);
    }

    private static void tree(TreeShape shape, Size size, double turn, int side, Random random) {
        // The root is at the edge of the foot; further up the trunk comes back over it.
        double aside = Math.floor(size.foot);
        double ax = side == 0 ? -aside : side == 1 ? aside : 0, az = side == 2 ? -aside : side == 3 ? aside : 0;
        for (int y = 0; y <= size.top; y++) {
            double radius = thick(size, y), x = middle(size, turn, ax, y, 0), z = middle(size, turn, az, y, 1);
            int cx = (int) Math.round(x), cz = (int) Math.round(z), wide = (int) Math.ceil(radius) + 1;
            for (int a = -wide; a <= wide; a++) for (int b = -wide; b <= wide; b++) {
                double from = Math.hypot(cx + a - x, cz + b - z);
                if (from > radius && (a != 0 || b != 0)) continue;
                // Only its core has to find a way up: around it the trunk grows past whatever somebody has built there.
                if (from <= 1.2 && y < size.top - 1) shape.trunk(cx + a, y, cz + b);
                else shape.wood(cx + a, y, cz + b, TreeShape.Part.LOG_Y);
            }
        }
        roots(shape, size, ax, az, Math.atan2(az, ax), random);
        for (int tier = 0; tier < size.tiers.length; tier++) for (int i = 0; i < 3; i++)
            bough(shape, size, turn, tier, turn + (i + tier / 3.0) * Math.PI * 2 / 3 + (random.nextDouble() - 0.5) * 0.35, random);
        crown(shape, size, turn, random);
        // Light winds up around it in two strands, like the snakes of its bark.
        for (int strand = 0; strand < 2; strand++) for (double y = 3; y < size.top - 5; y += 0.25) {
            double angle = turn + strand * Math.PI + y * Math.PI * 2 / (size.top * 0.29), out = thick(size, y) + 0.7;
            shape.put((int) Math.round(middle(size, turn, ax, y, 0) + Math.cos(angle) * out), (int) y, (int) Math.round(middle(size, turn, az, y, 1) + Math.sin(angle) * out), TreeShape.Part.GLOW);
        }
    }

    private static double thick(Size size, double y) { return size.neck + (size.middle - size.neck) * (1 - y / size.top) + (size.foot - size.middle) * Math.exp(-y * 14 / size.top); }

    /** The middle of the trunk at some height: beside the root at first, then above it, with a slow sway in between. */
    private static double middle(Size size, double turn, double aside, double y, int axis) {
        double t = y / size.top, sway = Math.sin(t * Math.PI * 2) * Math.sin(t * Math.PI) * size.top * 0.024;
        return aside * (1 - TeaTree.curve(y - size.top * 0.06, size.top * 0.3)) + sway * (axis == 0 ? Math.cos(turn) : Math.sin(turn));
    }

    /** Nine of them, high where they leave the trunk; none on the side of the spirit root. */
    private static void roots(TreeShape shape, Size size, double x, double z, double back, Random random) {
        for (int i = 0; i < 9; i++) {
            double angle = back + (i / 8.0 - 0.5) * Math.PI * 1.4, end = size.roots * (0.8 + random.nextDouble() * 0.2), bend = (random.nextDouble() - 0.5) * 0.7, high = size.foot * 1.1;
            for (double out = size.foot - 0.6; out <= end; out += 0.3) {
                double t = (out - size.foot + 0.6) / (end - size.foot + 0.6), way = angle + bend * t;
                int px = (int) Math.round(x + Math.cos(way) * out), pz = (int) Math.round(z + Math.sin(way) * out);
                for (int y = 0; y <= high * (1 - t) * (1 - t); y++) shape.wood(px, y, pz, y == 0 && t > 0.5 ? Math.abs(Math.cos(way)) > Math.abs(Math.sin(way)) ? TreeShape.Part.LOG_X : TreeShape.Part.LOG_Z : TreeShape.Part.LOG_Y);
            }
        }
    }

    /** It rises, bends over, and lets its end hang; wide enough to walk on. */
    private static void bough(TreeShape shape, Size size, double turn, int tier, double angle, Random random) {
        double from = size.tiers[tier], length = size.lengths[tier], cloud = size.clouds[tier], curl = (random.nextDouble() - 0.5) * 0.5;
        double x0 = middle(size, turn, 0, from, 0), z0 = middle(size, turn, 0, from, 1);
        double px = x0, py = from, pz = z0;
        int steps = 8, off = random.nextBoolean() ? 1 : -1;
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps, way = angle + curl * t, x = x0 + Math.cos(way) * length * t, z = z0 + Math.sin(way) * length * t, y = from + length * (0.62 * t - 0.42 * t * t);
            shape.branch(px, py, pz, x, y, z, length < 10 ? i < 4 ? 1 : 0 : i < 5 ? 1.5 : 1);
            px = x;
            py = y;
            pz = z;
            if (i != 4 && i != 6) continue;
            // Smaller clouds to both sides of it.
            double aside = way + (i == 4 ? off : -off) * 1.15, out = cloud * 0.95, sx = x + Math.cos(aside) * out, sz = z + Math.sin(aside) * out;
            int sy = (int) Math.round(y) + 1;
            shape.branch(x, y, z, sx, sy, sz, 0);
            shape.cloud(sx, sy, sz, cloud * 0.62, size.layers - 1, random);
            tassels(shape, sx, sy, sz, cloud * 0.55, size.tassel / 2 + 1, size.tassel, random);
        }
        int y = (int) Math.round(py);
        shape.cloud(px, y, pz, cloud, size.layers, random);
        tassels(shape, px, y, pz, cloud * 0.92, size.tassel + 2, size.tassel, random);
    }

    /** A skirt of leaves under a round deck, and arms that rise around it, each with a cloud of its own. Nothing is above the middle. */
    private static void crown(TreeShape shape, Size size, double turn, Random random) {
        int top = size.top, wide = (int) Math.ceil(size.deck);
        for (int down = 0; down <= wide; down++) for (int a = -wide; a <= wide; a++) for (int b = -wide; b <= wide; b++) {
            double from = Math.hypot(a, b);
            if (from <= Math.max(size.neck, size.deck - down * 1.1)) shape.wood(a, top - down, b, TreeShape.Part.LOG_Y);
            // A low hedge along the rim.
            else if (down == 0 && from <= size.deck + 1) shape.leaf(a, top, b);
            if (down == 0 && from > size.deck - 0.8 && from <= size.deck + 1 && random.nextInt(5) < 3) shape.put(a, top + 1, b, random.nextInt(4) == 0 ? TreeShape.Part.GLOW : TreeShape.Part.LEAVES);
        }
        int below = top - (int) Math.round(size.skirt * 0.6);
        shape.cloud(0, below, 0, size.skirt, size.layers, random);
        tassels(shape, 0, below, 0, size.skirt * 0.95, size.tassel * 2, size.tassel, random);
        for (int i = 0; i < size.arms; i++) {
            double angle = turn + (i + 0.5) * Math.PI * 2 / size.arms, x = Math.cos(angle), z = Math.sin(angle), elbow = (size.deck + size.out) / 2;
            shape.branch(x * (size.deck - 0.5), top, z * (size.deck - 0.5), x * elbow, top + 1, z * elbow, 0);
            shape.branch(x * elbow, top + 1, z * elbow, x * size.out, top + size.lift, z * size.out, 0);
            shape.cloud(x * size.out, top + size.lift, z * size.out, size.cloud, size.layers, random);
            tassels(shape, x * size.out, top + size.lift, z * size.out, size.cloud, size.tassel / 2, size.lift, random);
        }
    }

    /** Strands that hang down from a cloud, each with a light at its end. */
    static void tassels(TreeShape shape, double x, int y, double z, double radius, int count, int longest, Random random) {
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2, out = radius * (0.45 + 0.5 * random.nextDouble());
            int px = (int) Math.round(x + Math.cos(angle) * out), pz = (int) Math.round(z + Math.sin(angle) * out), length = 1 + random.nextInt(longest);
            if (shape.parts.get(TreeShape.pack(px, y, pz)) != TreeShape.Part.LEAVES) continue;
            for (int down = 1; down < length; down++) shape.leaf(px, y - down, pz);
            if (y - length > 0) shape.put(px, y - length, pz, TreeShape.Part.GLOW);
        }
    }
}
