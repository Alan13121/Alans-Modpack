package dev.alan.cultivation.garden;

import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The spirit root: where a plant was put into the ground, and what looks after every block of it. */
public final class SpiritRootBlock extends BaseEntityBlock {
    /** How large the plant stands there, which may be less than it has grown. */
    public static final EnumProperty<PlantStage> STAGE = EnumProperty.create("stage", PlantStage.class);
    private static final VoxelShape MOUND = Block.column(10, 0, 5), STEM = Block.column(8, 0, 16);
    /** Shows the almanac; set by the client. */
    public static Runnable openAlmanac = () -> {};
    public final Plant plant;

    public SpiritRootBlock(Plant plant, BlockBehaviour.Properties properties) {
        super(properties);
        this.plant = plant;
        registerDefaultState(stateDefinition.any().setValue(STAGE, PlantStage.SEED));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(STAGE); }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(STAGE)) {
            case SEED -> MOUND;
            case SEEDLING -> STEM;
            default -> Shapes.block();
        };
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SpiritRootBlockEntity(pos, state); }

    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, GardenContent.ROOT_ENTITY, SpiritRootBlockEntity::serverTick);
    }

    @Override protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) { return new ItemStack(GardenContent.SEEDS.get(plant)); }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) {
            if (level.isClientSide()) openAlmanac.run();
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof SpiritRootBlockEntity root) root.touch(server, pos);
        return InteractionResult.SUCCESS;
    }

    /** Spirit stones and inner cores make it grow. */
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!Feeding.isFood(stack)) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof SpiritRootBlockEntity root) Feeding.feed(server, root, stack);
        return InteractionResult.SUCCESS;
    }
}
