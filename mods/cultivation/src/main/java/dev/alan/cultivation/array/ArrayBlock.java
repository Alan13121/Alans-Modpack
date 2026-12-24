package dev.alan.cultivation.array;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The middle of an array: either a plate, which becomes whatever is chosen on it, or a finished gathering array that needs nothing at all. */
public final class ArrayBlock extends BaseEntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final VoxelShape SHAPE = Block.column(14, 0, 2);
    /** Stars of a gathering array; 0 for the plate. */
    public final int star;

    public ArrayBlock(int star, BlockBehaviour.Properties properties) {
        super(properties);
        this.star = star;
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    /** Stars of the gathering array this item is, or 0. */
    public static int gatheringStar(ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.BlockItem item && item.getBlock() instanceof ArrayBlock block ? block.star : 0;
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(ACTIVE); }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ArrayBlockEntity(pos, state); }

    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ArrayContent.ENTITY, level.isClientSide() ? ArrayBlockEntity::clientTick : ArrayBlockEntity::serverTick);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof ArrayBlockEntity array) array.setOwner(player.getUUID());
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof ArrayBlockEntity array) {
            if (star == 0) ArrayMenu.open(server, array);
            else if (array.state().formed()) server.sendOverlayMessage(Component.translatable("cultivation.array.gathering_ready", ArrayType.gather(star), ArrayType.radius(star)));
            else server.sendOverlayMessage(Component.translatable("cultivation.array.forming", ArrayState.percent(array.state().rise())));
        }
        return InteractionResult.SUCCESS;
    }
}
