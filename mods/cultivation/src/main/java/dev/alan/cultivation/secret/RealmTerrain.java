package dev.alan.cultivation.secret;

import dev.alan.cultivation.spell.Element;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;

/**
 * Every block of a secret realm and the places where things happen, worked out from the layout without touching a world.
 * Coordinates are relative to the middle of the plot; y is that of the world.
 */
public final class RealmTerrain {
    /** Half the inner width of the gallery, and how high its roof is above the floor. */
    public static final int GALLERY_WIDTH = 3, GALLERY_ROOF = 4;
    /** The ring of the thunder pool. */
    public static final int POOL = 8;
    /** The floor of the palace on which the king fights. */
    public static final int ARENA = 18;
    /** How far the place where one arrives is from the gate that leads back out. */
    private static final int GATE_BACK = 6;

    /** A beast waits here. */
    public record Lair(BlockPos at, int isle) {}

    private final Long2ObjectOpenHashMap<Matter> grid = new Long2ObjectOpenHashMap<>(1 << 17);
    /** Columns no scenery may stand in. */
    private final LongOpenHashSet kept = new LongOpenHashSet();
    private final RealmLayout layout;
    private final Element element;
    private final Random random;

    public final List<BlockPos> chests = new ArrayList<>(), herbs = new ArrayList<>(), swords = new ArrayList<>();
    public final List<Lair> lairs = new ArrayList<>();
    /** The chest of the cave, or null when there is no cave. */
    public BlockPos slip;
    /** Where one arrives, the foot of the gate behind that place, where the king waits, the trial's stele and where its reward appears. */
    public BlockPos arrival, gate, throne, stele, reward;

    private RealmTerrain(RealmLayout layout, Element element, long seed) {
        this.layout = layout;
        this.element = element;
        this.random = new Random(seed ^ 0x5EC2E7L);
    }

    public static RealmTerrain of(RealmLayout layout, Element element, long seed) {
        var terrain = new RealmTerrain(layout, element, seed);
        for (Isle isle : layout.isles()) terrain.ground(isle);
        for (Isle isle : layout.isles()) if (isle.parent() >= 0) terrain.way(layout.isles().get(isle.parent()), isle);
        for (int i = 0; i < layout.isles().size(); i++) terrain.furnish(layout.isles().get(i), i);
        for (Isle isle : layout.isles()) terrain.scenery(isle);
        return terrain;
    }

    public Long2ObjectOpenHashMap<Matter> grid() { return grid; }
    public Matter at(int x, int y, int z) { return grid.get(BlockPos.asLong(x, y, z)); }

    private void put(int x, int y, int z, Matter matter) { grid.put(BlockPos.asLong(x, y, z), matter); }
    private void soft(int x, int y, int z, Matter matter) { grid.putIfAbsent(BlockPos.asLong(x, y, z), matter); }
    private void dig(int x, int y, int z) { grid.remove(BlockPos.asLong(x, y, z)); }
    private static long column(int x, int z) { return BlockPos.asLong(x, 0, z); }

