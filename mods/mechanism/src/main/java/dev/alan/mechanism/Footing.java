package dev.alan.mechanism;

import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Where a puppet can stand. Never loads a chunk to find out. */
final class Footing {
    private Footing() {}

    private static boolean open(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }

    static boolean firm(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        // Farmland is a little lower than a whole block. Puppets are too light to trample it.
        return state.isFaceSturdy(level, pos, Direction.UP) || state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH);
    }

    /** @param feet the block its feet are in */
    static boolean stands(ServerLevel level, BlockPos feet) {
        return level.isLoaded(feet) && !level.isOutsideBuildHeight(feet.above()) && firm(level, feet.below()) && open(level, feet) && open(level, feet.above()) && level.isPositionEntityTicking(feet);
    }

    /** The best place in a box. @param cost of standing there; infinite if it will not do */
    static @Nullable BlockPos best(ServerLevel level, BlockPos from, BlockPos to, ToDoubleFunction<BlockPos> cost) {
        BlockPos best = null;
        double least = Double.POSITIVE_INFINITY;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            double price = cost.applyAsDouble(pos);
            if (price >= least || !stands(level, pos)) continue;
            least = price;
            best = pos.immutable();
        }
        return best;
    }
}
