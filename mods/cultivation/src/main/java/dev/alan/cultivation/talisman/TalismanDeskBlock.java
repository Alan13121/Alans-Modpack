package dev.alan.cultivation.talisman;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The desk talismans are drawn at. */
public final class TalismanDeskBlock extends Block {
    private static final VoxelShape SHAPE = Block.column(16, 0, 13);

    public TalismanDeskBlock(BlockBehaviour.Properties properties) { super(properties); }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new TalismanMenu(id, inventory, ContainerLevelAccess.create(level, pos)), Component.translatable("block.cultivation.talisman_desk")));
        return InteractionResult.SUCCESS;
    }
}
