package dev.alan.cultivation.garden;

import java.util.Random;

/** The shape of a moon lotus, which floats: leaves on the water, some of them raised like steps, and one great flower that opens at night. */
final class MoonLotus {
    private MoonLotus() {}

    static TreeShape shape(PlantStage stage, long seed, boolean open) {
        var shape = new TreeShape();
        var random = new Random(seed);
        double turn = random.nextDouble() * Math.PI * 2;
        random.setSeed(seed * 31 + stage.ordinal());
        switch (stage) {
            case SEED -> {}
            case SEEDLING -> shape.trunk.add(TreeShape.pack(0, 1, 0));
            case SAPLING -> {
                stalk(shape, 3, false);
                pads(shape, turn, 4, 2.6, 0.5, 1.5, 0, 0, random);
                flower(shape, 4, 2.6, turn, open);
            }
            case GREAT -> {
                stalk(shape, 7, false);
                pads(shape, turn, 7, 3.4, 0.55, 2.2, 2, 2.4, random);
                flower(shape, 8, 4.4, turn, open);
            }
            case ANCIENT -> {
                stalk(shape, 13, true);
                pads(shape, turn, 13, 4, 0.72, 2.9, 5, 2.6, random);
                flower(shape, 14, 7.6, turn, open);
            }
        }
        return shape;
    }

    private static void stalk(TreeShape shape, int height, boolean thick) {
        for (int y = 1; y <= height; y++) {
            shape.trunk(0, y, 0);
            // The root stays free on all sides.
            if (thick && y > 1) for (int[] side : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) shape.wood(side[0], y, side[1], TreeShape.Part.LOG_Y);
        }
    }

    /** Round leaves with a notch, in a spiral that widens; the first few stand on stems, one step above the other. */
    private static void pads(TreeShape shape, double turn, int count, double from, double widen, double radius, int raised, double step, Random random) {
        for (int i = 0; i < count; i++) {
            double angle = turn + i * TeaTree.GOLDEN, out = from + widen * i, size = radius * (0.75 + 0.35 * random.nextDouble());
            int x = (int) Math.round(Math.cos(angle) * out), z = (int) Math.round(Math.sin(angle) * out);
            int y = i < raised ? (int) Math.round(1 + i * step) : 0;
            if (y > 0) {
                // Steps go round the stalk, close enough to jump from one to the next.
                angle = turn + i * 1.15;
                x = (int) Math.round(Math.cos(angle) * (from + 0.4));
                z = (int) Math.round(Math.sin(angle) * (from + 0.4));
                size = radius * 0.72;
                for (int up = 0; up < y; up++) shape.wood(x, up, z, TreeShape.Part.LOG_Y);
            }
            int wide = (int) Math.ceil(size);
            double notch = angle;
            for (int a = -wide; a <= wide; a++) for (int b = -wide; b <= wide; b++) {
                double d = Math.hypot(a, b), off = Math.abs(Math.IEEEremainder(Math.atan2(b, a) - notch, Math.PI * 2));
                if (d > size + 0.2 || d > 0.9 && off < 0.42 && y == 0) continue;
                // The root has to be reachable.
                if (y == 0 && Math.abs(x + a) + Math.abs(z + b) < 2) continue;
                shape.put(x + a, y, z + b, TreeShape.Part.LEAVES);
            }
        }
    }

    private static void flower(TreeShape shape, int base, double radius, double turn, boolean open) {
        if (open) {
            bowl(shape, base, radius, radius * 0.5, 8, turn);
            bowl(shape, base, radius * 0.68, radius * 0.85, 7, turn + 0.4);
            if (radius > 4) bowl(shape, base, radius * 0.42, radius * 0.95, 5, turn + 0.9);
            // The heart of the flower.
            double heart = Math.max(0.6, radius * 0.2);
            int wide = (int) Math.ceil(heart);
            for (int y = 0; y <= Math.max(1, (int) (radius * 0.3)); y++) for (int a = -wide; a <= wide; a++) for (int b = -wide; b <= wide; b++)
                if (Math.hypot(a, b) <= heart) shape.parts.put(TreeShape.pack(a, base + y, b), TreeShape.Part.GLOW);
            return;
        }
        // A pointed bud, hollow inside.
        int height = (int) Math.round(radius * (radius < 3 ? 1.6 : 1.3));
        // A small one is plump, or there would be nothing round about it.
        double full = radius < 3 ? 0.62 : 0.46;
        for (int y = 0; y <= height; y++) {
            double t = y / (double) height, wide = radius * full * Math.pow(Math.sin(Math.PI * Math.pow(0.06 + 0.94 * t, 0.62)), 0.85);
            int reach = (int) Math.ceil(wide + 1);
            for (int a = -reach; a <= reach; a++) for (int b = -reach; b <= reach; b++) {
                double angle = Math.atan2(b, a), d = Math.hypot(a, b), edge = wide * (1 + 0.1 * Math.cos(5 * (angle - turn) + t * 2.4));
                if (d <= Math.max(0.5, edge) && (d > edge - 1.5 || y == 0)) shape.put(a, base + y, b, TreeShape.Part.PETAL);
            }
        }
        shape.parts.put(TreeShape.pack(0, base + height + 1, 0), TreeShape.Part.GLOW);
    }

    /** A ring of petals that rise towards their tips. */
    private static void bowl(TreeShape shape, int base, double radius, double rise, int petals, double turn) {
        int wide = (int) Math.ceil(radius);
        for (int a = -wide; a <= wide; a++) for (int b = -wide; b <= wide; b++) {
            double d = Math.hypot(a, b), angle = Math.atan2(b, a), edge = radius * (0.62 + 0.38 * Math.pow(Math.abs(Math.cos(petals * (angle - turn) / 2)), 0.7));
            if (d > edge) continue;
            int low = height(base, rise, Math.max(0, d - 1) / radius), high = height(base, rise, d / radius);
            // Steep parts have no gaps.
            for (int y = Math.min(low + 1, high); y <= high; y++) shape.put(a, y, b, TreeShape.Part.PETAL);
        }
    }

    private static int height(int base, double rise, double t) { return base + (int) Math.round(rise * Math.pow(t, 1.7)); }
}
