package dev.alan.atlas.map;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** The surroundings of the player as the map's own thread knows them, and which parts of them are connected with where the player is. */
public final class CaveGrid {
    /** Blocks to each side. */
    public static final int REACH = 48;
    private static final int WIDTH = 2 * REACH + 1;

    private record Place(int x, int y, int z) {}

    private final Map<Place, CaveSection> sections = new HashMap<>();
    /** By chunk, for each column the lowest block with nothing but sky above it. Missing where the sky does not matter. */
    private final Map<Long, int[]> skies = new HashMap<>();
    private final long[] seen = new long[(WIDTH * WIDTH * WIDTH + 63) / 64];
    private int[] queue = new int[1 << 14];

    public void put(int x, int y, int z, CaveSection section) { sections.put(new Place(x, y, z), section); }
    public void sky(int chunkX, int chunkZ, int @Nullable [] sky) {
        if (sky == null) skies.remove(Coords.key(chunkX, chunkZ));
        else skies.put(Coords.key(chunkX, chunkZ), sky);
    }

    /** Forgets what is more than this many sections away. */
    public void keep(int x, int y, int z, int reach) {
        sections.keySet().removeIf(p -> Math.abs(p.x - x) > reach || Math.abs(p.y - y) > reach || Math.abs(p.z - z) > reach);
        skies.keySet().removeIf(key -> Math.abs(Coords.keyX(key) - x) > reach || Math.abs(Coords.keyZ(key) - z) > reach);
    }

    /** What a flood has reached. */
    public final class Flood {
        /** By chunk, the floors one can get to, sorted. */
        public final Map<Long, int[]> floors = new HashMap<>();
        public int cells;
        private int bottom, top;

        /** What the map should say about a chunk now: what was reached, and what is known from before and still is a floor. */
        public int[] over(int chunkX, int chunkZ, int[] before) {
            int[] reached = floors.getOrDefault(Coords.key(chunkX, chunkZ), Caves.NONE);
            var kept = Arrays.stream(before).filter(floor -> {
                int y = Caves.y(floor), x = (chunkX << 4) + (Caves.column(floor) & 15), z = (chunkZ << 4) + (Caves.column(floor) >> 4);
                if (y < bottom || y >= top) return true;
                var above = section(x, y + 1, z);
                var at = section(x, y, z);
                return above == null || at == null || stands(at, CaveSection.index(x, y, z), above, CaveSection.index(x, y + 1, z));
            }).toArray();
            return Caves.merge(reached, kept);
        }
    }

    private @Nullable CaveSection section(int x, int y, int z) { return sections.get(new Place(x >> 4, y >> 4, z >> 4)); }
    /** Whether a block is the floor of the one above it: rock below air or water, or the surface of water. */
    private static boolean stands(CaveSection section, int at, CaveSection above, int over) {
        return above.open(over) && (!section.open(at) || section.fluid(at) && !above.fluid(over));
    }

