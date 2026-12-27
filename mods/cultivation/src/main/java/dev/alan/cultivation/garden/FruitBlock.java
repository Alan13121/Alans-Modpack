package dev.alan.cultivation.garden;

import dev.alan.cultivation.alchemy.Brewing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A ginseng fruit on its stem. A gentle hand picks it; knocked off, it slips into the earth and is gone. */
public final class FruitBlock extends Block {
    private static final VoxelShape SHAPE = Block.column(7, 3, 16);

    public FruitBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SpiritLogBlock.GROWN, true));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(SpiritLogBlock.GROWN); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) { return new ItemStack(GardenContent.FRUIT); }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        Brewing.give(server, new ItemStack(GardenContent.FRUIT));
        level.playSound(null, pos, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 1, 0.8f);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server) {
            burrow(server, pos, state);
            if (player instanceof ServerPlayer breaker) breaker.sendOverlayMessage(Component.translatable("cultivation.garden.fruit_gone"));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** It falls to the ground and digs itself in. */
    private static void burrow(ServerLevel level, BlockPos pos, BlockState state) {
        var ground = pos.mutable();
        for (int i = 0; i < 24 && level.getBlockState(ground.move(0, -1, 0)).isAir(); i++) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, ground.getY() + 0.5, pos.getZ() + 0.5, 2, 0.1, 0.3, 0.1, 0);
        var earth = level.getBlockState(ground);
        if (!earth.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, earth), pos.getX() + 0.5, ground.getY() + 1.1, pos.getZ() + 0.5, 24, 0.2, 0.1, 0.2, 0.1);
        level.playSound(null, ground, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 1, 1.4f);
    }
}
