package dev.alan.mechanism;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Takes blocks out of the world and puts them back, without anybody else noticing until all of them are done. */
final class Swap {
    /** Nothing drops, no chest spills, no neighbour looks. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS | Block.UPDATE_SKIP_ON_PLACE;

    private Swap() {}

    static void remove(ServerLevel level, BlockPos pos) { level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET); }

    /** Puts back what has just been removed, as if nothing had been. */
    static void restore(ServerLevel level, Cells.Cell cell, BlockPos pos) {
        level.setBlock(pos, cell.state(), QUIET);
        if (cell.data() == null) return;
        BlockEntity inside = BlockEntity.loadStatic(pos, cell.state(), cell.data(), level.registryAccess());
        if (inside != null) level.setBlockEntity(inside);
    }

    static boolean free(ServerLevel level, BlockPos pos) {
        BlockState there = level.getBlockState(pos);
        return there.isAir() || there.canBeReplaced() && !there.hasBlockEntity();
    }

    /** Whether something would fall off if this block were gone. */
    static boolean holds(ServerLevel level, BlockPos pos, BlockPos next) {
        BlockState there = level.getBlockState(next), state = level.getBlockState(pos);
        if (there.isCollisionShapeFullBlock(level, next) || state.hasBlockEntity() || !there.canSurvive(level, next)) return false;
        int unseen = QUIET & ~Block.UPDATE_CLIENTS;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), unseen);
        boolean stays = there.canSurvive(level, next);
        level.setBlock(pos, state, unseen);
        return !stays;
    }

    static void place(ServerLevel level, Cells.Cell cell, BlockPos pos) {
        // Somebody built here in the meantime: they get it back.
        if (!free(level, pos)) level.destroyBlock(pos, true);
        restore(level, cell, pos);
        // A button that was pressed on the way has forgotten when to come out again.
        var block = cell.state().getBlock();
        if (block instanceof ButtonBlock || block instanceof BasePressurePlateBlock || block instanceof SwitchBlock) level.scheduleTick(pos, block, 10);
    }

    /** Now those around may look, and those at the rim as well. */
    static void neighbours(ServerLevel level, Group group, int offset) {
        for (Cells.Cell cell : group.cells().all) {
            BlockPos pos = cell.at(group.way(), offset);
            boolean rim = false;
            for (Direction side : Direction.values()) {
                if (group.cells().has(cell, side)) continue;
                rim = true;
                BlockPos next = pos.relative(side);
                BlockState now = level.getBlockState(pos);
                if (level.getBlockState(next).isAir()) continue;
                level.neighborShapeChanged(side.getOpposite(), next, pos, now, Block.UPDATE_ALL, Block.UPDATE_LIMIT);
                level.neighborChanged(next, now.getBlock(), null);
            }
            if (!rim) continue;
            BlockState now = level.getBlockState(pos);
            if (now.isAir()) continue;
            Block.updateOrDestroy(now, Block.updateFromNeighbourShapes(now, level, pos), level, pos, Block.UPDATE_ALL);
            level.neighborChanged(pos, now.getBlock(), null);
        }
    }
}
