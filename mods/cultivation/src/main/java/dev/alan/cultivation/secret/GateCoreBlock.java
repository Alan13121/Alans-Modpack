package dev.alan.cultivation.secret;

import dev.alan.cultivation.spell.Element;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

/** The heart of a gate, in the middle of its lintel. It knows its realm; taking it takes the whole gate along. */
public final class GateCoreBlock extends BaseEntityBlock {
    /** The way someone looks who walks in. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final EnumProperty<Element> ELEMENT = VortexBlock.ELEMENT;
    public static final IntegerProperty GRADE = IntegerProperty.create("grade", 1, 5);

    public GateCoreBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(ELEMENT, Element.WOOD).setValue(GRADE, 1));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, OPEN, ELEMENT, GRADE); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new GateCoreBlockEntity(pos, state); }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof GateCoreBlockEntity core) GateMenu.open(server, core);
        return InteractionResult.SUCCESS;
    }

    /** Only a pickaxe gets it out. */
    @Override protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return player.hasCorrectToolForDrops(state) ? super.getDestroyProgress(state, player, level, pos) : 0;
    }

    private static ItemStack item(BlockState state, BlockEntity entity) {
        var stack = new ItemStack(SecretContent.GATE_CORE);
        if (entity instanceof GateCoreBlockEntity core && core.realm() >= 0) stack.set(SecretContent.BOND, new GateBond(core.realm(), state.getValue(ELEMENT), state.getValue(GRADE)));
        return stack;
    }

    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) { return List.of(item(state, params.getOptionalParameter(LootContextParams.BLOCK_ENTITY))); }
    @Override protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) { return new ItemStack(this); }

    /** A realm must not get lost, not even to someone in creative mode. */
    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops() && level.getBlockEntity(pos) instanceof GateCoreBlockEntity core && core.realm() >= 0) {
            var drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, item(state, core));
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
