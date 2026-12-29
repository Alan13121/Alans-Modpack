package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** A whole block that sets mechanisms going, however far away they are. It can look like any other block and so be part of a wall or floor. */
public final class SwitchBlock extends BaseEntityBlock {
    public enum Type {
        /** Pressed once. */ BUTTON,
        /** While somebody stands on it. */ PLATE,
        /** On or off. */ LEVER;
        public String id() { return "hidden_" + name().toLowerCase(Locale.ROOT); }
    }

    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public final Type type;

    public SwitchBlock(Type type, Properties properties) {
        super(properties);
        this.type = type;
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(POWERED); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SwitchBlockEntity(pos, state); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    /** Whether a block is whole enough for others to look like it. */
    public static boolean canLookLike(BlockState state, Level level, BlockPos pos) {
        return state.getRenderShape() == RenderShape.MODEL && !(state.getBlock() instanceof SwitchBlock) && state.isCollisionShapeFullBlock(level, pos);
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        // Only the first time, so that a hidden button can still be pressed with a block in the hand.
        if (stack.getItem() instanceof BlockItem item && level.getBlockEntity(pos) instanceof SwitchBlockEntity entity && entity.look() == null) {
            BlockState look = item.getBlock().getStateForPlacement(new BlockPlaceContext(player, hand, stack, hit));
            if (look == null) look = item.getBlock().defaultBlockState();
            if (canLookLike(look, level, pos)) {
                if (!level.isClientSide()) {
                    entity.look(look);
                    level.playSound(null, pos, look.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8f, 1);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (type == Type.PLATE) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (type == Type.LEVER) set(server, pos, state, !state.getValue(POWERED), (ServerPlayer) player);
        else if (!state.getValue(POWERED)) {
            set(server, pos, state, true, (ServerPlayer) player);
            level.scheduleTick(pos, this, 10);
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (type == Type.PLATE && entity instanceof LivingEntity && !state.getValue(POWERED) && level instanceof ServerLevel server) {
            set(server, pos, state, true, entity instanceof ServerPlayer player ? player : null);
            level.scheduleTick(pos, this, 10);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (type == Type.LEVER || !state.getValue(POWERED)) return;
        if (type == Type.PLATE && !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).move(0, 0.5, 0).deflate(0.05, 0, 0.05), entity -> !entity.isSpectator()).isEmpty()) level.scheduleTick(pos, this, 5);
        else set(level, pos, state, false, null);
    }

    private void set(ServerLevel level, BlockPos pos, BlockState state, boolean on, @Nullable ServerPlayer player) {
        level.setBlockAndUpdate(pos, state.setValue(POWERED, on));
        level.playSound(null, pos, SoundEvents.BAMBOO_WOOD_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5f, on ? 0.8f : 0.6f);
        if (level.getBlockEntity(pos) instanceof SwitchBlockEntity entity) Switches.pressed(level, entity, type, on, player);
    }

    static final Codec<List<Integer>> LINKS = Codec.INT.listOf(0, 256);
}
