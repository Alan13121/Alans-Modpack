package dev.alan.cultivation.grotto;

import dev.alan.cultivation.CultivationMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Builds the floating island ring by ring. Only air is ever replaced, so whatever a player built stays. */
final class Island {
    private static final int DEEPEST = 10;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private Island() {}

    /** Adds ring {@code ring} of an island that is going to be {@code target} blocks from centre to edge. */
    static void ring(ServerLevel level, Plot plot, int ring, int target) {
        for (int d = -ring; d < ring; d++) {
            column(level, plot, d, -ring, target);
            column(level, plot, d, ring - 1, target);
            if (d == -ring || d == ring - 1) continue;
            column(level, plot, -ring, d, target);
            column(level, plot, ring - 1, d, target);
        }
    }

    private static void column(ServerLevel level, Plot plot, int dx, int dz, int target) {
        // Thin at the edge, thick further in, with a ragged underside.
        int fromEdge = target - Plot.ring(dx, dz);
        int depth = Math.min(DEEPEST, 2 + fromEdge * 2) + Math.floorMod(dx * 7349 ^ dz * 9151, 3);
        var pos = new BlockPos.MutableBlockPos();
        for (int down = 0; down < depth; down++) {
            pos.set(plot.x() + dx, Plot.GROUND - down, plot.z() + dz);
            if (!level.getBlockState(pos).isAir()) continue;
            BlockState state = (down == 0 ? Blocks.GRASS_BLOCK : down < 4 ? Blocks.DIRT : Blocks.STONE).defaultBlockState();
            level.setBlock(pos, state, FLAGS);
        }
    }

    /** The pond and the tree of a new island. */
    static void scenery(ServerLevel level, Plot plot) {
        BlockPos pond = plot.centre().offset(-8, 0, -7);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (Math.abs(dx) + Math.abs(dz) > 3) continue;
            level.setBlock(pond.offset(dx, 0, dz), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(pond.offset(dx, -1, dz), Blocks.CLAY.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var cherry = level.registryAccess().lookupOrThrow(Registries.FEATURE).getOrThrow(TreeFeatures.CHERRY).value();
        // A tree may refuse a random shape; the plot number keeps the attempts the same every time.
        for (int attempt = 0; attempt < 10; attempt++)
            if (cherry.place(level, level.getChunkSource().getGenerator(), RandomSource.create(plot.index() * 31L + attempt), plot.centre().offset(7, 1, -8))) return;
        CultivationMod.LOG.warn("No tree on the island of plot {}", plot.index());
    }
}
