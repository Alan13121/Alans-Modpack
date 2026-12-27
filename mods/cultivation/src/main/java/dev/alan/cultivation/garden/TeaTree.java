package dev.alan.cultivation.garden;

import java.util.Random;

/** The shape of an old tea tree: a leaning trunk, and leaves that lie on its branches like layers of cloud. The same number always gives the same tree. */
final class TeaTree {
    /** Leaves around a stem in the angle at which they shade each other least. */
    static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));
    private TeaTree() {}

    static TreeShape shape(PlantStage stage, long seed) {
        var shape = new TreeShape();
        // All stages of one tree lean the same way.
        var random = new Random(seed);
        double turn = random.nextDouble() * Math.PI * 2;
        int side = random.nextInt(4);
        random.setSeed(seed * 31 + stage.ordinal());
        switch (stage) {
            case SEED -> {}
            // The root's own model is two blocks high.
            case SEEDLING -> shape.trunk.add(TreeShape.pack(0, 1, 0));
            case SAPLING -> sapling(shape, turn, random);
            case GREAT -> great(shape, turn, side, random);
            case ANCIENT -> ancient(shape, turn, side, random);
        }
        shape.glow(stage == PlantStage.SAPLING ? 0.12 : 0.2, random);
        return shape;
    }

    private static void sapling(TreeShape shape, double turn, Random random) {
        double lean = 1.2;
        for (int y = 1; y <= 4; y++) shape.trunk(bend(turn, lean, y, 4, 0), y, bend(turn, lean, y, 4, 1));
        double x = Math.cos(turn) * lean, z = Math.sin(turn) * lean;
        shape.cloud(x, 5, z, 2.1, 2, random);
        for (int i = 0; i < 2; i++) {
            double angle = turn + 2 + i * GOLDEN, length = 2.8 - i * 0.2;
            int y = 2 + i;
            double fx = bend(turn, lean, y, 4, 0), fz = bend(turn, lean, y, 4, 1), tx = fx + Math.cos(angle) * length, tz = fz + Math.sin(angle) * length;
            shape.branch(fx, y, fz, tx, y, tz, 0);
            shape.cloud(tx, y, tz, 1.4, 2, random);
        }
    }

    private static void great(TreeShape shape, double turn, int side, Random random) {
        // Two by two, with the root in one corner so that it can always be reached.
        int sx = side == 0 || side == 3 ? 1 : -1, sz = side < 2 ? 1 : -1;
        double lean = 1.8;
        for (int y = 0; y <= 9; y++) {
            int bx = y < 3 ? 0 : bend(turn, lean, y - 2, 8, 0), bz = y < 3 ? 0 : bend(turn, lean, y - 2, 8, 1);
            shape.trunk(bx, y, bz);
            if (y > 6) continue;
            shape.trunk(bx + sx, y, bz);
            shape.trunk(bx, y, bz + sz);
            shape.trunk(bx + sx, y, bz + sz);
        }
        roots(shape, sx * 0.5, sz * 0.5, Math.atan2(sz, sx), 4, 1.3, 3.2, false, random);
        double x = Math.cos(turn) * lean, z = Math.sin(turn) * lean;
        shape.branch(x, 9, z, x, 10, z, 0);
        shape.cloud(x, 10, z, 3.3, 4, random);
        double[] heights = {5, 6, 7, 8.4}, lengths = {5.4, 5, 4.4, 3.6}, clouds = {3.1, 2.9, 2.7, 2.3};
        for (int i = 0; i < heights.length; i++) limb(shape, turn, lean, 8, 2, heights[i], turn + 1.2 + i * GOLDEN, lengths[i], 1, clouds[i], 3, 0, random);
    }

    private static void ancient(TreeShape shape, double turn, int side, Random random) {
        // Three by three; the root is the middle of one side.
        int fx = side == 0 ? 1 : side == 1 ? -1 : 0, fz = side == 2 ? 1 : side == 3 ? -1 : 0;
        double lean = 2.6;
        for (int y = 0; y <= 18; y++) {
            double t = Math.max(0, y - 3), ox = -fx * Math.max(0, 1 - t / 6) + curve(t, 15) * Math.cos(turn) * lean, oz = -fz * Math.max(0, 1 - t / 6) + curve(t, 15) * Math.sin(turn) * lean;
            double radius = y < 5 ? 1.5 : y < 14 ? 1.2 : 0.8;
            int cx = (int) Math.round(ox), cz = (int) Math.round(oz);
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                if (Math.hypot(a, b) > radius) continue;
                if (y <= 13) shape.trunk(cx + a, y, cz + b);
                else shape.wood(cx + a, y, cz + b, TreeShape.Part.LOG_Y);
            }
        }
        roots(shape, -fx, -fz, Math.atan2(-fz, -fx), 5, 2.2, 4.4, true, random);
        double x = Math.cos(turn) * lean, z = Math.sin(turn) * lean;
        shape.branch(x, 18, z, x, 21, z, 0);
        shape.cloud(x, 20, z, 5, 5, random);
        double[] heights = {8, 9.4, 11, 12.6, 14.4, 16, 17.6}, lengths = {10, 9.6, 8.8, 7.8, 6.8, 5.8, 5}, clouds = {4.6, 4.5, 4.3, 4.1, 3.8, 3.5, 3.2};
        for (int i = 0; i < heights.length; i++)
            limb(shape, turn, lean, 15, 3, heights[i], turn + 0.9 + i * GOLDEN, lengths[i], i < 4 ? 1.3 : 1, clouds[i], i < 5 ? 4 : 3, i < 4 ? 2.5 : 0, random);
    }

    /** A branch that climbs a little, runs out level, and carries a cloud at its end; a long one has a smaller cloud halfway, off to one side, so that the way along it stays free. */
    static void limb(TreeShape shape, double turn, double lean, double span, double straight, double height, double angle, double length, double half, double cloud, int layers, double second, Random random) {
        double at = curve(Math.max(0, height - straight), span) * lean, x = Math.cos(turn) * at, z = Math.sin(turn) * at;
        double kink = angle + (random.nextDouble() - 0.5) * 0.7, mid = length * 0.45, level = Math.round(height + 1.4);
        double mx = x + Math.cos(kink) * mid, mz = z + Math.sin(kink) * mid, tx = x + Math.cos(angle) * length, tz = z + Math.sin(angle) * length;
        shape.branch(x, height, z, mx, level, mz, half);
        shape.branch(mx, level, mz, tx, level, tz, half);
        shape.cloud(tx, (int) level, tz, cloud, layers, random);
        if (second == 0) return;
        double off = angle + (random.nextBoolean() ? 1.1 : -1.1), sx = mx + Math.cos(off) * 4.8, sz = mz + Math.sin(off) * 4.8;
        shape.branch(mx, level, mz, sx, level + 1, sz, 0);
        shape.cloud(sx, (int) level + 1, sz, second, 3, random);
    }

    /** Roots that run over the ground, none of them on the side of the spirit root. {@code back} points away from it. */
    static void roots(TreeShape shape, double x, double z, double back, int count, double from, double to, boolean high, Random random) {
        for (int i = 0; i < count; i++) {
            double angle = back + (count == 1 ? 0 : (i / (count - 1.0) - 0.5) * Math.PI * 1.15) + (random.nextDouble() - 0.5) * 0.2, end = to - random.nextDouble();
            double ax = Math.cos(angle), az = Math.sin(angle);
            shape.branch(x + ax * from, 0, z + az * from, x + ax * end, 0, z + az * end, 0);
            if (high) shape.wood((int) Math.round(x + ax * from), 1, (int) Math.round(z + az * from), TreeShape.Part.LOG_Y);
        }
    }

    /** From 0 to 1, slowly at both ends, over so many steps. */
    static double curve(double t, double span) {
        double s = Math.clamp(t / span, 0, 1);
        return s * s * (3 - 2 * s);
    }

    static int bend(double turn, double lean, double t, double span, int axis) { return (int) Math.round(curve(t, span) * lean * (axis == 0 ? Math.cos(turn) : Math.sin(turn))); }
}
