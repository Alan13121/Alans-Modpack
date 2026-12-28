package dev.alan.cultivation.garden;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.Direction;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Wood of a spirit plant. */
public final class SpiritLogBlock extends RotatedPillarBlock {
    /** Whether a root put the block there. What a player places is false, so the two are never mistaken for each other. */
    public static final BooleanProperty GROWN = BooleanProperty.create("grown");

    /** Pixels across; a stalk is thinner than a trunk. */
    private final Map<Direction.Axis, VoxelShape> shapes;

    public SpiritLogBlock(int width, BlockBehaviour.Properties properties) {
        super(properties);
        shapes = Shapes.rotateAllAxis(Block.cube(width, width, 16));
        registerDefaultState(defaultBlockState().setValue(GROWN, false));
    }

    /** Whether some root has put this block where it is. */
    public static boolean grown(BlockState state) { return state.hasProperty(GROWN) && state.getValue(GROWN); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(GROWN);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return shapes.get(state.getValue(AXIS)); }

    /** With an empty hand only: everything else is there to build with. */
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return touch(state, pos, player);
    }

    /** Picks what is ripe, or says how the plant is doing. */
    static InteractionResult touch(BlockState state, BlockPos pos, Player player) {
        if (!grown(state) || !player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            var root = Garden.owner(server.level(), pos);
            if (root != null) root.touch(server, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
