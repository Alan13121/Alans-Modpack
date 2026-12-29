package dev.alan.atlas.map;

import org.jspecify.annotations.Nullable;

/** Turns what is known into colours. */
final class Painter {
    interface Regions { @Nullable Region get(int x, int z); }

    /** How many blocks the mist reaches into what is known. */
    private static final int MIST = 8;
    /** How much of the void can be seen, of 255. */
    private static final int ABYSS = 80;

    private final Regions regions;
    private final int[] palette;
    private final int view;

    Painter(Regions regions, int[] palette, int view) {
        this.regions = regions;
        this.palette = palette;
        this.view = view;
    }

    private @Nullable Region region(int chunkX, int chunkZ) { return regions.get(Coords.regionOfChunk(chunkX), Coords.regionOfChunk(chunkZ)); }

    private @Nullable ChunkSample sample(int chunkX, int chunkZ) {
        var region = region(chunkX, chunkZ);
        return region == null ? null : region.chunk(chunkX, chunkZ);
    }

    private int[] floors(int chunkX, int chunkZ) {
        var region = region(chunkX, chunkZ);
        return region == null ? Caves.NONE : region.floors(chunkX, chunkZ);
    }

    /** @param filled whether the unknown has a colour; otherwise it is left out, and what is known fades into it */
    int[] chunk(int x, int z, boolean filled) { return view == Caves.SURFACE ? surface(x, z, filled) : caves(x, z, filled); }

    private int[] surface(int chunkX, int chunkZ, boolean filled) {
        var pixels = new int[256];
        var here = sample(chunkX, chunkZ);
        if (here == null) {
            if (filled) for (int i = 0; i < 256; i++) pixels[i] = Shade.silk((chunkX << 4) + (i & 15), (chunkZ << 4) + (i >> 4));
            return pixels;
        }
        var north = sample(chunkX, chunkZ - 1);
        var west = sample(chunkX - 1, chunkZ);
        for (int i = 0; i < 256; i++) {
            int x = i & 15, z = i >> 4, height = here.heights()[i];
            int rise = (z == 0 ? rise(height, north, 240 + x) : rise(height, here, i - 16)) + (x == 0 ? rise(height, west, i + 15) : rise(height, here, i - 1));
            byte column = here.columns()[i];
            pixels[i] = Shade.argb(column, palette[Column.color(column)], rise, x, z);
            // Nothing below: islands float in the mist, only a little clearer than where nobody has been.
            if (!filled && column == Column.VOID) pixels[i] = pixels[i] & 0xFFFFFF | ABYSS << 24;
        }
        if (!filled) mist(chunkX, chunkZ, pixels, west != null, sample(chunkX + 1, chunkZ) != null, north != null, sample(chunkX, chunkZ + 1) != null);
        return pixels;
    }

    /** Next to a place nobody has seen, the ground counts as level. */
    private static int rise(int height, @Nullable ChunkSample chunk, int at) {
        return chunk == null || chunk.columns()[at] == Column.VOID ? 0 : height - chunk.heights()[at];
    }

    private static void mist(int chunkX, int chunkZ, int[] pixels, boolean west, boolean east, boolean north, boolean south) {
        if (west && east && north && south) return;
        for (int i = 0; i < 256; i++) {
            int x = i & 15, z = i >> 4, away = MIST;
            if (!west) away = Math.min(away, x);
            if (!east) away = Math.min(away, 15 - x);
            if (!north) away = Math.min(away, z);
            if (!south) away = Math.min(away, 15 - z);
            pixels[i] = pixels[i] & 0xFFFFFF | (pixels[i] >>> 24) * (away + 1) / (MIST + 1) << 24;
        }
    }

    private int[] caves(int chunkX, int chunkZ, boolean filled) {
        var pixels = new int[256];
        int[] here = Caves.pick(floors(chunkX, chunkZ), view), north = Caves.pick(floors(chunkX, chunkZ - 1), view), south = Caves.pick(floors(chunkX, chunkZ + 1), view),
            west = Caves.pick(floors(chunkX - 1, chunkZ), view), east = Caves.pick(floors(chunkX + 1, chunkZ), view);
        for (int i = 0; i < 256; i++) {
            int x = i & 15, z = i >> 4, floor = here[i];
            int up = z == 0 ? north[240 + x] : here[i - 16], down = z == 15 ? south[x] : here[i + 16], left = x == 0 ? west[i + 15] : here[i - 1], right = x == 15 ? east[i - 15] : here[i + 1];
            if (floor < 0) {
                if (up >= 0 || down >= 0 || left >= 0 || right >= 0) pixels[i] = Shade.OUTLINE;
                else if (filled) pixels[i] = Shade.rock(x, z);
                continue;
            }
            int y = Caves.y(floor), rise = (up < 0 ? 0 : y - Caves.y(up)) + (left < 0 ? 0 : y - Caves.y(left));
            byte look = Caves.look(floor);
            // The surface of water is level, and its ground is hidden.
            if (Column.depth(look) > 0) rise = 0;
            pixels[i] = Shade.cave(look, palette[Column.color(look)], rise, Caves.light(y, view));
        }
        return pixels;
    }

    /** A whole region, made smaller by halving it this many times. What is not known is transparent. */
    int[] region(Region region, int regionX, int regionZ, int halvings) {
        int size = Coords.REGION >> halvings, cell = 1 << halvings;
        var out = new int[size * size];
        for (int at = 0; at < Region.CHUNKS; at++) {
            if (view == Caves.SURFACE ? region.surface[at] == null : region.caves[at] == null) continue;
            int cx = at % Coords.REGION_CHUNKS, cz = at / Coords.REGION_CHUNKS;
            int[] pixels = chunk(regionX * Coords.REGION_CHUNKS + cx, regionZ * Coords.REGION_CHUNKS + cz, false);
            for (int z = 0; z < 16; z += cell) for (int x = 0; x < 16; x += cell)
                out[(cz * 16 + z >> halvings) * size + (cx * 16 + x >> halvings)] = average(pixels, x, z, cell);
        }
        return out;
    }

    private static int average(int[] pixels, int left, int top, int cell) {
        if (cell == 1) return pixels[top * 16 + left];
        int a = 0, r = 0, g = 0, b = 0;
        for (int z = top; z < top + cell; z++) for (int x = left; x < left + cell; x++) {
            int pixel = pixels[z * 16 + x], alpha = pixel >>> 24;
            a += alpha;
            r += (pixel >> 16 & 255) * alpha;
            g += (pixel >> 8 & 255) * alpha;
            b += (pixel & 255) * alpha;
        }
        return a == 0 ? 0 : a / (cell * cell) << 24 | r / a << 16 | g / a << 8 | b / a;
    }
}
