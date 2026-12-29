package dev.alan.mechanism;

import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The order in which an area is dug out: from the top down, and every layer in strips, up one and down the next.
 * Whoever digs stands on what comes later, so that they never dig away their own ground: at the end they stand outside.
 */
public record Sweep(Frame frame) implements Comparator<BlockPos> {
    private static final int STRIP = 3;

    /** Smaller is sooner. */
    public long key(BlockPos pos) {
        boolean along = frame.size(Direction.Axis.X) >= frame.size(Direction.Axis.Z);
        int far = along ? pos.getX() - frame.min().getX() : pos.getZ() - frame.min().getZ(), side = along ? pos.getZ() - frame.min().getZ() : pos.getX() - frame.min().getX();
        int length = frame.size(along ? Direction.Axis.X : Direction.Axis.Z), strip = side / STRIP;
        if (strip % 2 == 1) far = length - 1 - far;
        return (((long) (frame.max().getY() - pos.getY()) << 16 | strip) << 16 | far) << 8 | side % STRIP;
    }

    @Override public int compare(BlockPos a, BlockPos b) { return Long.compare(key(a), key(b)); }
}
