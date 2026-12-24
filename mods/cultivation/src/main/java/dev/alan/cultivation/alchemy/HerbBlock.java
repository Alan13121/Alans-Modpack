package dev.alan.cultivation.alchemy;

import dev.alan.cultivation.CultivationMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A spirit herb. Its own seed: planted on nearly any ground, it ripens in any light. */
public final class HerbBlock extends CropBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    private static final TagKey<Block> SOIL = TagKey.create(Registries.BLOCK, CultivationMod.id("herb_soil"));
    private static final VoxelShape[] SHAPES = Block.boxes(3, age -> Block.column(12, 0, 5 + age * 3));

    public HerbBlock(BlockBehaviour.Properties properties) { super(properties); }

    @Override protected IntegerProperty getAgeProperty() { return AGE; }
    @Override public int getMaxAge() { return 3; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(AGE); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPES[getAge(state)]; }
    @Override protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) { return state.is(SOIL); }
    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) { return mayPlaceOn(level.getBlockState(pos.below()), level, pos.below()); }
    @Override protected int getBonemealAgeIncrease(Level level) { return 1; }
    @Override protected ItemLike getBaseSeedId() { return this; }

    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) == 0) growCrops(level, pos, state);
    }
}
