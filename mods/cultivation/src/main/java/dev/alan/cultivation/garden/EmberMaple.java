package dev.alan.cultivation.garden;

import java.util.Random;

/** The shape of a red cloud maple: a straight trunk that forks upwards into one great round crown. */
final class EmberMaple {
    private EmberMaple() {}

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
                for (int y = 1; y <= 3; y++) shape.trunk(0, y, 0);
                shape.wood(0, 4, 0, TreeShape.Part.LOG_Y);
                shape.cloud(0, 3, 0, 2.5, 4, random);
            }
            case GREAT -> tree(shape, turn, side, 1.2, 5, 9, 4, 3.4, 3.2, 4, random);
            case ANCIENT -> tree(shape, turn, side, 1.6, 8, 16, 7, 5.6, 4.8, 6, random);
        }
        shape.glow(stage == PlantStage.SAPLING ? 0.1 : 0.16, random);
        return shape;
    }

    /** @param fork where the first branch leaves the trunk, @param top where the trunk ends */
    private static void tree(TreeShape shape, double turn, int side, double thick, int fork, int top, int limbs, double reach, double cloud, int layers, Random random) {
        int fx = side == 0 ? 1 : side == 1 ? -1 : 0, fz = side == 2 ? 1 : side == 3 ? -1 : 0;
        for (int y = 0; y <= top; y++) {
            double radius = y <= fork ? thick : Math.max(0.5, thick - 0.5);
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
                if (Math.hypot(a, b) > radius) continue;
                if (y <= fork + 1) shape.trunk(a - fx, y, b - fz);
                else shape.wood(a - fx, y, b - fz, TreeShape.Part.LOG_Y);
            }
        }
        TeaTree.roots(shape, -fx, -fz, Math.atan2(-fz, -fx), 4, thick + 0.6, thick + 2.2, thick > 1.5, random);
        for (int i = 0; i < limbs; i++) {
            double angle = turn + i * TeaTree.GOLDEN, up = fork + (top - fork - 2) * i / (double) limbs, out = reach * (1.15 - 0.3 * i / limbs);
            double x = -fx + Math.cos(angle) * out, z = -fz + Math.sin(angle) * out;
            int high = (int) Math.round(up + out * 0.7);
            shape.branch(-fx, up, -fz, x, high, z, i < 3 && thick > 1.5 ? 1 : 0);
            shape.cloud(x, high, z, cloud, layers, random);
        }
        shape.cloud(-fx, top - 1, -fz, cloud * 1.12, layers + 1, random);
    }
}
