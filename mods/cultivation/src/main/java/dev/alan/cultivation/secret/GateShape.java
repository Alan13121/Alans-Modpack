package dev.alan.cultivation.secret;

import dev.alan.cultivation.spell.Element;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * What a gate is made of. The base is the middle block of the lowest step, on top of which the doorway begins; facing is the way someone
 * looks who walks in. The same gate always looks the same, so it can be told apart from what was built around it.
 */
public final class GateShape {
    /** The core sits this far above the base, in the middle of the lintel. */
    public static final int CORE = 4;
    /** For the message when there is not enough room. */
    public static final int WIDTH = 9, HEIGHT = 7, DEPTH = 3;
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private GateShape() {}

    private static BlockPos at(BlockPos base, Direction facing, int right, int up, int ahead) {
        return base.relative(facing.getClockWise(), right).above(up).relative(facing, ahead);
    }

    static BlockPos core(BlockPos base) { return base.above(CORE); }

    /** The nine blocks one walks through. */
    static List<BlockPos> doorway(BlockPos base, Direction facing) {
        var all = new ArrayList<BlockPos>();
        for (int up = 1; up <= 3; up++) for (int right = -1; right <= 1; right++) all.add(at(base, facing, right, up, 0));
        return all;
    }

    private static BlockState bricks(int right, int up) {
        return (switch (Math.floorMod(right * 7 + up * 3, 6)) {
            case 0, 3 -> Blocks.MOSSY_COBBLESTONE;
            case 1 -> Blocks.CRACKED_DEEPSLATE_BRICKS;
            default -> Blocks.DEEPSLATE_BRICKS;
        }).defaultBlockState();
    }

    /** Everything but the core and what is in the doorway. */
    static Map<BlockPos, BlockState> frame(BlockPos base, Direction facing) {
        var all = new LinkedHashMap<BlockPos, BlockState>();
        var stairs = Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState();
        for (int right = -4; right <= 4; right++) {
            boolean end = Math.abs(right) == 4;
            var slab = (right % 2 == 0 ? Blocks.DEEPSLATE_BRICK_SLAB : Blocks.MOSSY_COBBLESTONE_SLAB).defaultBlockState();
            all.put(at(base, facing, right, 0, 0), end ? stairs.setValue(StairBlock.FACING, right < 0 ? facing.getClockWise() : facing.getCounterClockWise()) : bricks(right, 0));
            all.put(at(base, facing, right, 0, -1), end ? slab : stairs.setValue(StairBlock.FACING, facing));
            all.put(at(base, facing, right, 0, 1), end ? slab : stairs.setValue(StairBlock.FACING, facing.getOpposite()));
        }
        for (int side : new int[] {-2, 2}) for (int up = 1; up <= 4; up++) all.put(at(base, facing, side, up, 0), up == 4 ? Blocks.CHISELED_DEEPSLATE.defaultBlockState() : bricks(side, up));
        for (int side : new int[] {-1, 1}) all.put(at(base, facing, side, 4, 0), Blocks.DEEPSLATE_TILES.defaultBlockState());
        // The beam; its right corner has crumbled.
        for (int right = -3; right <= 2; right++) all.put(at(base, facing, right, 5, 0), (right == 1 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES).defaultBlockState());
        all.put(at(base, facing, -3, 6, 0), Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing.getCounterClockWise()));
        for (int right = -2; right <= 0; right++) all.put(at(base, facing, right, 6, 0), Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
        // Vines on the front of the left pillar and at the broken end.
        var vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(facing), true);
        for (int up = 2; up <= 5; up++) all.put(at(base, facing, -2, up, -1), vine);
        for (int up = 4; up <= 5; up++) all.put(at(base, facing, 2, up, -1), vine);
        return all;
    }

    /** Stones lying about, where there is ground for them. */
    private static Map<BlockPos, BlockState> rubble(BlockPos base, Direction facing) {
        var all = new LinkedHashMap<BlockPos, BlockState>();
        all.put(at(base, facing, 5, 0, -1), Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState());
        all.put(at(base, facing, 5, 0, -2), Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState());
        all.put(at(base, facing, 6, 0, 1), Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
        all.put(at(base, facing, 4, 0, 2), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        all.put(at(base, facing, -5, 0, 1), Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState());
        all.put(at(base, facing, -6, 0, -1), Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState());
        return all;
    }

    private static boolean free(LevelReader level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return !level.isOutsideBuildHeight(pos) && state.getFluidState().isEmpty() && (state.isAir() || state.canBeReplaced());
    }

    /** Whether the whole gate has room here without replacing anything but air, grass and snow. */
    static boolean fits(LevelReader level, BlockPos base, Direction facing) {
        for (BlockPos pos : frame(base, facing).keySet()) if (!free(level, pos)) return false;
        for (BlockPos pos : doorway(base, facing)) if (!free(level, pos)) return false;
        return free(level, core(base));
    }

    /** Puts up everything but the core, as far as the places are wanted: while a world is generated only one chunk may be touched at a time. */
    static void build(LevelAccessor level, BlockPos base, Direction facing, Predicate<BlockPos> where) {
        frame(base, facing).forEach((pos, state) -> {
            if (where.test(pos)) level.setBlock(pos, state, FLAGS);
        });
        rubble(base, facing).forEach((pos, state) -> {
            if (where.test(pos) && free(level, pos) && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) level.setBlock(pos, state, FLAGS);
        });
    }

    /** Fills the doorway with the vortex of an element, or empties it. What someone built in there stays. */
    static void fill(LevelAccessor level, BlockPos base, Direction facing, @org.jspecify.annotations.Nullable Element element) {
        for (BlockPos pos : doorway(base, facing)) {
            var state = level.getBlockState(pos);
            if (element != null && (state.is(SecretContent.VORTEX) || free(level, pos))) level.setBlock(pos, VortexBlock.of(facing, element), Block.UPDATE_CLIENTS);
            else if (element == null && state.is(SecretContent.VORTEX)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Takes away what is left of a gate whose core is gone. */
    static void remove(LevelAccessor level, BlockPos base, Direction facing) {
        fill(level, base, facing, null);
        var parts = new LinkedHashMap<>(frame(base, facing));
        parts.putAll(rubble(base, facing));
        // The vines first: nothing should drop.
        parts.entrySet().stream().sorted(java.util.Comparator.comparing(e -> !e.getValue().is(Blocks.VINE))).forEach(e -> {
            if (level.getBlockState(e.getKey()).is(e.getValue().getBlock())) level.setBlock(e.getKey(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        });
    }
}
