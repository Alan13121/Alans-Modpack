package dev.alan.cultivation.garden;

import java.util.Random;

/** The shape of a sword bamboo: a grove of straight stalks, the tallest in the middle, with blades for leaves. */
final class SwordBamboo {
    private SwordBamboo() {}

    static TreeShape shape(PlantStage stage, long seed) {
        var shape = new TreeShape();
        // The same stalks through all stages, so that the grove spreads instead of starting again.
        var random = new Random(seed);
        double turn = random.nextDouble() * Math.PI * 2;
        switch (stage) {
            case SEED -> {}
            case SEEDLING -> shape.trunk.add(TreeShape.pack(0, 1, 0));
            case SAPLING -> grove(shape, turn, 6, 6, 1.35, random);
            case GREAT -> grove(shape, turn, 13, 14, 1.3, random);
            case ANCIENT -> grove(shape, turn, 26, 24, 1.28, random);
        }
        random.setSeed(seed * 31 + stage.ordinal());
        shape.glow(0.18, random);
        return shape;
    }

    private static void grove(TreeShape shape, double turn, int count, int tall, double spread, Random random) {
        var stalks = new java.util.HashSet<Integer>();
        for (int i = 0; i < count; i++) {
            double out = i == 0 ? 0 : 0.9 + Math.sqrt(i) * spread, angle = turn + i * TeaTree.GOLDEN;
            int x = (int) Math.round(Math.cos(angle) * out), z = (int) Math.round(Math.sin(angle) * out);
            double share = random.nextDouble(), way = random.nextDouble() * Math.PI * 2;
            // Never two side by side: there has to be room between them, and a way to the root.
            boolean close = i > 0 && Math.abs(x) + Math.abs(z) < 2;
            for (int[] step : new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) close |= stalks.contains(TreeShape.pack(x + step[0], 0, z + step[1]));
            if (close) continue;
            stalks.add(TreeShape.pack(x, 0, z));
            int height = Math.max(3, (int) Math.round(tall * (1 - 0.45 * i / count) * (i == 0 ? 0.96 : 0.82 + 0.16 * share)));
            for (int y = 0; y < height; y++) if (i == 0) shape.trunk(x, y, z); else shape.wood(x, y, z, TreeShape.Part.LOG_Y);
            blades(shape, x, z, height, way);
        }
    }

    /** Tufts around the upper half, each a little further round than the one below, and a plume that bends over. */
    private static void blades(TreeShape shape, int x, int z, int height, double way) {
        for (int y = Math.max(2, (int) (height * 0.42)); y < height; y += 2) {
            double angle = way + y * 1.9;
            for (int i = 0; i < 2; i++) {
                int dx = (int) Math.round(Math.cos(angle + i * Math.PI)), dz = (int) Math.round(Math.sin(angle + i * Math.PI));
                shape.leaf(x + dx, y, z + dz);
                if (i == 0 && y > height * 0.6) shape.leaf(x + 2 * dx, y, z + 2 * dz);
            }
        }
        shape.leaf(x, height, z);
        if (height > 5) shape.leaf(x, height + 1, z);
        int dx = (int) Math.round(Math.cos(way)), dz = (int) Math.round(Math.sin(way));
        shape.leaf(x + dx, height, z + dz);
        shape.leaf(x - dx, height - 1, z - dz);
        shape.leaf(x + dz, height - 1, z + dx);
    }
}
