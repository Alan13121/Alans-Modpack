package dev.alan.cultivation.secret;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Where the islands of a secret realm float and which bridges join them: decided by the seed alone. A chain of beast islands climbs from
 * the entrance to the palace; everything else hangs off that chain. Island 0 is the entrance, and every island but it has one bridge to its parent.
 */
public record RealmLayout(List<Isle> isles) {
    /** Nothing is further from the middle than this, in x or z. */
    public static final int HALF = 176;
    /** The y of the ground of the entrance. */
    public static final int GROUND = 96;
    /** Highest climb of a bridge, and the least gap between two shores: half a block up per block is walked without jumping. */
    private static final int CLIMB = 4, GAP = 9;
    private static final int CLEAR = 7;

    public static RealmLayout of(long seed, Trial trial) {
        var random = new Random(seed);
        while (true) {
            var isles = attempt(random, trial);
            if (isles != null) return new RealmLayout(List.copyOf(isles));
        }
    }

    public Isle entrance() { return isles.getFirst(); }
    public Isle palace() { return only(Isle.Kind.PALACE); }
    public Isle trial() { return isles.stream().filter(i -> i.kind().trial()).findFirst().orElseThrow(); }
    private Isle only(Isle.Kind kind) { return isles.stream().filter(i -> i.kind() == kind).findFirst().orElseThrow(); }

    private static List<Isle> attempt(Random random, Trial trial) {
        int beasts = 4 + random.nextInt(3), gardens = 1 + random.nextInt(2);
        boolean cave = random.nextBoolean();
        int chain = 2 + random.nextInt(2);
        var out = new ArrayList<Isle>();
        out.add(new Isle(Isle.Kind.ENTRANCE, 0, GROUND, 0, Isle.Kind.ENTRANCE.radius, -1, 1, 0));
        double heading = 0;
        for (int i = 0; i < chain; i++) {
            heading = Math.clamp(heading + (random.nextDouble() - 0.5) * 1.6, -0.75, 0.75);
            if (!add(out, random, Isle.Kind.BEAST, out.size() - 1, heading, 0, true)) return null;
        }
        if (!add(out, random, Isle.Kind.PALACE, chain, heading * 0.5, 0, true)) return null;
        var rest = new ArrayList<Isle.Kind>();
        rest.add(Isle.Kind.of(trial));
        for (int i = chain; i < beasts; i++) rest.add(Isle.Kind.BEAST);
        for (int i = 0; i < gardens; i++) rest.add(Isle.Kind.GARDEN);
        if (cave) rest.add(Isle.Kind.CAVE);
        Collections.shuffle(rest, random);
        for (var kind : rest) {
            boolean placed = false;
            for (int tries = 0; tries < 60 && !placed; tries++) {
                int parent = random.nextInt(out.size());
                var from = out.get(parent).kind();
                if (from == Isle.Kind.BEAST || from == Isle.Kind.ENTRANCE) placed = add(out, random, kind, parent, Math.PI / 2 * (random.nextBoolean() ? 1 : -1), 1.1, false);
            }
            if (!placed) return null;
        }
        return centred(out);
    }

    /** Puts an island in this direction from its parent if there is room for it and its bridge. */
    private static boolean add(List<Isle> out, Random random, Isle.Kind kind, int parent, double heading, double spread, boolean climbs) {
        Isle from = out.get(parent);
        double angle = heading + (random.nextDouble() - 0.5) * 2 * spread;
        int radius = kind.radius + (kind == Isle.Kind.BEAST ? random.nextInt(5) - 2 : 0);
        double distance = from.radius() + radius + GAP + random.nextInt(6);
        int x = from.x() + (int) Math.round(Math.cos(angle) * distance), z = from.z() + (int) Math.round(Math.sin(angle) * distance);
        int climb = climbs ? random.nextInt(CLIMB + 1) : random.nextInt(2 * CLIMB + 1) - CLIMB;
        boolean alongX = Math.abs(x - from.x()) >= Math.abs(z - from.z());
        var isle = new Isle(kind, x, from.y() + climb, z, radius, parent, alongX ? Integer.signum(x - from.x()) : 0, alongX ? 0 : Integer.signum(z - from.z()));
        for (int i = 0; i < out.size(); i++) {
            Isle other = out.get(i);
            // The parent is just as far away as its bridge is long.
            if (i != parent && Math.hypot(other.x() - x, other.z() - z) < other.radius() + radius + CLEAR) return false;
            // The new bridge keeps off the other islands, and the new island and its bridge keep off the other bridges.
            if (i != parent && distance(other.x(), other.z(), from, isle) < other.radius() + 4) return false;
            if (other.parent() < 0) continue;
            Isle start = out.get(other.parent());
            if (distance(x, z, start, other) < radius + 4) return false;
            if (other.parent() != parent && i != parent && crosses(from, isle, start, other)) return false;
        }
        out.add(isle);
        return true;
    }

    /** From a point to the bridge between two islands. */
    private static double distance(double px, double pz, Isle a, Isle b) {
        double ax = a.hubX(), az = a.hubZ(), dx = b.hubX() - ax, dz = b.hubZ() - az;
        double t = Math.clamp(((px - ax) * dx + (pz - az) * dz) / (dx * dx + dz * dz), 0, 1);
        return Math.hypot(px - ax - t * dx, pz - az - t * dz);
    }

    private static boolean crosses(Isle a, Isle b, Isle c, Isle d) {
        for (int i = 0; i <= 20; i++) {
            double t = i / 20.0;
            if (distance(a.hubX() + (b.hubX() - a.hubX()) * t, a.hubZ() + (b.hubZ() - a.hubZ()) * t, c, d) < 6) return true;
        }
        return false;
    }

    /** Moves everything so that the middle is in the middle; null when it does not fit. */
    private static List<Isle> centred(List<Isle> isles) {
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (Isle i : isles) {
            minX = Math.min(minX, i.x() - i.radius());
            maxX = Math.max(maxX, i.x() + i.radius());
            minZ = Math.min(minZ, i.z() - i.radius());
            maxZ = Math.max(maxZ, i.z() + i.radius());
        }
        int cx = (minX + maxX) / 2, cz = (minZ + maxZ) / 2;
        // Some air is left on all sides: whoever flies around there is still inside.
        if (maxX - minX > 2 * HALF - 48 || maxZ - minZ > 2 * HALF - 48) return null;
        return isles.stream().map(i -> new Isle(i.kind(), i.x() - cx, i.y(), i.z() - cz, i.radius(), i.parent(), i.dx(), i.dz())).toList();
    }
}
