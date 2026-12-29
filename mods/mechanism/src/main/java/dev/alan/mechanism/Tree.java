package dev.alan.mechanism;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A tree that has grown, never a house of logs. @param logs from the top down @param leaves those that are its own @param plantings what to plant when it is gone */
record Tree(List<BlockPos> logs, List<BlockPos> leaves, List<Planting> plantings) {
    private static final int MOST_LOGS = 512, MOST_LEAVES = 4096, MOST_SEEN = 8192;
    /** A tree has at least one leaf for this many logs. */
    private static final int LOGS_PER_LEAF = 3;

    /** @param seen all logs that belong together with the first one, whether it is a tree or not @param inside whether a log may be cut there @return null if it is none, or cannot be cut without touching something else */
    static @Nullable Tree of(ServerLevel level, BlockPos first, Set<BlockPos> seen, Predicate<BlockPos> inside) {
        Block wood = level.getBlockState(first).getBlock();
        var logs = new ArrayList<BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        queue.add(first);
        seen.add(first);
        boolean good = true;
        while (!queue.isEmpty()) {
            BlockPos log = queue.poll();
            logs.add(log);
            if (logs.size() > MOST_SEEN) return null;
            good &= logs.size() <= MOST_LOGS;
            good = good && inside.test(log) && !Keep.kept(level, log, level.getBlockState(log));
            for (BlockPos near : BlockPos.betweenClosed(log.offset(-1, -1, -1), log.offset(1, 1, 1))) {
                if (seen.contains(near)) continue;
                if (!level.isLoaded(near)) {
                    good = false;
                    continue;
                }
                BlockState state = level.getBlockState(near);
                if (state.is(wood)) {
                    BlockPos next = near.immutable();
                    seen.add(next);
                    queue.add(next);
                } else if (near.distManhattan(log) == 1 && !wild(state)) good = false;
            }
        }
        if (!good) return null;

        // Every leaf knows how far it is from the nearest log. Those that say what we count are nearest to ours.
        var leaves = new ArrayList<BlockPos>();
        var known = new HashSet<BlockPos>(logs);
        List<BlockPos> edge = logs;
        Block foliage = null;
        for (int far = 1; far < LeavesBlock.DECAY_DISTANCE && !edge.isEmpty(); far++) {
            var next = new ArrayList<BlockPos>();
            for (BlockPos pos : edge) for (Direction side : Direction.values()) {
                BlockPos near = pos.relative(side);
                if (known.contains(near) || !level.isLoaded(near)) continue;
                BlockState state = level.getBlockState(near);
                if (!(state.getBlock() instanceof LeavesBlock)) continue;
                // Leaves that somebody has put there.
                if (state.getValue(LeavesBlock.PERSISTENT)) {
                    if (far == 1) return null;
                    continue;
                }
                if (state.getValue(LeavesBlock.DISTANCE) != far) continue;
                known.add(near);
                next.add(near);
                if (foliage == null) foliage = state.getBlock();
            }
            leaves.addAll(next);
            if (leaves.size() > MOST_LEAVES) return null;
            edge = next;
        }
        Block sapling = foliage == null ? null : sapling(foliage);
        if (sapling == null || leaves.size() < 4 || leaves.size() * LOGS_PER_LEAF < logs.size()) return null;

        var plantings = plantings(level, logs, sapling);
        if (plantings == null || plantings.size() > 1 && leaves.size() < 12 * plantings.size()) return null;
        logs.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).reversed().thenComparingLong(BlockPos::asLong));
        return new Tree(logs, leaves, plantings);
    }

    /** Where its trunks stand. @return null if they are thicker than any tree, like a wall */
    private static @Nullable List<Planting> plantings(ServerLevel level, List<BlockPos> logs, Block sapling) {
        BlockState state = sapling.defaultBlockState();
        var feet = new HashSet<BlockPos>();
        for (BlockPos log : logs) if (state.canSurvive(level, log)) feet.add(log);
        if (feet.isEmpty()) return null;
        var plantings = new ArrayList<Planting>();
        while (!feet.isEmpty()) {
            var trunk = new ArrayList<BlockPos>();
            var queue = new ArrayDeque<BlockPos>();
            queue.add(feet.iterator().next());
            feet.remove(queue.peek());
            while (!queue.isEmpty()) {
                BlockPos foot = queue.poll();
                trunk.add(foot);
                for (BlockPos near : BlockPos.betweenClosed(foot.offset(-1, -1, -1), foot.offset(1, 1, 1))) if (feet.remove(near)) queue.add(near.immutable());
            }
            int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
            Map<Integer, Integer> heights = new HashMap<>();
            for (BlockPos foot : trunk) {
                minX = Math.min(minX, foot.getX());
                maxX = Math.max(maxX, foot.getX());
                minZ = Math.min(minZ, foot.getZ());
                maxZ = Math.max(maxZ, foot.getZ());
                heights.merge(foot.getY(), 1, Integer::sum);
            }
            if (maxX - minX > 1 || maxZ - minZ > 1) return null;
            // Only four at one height make a thick tree; on a slope it becomes a thin one.
            if (trunk.size() == 4 && heights.size() == 1) plantings.add(new Planting(state, List.copyOf(trunk)));
            else if (!alwaysThick(sapling)) plantings.add(new Planting(state, List.of(trunk.getFirst())));
        }
        return plantings;
    }

    private static boolean alwaysThick(Block sapling) { return sapling == Blocks.DARK_OAK_SAPLING || sapling == Blocks.PALE_OAK_SAPLING; }

    /** The sapling that leaves drop, going by their names. Trees without one, such as those of cultivators, are not for cutting. */
    static @Nullable Block sapling(Block leaves) {
        if (leaves == Blocks.AZALEA_LEAVES || leaves == Blocks.FLOWERING_AZALEA_LEAVES) return Blocks.AZALEA;
        var id = BuiltInRegistries.BLOCK.getKey(leaves);
        if (!id.getPath().endsWith("_leaves")) return null;
        Block sapling = BuiltInRegistries.BLOCK.getValue(id.withPath(id.getPath().replace("_leaves", "_sapling")));
        return sapling.defaultBlockState().is(BlockTags.SAPLINGS) ? sapling : null;
    }

    /** What may stand next to a tree without anybody having put it there. */
    private static boolean wild(BlockState state) {
        return state.isAir() || state.canBeReplaced() || !state.getFluidState().isEmpty() || state.is(BlockTags.LOGS) && !stripped(state) || state.getBlock() instanceof LeavesBlock || state.is(BlockTags.SUBSTRATE_OVERWORLD)
            || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.SNOW) || WILD.contains(state.getBlock());
    }

    private static boolean stripped(BlockState state) { return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().startsWith("stripped_"); }

    private static final Set<Block> WILD = Set.of(Blocks.GRAVEL, Blocks.CLAY, Blocks.VINE, Blocks.COCOA, Blocks.BEE_NEST, Blocks.BROWN_MUSHROOM, Blocks.RED_MUSHROOM, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.RED_MUSHROOM_BLOCK, Blocks.MUSHROOM_STEM,
        Blocks.MOSS_CARPET, Blocks.PALE_MOSS_CARPET, Blocks.PALE_HANGING_MOSS, Blocks.SUGAR_CANE, Blocks.BAMBOO, Blocks.PUMPKIN, Blocks.MELON, Blocks.SWEET_BERRY_BUSH, Blocks.BIG_DRIPLEAF, Blocks.ICE, Blocks.PACKED_ICE, Blocks.FIREFLY_BUSH, Blocks.RESIN_CLUMP, Blocks.MANGROVE_ROOTS, Blocks.LILY_PAD);
}
