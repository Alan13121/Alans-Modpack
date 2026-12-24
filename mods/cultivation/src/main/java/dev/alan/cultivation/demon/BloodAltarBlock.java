package dev.alan.cultivation.demon;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Where one falls to the demonic path, creatures are bled and the avatar is shaped. Low enough for every creature to walk onto. */
public final class BloodAltarBlock extends Block {
    private static final VoxelShape SHAPE = Block.column(16, 0, 8);
    /** Set by the client: shows what the altar has to offer. */
    public static Consumer<BlockPos> open = pos -> {};

    public BloodAltarBlock(BlockBehaviour.Properties properties) { super(properties); }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) open.accept(pos);
        return InteractionResult.SUCCESS;
    }

    @Override public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level instanceof ServerLevel server && entity instanceof LivingEntity victim) DemonArts.bleed(server, pos, victim);
        super.stepOn(level, pos, state, entity);
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(new DustParticleOptions(0x9A0814, 0.9f), pos.getX() + 0.25 + random.nextDouble() * 0.5, pos.getY() + 0.55, pos.getZ() + 0.25 + random.nextDouble() * 0.5, 0, 0.03, 0);
    }
}