    /** Everything connected with a block, no further than {@link #REACH} from it. Not out into the open: there the map shows the surface. */
    public Flood flood(int startX, int startY, int startZ) {
        var flood = new Flood();
        flood.bottom = startY - REACH;
        flood.top = startY + REACH;
        int left = startX - REACH, bottom = startY - REACH, north = startZ - REACH;
        // Looked up once, the flood asks millions of times.
        int firstX = left >> 4, firstY = bottom - 1 >> 4, firstZ = north >> 4;
        int across = (startX + REACH >> 4) - firstX + 1, high = (startY + REACH >> 4) - firstY + 1, deep = (startZ + REACH >> 4) - firstZ + 1;
        var near = new CaveSection[across * high * deep];
        var sky = new int[across * deep][];
        for (int z = 0; z < deep; z++) for (int x = 0; x < across; x++) {
            sky[z * across + x] = skies.get(Coords.key(firstX + x, firstZ + z));
            for (int y = 0; y < high; y++) near[(z * across + x) * high + y] = sections.get(new Place(firstX + x, firstY + y, firstZ + z));
        }
        Arrays.fill(seen, 0);
        var found = new HashMap<Long, int[]>();
        var counts = new HashMap<Long, Integer>();
        int head = 0, tail = 0;
        if (enter(REACH, REACH, REACH, left, bottom, north, firstX, firstY, firstZ, across, high, near, sky)) queue[tail++] = cell(REACH, REACH, REACH);
        while (head < tail) {
            int cell = queue[head++], x = cell % WIDTH, z = cell / WIDTH % WIDTH, y = cell / WIDTH / WIDTH;
            int wx = left + x, wy = bottom + y, wz = north + z;
            int column = ((wz >> 4) - firstZ) * across + (wx >> 4) - firstX;
            var here = near[column * high + (wy >> 4) - firstY];
            var under = near[column * high + (wy - 1 >> 4) - firstY];
            int below = CaveSection.index(wx, wy - 1, wz);
            int over = CaveSection.index(wx, wy, wz);
            if (under != null && stands(under, below, here, over)) {
                long key = Coords.key(wx >> 4, wz >> 4);
                int[] list = found.computeIfAbsent(key, k -> new int[64]);
                int count = counts.merge(key, 1, Integer::sum);
                if (count > list.length) found.put(key, list = Arrays.copyOf(list, list.length * 2));
                list[count - 1] = Caves.floor((wz & 15) << 4 | wx & 15, wy - 1, here.fluid(over) ? Column.DROWNED : under.look(below));
            }
            if (tail + 6 > queue.length) queue = Arrays.copyOf(queue, queue.length * 2);
            if (x > 0 && enter(x - 1, y, z, left, bottom, north, firstX, firstY, firstZ, across, high, near, sky)) queue[tail++] = cell - 1;
            if (x < WIDTH - 1 && enter(x + 1, y, z, left, bottom, north, firstX, firstY, firstZ, across, high, near, sky)) queue[tail++] = cell + 1;
            if (z > 0 && enter(x, y, z - 1, left, bottom, north, firstX, firstY, firstZ, across, high, near, sky)) queue[tail++] = cell - WIDTH;
            if (z < WIDTH - 1 && enter(x, y, z + 1, left, bottom, north, firstX, firstY, firstZ, across, high, near, sky)) queue[tail++] = cell + WIDTH;
            if (y > 0 && enter(x, y - 1, z, left, bottom, north, firstX, firstY, firstZ, across, high, near, sky)) queue[tail++] = cell - WIDTH * WIDTH;
            if (y < WIDTH - 1 && enter(x, y + 1, z, left, bottom, north, firstX, firstY, firstZ, across, high, near, sky)) queue[tail++] = cell + WIDTH * WIDTH;
        }
        flood.cells = tail;
        found.forEach((key, list) -> {
            int[] floors = Arrays.copyOf(list, counts.get(key));
            Arrays.sort(floors);
            flood.floors.put(key, floors);
        });
        return flood;
    }

    private static int cell(int x, int y, int z) { return (y * WIDTH + z) * WIDTH + x; }

    /** Marks a block as seen. Whether it is new and can be gone through. */
    private boolean enter(int x, int y, int z, int left, int bottom, int north, int firstX, int firstY, int firstZ, int across, int high, CaveSection[] near, int[][] sky) {
        int cell = cell(x, y, z);
        if ((seen[cell >> 6] >>> cell & 1) != 0) return false;
        seen[cell >> 6] |= 1L << cell;
        int wx = left + x, wy = bottom + y, wz = north + z, column = ((wz >> 4) - firstZ) * across + (wx >> 4) - firstX;
        var section = near[column * high + (wy >> 4) - firstY];
        if (section == null || !section.open(CaveSection.index(wx, wy, wz))) return false;
        return sky[column] == null || wy < sky[column][(wz & 15) << 4 | wx & 15];
    }
}
