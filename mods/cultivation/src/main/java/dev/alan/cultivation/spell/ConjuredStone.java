package dev.alan.cultivation.spell;

import dev.alan.cultivation.CultivationMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Stone raised by a spell. It crumbles by its own scheduled tick, which the chunk saves, so walls never stay behind. */
public final class ConjuredStone extends Block {
    public static final int LIFE = 300;

    public ConjuredStone(Properties properties) { super(properties); }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) level.scheduleTick(pos, this, LIFE + level.getRandom().nextInt(20));
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) { level.destroyBlock(pos, false); }

    /** Breaks every conjured block around a position. @return whether there was any */
    public static boolean shatter(ServerLevel level, BlockPos centre, int radius) {
        boolean any = false;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-radius, -3, -radius), centre.offset(radius, 9, radius))) {
            if (!level.getBlockState(pos).is(CultivationMod.CONJURED_STONE)) continue;
            level.destroyBlock(pos, false);
            any = true;
        }
        return any;
    }
}
