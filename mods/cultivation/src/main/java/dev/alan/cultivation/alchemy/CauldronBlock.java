package dev.alan.cultivation.alchemy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A cauldron to brew pills in. It keeps nothing inside: herbs come from the inventory, elements from the ding. */
public final class CauldronBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(Block.column(12, 0, 3), Block.column(14, 3, 13));
    public final CauldronType type;

    public CauldronBlock(CauldronType type, BlockBehaviour.Properties properties) {
        super(properties);
        this.type = type;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server)
            AlchemyMenu.open(server, type, p -> p.level() == level && level.getBlockState(pos).is(this) && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) < 64);
        return InteractionResult.SUCCESS;
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5, z = pos.getZ() + 0.5;
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, x + random.nextDouble() * 0.4 - 0.2, pos.getY() + 0.95, z + random.nextDouble() * 0.4 - 0.2, 0, 0.03, 0);
        if (random.nextInt(2) == 0) level.addParticle(type == CauldronType.DARK_ICE ? ParticleTypes.SNOWFLAKE : type.grade == 7 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME,
            x + random.nextDouble() * 0.5 - 0.25, pos.getY() + 0.08, z + random.nextDouble() * 0.5 - 0.25, 0, 0.005, 0);
    }
}
