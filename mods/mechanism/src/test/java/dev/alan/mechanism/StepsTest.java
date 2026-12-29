package dev.alan.mechanism;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class StepsTest {
    private static Frame frame(int wide, int deep) { return Frame.of(new BlockPos(3, 10, -7), new BlockPos(2 + wide, 10, -8 + deep)); }
    private static int step(Frame frame, int distance, int turn, int x, int z) { return Steps.of(frame, distance, turn, frame.min().offset(x, 0, z)); }

    @Test void eachBlockOfTheRimIsOneStep() {
        var frame = frame(3, 3);
        assertEquals(8, Steps.length(frame));
        int[][] rim = {{0, 0}, {1, 0}, {2, 0}, {2, 1}, {2, 2}, {1, 2}, {0, 2}, {0, 1}};
        for (int i = 0; i < 8; i++) assertEquals(i + 1, step(frame, 8, 0, rim[i][0], rim[i][1]));
        assertEquals(0, step(frame, 8, 0, 1, 1), "the pillar stays");
    }

    @Test void itBeginsAtAnyCornerEitherWay() {
        int[][] corners = {{0, 0}, {4, 0}, {4, 3}, {0, 3}};
        var frame = frame(5, 4);
        for (int turn = 0; turn < Steps.TURNS; turn++) {
            assertEquals(1, step(frame, Steps.length(frame), turn, corners[turn % 4][0], corners[turn % 4][1]), "turn " + turn);
            // Every step is there once along the rim, and next to the one before.
            int[] last = null;
            for (int want = 1; want <= Steps.length(frame); want++) {
                int[] found = null;
                for (int x = 0; x < 5; x++) for (int z = 0; z < 4; z++) if ((x % 4 == 0 || z % 3 == 0) && step(frame, Steps.length(frame), turn, x, z) == want) {
                    assertNull(found);
                    found = new int[] {x, z};
                }
                assertNotNull(found);
                if (last != null) assertEquals(1, Math.abs(found[0] - last[0]) + Math.abs(found[1] - last[1]));
                last = found;
            }
        }
        assertNotEquals(step(frame, 14, 0, 1, 0), step(frame, 14, 4, 1, 0));
    }

    @Test void fewerStepsAreWiderAndNoneIsLeftOut() {
        for (int wide = 1; wide <= 7; wide++) for (int deep = 1; deep <= 7; deep++) for (int turn = 0; turn < Steps.TURNS; turn++) {
            var frame = frame(wide, deep);
            for (int distance = 1; distance <= Steps.length(frame); distance++) {
                var seen = new java.util.BitSet();
                for (int x = 0; x < wide; x++) for (int z = 0; z < deep; z++) {
                    int step = step(frame, distance, turn, x, z);
                    assertTrue(step >= 0 && step <= distance);
                    if (step > 0) seen.set(step);
                }
                assertEquals(distance, seen.cardinality(), wide + "x" + deep + " in " + distance);
            }
        }
    }

    @Test void aNarrowFloorIsAStraightFlight() {
        var frame = frame(2, 6);
        assertTrue(Steps.straight(frame));
        for (int z = 0; z < 6; z++) for (int x = 0; x < 2; x++) {
            assertEquals(z + 1, step(frame, 6, 0, x, z));
            assertEquals(6 - z, step(frame, 6, 1, x, z));
        }
        assertFalse(Steps.straight(frame(2, 2)));
        assertEquals(1, step(frame(1, 1), 1, 0, 0, 0));
    }
}
