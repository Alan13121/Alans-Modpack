package dev.alan.mechanism;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class FrameTest {
    private static final Frame FRAME = Frame.of(new BlockPos(3, 5, -2), new BlockPos(0, 1, 1));

    private static Mechanism mechanism(Frame frame, Kind kind, int at) {
        return new Mechanism(1, new UUID(0, 0), null, frame, Mechanism.Plan.usual("", kind, frame), Triggers.PLAIN, new Mechanism.State(at, at, false, List.of(), false));
    }

    @Test void cornersInAnyOrder() {
        assertEquals(new BlockPos(0, 1, -2), FRAME.min());
        assertEquals(4 * 5 * 4, FRAME.all().size());
    }

    @Test void leavesOutSingleBlocks() {
        var pos = new BlockPos(2, 3, 0);
        var frame = FRAME.flip(pos);
        assertFalse(frame.has(pos));
        assertEquals(pos, frame.at(frame.skipped().nextSetBit(0)));
        assertTrue(FRAME.has(pos), "the old one stays as it is");
        assertTrue(frame.flip(pos).has(pos));
        var larger = frame.resized(new BlockPos(-3, 0, -5), new BlockPos(6, 9, 4));
        assertFalse(larger.has(pos));
        assertEquals(1, larger.skipped().cardinality());
    }

    @Test void sharesOnlyRealBlocks() {
        var pos = new BlockPos(3, 5, 1);
        var other = Frame.of(pos, pos.offset(2, 2, 2));
        assertTrue(FRAME.shares(other));
        assertFalse(FRAME.flip(pos).shares(other));
        assertTrue(FRAME.flip(pos).meets(other));
    }

    @Test void limits() {
        assertTrue(Frame.of(BlockPos.ZERO, new BlockPos(31, 0, 0)).fits());
        assertFalse(Frame.of(BlockPos.ZERO, new BlockPos(32, 0, 0)).fits());
        assertEquals("too_large", mechanism(Frame.of(BlockPos.ZERO, new BlockPos(0, 32, 0)), Kind.SLIDE, 0).problem());
    }

    @Test void halvesGoApart() {
        for (int wide = 1; wide <= 5; wide++) {
            var door = mechanism(Frame.of(BlockPos.ZERO, new BlockPos(wide - 1, 2, 0)), Kind.SPLIT, 0);
            assertEquals((wide + 1) / 2, door.plan().distance());
            int far = 0;
            for (int x = 0; x < wide; x++) if (door.way(new BlockPos(x, 0, 0)) == Direction.EAST) far++;
            assertEquals(wide / 2, far);
        }
    }

    @Test void bridgesRestWhereTheyLie() {
        var frame = Frame.of(BlockPos.ZERO, new BlockPos(5, 0, 1));
        assertTrue(mechanism(frame, Kind.BRIDGE, 0).open());
        assertFalse(mechanism(frame, Kind.BRIDGE, 6).open());
        assertEquals(0, mechanism(frame, Kind.BRIDGE, 6).place(true));
        assertFalse(mechanism(frame, Kind.SLIDE, 0).open());
        assertEquals(6, mechanism(frame, Kind.SLIDE, 0).place(true));
    }

    @Test void usualPlansAreAllowed() {
        for (Kind kind : Kind.values()) assertEquals("", mechanism(FRAME, kind, 0).problem(), kind.name());
    }
}
