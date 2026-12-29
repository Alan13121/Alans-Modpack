package dev.alan.mechanism;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class SweepTest {
    private static void walk(int x, int y, int z) {
        var frame = Frame.of(new BlockPos(-3, -60, 7), new BlockPos(-4 + x, -61 + y, 6 + z));
        var sweep = new Sweep(frame);
        var all = frame.all();
        all.sort(sweep);
        assertEquals(x * y * z, all.stream().map(sweep::key).collect(java.util.stream.Collectors.toCollection(HashSet::new)).size(), "every block has a turn of its own");
        for (int i = 1; i < all.size(); i++) {
            BlockPos before = all.get(i - 1), now = all.get(i);
            assertTrue(now.getY() <= before.getY(), "from the top down");
            if (now.getY() == before.getY()) assertTrue(before.distChessboard(now) <= 3, before + " to " + now + " is one step");
        }
    }

    @Test void fromTheTopDownWithoutJumps() {
        walk(1, 1, 1);
        walk(5, 4, 5);
        walk(16, 3, 7);
        walk(4, 2, 13);
        walk(64, 2, 64);
    }
}
