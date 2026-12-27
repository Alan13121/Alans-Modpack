package dev.alan.cultivation.garden;

import java.util.Random;

/** The shape of a ginseng fruit tree: a stout old trunk under a wide crown, low enough to reach what hangs from it. */
final class GinsengTree {
    /** More places than fruits, since some are always taken. */
    private static final int PLACES = 24;
    private GinsengTree() {}

    static TreeShape shape(PlantStage stage, long seed) {
        var shape = new TreeShape();
        var random = new Random(seed);
        double turn = random.nextDouble() * Math.PI * 2;
        int side = random.nextInt(4);
        random.setSeed(seed * 31 + stage.ordinal());
        switch (stage) {
            case SEED -> {}
            case SEEDLING -> shape.trunk.add(TreeShape.pack(0, 1, 0));
            case SAPLING -> {
                for (int y = 1; y <= 4; y++) shape.trunk(0, y, 0);
                for (int i = 0; i < 3; i++) {
                    double angle = turn + i * TeaTree.GOLDEN, x = Math.cos(angle) * 1.8, z = Math.sin(angle) * 1.8;
                    shape.branch(0, 3, 0, x, 4, z, 0);
                    shape.cloud(x, 4, z, 1.7, 2, random);
                }
                shape.cloud(0, 5, 0, 2, 2, random);
            }
            case GREAT -> tree(shape, turn, side, 1.5, 9, new double[] {4, 5, 6.4, 7.6}, new double[] {5, 4.8, 4.2, 3.4}, 2.9, random);
            case ANCIENT -> tree(shape, turn, side, 2.5, 17, new double[] {4.6, 5.4, 6.4, 8.6, 10.6, 12.6, 14.6}, new double[] {10.4, 10, 9.4, 8.4, 7.2, 6, 5}, 4.5, random);
        }
        shape.glow(0.08, random);
        shape.hangFruit(PLACES, random);
        return shape;
    }

    private static void tree(TreeShape shape, double turn, int side, double thick, int top, double[] heights, double[] lengths, double cloud, Random random) {
        int fx = side == 0 ? 1 : side == 1 ? -1 : 0, fz = side == 2 ? 1 : side == 3 ? -1 : 0, away = (int) thick;
        double x = -fx * away, z = -fz * away;
        for (int y = 0; y <= top; y++) {
            // Swollen at the foot, and gnarled further up.
            double radius = Math.max(0.8, thick - (y > 3 ? 0.5 : 0) - Math.max(0, y - 5) * (thick - 0.8) / top);
            int cx = (int) Math.round(x), cz = (int) Math.round(z);
            for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) {
                if (Math.hypot(a, b) > radius) continue;
                if (y <= top - 4) shape.trunk(cx + a, y, cz + b);
                else shape.wood(cx + a, y, cz + b, TreeShape.Part.LOG_Y);
            }
        }
        TeaTree.roots(shape, x, z, Math.atan2(-fz, -fx), thick > 2 ? 7 : 5, thick + 0.5, thick + (thick > 2 ? 3.6 : 2), thick > 2, random);
        for (int i = 0; i < heights.length; i++) {
            double angle = turn + i * TeaTree.GOLDEN + (random.nextDouble() - 0.5) * 0.3, level = Math.round(heights[i] + 1.4);
            double mx = x + Math.cos(angle) * lengths[i] * 0.45, mz = z + Math.sin(angle) * lengths[i] * 0.45, tx = x + Math.cos(angle) * lengths[i], tz = z + Math.sin(angle) * lengths[i];
            shape.branch(x, heights[i], z, mx, level, mz, thick > 2 && i < 5 ? 1.3 : 1);
            shape.branch(mx, level, mz, tx, level, tz, thick > 2 && i < 5 ? 1.3 : 0);
            shape.cloud(tx, (int) level, tz, cloud * (1 - 0.045 * i), 3, random);
        }
        shape.cloud(x, top, z, cloud * 1.1, 4, random);
    }
}
