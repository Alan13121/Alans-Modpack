package dev.alan.atlas.map;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CavesTest {
    private static final byte ROCK = 11, WOOD = 13, WET = Column.of(12, 3);
    @TempDir Path folder;

    /** A piece of the world made of solid rock. */
    private static final class Rock {
        final byte[][][] blocks = new byte[128][128][128];
        final CaveGrid grid = new CaveGrid();
        Rock() { for (var plane : blocks) for (var row : plane) Arrays.fill(row, ROCK); }

        /** What 0 is stands open; {@link #WET} is water. */
        Rock fill(int x0, int y0, int z0, int x1, int y1, int z1, int what) {
            for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) blocks[y][z][x] = (byte) what;
            return this;
        }

        Rock put() {
            for (int sy = 0; sy < 8; sy++) for (int sz = 0; sz < 8; sz++) for (int sx = 0; sx < 8; sx++) {
                var section = new CaveSection.Builder();
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    byte block = blocks[sy * 16 + y][sz * 16 + z][sx * 16 + x];
                    int at = CaveSection.index(x, y, z);
                    if (block == 0) section.open(at);
                    else if (block == WET) section.fluid(at, block);
                    else section.solid(at, block);
                }
                grid.put(sx, sy, sz, section.build());
            }
            return this;
        }
    }

    private static int[] at(CaveGrid.Flood flood, int x, int z) {
        return Arrays.stream(flood.floors.getOrDefault(Coords.key(x >> 4, z >> 4), Caves.NONE)).filter(f -> Caves.column(f) == ChunkSample.index(x, z)).toArray();
    }

    @Test void aFloorIsWrittenInOneNumber() {
        var random = new Random(3);
        for (int i = 0; i < 1000; i++) {
            int column = random.nextInt(256), y = random.nextInt(4064) - 2032;
            byte look = (byte) random.nextInt(256);
            int floor = Caves.floor(column, y, look);
            assertTrue(floor >= 0);
            assertEquals(column, Caves.column(floor));
            assertEquals(y, Caves.y(floor));
            assertEquals(look, Caves.look(floor));
        }
        assertTrue(Caves.floor(1, -60, (byte) 0) > Caves.floor(0, 300, (byte) -1), "sorted by column first");
    }

    @Test void theHeightLookedAtMovesInSteps() {
        assertEquals(64, Caves.view(Caves.SURFACE, 62));
        assertEquals(64, Caves.view(64, 58));
        assertEquals(64, Caves.view(64, 70));
        assertEquals(72, Caves.view(64, 71));
        assertEquals(-56, Caves.view(Caves.SURFACE, -57));
    }

    @Test void theNearestFloorIsShown() {
        int[] floors = {Caves.floor(0, 10, ROCK), Caves.floor(0, 20, ROCK), Caves.floor(0, 40, ROCK), Caves.floor(7, 200, ROCK)};
        assertEquals(20, Caves.y(Caves.pick(floors, 24)[0]));
        assertEquals(10, Caves.y(Caves.pick(floors, 8)[0]));
        assertEquals(40, Caves.y(Caves.pick(floors, 40)[0]));
        assertEquals(20, Caves.y(Caves.pick(floors, 32)[0]), "what is above counts double");
        assertEquals(-1, Caves.pick(floors, 24)[7], "too far away");
        assertEquals(-1, Caves.pick(floors, 24)[1]);
        assertEquals(1, Caves.light(24, 24));
        assertTrue(Caves.light(0, 24) < Caves.light(12, 24) && Caves.light(-24, 24) >= 0.35f);
    }

    @Test void onlyWhatIsConnectedIsFound() {
        // A room, a corridor to a second one, and a third one with nothing but rock around it.
        var rock = new Rock().fill(50, 60, 50, 60, 64, 60, 0).fill(61, 60, 55, 75, 61, 55, 0).fill(76, 58, 50, 84, 64, 60, 0).fill(50, 60, 66, 60, 64, 76, 0).put();
        var flood = rock.grid.flood(55, 60, 55);
        assertArrayEquals(new int[] {Caves.floor(ChunkSample.index(52, 52), 59, ROCK)}, at(flood, 52, 52));
        assertEquals(59, Caves.y(at(flood, 70, 55)[0]));
        assertEquals(57, Caves.y(at(flood, 80, 55)[0]));
        assertEquals(0, at(flood, 55, 70).length, "the closed room is not found");
        assertEquals(0, at(flood, 70, 50).length, "and neither is rock");
        assertEquals(11 * 11 * 5 + 15 * 2 + 9 * 11 * 7, flood.cells);
        // Through the wall.
        rock.fill(55, 60, 61, 55, 61, 65, 0).put();
        assertEquals(1, at(rock.grid.flood(55, 60, 55), 55, 70).length);
        assertEquals(0, rock.grid.flood(10, 10, 10).cells, "nothing can be seen from inside the rock");
    }

    @Test void floorsAboveEachOtherAreAllKept() {
        // Two storeys with a shaft between them, and a pool in the lower one.
        var rock = new Rock().fill(50, 40, 50, 60, 44, 60, 0).fill(50, 60, 50, 60, 64, 60, 0).fill(50, 45, 50, 50, 59, 50, 0).fill(55, 38, 55, 57, 39, 57, WET).fill(59, 40, 59, 59, 40, 59, WOOD).put();
        var flood = rock.grid.flood(55, 60, 58);
        assertArrayEquals(new int[] {39, 59}, Arrays.stream(at(flood, 53, 53)).map(Caves::y).toArray());
        assertArrayEquals(new int[] {39}, Arrays.stream(at(flood, 50, 50)).map(Caves::y).toArray(), "the shaft goes down to the floor");
        assertArrayEquals(new int[] {37, 39, 59}, Arrays.stream(at(flood, 56, 56)).map(Caves::y).toArray(), "the water and the ground below it");
        assertEquals(WET, Caves.look(at(flood, 56, 56)[1]));
        assertEquals(WOOD, Caves.look(at(flood, 59, 59)[0]));
        assertEquals(40, Caves.y(at(flood, 59, 59)[0]));
    }

    @Test void theFloodStopsUnderTheSkyAndAtItsReach() {
        var rock = new Rock().fill(0, 60, 50, 127, 64, 60, 0).put();
        var flood = rock.grid.flood(64, 60, 55);
        assertEquals(1, at(flood, 64 + CaveGrid.REACH, 55).length);
        assertEquals(0, at(flood, 64 + CaveGrid.REACH + 1, 55).length);
        var sky = new int[256];
        Arrays.fill(sky, 200);
        // From x = 72 on there is no roof.
        for (int i = 0; i < 256; i++) if ((i & 15) >= 8) sky[i] = 60;
        rock.grid.sky(4, 3, sky);
        flood = rock.grid.flood(64, 60, 55);
        assertEquals(1, at(flood, 71, 55).length);
        assertEquals(0, at(flood, 72, 55).length, "outside is not a cave");
        assertEquals(0, at(flood, 90, 55).length, "and nothing behind it is reached");
    }

    @Test void whatHasBeenSeenStaysUntilItChanges() {
        var rock = new Rock().fill(50, 60, 50, 60, 64, 60, 0).fill(56, 60, 61, 56, 61, 61, 0).fill(50, 60, 62, 60, 64, 70, 0).put();
        int[] seen = rock.grid.flood(55, 60, 55).over(3, 4, Caves.NONE);
        assertTrue(seen.length > 0);
        // The way there is closed, and part of the floor is built over.
        rock.fill(56, 60, 61, 56, 61, 61, ROCK).fill(52, 60, 66, 52, 60, 66, WOOD).put();
        var flood = rock.grid.flood(55, 60, 55);
        assertFalse(flood.floors.containsKey(Coords.key(3, 4)));
        int[] now = flood.over(3, 4, seen);
        assertEquals(seen.length - 1, now.length, "still known, but for the one that is no floor any more");
        assertArrayEquals(Arrays.stream(now).sorted().toArray(), now);
        // Far above or below nothing is known about it.
        assertArrayEquals(seen, rock.fill(55, 5, 55, 55, 6, 55, 0).put().grid.flood(55, 5, 55).over(3, 4, seen));
    }

    @Test void cavesAreInTheFileNextToTheSurface() {
        var store = new MapStore(folder);
        int[] floors = {Caves.floor(17, 12, ROCK), Caves.floor(17, 60, ROCK)};
        assertTrue(store.apply(-3, 5, floors));
        assertFalse(store.apply(-3, 5, floors.clone()));
        store.save();
        var again = new MapStore(folder);
        assertArrayEquals(floors, again.floors(-3, 5));
        assertEquals(Column.UNKNOWN, again.column(-47, 81), "from above it is still unknown");
        assertEquals(new MapStore.Spot(12, ""), again.spot(-47, 81, 8));
        assertEquals(new MapStore.Spot(60, ""), again.spot(-47, 81, 64));
        assertNull(again.spot(-46, 81, 8));
        int[] palette = new int[64];
        Arrays.fill(palette, 0x808080);
        int[] near = again.paint(-3, 5, palette, 8);
        assertEquals(Shade.cave(ROCK, 0x808080, 0, 1), near[17]);
        assertEquals(Shade.OUTLINE, near[16]);
        assertEquals(Shade.rock(3, 3), near[3 * 16 + 3]);
    }

    @Test void allCavesOfAChunkAreFoundWithoutAWayToThem() {
        var section = new CaveSection.Builder();
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int at = CaveSection.index(x, y, z);
            if (x == 3 && z == 4 && (y == 5 || y == 6 || y == 11)) section.open(at);
            else section.solid(at, ROCK);
        }
        var chunk = new CaveChunk(2, -1, 0, new CaveSection[] {section.build()}, null);
        int[] all = chunk.floors((x, y, z) -> true);
        assertArrayEquals(new int[] {4, 10}, Arrays.stream(all).map(Caves::y).toArray(), "both caves");
        assertTrue(Arrays.stream(all).allMatch(f -> Caves.column(f) == ChunkSample.index(3, 4)));
        assertArrayEquals(new int[] {4}, Arrays.stream(chunk.floors((x, y, z) -> x == 35 && z == -12 && y < 8)).map(Caves::y).toArray(), "only within reach, in blocks of the world");
        // What was known outside of what was asked for stays, and what is not there any more goes.
        int[] before = {Caves.floor(ChunkSample.index(3, 4), 7, ROCK), Caves.floor(ChunkSample.index(3, 4), 10, ROCK)};
        assertArrayEquals(new int[] {4, 10}, Arrays.stream(chunk.over(before, (x, y, z) -> y < 9)).map(Caves::y).sorted().toArray());
        // Nothing below open sky is a cave.
        var sky = new int[256];
        Arrays.fill(sky, 8);
        assertArrayEquals(new int[] {4}, Arrays.stream(new CaveChunk(2, -1, 0, chunk.sections(), sky).floors((x, y, z) -> true)).map(Caves::y).toArray());
    }
}
