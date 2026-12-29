package dev.alan.atlas.map;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShadeTest {
    private static int brightness(int argb) { return (argb >> 16 & 255) + (argb >> 8 & 255) + (argb & 255); }

    @Test void slopesFacingTheLightAreBrighter() {
        assertTrue(Shade.light(2) > Shade.light(0) && Shade.light(0) > Shade.light(-2));
        assertEquals(Shade.light(50), Shade.light(500), "a cliff is no brighter than a steep slope");
        assertTrue(Shade.light(-500) > 0.5f, "and never black");
    }

    @Test void deepWaterIsDarker() {
        int before = Integer.MAX_VALUE;
        for (int depth : new int[] {1, 4, 8, 10}) {
            int now = brightness(Shade.argb(Column.of(12, depth), 0x4040FF, 0, 0, 0));
            assertTrue(now < before, "depth " + depth);
            before = now;
        }
        assertEquals(Shade.argb(Column.of(12, 10), 0x4040FF, 0, 0, 0), Shade.argb(Column.of(12, 60), 0x4040FF, 0, 0, 0));
    }

    @Test void whatNobodyHasSeenIsSilkWhateverIsNextToIt() {
        assertEquals(Shade.argb(Column.UNKNOWN, 0, 0, 0, 0), Shade.argb(Column.UNKNOWN, 0xFF0000, 90, 0, 0));
        assertNotEquals(Shade.argb(Column.UNKNOWN, 0, 0, 0, 0), Shade.argb(Column.VOID, 0, 0, 0, 0), "nothing there is not the same as not known");
    }

    @Test void aColumnKeepsItsColour() {
        for (int color = 1; color < 64; color++) for (int depth : new int[] {0, 1, 4, 8, 10}) {
            byte column = Column.of(color, depth);
            assertEquals(color, Column.color(column));
            assertNotEquals(Column.UNKNOWN, column);
            assertNotEquals(Column.VOID, column);
        }
        assertEquals(Column.VOID, Column.of(0, 0));
    }

    @Test void coloursDoNotOverflow() {
        assertEquals(0xFFFFFFFF, Shade.scale(0xFFFFFF, 1.1f));
        assertEquals(0xFF808000, Shade.scale(0xFFFF00, 0.5f));
    }
}
