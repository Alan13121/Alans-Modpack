package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Something that has to be planted again as soon as there is seed for it. @param spots one, or the four of a thick tree, which only grows from four */
record Planting(BlockState state, List<BlockPos> spots) {
    static final Codec<Planting> CODEC = RecordCodecBuilder.create(i -> i.group(BlockState.CODEC.fieldOf("state").forGetter(Planting::state), BlockPos.CODEC.listOf().fieldOf("spots").forGetter(Planting::spots)).apply(i, Planting::new));

    Item seed() { return state.getBlock().asItem(); }

    /** Whether it can still grow there: nobody has built or planted anything in the meantime. */
    boolean fits(ServerLevel level) {
        for (BlockPos spot : spots) {
            BlockState there = level.getBlockState(spot);
            if (!there.canBeReplaced() || !there.getFluidState().isEmpty() || !state.canSurvive(level, spot) || Keep.kept(level, spot, there)) return false;
        }
        return true;
    }

    /** Plants it with seed from the pack. */
    void plant(ServerLevel level, Puppet puppet) {
        puppet.pack().removeItemType(seed(), spots.size());
        for (BlockPos spot : spots) {
            level.setBlock(spot, state, Block.UPDATE_ALL);
            level.playSound(null, spot, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8f, 1);
        }
    }
}
