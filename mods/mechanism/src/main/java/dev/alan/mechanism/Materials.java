package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.PushReaction;
import org.jspecify.annotations.Nullable;

/** What it takes to put a block somewhere: no less than a player would need, and nothing that a player could not. */
final class Materials {
    /** Blocks that nobody gets hold of outside of creative mode. */
    static final TagKey<Block> UNBUILDABLE = TagKey.create(Registries.BLOCK, MechanismsMod.id("unbuildable"));

    /** @param back what is left over, such as an empty bucket */
    record Part(Item item, int count, @Nullable Item back) {}

    /** When it is the turn of a block: walls first, then what flows, then what needs something to hold on to. */
    static final int SOLID = 0, FLUID = 1, LATE = 2;

    /** These say what has happened to a block or what is in it, not what it is. */
    private static final Set<String> PASSING = Set.of("age", "honey_level", "charges", "bites", "moisture", "stage", "hatch", "power", "dusted", "vault_state", "trial_spawner_state", "ominous", "powered", "triggered", "extended", "enabled", "locked",
        "occupied", "has_book", "has_record", "has_bottle_0", "has_bottle_1", "has_bottle_2", "crafting", "unstable", "attached", "disarmed", "eye", "berries", "natural", "slot_0_occupied", "slot_1_occupied", "slot_2_occupied", "slot_3_occupied",
        "slot_4_occupied", "slot_5_occupied", "tilt", "sculk_sensor_phase", "shrieking", "can_summon", "bloom", "creaking_heart_state", "cracked", "hydration", "map", "level");

    private static final Map<BlockState, List<Part>> COSTS = new ConcurrentHashMap<>();
    private static final List<Part> NONE = List.of();
    private static final Map<Block, String> KINDS = new IdentityHashMap<>();

    private Materials() {}

    static void clear() {
        COSTS.clear();
        KINDS.clear();
    }

    // --- what goes into a blueprint