    private void keep(int x, int z, double radius) {
        int r = (int) Math.ceil(radius);
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) if (dx * dx + dz * dz <= radius * radius) kept.add(column(x + dx, z + dz));
    }

    /** Where one arrives: known without working out the rest. */
    static BlockPos arrival(Isle entrance) { return new BlockPos(entrance.ax(-2, 0), entrance.y() + 1, entrance.az(-2, 0)); }

    // --- the islands

    /** A flat top with a ragged shore, and a cone of rock below. */
    private void ground(Isle isle) {
        int r = isle.radius(), waves = 3 + random.nextInt(3);
        double turn = random.nextDouble() * Math.PI * 2, turn2 = random.nextDouble() * Math.PI * 2, rough = isle.kind() == Isle.Kind.PALACE ? 0.04 : 0.1;
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            double angle = Math.atan2(dz, dx), shore = r * (1 - rough + rough * (0.6 * Math.sin(angle * waves + turn) + 0.4 * Math.sin(angle * (waves + 4) + turn2)));
            double d = Math.sqrt(dx * dx + dz * dz) / shore;
            if (d > 1) continue;
            int x = isle.x() + dx, z = isle.z() + dz;
            int depth = 2 + (int) ((1 - d * d) * r * 0.6) + noise(x, z) % 3;
            put(x, isle.y(), z, Matter.GROUND);
            for (int down = 1; down < depth; down++) put(x, isle.y() - down, z, down < 3 ? Matter.SOIL : noise(x * 31 + down, z) % 23 == 0 ? Matter.GLOW : Matter.ROCK);
        }
    }

    static int noise(int x, int z) {
        int h = x * 0x1F1F1F1F ^ z * 0x5F356495;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        return (h ^ h >>> 13) & 0x7FFFFFFF;
    }

    /** The paved way from one island's middle to the next one's, with a stone bridge in between. */
    private void way(Isle from, Isle to) {
        double ax = from.hubX(), az = from.hubZ(), dx = to.hubX() - ax, dz = to.hubZ() - az, length = Math.hypot(dx, dz);
        // The bridge begins and ends a little inside the shore.
        double start = 0, end = length;
        while (from.covers(ax + dx * start / length, az + dz * start / length, -from.radius() * 0.24)) start += 0.25;
        while (to.covers(ax + dx * end / length, az + dz * end / length, -to.radius() * 0.24)) end -= 0.25;
        // The gallery's door is outside that circle.
        end = Math.min(end, length - 2);
        int reach = 4;
        for (int x = (int) Math.floor(Math.min(ax, to.hubX())) - reach; x <= Math.max(ax, to.hubX()) + reach; x++)
            for (int z = (int) Math.floor(Math.min(az, to.hubZ())) - reach; z <= Math.max(az, to.hubZ()) + reach; z++) {
                double along = ((x - ax) * dx + (z - az) * dz) / length, off = Math.abs((x - ax) * dz - (z - az) * dx) / length;
                if (along < -1.5 || along > length + 1.5 || off > 3.2) continue;
                kept.add(column(x, z));
                if (off > 2.4) continue;
                boolean edge = off > 1.5;
                if (along < start || along > end) {
                    int y = along < start ? from.y() : to.y();
                    if (!edge && at(x, y, z) == Matter.GROUND) put(x, y, z, Matter.PATH);
                    continue;
                }
                int halves = (int) Math.round(2 * (from.y() + (to.y() - from.y()) * (along - start) / (end - start)));
                int y = Math.floorDiv(halves, 2);
                boolean half = (halves & 1) != 0;
                for (int up = 1; up <= 4; up++) dig(x, y + up, z);
                put(x, y, z, Matter.BRIDGE);
                // Thicker towards the shores, like an arch.
                int arch = (int) (3.5 * Math.pow(Math.abs(2 * (along - start) / (end - start) - 1), 2));
                for (int down = 1; down <= arch; down++) soft(x, y - down, z, Matter.BRIDGE);
                if (!edge) {
                    if (half) put(x, y + 1, z, Matter.BRIDGE_SLAB);
                } else if (!from.covers(x, z, 0.5) && !to.covers(x, z, 0.5)) {
                    if (half) put(x, y + 1, z, Matter.BRIDGE);
                    put(x, y + (half ? 2 : 1), z, Matter.RAIL);
                    if ((int) Math.floor(along) % 7 == 3 && off < 2.1) put(x, y + (half ? 3 : 2), z, Matter.LANTERN);
                }
            }
    }

    // --- what is on them

    private void furnish(Isle isle, int index) {
        keep(isle.hubX(), isle.hubZ(), 4);
        switch (isle.kind()) {
            case ENTRANCE -> {
                arrival = arrival(isle);
                gate = new BlockPos(isle.ax(-GATE_BACK, 0), isle.y() + 1, isle.az(-GATE_BACK, 0));
                for (int right = -5; right <= 5; right++) for (int ahead = -2; ahead <= 3; ahead++) {
                    int x = isle.ax(-GATE_BACK + ahead, right), z = isle.az(-GATE_BACK + ahead, right);
                    kept.add(column(x, z));
                    // The gate stands on solid ground, however the shore runs.
                    if (ahead >= -1) for (int down = 0; down < 3; down++) soft(x, isle.y() - down, z, Matter.ROCK);
                }
                for (int right = -1; right <= 1; right++) for (int ahead = -4; ahead <= 0; ahead++) put(isle.ax(ahead, right), isle.y(), isle.az(ahead, right), Matter.PATH);
            }
            case BEAST -> {
                int count = 2 + random.nextInt(3);
                for (int i = 0; i < count; i++) lair(isle, index);
                BlockPos chest = spot(isle, 0.75, 1);
                if (chest != null) chests.add(chest);
            }
            case GARDEN -> garden(isle, index);
            case GALLERY -> gallery(isle);
            case THUNDER -> {
                for (int dx = -POOL - 1; dx <= POOL + 1; dx++) for (int dz = -POOL - 1; dz <= POOL + 1; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > POOL + 1) continue;
                    kept.add(column(isle.x() + dx, isle.z() + dz));
                    put(isle.x() + dx, isle.y(), isle.z() + dz, d > POOL - 0.2 ? Matter.CARVED : d > 4 && d < 5 ? Matter.PATH : Matter.BRICK);
                }
                stele = new BlockPos(isle.ax(POOL + 3, 0), isle.y() + 1, isle.az(POOL + 3, 0));
                reward = new BlockPos(isle.ax(POOL + 3, 2), isle.y() + 1, isle.az(POOL + 3, 2));
                keep(stele.getX(), stele.getZ(), 3.5);
                for (int side : new int[] {-1, 1}) for (int up = 1; up <= 5; up++) for (int ahead : new int[] {-6, 6})
                    if (at(isle.ax(ahead, side * 10), isle.y(), isle.az(ahead, side * 10)) != null) put(isle.ax(ahead, side * 10), isle.y() + up, isle.az(ahead, side * 10), up == 5 ? Matter.LANTERN : Matter.PILLAR);
            }
            case STELE -> {
                for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if (dx * dx + dz * dz <= 11) put(isle.x() + dx, isle.y(), isle.z() + dz, dx * dx + dz * dz > 6 ? Matter.CARVED : Matter.BRICK);
                stele = new BlockPos(isle.x(), isle.y() + 1, isle.z());
                reward = new BlockPos(isle.ax(2, 0), isle.y() + 1, isle.az(2, 0));
                // Room to fight, and for the beasts to come from all sides.
                keep(isle.x(), isle.z(), 12);
            }
            case CAVE -> cave(isle);
            case PALACE -> palace(isle);
        }
    }

    /** A free place on the ground this far out at most, kept free from now on; null when there is none. */
    private BlockPos spot(Isle isle, double out, int room) {
        for (int tries = 0; tries < 80; tries++) {
            double angle = random.nextDouble() * Math.PI * 2, d = isle.radius() * out * Math.sqrt(0.15 + 0.85 * random.nextDouble());
            int x = isle.x() + (int) Math.round(Math.cos(angle) * d), z = isle.z() + (int) Math.round(Math.sin(angle) * d);
            if (!free(isle, x, z, room)) continue;
            keep(x, z, room + 0.5);
            return new BlockPos(x, isle.y() + 1, z);
        }
        return null;
    }

    private void lair(Isle isle, int index) {
        BlockPos at = spot(isle, 0.7, 2);
        // Next to the way there is always room.
        lairs.add(new Lair(at == null ? new BlockPos(isle.x() + random.nextInt(5) - 2, isle.y() + 1, isle.z() + random.nextInt(5) - 2) : at, index));
    }

    /** Plain ground, not kept, in this square around a column. */
    private boolean free(Isle isle, int x, int z, int room) {
        for (int dx = -room; dx <= room; dx++) for (int dz = -room; dz <= room; dz++)
            if (kept.contains(column(x + dx, z + dz)) || at(x + dx, isle.y(), z + dz) != Matter.GROUND || at(x + dx, isle.y() + 1, z + dz) != null) return false;
        return true;
    }

    private void garden(Isle isle, int index) {
        for (int bed = 0; bed < 4; bed++) {
            BlockPos at = spot(isle, 0.75, 2);
            if (at == null) continue;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                int x = at.getX() + dx, z = at.getZ() + dz;
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) put(x, isle.y(), z, Matter.PATH);
                else {
                    put(x, isle.y(), z, Matter.HERB_SOIL);
                    if (random.nextInt(3) > 0) herbs.add(new BlockPos(x, isle.y() + 1, z));
                }
            }
        }
        lair(isle, index);
    }

    private void gallery(Isle isle) {
        int half = Isle.GALLERY_HALF, wide = GALLERY_WIDTH + 1;
        for (int ahead = -half - 5; ahead <= half + 5; ahead++) for (int right = -wide - 1; right <= wide + 1; right++) {
            int x = isle.ax(ahead, right), z = isle.az(ahead, right);
            kept.add(column(x, z));
            boolean inside = Math.abs(ahead) <= half;
            if (Math.abs(right) <= wide) {
                // The far door may reach over the shore.
                for (int down = 0; down < 3; down++) soft(x, isle.y() - down, z, Matter.ROCK);
                put(x, isle.y(), z, inside ? Math.floorMod(ahead, 4) == 0 ? Matter.CARVED : Matter.BRICK : Matter.PATH);
            }
            if (!inside) continue;
            if (Math.abs(right) == wide) for (int up = 1; up <= GALLERY_ROOF; up++)
                put(x, isle.y() + up, z, Math.floorMod(ahead, 4) == 2 ? Matter.PILLAR : up == 1 || up == GALLERY_ROOF ? Matter.BRICK : Matter.GLASS);
            if (Math.abs(right) <= wide) put(x, isle.y() + GALLERY_ROOF, z, right == 0 && Math.floorMod(ahead, 4) == 0 ? Matter.GLOW : Math.abs(right) == wide ? Matter.BRICK : Matter.GLASS);
        }
        stele = new BlockPos(isle.ax(-half - 3, 2), isle.y() + 1, isle.az(-half - 3, 2));
        reward = new BlockPos(isle.ax(half + 3, 0), isle.y() + 1, isle.az(half + 3, 0));
    }

    /** A domed hut with its door towards the bridge. */
    private void cave(Isle isle) {
        int r = 4, middle = 5;
        for (int ahead = -r - 1; ahead <= r + 1; ahead++) for (int right = -r - 1; right <= r + 1; right++) {
            int x = isle.ax(middle + ahead, right), z = isle.az(middle + ahead, right);
            kept.add(column(x, z));
            double flat = Math.sqrt(ahead * ahead + right * right);
            if (flat > r + 0.4) continue;
            for (int down = 0; down < 2; down++) soft(x, isle.y() - down, z, Matter.ROCK);
            put(x, isle.y(), z, Matter.BRICK);
            for (int up = 1; up <= r + 1; up++) {
                double d = Math.sqrt(flat * flat + (up - 1) * (up - 1));
                if (d > r + 0.4 || d <= r - 0.7) continue;
                if (ahead < 0 && Math.abs(right) <= 1 && up <= 3) continue;
                put(x, isle.y() + up, z, noise(x + up, z - up) % 4 == 0 ? Matter.CARVED : Matter.BRICK);
            }
        }
        slip = new BlockPos(isle.ax(middle + 2, 0), isle.y() + 1, isle.az(middle + 2, 0));
        for (int side : new int[] {-2, 2}) put(isle.ax(middle + 1, side), isle.y() + 1, isle.az(middle + 1, side), Matter.LANTERN);
    }

    private void palace(Isle isle) {
        for (int dx = -ARENA; dx <= ARENA; dx++) for (int dz = -ARENA; dz <= ARENA; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > ARENA + 0.3) continue;
            boolean mark = d > ARENA - 0.8 || d > 9.5 && d < 10.5 || d < 2.5 || d < 10 && (dx == 0 || dz == 0);
            put(isle.x() + dx, isle.y(), isle.z() + dz, mark ? Matter.CARVED : Matter.BRICK);
        }
        keep(isle.x(), isle.z(), ARENA + 1);
        for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2 * (i + 0.5) / 12;
            int x = isle.x() + (int) Math.round(Math.cos(angle) * 20), z = isle.z() + (int) Math.round(Math.sin(angle) * 20);
            boolean taken = false;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) taken |= kept.contains(column(x + dx, z + dz)) && at(x + dx, isle.y(), z + dz) != Matter.BRICK && Math.hypot(x + dx - isle.x(), z + dz - isle.z()) > ARENA + 1;
            if (taken) continue;
            // Some have broken off.
            int height = random.nextInt(4) == 0 ? 3 + random.nextInt(3) : 9;
            for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
                soft(x + dx, isle.y(), z + dz, Matter.ROCK);
                for (int up = 1; up <= height; up++) put(x + dx, isle.y() + up, z + dz, up == 1 || up == height ? Matter.CARVED : Matter.PILLAR);
                if (height == 9 && dx == 0 && dz == 0) put(x, isle.y() + 10, z, Matter.LANTERN);
            }
            keep(x, z, 2);
        }
        throne = new BlockPos(isle.x(), isle.y() + 1, isle.z());
    }

    // --- scenery

    private void scenery(Isle isle) {
        int area = isle.radius() * isle.radius();
        int falls = element == Element.WATER || element == Element.FIRE ? 1 + area / 250 : 0;
        for (int i = 0; i < falls; i++) fall(isle, element == Element.WATER ? Matter.WATER : Matter.LAVA);
        int big = switch (element) {
            case METAL -> area / 32;
            case WOOD -> area / 60;
            case WATER, FIRE -> area / 36;
            case EARTH -> area / 45;
        };
        if (element == Element.FIRE && isle.kind() == Isle.Kind.BEAST) river(isle);
        if (element == Element.WATER && isle.kind() == Isle.Kind.BEAST) pool(isle);
        for (int i = 0; i < big; i++) {
            int room = switch (element) {
                case EARTH -> 2;
                case WOOD, WATER -> 1;
                default -> 0;
            };
            BlockPos at = outlying(isle, room);
            if (at == null) break;
            switch (element) {
                case METAL -> sword(at);
                case WOOD -> tree(at);
                case WATER -> spike(at);
                case FIRE -> basalt(at);
                case EARTH -> stack(at);
            }
        }
        for (int i = 0; i < area / 8; i++) {
            BlockPos at = outlying(isle, 0);
            if (at == null) break;
            if (element == Element.METAL && i % 5 == 0) swords.add(at);
            else put(at.getX(), at.getY(), at.getZ(), Matter.PLANT);
        }
    }

    /** Like {@link #spot}, but right out to the shore. */
    private BlockPos outlying(Isle isle, int room) { return spot(isle, 0.93, room); }

    /** Half of a sword that fell from the sky long ago: the blade in the ground, the hilt up, unless it is broken. */
    private void sword(BlockPos at) {
        int height = 4 + random.nextInt(8);
        boolean broken = random.nextInt(3) == 0, alongX = random.nextBoolean();
        int x = at.getX(), y = at.getY(), z = at.getZ();
        for (int up = -1; up < (broken ? height / 2 : height); up++) put(x, y + up, z, Matter.BLADE);
        if (broken) return;
        int wide = height > 8 ? 2 : 1;
        for (int side = -wide; side <= wide; side++) soft(x + (alongX ? side : 0), y + height, z + (alongX ? 0 : side), alongX ? Matter.GUARD_X : Matter.GUARD_Z);
        put(x, y + height, z, Matter.CARVED);
        for (int up = 1; up <= 1 + wide; up++) put(x, y + height + up, z, Matter.HILT);
    }

    /** A thick trunk under a wide crown with glowing vines. */
    private void tree(BlockPos at) {
        int height = 9 + random.nextInt(7), crown = 4 + random.nextInt(2);
        int x = at.getX(), y = at.getY(), z = at.getZ();
        for (int dx = -crown; dx <= crown; dx++) for (int dz = -crown; dz <= crown; dz++) for (int dy = -2; dy <= 3; dy++) {
            double d = (dx * dx + dz * dz) / (double) (crown * crown) + dy * dy / 10.0;
            if (d > 1 || d > 0.75 && noise(x + dx * 7 + dy, z + dz) % 3 == 0) continue;
            soft(x + dx, y + height + dy, z + dz, Matter.LEAVES);
            if (at(x + dx, y + height + dy - 1, z + dz) != null || noise(x + dx, z + dz) % 7 != 0) continue;
            int length = 2 + noise(z + dz, x + dx) % 4;
            for (int down = 1; down <= length; down++) {
                if (at(x + dx, y + height + dy - down, z + dz) != null) break;
                put(x + dx, y + height + dy - down, z + dz, down == length ? Matter.VINE_TIP : Matter.VINE);
            }
        }
        for (int up = 0; up <= height; up++) for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) put(x + dx, y + up, z + dz, Matter.LOG);
        for (int[] root : new int[][] {{-1, 0}, {2, 1}, {0, 2}, {1, -1}}) if (random.nextBoolean() && at(x + root[0], y - 1, z + root[1]) == Matter.GROUND) soft(x + root[0], y, z + root[1], Matter.LOG);
    }

    private void spike(BlockPos at) {
        int height = 4 + random.nextInt(9);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int tall = dx == 0 && dz == 0 ? height : dx == 0 || dz == 0 ? height / 2 - random.nextInt(2) : height / 4;
            for (int up = 0; up < tall; up++) put(at.getX() + dx, at.getY() + up, at.getZ() + dz, dx == 0 && dz == 0 ? Matter.BLUE_ICE : Matter.ICE);
        }
    }

    private void basalt(BlockPos at) {
        int height = 2 + random.nextInt(7);
        for (int up = 0; up < height; up++) put(at.getX(), at.getY() + up, at.getZ(), Matter.COLUMN);
        for (int[] side : new int[][] {{1, 0}, {0, 1}, {-1, 0}, {0, -1}}) {
            if (at(at.getX() + side[0], at.getY() - 1, at.getZ() + side[1]) != Matter.GROUND || kept.contains(column(at.getX() + side[0], at.getZ() + side[1]))) continue;
            for (int up = 0; up < height - 1 - random.nextInt(3); up++) soft(at.getX() + side[0], at.getY() + up, at.getZ() + side[1], Matter.COLUMN);
        }
    }

    /** A pillar of rock, thinner in some places than in others. */
    private void stack(BlockPos at) {
        int height = 7 + random.nextInt(14);
        double turn = random.nextDouble() * 6;
        for (int up = 0; up < height; up++) {
            double r = 2 * (0.82 + 0.25 * Math.sin(up * 0.55 + turn)) * (up > height - 3 ? 0.6 : 1);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (dx * dx + dz * dz <= r * r) put(at.getX() + dx, at.getY() + up, at.getZ() + dz, Matter.COLUMN);
        }
    }

    /** A spring at the shore that pours over the edge. */
    private void fall(Isle isle, Matter liquid) {
        for (int tries = 0; tries < 30; tries++) {
            boolean alongX = random.nextBoolean();
            int side = random.nextBoolean() ? 1 : -1, off = random.nextInt(isle.radius()) - isle.radius() / 2;
            int x = isle.x() + (alongX ? 0 : off), z = isle.z() + (alongX ? off : 0), sx = alongX ? side : 0, sz = alongX ? 0 : side;
            while (at(x + sx, isle.y(), z + sz) != null) {
                x += sx;
                z += sz;
            }
            if (at(x, isle.y(), z) != Matter.GROUND || kept.contains(column(x, z)) || kept.contains(column(x + sx, z + sz))) continue;
            // Held on every side but the outer one.
            if (at(x - sx, isle.y(), z - sz) == null || at(x + sz, isle.y(), z + sx) == null || at(x - sz, isle.y(), z - sx) == null) continue;
            soft(x, isle.y() - 1, z, Matter.SOIL);
            put(x, isle.y(), z, liquid);
            keep(x, z, 1.5);
            return;
        }
    }

    /** Lava winding across a beast island, under the ways that cross it, with a ford every few steps. */
    private void river(Isle isle) {
        boolean alongX = random.nextBoolean();
        double shift = (random.nextInt(2) * 2 - 1) * isle.radius() * 0.45, turn = random.nextDouble() * 6;
        for (int along = -isle.radius(); along <= isle.radius(); along++) {
            if (Math.floorMod(along, 9) < 2) continue;
            int middle = (int) Math.round(shift + Math.sin(along * 0.35 + turn) * 1.8);
            for (int side = 0; side <= 1; side++) {
                int x = isle.x() + (alongX ? along : middle + side), z = isle.z() + (alongX ? middle + side : along);
                if (at(x, isle.y(), z) == Matter.GROUND && !kept.contains(column(x, z)) && banked(isle, x, z)) liquid(isle, x, z, Matter.LAVA);
            }
        }
    }

    private void pool(Isle isle) {
        BlockPos at = spot(isle, 0.6, 3);
        if (at == null) return;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
            if (dx * dx + dz * dz <= 8 && banked(isle, at.getX() + dx, at.getZ() + dz)) liquid(isle, at.getX() + dx, at.getZ() + dz, Matter.WATER);
    }

    private void liquid(Isle isle, int x, int z, Matter liquid) {
        put(x, isle.y(), z, liquid);
        kept.add(column(x, z));
    }

    /** Whether nothing would run out of here: ground on all sides and below. */
    private boolean banked(Isle isle, int x, int z) {
        for (int[] side : new int[][] {{1, 0}, {0, 1}, {-1, 0}, {0, -1}}) if (at(x + side[0], isle.y(), z + side[1]) == null) return false;
        return at(x, isle.y() - 1, z) != null;
    }
}
