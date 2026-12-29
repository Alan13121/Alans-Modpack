package dev.alan.mechanism;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** How an area is divided among those who work in it: in strips across its longer side, and those in fields when there are too many for strips. Every block is in just one share. */
public record Shares(Frame frame, int count) {
    /** Nobody works in a strip that is narrower than this. */
    private static final int NARROW = 4;

    /** Whose share a block is in, from 0 to count - 1. What lies outside belongs to the nearest one. */
    public int of(BlockPos pos) {
        if (count <= 1) return 0;
        boolean along = frame.size(Direction.Axis.X) >= frame.size(Direction.Axis.Z);
        Direction.Axis axis = along ? Direction.Axis.X : Direction.Axis.Z, other = along ? Direction.Axis.Z : Direction.Axis.X;
        int strips = Math.min(count, Math.max(frame.size(axis) / NARROW, (count + frame.size(other) - 1) / frame.size(other))), strip = part(pos, axis, strips);
        // The first strips have one more field if it does not come out even.
        int fields = count / strips, more = count % strips;
        return strip * fields + Math.min(strip, more) + part(pos, other, fields + (strip < more ? 1 : 0));
    }

    private int part(BlockPos pos, Direction.Axis axis, int parts) {
        int size = frame.size(axis);
        return Math.clamp(pos.get(axis) - frame.min().get(axis), 0, size - 1) * parts / size;
    }
}