    /** The block as it is when it is new. Air for what is not a block of its own. */
    static BlockState tidy(BlockState state) {
        Block block = state.getBlock();
        if (state.isAir() || block instanceof BaseFireBlock || block instanceof PistonHeadBlock || block instanceof MovingPistonBlock) return Blocks.AIR.defaultBlockState();
        if (block instanceof BubbleColumnBlock) return Blocks.WATER.defaultBlockState();
        if (block instanceof LiquidBlock) return state.getFluidState().isSource() ? state : Blocks.AIR.defaultBlockState();
        // Carpets of moss climb up walls by themselves.
        if (block instanceof MossyCarpetBlock && !state.getValue(BlockStateProperties.BOTTOM)) return Blocks.AIR.defaultBlockState();
        if (block instanceof PitcherCropBlock && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) return Blocks.AIR.defaultBlockState();
        if (block instanceof AttachedStemBlock) return (block == Blocks.ATTACHED_PUMPKIN_STEM ? Blocks.PUMPKIN_STEM : Blocks.MELON_STEM).defaultBlockState();
        for (Property<?> property : state.getProperties()) {
            String name = property.getName();
            if (PASSING.contains(name) && !(block instanceof LeverBlock) || name.equals("lit") && !(block instanceof CampfireBlock || block instanceof AbstractCandleBlock || block instanceof CopperBulbBlock)) state = fresh(state, property);
        }
        if (block instanceof LayeredCauldronBlock) state = state.setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL);
        if (state.hasProperty(BlockStateProperties.PERSISTENT)) state = state.setValue(BlockStateProperties.PERSISTENT, true);
        return state;
    }

    private static <T extends Comparable<T>> BlockState fresh(BlockState state, Property<T> property) { return state.setValue(property, state.getBlock().defaultBlockState().getValue(property)); }

    // --- blocks that take two places

    /** Where the other half of it is; null if it has none. */
    static @Nullable Direction other(BlockState state) {
        if (state.hasProperty(BlockStateProperties.BED_PART) && state.getBlock() instanceof HorizontalDirectionalBlock) {
            Direction way = state.getValue(HorizontalDirectionalBlock.FACING);
            return state.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT ? way : way.getOpposite();
        }
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && !(state.getBlock() instanceof PitcherCropBlock)) return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN;
        return state.getBlock() instanceof BenchBlock ? BenchBlock.toOther(state) : null;
    }

    /** Whether this is the half that comes along with the other one. */
    static boolean second(BlockState state) {
        if (other(state) == null) return false;
        if (state.hasProperty(BlockStateProperties.BED_PART)) return state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD;
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
        return state.getValue(BenchBlock.PART) == BenchBlock.Part.RIGHT;
    }

    // --- what it costs

    /** What one needs for it, nothing for air and for second halves; null if it cannot be done. */
    static @Nullable List<Part> cost(BlockState state) {
        var cost = COSTS.computeIfAbsent(state, Materials::reckon);
        return cost == IMPOSSIBLE ? null : cost;
    }

    private static final List<Part> IMPOSSIBLE = new ArrayList<>();

    private static List<Part> reckon(BlockState state) {
        Block block = state.getBlock();
        if (state.isAir() || second(state)) return NONE;
        if (block instanceof LiquidBlock) return bucket(state);
        if (block instanceof GameMasterBlock || state.is(UNBUILDABLE) || state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) < 0) return IMPOSSIBLE;
        var parts = new ArrayList<Part>();
        if (block instanceof FlowerPotBlock pot && pot.getPotted() != Blocks.AIR) {
            parts.add(new Part(Items.FLOWER_POT, 1, null));
            if (!add(parts, pot.getPotted(), 1)) return IMPOSSIBLE;
        } else if (block instanceof CandleCakeBlock) {
            parts.add(new Part(Items.CAKE, 1, null));
            if (!add(parts, candle(block), 1)) return IMPOSSIBLE;
        } else if (block == Blocks.WATER_CAULDRON || block == Blocks.LAVA_CAULDRON || block == Blocks.POWDER_SNOW_CAULDRON) {
            parts.add(new Part(Items.CAULDRON, 1, null));
            parts.add(new Part(block == Blocks.WATER_CAULDRON ? Items.WATER_BUCKET : block == Blocks.LAVA_CAULDRON ? Items.LAVA_BUCKET : Items.POWDER_SNOW_BUCKET, 1, Items.BUCKET));
        } else if (block == Blocks.POWDER_SNOW) parts.add(new Part(Items.POWDER_SNOW_BUCKET, 1, Items.BUCKET));
        else if (block == Blocks.FARMLAND || block == Blocks.DIRT_PATH) parts.add(new Part(Items.DIRT, 1, null));
        else if (block == Blocks.TALL_GRASS) parts.add(new Part(Items.SHORT_GRASS, 2, null));
        else if (block == Blocks.LARGE_FERN) parts.add(new Part(Items.FERN, 2, null));
        else if (block == Blocks.TALL_SEAGRASS) {
            parts.add(new Part(Items.SEAGRASS, 2, null));
            // There is water in both halves.
            parts.addAll(bucket(state));
        }
        else if (block == Blocks.BAMBOO_SAPLING) parts.add(new Part(Items.BAMBOO, 1, null));
        else if (block == Blocks.KELP_PLANT) parts.add(new Part(Items.KELP, 1, null));
        else if (block == Blocks.BIG_DRIPLEAF_STEM) parts.add(new Part(Items.BIG_DRIPLEAF, 1, null));
        else if (block == Blocks.CAVE_VINES || block == Blocks.CAVE_VINES_PLANT) parts.add(new Part(Items.GLOW_BERRIES, 1, null));
        else if (block == Blocks.WEEPING_VINES_PLANT) parts.add(new Part(Items.WEEPING_VINES, 1, null));
        else if (block == Blocks.TWISTING_VINES_PLANT) parts.add(new Part(Items.TWISTING_VINES, 1, null));
        else if (!add(parts, block, many(state))) return IMPOSSIBLE;
        // Whatever stands in water brings it along.
        if (state.getFluidState().is(Fluids.WATER)) parts.addAll(bucket(state));
        return List.copyOf(parts);
    }

    private static List<Part> bucket(BlockState state) {
        Item bucket = state.getFluidState().getType().getBucket();
        return bucket == Items.AIR ? IMPOSSIBLE : List.of(new Part(bucket, 1, Items.BUCKET));
    }

    private static boolean add(List<Part> parts, @Nullable Block block, int count) {
        Item item = block == null ? Items.AIR : block.asItem();
        if (item != Items.AIR) parts.add(new Part(item, count, null));
        return item != Items.AIR;
    }

    private static @Nullable Block candle(Block cake) {
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(cake);
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(id.withPath(id.getPath().replace("_cake", "")));
    }

    /** How many of its item are in one block. */
    static int many(BlockState state) {
        if (state.hasProperty(BlockStateProperties.SLAB_TYPE)) return state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE ? 2 : 1;
        for (IntegerProperty property : new IntegerProperty[] {BlockStateProperties.CANDLES, BlockStateProperties.PICKLES, BlockStateProperties.EGGS, BlockStateProperties.LAYERS, BlockStateProperties.FLOWER_AMOUNT, BlockStateProperties.SEGMENT_AMOUNT})
            if (state.hasProperty(property)) return state.getValue(property);
        if (state.getBlock() instanceof MultifaceBlock || state.getBlock() instanceof VineBlock) {
            int faces = 0;
            for (Property<?> property : state.getProperties()) if (!property.getName().equals("waterlogged") && state.getValue(property) == Boolean.TRUE) faces++;
            return Math.max(1, faces);
        }
        return 1;
    }

    static int turn(BlockState state) {
        if (state.getBlock() instanceof LiquidBlock) return FLUID;
        return state.getPistonPushReaction() == PushReaction.POPPED || state.getBlock() instanceof BaseRailBlock || state.getBlock() instanceof FallingBlock || state.getBlock() instanceof DiodeBlock ? LATE : SOLID;
    }

    // --- whether it is there already

    /** Whether somebody who wants the one would be content with the other. */
    static boolean same(BlockState wanted, BlockState there) {
        if (wanted == there) return true;
        if (wanted.getBlock() instanceof LiquidBlock) return there.getFluidState().isSource() && there.getFluidState().getType() == wanted.getFluidState().getType();
        return (wanted.getBlock() == there.getBlock() || !there.isAir() && kind(wanted.getBlock()).equals(kind(there.getBlock()))) && many(wanted) == many(there);
    }

    /** Blocks turn into others by themselves: grass spreads and dies, copper gets old, stems find their pumpkin. */
    private static String kind(Block block) {
        return KINDS.computeIfAbsent(block, b -> {
            var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b);
            String path = id.getPath();
            if (Set.of("grass_block", "dirt", "farmland", "dirt_path", "mycelium", "podzol").contains(path)) return "dirt";
            for (String age : new String[] {"exposed_", "weathered_", "oxidized_", "attached_"}) path = path.replace(age, "");
            if (path.equals("copper_block")) path = "copper";
            if (path.equals("waxed_copper_block")) path = "waxed_copper";
            for (String plant : new String[] {"kelp", "cave_vines", "weeping_vines", "twisting_vines"}) if (path.equals(plant + "_plant")) path = plant;
            if (path.equals("big_dripleaf_stem")) path = "big_dripleaf";
            if (path.equals("bamboo_sapling")) path = "bamboo";
            if (path.endsWith("concrete_powder")) path = path.replace("_powder", "");
            return id.getNamespace() + ":" + path;
        });
    }
}
