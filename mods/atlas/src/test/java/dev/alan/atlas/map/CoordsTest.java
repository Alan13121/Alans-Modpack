package dev.alan.atlas.map;

import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CoordsTest {
    @Test void blocksWestOfTheOriginBelongToNegativeRegions() {
        assertEquals(-1, Coords.regionOfBlock(-1));
        assertEquals(-1, Coords.regionOfBlock(-512));
        assertEquals(-2, Coords.regionOfBlock(-513));
        assertEquals(0, Coords.regionOfBlock(511));
        assertEquals(1, Coords.regionOfBlock(512));
        for (int block = -2000; block < 2000; block++) assertEquals(Coords.regionOfBlock(block), Coords.regionOfChunk(Coords.chunk(block)));
    }

    @Test void everyColumnOfARegionHasItsOwnPlace() {
        var seen = new HashSet<Integer>();
        for (int z = -512; z < 0; z++) for (int x = -512; x < 0; x++) seen.add(Coords.cell(x >> 4, z >> 4) << 8 | ChunkSample.index(x, z));
        assertEquals(512 * 512, seen.size());
        assertEquals(Coords.cell(5, 7), Coords.cell(5 - 32, 7 + 64));
    }

    @Test void keysGiveBothCoordinatesBack() {
        for (int x : new int[] {-1_875_000, -1, 0, 1, 1_875_000}) for (int z : new int[] {-1_875_000, -1, 0, 1, 1_875_000}) {
            long key = Coords.key(x, z);
            assertEquals(x, Coords.keyX(key));
            assertEquals(z, Coords.keyZ(key));
        }
    }

    @Test void noTwoChunksInReachShareAPlace() {
        var seen = new HashSet<Integer>();
        int reach = Coords.REGION_CHUNKS / 2 - 1;
        for (int z = -reach; z <= reach; z++) for (int x = -reach; x <= reach; x++) assertTrue(seen.add(Coords.cell(x - 1000, z + 3)));
    }

    @Test void theTextureStaysExactFarAway() {
        assertEquals(0.5f / 512, Coords.wrap(0.5));
        assertEquals(511f / 512, Coords.wrap(-1));
        assertEquals((float) ((29_999_872.25 % 512) / 512), Coords.wrap(29_999_872.25));
        for (double block = -1100; block < 1100; block += 0.37) assertTrue(Coords.wrap(block) >= 0 && Coords.wrap(block) <= 1);
    }

    @Test void blocksAreWholePixels() {
        assertEquals(0.5, Scale.blocksPerPixel(288, 128, 294));
        assertEquals(1 / 5.0, Scale.blocksPerPixel(288, 64, 294), 1e-9);
        assertEquals(1.0, Scale.blocksPerPixel(288, 256, 294));
        // Never more than the texture holds, whatever the window.
        for (int pixels = 48; pixels < 1000; pixels++) for (int blocks : new int[] {64, 128, 256}) {
            double shown = pixels * Scale.blocksPerPixel(pixels, blocks, 294);
            assertTrue(shown <= 294.0001, pixels + " pixels, " + blocks + " blocks: " + shown);
        }
        assertEquals(-3.5, Scale.snap(-3.26, 0.5));
    }
}
