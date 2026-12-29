package dev.alan.mechanism;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** What can be harvested. Everything that is a crop to the game is one here too, so the herbs of cultivators need nothing of their own. */
final class Crops {
    private Crops() {}

    private static boolean tall(BlockState state) { return state.is(Blocks.SUGAR_CANE) || state.is(Blocks.CACTUS) || state.is(Blocks.BAMBOO); }

    /** By itself; see {@link #harvest} for what is around it. */
    static boolean ripe(BlockState state) {
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)
            || state.is(Blocks.NETHER_WART) && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE
            || state.is(Blocks.COCOA) && state.getValue(CocoaBlock.AGE) == CocoaBlock.MAX_AGE
            || state.is(Blocks.SWEET_BERRY_BUSH) && state.getValue(SweetBerryBushBlock.AGE) == SweetBerryBushBlock.MAX_AGE
            || state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN) || tall(state);
    }

    /** Whether to harvest it: the top of what grows tall, but never its foot, and only fruits that hang on their stem. */
    static boolean harvest(ServerLevel level, BlockPos pos, BlockState state) {
        if (!ripe(state)) return false;
        if (tall(state)) return level.getBlockState(pos.below()).is(state.getBlock()) && !level.getBlockState(pos.above()).is(state.getBlock());
        if (!state.is(Blocks.MELON) && !state.is(Blocks.PUMPKIN)) return true;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos stem = pos.relative(side);
            if (!level.isLoaded(stem)) return false;
            BlockState there = level.getBlockState(stem);
            if (there.getBlock() instanceof AttachedStemBlock && there.getValue(AttachedStemBlock.FACING) == side.getOpposite()) return true;
        }
        return false;
    }

    /** What is there after it has been planted again, or null for what grows back by itself. */
    static @Nullable BlockState fresh(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) return crop.getStateForAge(0);
        if (state.is(Blocks.NETHER_WART)) return state.setValue(NetherWartBlock.AGE, 0);
        return state.is(Blocks.COCOA) ? state.setValue(CocoaBlock.AGE, 0) : null;
    }

    /** What is left of a bush that is only picked. */
    static @Nullable BlockState picked(BlockState state) { return state.is(Blocks.SWEET_BERRY_BUSH) ? state.setValue(SweetBerryBushBlock.AGE, 1) : null; }
}
