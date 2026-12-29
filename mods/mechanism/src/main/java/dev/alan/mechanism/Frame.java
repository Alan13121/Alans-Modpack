package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.stream.LongStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** The box around the blocks of a mechanism where they are at home. @param skipped those in it that do not belong to it, see {@link #index} */
public record Frame(BlockPos min, BlockPos max, BitSet skipped) {
    public static final int MOST_SIDE = 32;
    private static final Codec<BitSet> BITS = Codec.LONG_STREAM.xmap(longs -> BitSet.valueOf(longs.toArray()), bits -> LongStream.of(bits.toLongArray()));
    public static final Codec<Frame> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("min").forGetter(Frame::min), BlockPos.CODEC.fieldOf("max").forGetter(Frame::max),
        BITS.optionalFieldOf("skipped", new BitSet()).forGetter(Frame::skipped)).apply(i, Frame::new));

    public static Frame of(BlockPos a, BlockPos b) { return new Frame(BlockPos.min(a, b), BlockPos.max(a, b), new BitSet()); }

    public int size(Direction.Axis axis) { return max.get(axis) - min.get(axis) + 1; }
    public boolean fits() {
        for (var axis : Direction.Axis.VALUES) if (size(axis) < 1 || size(axis) > MOST_SIDE) return false;
        return true;
    }

    public boolean inside(BlockPos pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX() && pos.getY() >= min.getY() && pos.getY() <= max.getY() && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }
    private int index(BlockPos pos) {
        return ((pos.getY() - min.getY()) * size(Direction.Axis.Z) + pos.getZ() - min.getZ()) * size(Direction.Axis.X) + pos.getX() - min.getX();
    }
    /** The block that belongs to a bit of {@link #skipped}. */
    public BlockPos at(int index) {
        int x = size(Direction.Axis.X), z = size(Direction.Axis.Z);
        return min.offset(index % x, index / x / z, index / x % z);
    }
    public boolean has(BlockPos pos) { return inside(pos) && !skipped.get(index(pos)); }

    /** Takes one out, or back in. */
    public Frame flip(BlockPos pos) {
        if (!inside(pos)) return this;
        var bits = (BitSet) skipped.clone();
        bits.flip(index(pos));
        return new Frame(min, max, bits);
    }

    /** The same with other corners; what had been taken out stays out. */
    public Frame resized(BlockPos a, BlockPos b) {
        var frame = of(a, b);
        if (skipped.isEmpty()) return frame;
        for (BlockPos pos : BlockPos.betweenClosed(frame.min, frame.max)) if (inside(pos) && skipped.get(index(pos))) frame.skipped.set(frame.index(pos));
        return frame;
    }

    public List<BlockPos> all() {
        var all = new ArrayList<BlockPos>();
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) if (!skipped.get(index(pos))) all.add(pos.immutable());
        return all;
    }

    public boolean meets(Frame other) {
        for (var axis : Direction.Axis.VALUES) if (max.get(axis) < other.min.get(axis) || other.max.get(axis) < min.get(axis)) return false;
        return true;
    }

    /** Whether a block belongs to both. */
    public boolean shares(Frame other) {
        if (!meets(other)) return false;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.max(min, other.min), BlockPos.min(max, other.max))) if (has(pos) && other.has(pos)) return true;
        return false;
    }
}
