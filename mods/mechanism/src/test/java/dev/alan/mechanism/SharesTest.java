package dev.alan.mechanism;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class SharesTest {
    /** Everybody gets something, and nobody much more than the others. */
    private static void divide(int x, int z, int count) {
        var frame = Frame.of(new BlockPos(-5, 3, 9), new BlockPos(-6 + x, 5, 8 + z));
        var shares = new Shares(frame, count);
        int[] blocks = new int[count];
        for (BlockPos pos : frame.all()) blocks[shares.of(pos)]++;
        int fair = x * 3 * z / count;
        for (int one : blocks) assertTrue(one > 0 && one <= fair * 3, x + "x" + z + " by " + count + ": " + one + " where " + fair + " is fair");
    }

    @Test void everybodyGetsAPart() {
        for (int count : new int[] {1, 2, 3, 7, 16, 50}) {
            divide(64, 64, count);
            divide(64, 20, count);
            divide(20, 64, count);
        }
        divide(9, 9, 5);
        divide(4, 1, 2);
    }

    @Test void moreHandsThanBlocks() {
        var frame = Frame.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0));
        for (BlockPos pos : frame.all()) assertTrue(new Shares(frame, 9).of(pos) < 9);
    }

    @Test void sharesHangTogether() {
        var shares = new Shares(Frame.of(new BlockPos(0, 0, 0), new BlockPos(63, 0, 63)), 4);
        assertEquals(0, shares.of(new BlockPos(0, 0, 40)));
        assertEquals(0, shares.of(new BlockPos(15, 0, 3)));
        assertEquals(3, shares.of(new BlockPos(48, 0, 0)));
        assertEquals(3, shares.of(new BlockPos(99, 0, 99)));
    }
}
