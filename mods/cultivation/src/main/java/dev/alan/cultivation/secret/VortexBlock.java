package dev.alan.cultivation.secret;

import dev.alan.cultivation.pet.SpiritPet;
import dev.alan.cultivation.spell.Element;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What swirls in an open gate. Whoever walks into it comes out on the other side. */
public final class VortexBlock extends Block {
    /** The way the pane runs: across the doorway. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<Element> ELEMENT = EnumProperty.create("element", Element.class);
    private static final Map<Direction.Axis, VoxelShape> SHAPES = Shapes.rotateHorizontalAxis(Block.column(4, 16, 0, 16));

    public VortexBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(ELEMENT, Element.WOOD));
    }

    static BlockState of(Direction facing, Element element) { return SecretContent.VORTEX.defaultBlockState().setValue(AXIS, facing.getClockWise().getAxis()).setValue(ELEMENT, element); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(AXIS, ELEMENT); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPES.get(state.getValue(AXIS)); }
    @Override protected boolean skipRendering(BlockState state, BlockState neighbour, Direction direction) { return neighbour.is(this) || super.skipRendering(state, neighbour, direction); }

    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        if (entity instanceof ServerPlayer player) SecretRealms.touch(player, pos);
        else if (entity instanceof SpiritPet pet && pet.getControllingPassenger() instanceof ServerPlayer player) SecretRealms.touch(player, pos);
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean x = state.getValue(AXIS) == Direction.Axis.X;
        double off = 0.5 + (random.nextDouble() - 0.5) * 0.8, along = random.nextDouble();
        level.addParticle(new DustParticleOptions(state.getValue(ELEMENT).color, 0.8f), pos.getX() + (x ? along : off), pos.getY() + random.nextDouble(), pos.getZ() + (x ? off : along), 0, 0, 0);
    }
}
