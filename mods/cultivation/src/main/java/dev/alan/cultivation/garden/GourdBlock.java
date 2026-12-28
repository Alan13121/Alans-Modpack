package dev.alan.cultivation.garden;

import dev.alan.cultivation.alchemy.Brewing;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A gourd that hangs from its vine. */
public final class GourdBlock extends Block {
    private static final VoxelShape SHAPE = Block.column(12, 1, 16);
    public final Gourd gourd;

    public GourdBlock(Gourd gourd, BlockBehaviour.Properties properties) {
        super(properties);
        this.gourd = gourd;
        registerDefaultState(defaultBlockState().setValue(SpiritLogBlock.GROWN, true));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(SpiritLogBlock.GROWN); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) { return new ItemStack(GardenContent.GOURD_ITEMS.get(gourd)); }

    /** Picks it. The vine notices by itself. */
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        Brewing.give(server, new ItemStack(GardenContent.GOURD_ITEMS.get(gourd)));
        level.playSound(null, pos, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.7f);
        return InteractionResult.SUCCESS_SERVER;
    }
}
