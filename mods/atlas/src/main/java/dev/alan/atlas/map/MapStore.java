package dev.alan.atlas.map;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The map of one world: a folder of regions, of which only the ones used last are in memory. Belongs to the map's own thread. */
public final class MapStore {
    private static final Logger LOG = LoggerFactory.getLogger("atlas");
    /** Regions kept in memory, at most about 1 MB each from above. The minimap needs up to nine at a corner, with their neighbours. */
    public static final int KEPT = 24;

    /** Null for a map that is forgotten when the world is left. */
    private final @Nullable Path folder;
    /** The ones used longest ago come first. */
    private final Map<Long, Region> regions = new LinkedHashMap<>(32, 0.75f, true);
    /** Regions looked at last, without a place in the map above. Only copies of files: whatever changes is taken out first. */
    private static final int GLANCES = 12;
    private final Map<Long, Region> glances = new LinkedHashMap<>(16, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Long, Region> eldest) { return size() > GLANCES; }
    };

    public MapStore(@Nullable Path folder) { this.folder = folder; }

    /** The region with these region coordinates; empty if nobody has been there. */
    public Region region(int x, int z) {
        long key = Coords.key(x, z);
        Region region = regions.get(key);
        if (region != null) return region;
        // From here on it may change.
        glances.remove(key);
        region = load(x, z);
        regions.put(key, region);
        if (folder != null) makeRoom(key);
        return region;
    }

    public int loaded() { return regions.size(); }

    public byte column(int x, int z) { return of(x, z).column(x, z); }
    private Region of(int x, int z) { return region(Coords.regionOfBlock(x), Coords.regionOfBlock(z)); }
    private Region ofChunk(int x, int z) { return region(Coords.regionOfChunk(x), Coords.regionOfChunk(z)); }

    public boolean apply(ChunkSample chunk) { return ofChunk(chunk.x(), chunk.z()).apply(chunk); }
    public boolean apply(int chunkX, int chunkZ, int[] floors) { return ofChunk(chunkX, chunkZ).apply(chunkX, chunkZ, floors); }
    public int[] floors(int chunkX, int chunkZ) { return ofChunk(chunkX, chunkZ).floors(chunkX, chunkZ); }

    /** The finished colours of a chunk, 256 of them. @param view a height for the caves there, or {@link Caves#SURFACE} */
    public int[] paint(int chunkX, int chunkZ, int[] palette, int view) { return new Painter(this::region, palette, view).chunk(chunkX, chunkZ, true); }

    /** Looks at a region without keeping it: a glance at a whole continent must not push out what is around the player. Null if nobody has been there. */
    public @Nullable Region glance(int x, int z) {
        long key = Coords.key(x, z);
        Region region = regions.get(key);
        if (region == null) region = glances.get(key);
        if (region == null) {
            Path file = file(x, z);
            if (file == null || !Files.isRegularFile(file)) return null;
            glances.put(key, region = load(x, z));
        }
        return region.empty() ? null : region;
    }

    /** The regions something is known about, as {@link Coords#key}. */
    public Set<Long> known() {
        var known = new HashSet<Long>();
        regions.forEach((key, region) -> { if (!region.empty()) known.add(key); });
        if (folder == null || !Files.isDirectory(folder)) return known;
        try (var files = Files.newDirectoryStream(folder, "r.*.atlas")) {
            for (Path file : files) {
                String[] parts = file.getFileName().toString().split("\\.");
                if (parts.length == 4 && parts[1].matches("-?\\d{1,6}") && parts[2].matches("-?\\d{1,6}")) known.add(Coords.key(Integer.parseInt(parts[1]), Integer.parseInt(parts[2])));
            }
        } catch (IOException e) {
            LOG.warn("Cannot look into {}", folder, e);
        }
        return known;
    }

    /** The most halvings: one pixel for a whole chunk. */
    public static final int HALVINGS = 4;

    /** A region for the large map, made smaller by halving it, with nothing where nobody has been; null if that is everywhere. */
    public int @Nullable [] picture(int x, int z, int[] palette, int view, int halvings) {
        Region region = glance(x, z);
        if (region == null) return null;
        return new Painter(this::glance, palette, view).region(region, x, z, halvings);
    }

    /** Where to begin looking at a world one is not in: amid what is known nearest to its middle. @param y the height of most floors there, if there are caves */
    public record Start(int x, int y, int z) {}

    public @Nullable Start start() {
        long nearest = known().stream().min(Comparator.comparingLong(k -> (long) Coords.keyX(k) * Coords.keyX(k) + (long) Coords.keyZ(k) * Coords.keyZ(k))).orElse(Long.MIN_VALUE);
        Region region = nearest == Long.MIN_VALUE ? null : glance(Coords.keyX(nearest), Coords.keyZ(nearest));
        if (region == null) return null;
        long x = 0, z = 0, count = 0;
        var heights = new ArrayList<Integer>();
        for (int i = 0; i < Region.CHUNKS; i++) {
            if (region.surface[i] == null && region.caves[i] == null) continue;
            x += i % Coords.REGION_CHUNKS;
            z += i / Coords.REGION_CHUNKS;
            count++;
            if (region.caves[i] != null) for (int floor : region.caves[i]) heights.add(Caves.y(floor));
        }
        Collections.sort(heights);
        return new Start(Coords.keyX(nearest) * Coords.REGION + (int) (x * 16 / count) + 8, heights.isEmpty() ? 0 : heights.get(heights.size() / 2), Coords.keyZ(nearest) * Coords.REGION + (int) (z * 16 / count) + 8);
    }

    /** What the large map says about a place. @param y the floor shown there @param biome empty underground */
    public record Spot(int y, String biome) {}

    public @Nullable Spot spot(int x, int z, int view) {
        Region region = glance(Coords.regionOfBlock(x), Coords.regionOfBlock(z));
        if (region == null) return null;
        String biome = region.biome(x, z);
        if (view == Caves.SURFACE) return biome == null ? null : new Spot(region.height(x, z), biome);
        int floor = Caves.pick(region.floors(x >> 4, z >> 4), view)[ChunkSample.index(x, z)];
        return floor < 0 ? null : new Spot(Caves.y(floor), "");
    }

    /** Whether somebody has been in a chunk, above or below the ground. */
    public boolean known(int chunkX, int chunkZ) {
        Region region = glance(Coords.regionOfChunk(chunkX), Coords.regionOfChunk(chunkZ));
        return region != null && (region.chunk(chunkX, chunkZ) != null || region.floors(chunkX, chunkZ).length > 0);
    }

    /** Forgets the whole map, in memory and on disk. */
    public void clear() {
        regions.clear();
        glances.clear();
        if (folder == null || !Files.isDirectory(folder)) return;
        try (var files = Files.newDirectoryStream(folder, "r.*.atlas")) {
            for (Path file : files) Files.delete(file);
        } catch (IOException e) {
            LOG.error("Cannot clear the map in {}", folder, e);
        }
    }

    /** Writes everything that is not on disk yet. */
    public void save() { regions.forEach(this::save); }

    private void makeRoom(long keep) {
        for (Iterator<Map.Entry<Long, Region>> all = regions.entrySet().iterator(); regions.size() > KEPT && all.hasNext();) {
            var oldest = all.next();
            if (oldest.getKey() == keep) continue;
            save(oldest.getKey(), oldest.getValue());
            all.remove();
        }
    }

    private Region load(int x, int z) {
        Path file = file(x, z);
        if (file == null || !Files.isRegularFile(file)) return new Region();
        try {
            return RegionFile.read(file, x, z);
        } catch (IOException | RuntimeException e) {
            LOG.warn("Cannot read the map file {}, starting it again; the old one is kept as .bad", file, e);
            try {
                Files.move(file, file.resolveSibling(file.getFileName() + ".bad"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException again) {
                LOG.warn("Cannot put {} aside", file, again);
            }
            return new Region();
        }
    }

    private void save(long key, Region region) {
        Path file = file(Coords.keyX(key), Coords.keyZ(key));
        if (file == null || !region.dirty()) return;
        try {
            RegionFile.write(file, region);
            region.saved();
        } catch (IOException e) {
            LOG.error("Cannot write the map file {}", file, e);
        }
    }

    private @Nullable Path file(int x, int z) { return folder == null ? null : folder.resolve("r." + x + "." + z + ".atlas"); }
}
