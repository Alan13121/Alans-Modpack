package dev.alan.atlas.map;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MapStoreTest {
    private static final int[] PALETTE = new int[64];
    static { Arrays.fill(PALETTE, 0x808080); }

    @TempDir Path folder;

    private static ChunkSample chunk(int x, int z, int color, int height, String biome) {
        var columns = new byte[256];
        var heights = new short[256];
        var biomes = new String[16];
        Arrays.fill(columns, Column.of(color, 0));
        Arrays.fill(heights, (short) height);
        Arrays.fill(biomes, biome);
        return new ChunkSample(x, z, columns, heights, biomes);
    }

    @Test void aRegionComesBackAsItWas() throws IOException {
        var random = new Random(5);
        var region = new Region();
        String[] names = {"minecraft:plains", "minecraft:river", "atlas:測試"};
        for (int i = 0; i < 300; i++) {
            var sample = chunk(random.nextInt(32), random.nextInt(32), 1, 0, "");
            random.nextBytes(sample.columns());
            for (int j = 0; j < 256; j++) sample.heights()[j] = (short) (random.nextInt(4064) - 2032);
            for (int j = 0; j < 16; j++) sample.biomes()[j] = names[random.nextInt(3)];
            region.apply(sample);
        }
        region.apply(3, 4, new int[] {Caves.floor(0, -2032, (byte) 200), Caves.floor(255, 2031, (byte) 11)});
        region.apply(31, 31, new int[] {Caves.floor(17, 40, (byte) 1)});
        var back = RegionFile.decode(RegionFile.encode(region), -1, 2);
        same(region, back);
        for (var chunk : back.surface) if (chunk != null) assertTrue(chunk.x() >= -32 && chunk.x() < 0 && chunk.z() >= 64 && chunk.z() < 96);
        assertFalse(back.dirty());
        assertTrue(RegionFile.decode(RegionFile.encode(new Region()), 0, 0).empty());
    }

    private static void same(Region one, Region other) {
        for (int i = 0; i < Region.CHUNKS; i++) {
            assertEquals(one.surface[i] == null, other.surface[i] == null);
            if (one.surface[i] != null) assertTrue(one.surface[i].same(other.surface[i]));
            assertArrayEquals(one.caves[i], other.caves[i]);
        }
    }

    @Test void aDamagedFileIsNoticedEverywhere() throws IOException {
        var region = new Region();
        for (int i = 0; i < 40; i++) region.apply(chunk(i % 32, i / 32, 1 + i, 60 + i, "b" + i));
        region.apply(5, 5, new int[] {Caves.floor(9, 12, (byte) 3)});
        byte[] good = RegionFile.encode(region);
        for (int length = 0; length < good.length; length += 97) {
            byte[] cut = Arrays.copyOf(good, length);
            assertThrows(IOException.class, () -> RegionFile.decode(cut, 0, 0));
        }
        for (int at = 0; at < good.length; at += 31) {
            byte[] bad = good.clone();
            bad[at] ^= 0x10;
            try {
                // A bit that means nothing may be wrong, a different map may not come of it.
                same(region, RegionFile.decode(bad, 0, 0));
            } catch (IOException expected) {
                // Noticed.
            }
        }
    }

    @Test void aMapIsThereAgainAfterwards() {
        var store = new MapStore(folder);
        assertTrue(store.apply(chunk(-1, 40, 7, 70, "minecraft:forest")));
        assertFalse(store.apply(chunk(-1, 40, 7, 70, "minecraft:forest")), "nothing new");
        store.save();
        var again = new MapStore(folder);
        assertEquals(Column.of(7, 0), again.column(-16, 640));
        assertEquals("minecraft:forest", again.region(-1, 1).biome(-16, 640));
        assertEquals(70, again.region(-1, 1).height(-16, 640));
        assertEquals(Column.UNKNOWN, again.column(0, 640));
        assertNull(again.region(0, 1).biome(0, 640));
    }

    @Test void anInterruptedSaveLeavesTheOldMap() throws IOException {
        var store = new MapStore(folder);
        store.apply(chunk(0, 0, 7, 70, "a"));
        store.save();
        // What a save looks like when the game is killed in the middle of it.
        Path file = folder.resolve("r.0.0.atlas"), half = folder.resolve("r.0.0.atlas.new");
        Files.write(half, Arrays.copyOf(Files.readAllBytes(file), 100));
        var again = new MapStore(folder);
        assertEquals(Column.of(7, 0), again.column(3, 3));
        again.apply(chunk(1, 0, 9, 70, "a"));
        again.save();
        assertFalse(Files.exists(half));
        assertEquals(Column.of(9, 0), new MapStore(folder).column(16, 0));
    }

    @Test void aBrokenFileIsPutAsideAndTheMapGoesOn() throws IOException {
        Files.write(folder.resolve("r.0.0.atlas"), new byte[] {1, 2, 3});
        var store = new MapStore(folder);
        assertEquals(Column.UNKNOWN, store.column(0, 0));
        assertTrue(Files.exists(folder.resolve("r.0.0.atlas.bad")));
        store.apply(chunk(0, 0, 7, 70, "a"));
        store.save();
        assertEquals(Column.of(7, 0), new MapStore(folder).column(0, 0));
    }

    @Test void onlyAFewRegionsStayInMemoryAndNoneIsLost() {
        var store = new MapStore(folder);
        for (int i = 0; i < 60; i++) {
            store.apply(chunk(i * 32, 0, 1 + i, 64, "a"));
            assertTrue(store.loaded() <= MapStore.KEPT);
        }
        for (int i = 0; i < 60; i++) assertEquals(Column.of(1 + i, 0), store.column(i * 512, 0));
    }

    @Test void aPassingMapLeavesNoFiles() throws IOException {
        var store = new MapStore(null);
        for (int i = 0; i < 20; i++) store.apply(chunk(i * 32, 0, 1 + i, 64, "a"));
        store.save();
        for (int i = 0; i < 20; i++) assertEquals(Column.of(1 + i, 0), store.column(i * 512, 0));
        try (var files = Files.list(folder)) { assertEquals(0, files.count()); }
    }

    @Test void theShadeGoesOnAcrossChunksAndRegions() {
        var store = new MapStore(folder);
        store.apply(chunk(0, 0, 7, 70, "a"));
        int level = store.paint(0, 0, PALETTE, Caves.SURFACE)[0];
        assertEquals(store.paint(0, 0, PALETTE, Caves.SURFACE)[17], level, "next to the unknown the ground counts as level");
        store.apply(chunk(-1, 0, 7, 60, "a"));
        assertTrue((store.paint(0, 0, PALETTE, Caves.SURFACE)[0] & 255) > (level & 255), "higher than what lies to the west");
        assertEquals(level, store.paint(0, 0, PALETTE, Caves.SURFACE)[1]);
        store.apply(chunk(-1, 0, 7, 80, "a"));
        assertTrue((store.paint(0, 0, PALETTE, Caves.SURFACE)[0] & 255) < (level & 255), "and lower");
    }

    @Test void aPictureShowsWhatIsKnownAndFadesIntoTheRest() {
        var store = new MapStore(folder);
        assertNull(store.picture(0, 0, PALETTE, Caves.SURFACE, 0));
        for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) store.apply(chunk(x, z, 7, 70, "a"));
        int[] picture = store.picture(0, 0, PALETTE, Caves.SURFACE, 0);
        assertEquals(512 * 512, picture.length);
        assertEquals(0, picture[100]);
        assertEquals(255, picture[24 * 512 + 24] >>> 24);
        assertTrue(picture[0] >>> 24 < 64, "the edge is in the mist");
        for (int halvings = 1; halvings <= MapStore.HALVINGS; halvings++) {
            int[] smaller = store.picture(0, 0, PALETTE, Caves.SURFACE, halvings);
            int size = 512 >> halvings;
            assertEquals(size * size, smaller.length);
            assertEquals(255, smaller[(24 >> halvings) * size + (24 >> halvings)] >>> 24);
            assertEquals(0, smaller[100 >> halvings]);
        }
        assertNull(store.picture(5, 5, PALETTE, Caves.SURFACE, 4), "looking makes nothing known");
        assertEquals(Set.of(Coords.key(0, 0)), store.known());
        store.save();
        var again = new MapStore(folder);
        assertEquals(Set.of(Coords.key(0, 0)), again.known());
        assertArrayEquals(picture, again.picture(0, 0, PALETTE, Caves.SURFACE, 0));
        assertEquals(0, again.loaded(), "a glance keeps nothing in memory");
        assertEquals(new MapStore.Spot(70, "a"), again.spot(5, 5, Caves.SURFACE));
        again.apply(chunk(0, 0, 9, 80, "b"));
        assertEquals(new MapStore.Spot(80, "b"), again.spot(5, 5, Caves.SURFACE), "and nothing out of date");
        again.clear();
        assertTrue(again.known().isEmpty() && new MapStore(folder).known().isEmpty());
        assertNull(again.spot(5, 5, Caves.SURFACE));
    }

    @Test void regionsMeetWithoutMistBetweenThem() {
        var store = new MapStore(folder);
        for (int x = -3; x < 3; x++) for (int z = 0; z < 3; z++) store.apply(chunk(x, z, 7, 70, "a"));
        store.save();
        var again = new MapStore(folder);
        assertEquals(255, again.picture(0, 0, PALETTE, Caves.SURFACE, 0)[24 * 512] >>> 24);
        assertEquals(255, again.picture(-1, 0, PALETTE, Caves.SURFACE, 0)[24 * 512 + 511] >>> 24);
        assertEquals(new MapStore.Start(24, 0, 24), again.start());
        assertNull(new MapStore(folder.resolve("nowhere")).start());
    }

    @Test void worldsAreMappedByWhatTheyAre() {
        assertEquals(WorldKind.SURFACE, WorldKind.of("minecraft", "overworld", false));
        assertEquals(WorldKind.SURFACE, WorldKind.of("minecraft", "the_end", false));
        assertEquals(WorldKind.CAVES, WorldKind.of("minecraft", "the_nether", true));
        assertEquals(WorldKind.CAVES, WorldKind.of("mineworld", "w1", false));
        assertEquals(WorldKind.SURFACE, WorldKind.of("cultivation", "grotto", false));
        assertEquals(WorldKind.PASSING, WorldKind.of("cultivation", "secret_realm", false));
    }
}
