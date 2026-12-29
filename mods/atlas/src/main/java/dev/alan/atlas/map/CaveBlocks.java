package dev.alan.atlas.map;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.material.MapColor;

/** What blocks are to somebody who walks through caves. Works on copies, so any thread may do it. */
public final class CaveBlocks {
    private static final byte OPEN = -1, WATER = -2;
    private static final Map<BlockState, Byte> LOOKS = new ConcurrentHashMap<>();
    private CaveBlocks() {}

    public static CaveSection reduce(PalettedContainer<BlockState> states) {
        var section = new CaveSection.Builder();
        // Where one cannot be, the only floor is the topmost layer: somebody may stand on it.
        int from = states.maybeHas(state -> of(state) == OPEN || of(state) == WATER) ? 0 : 15;
        for (int y = from; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int at = CaveSection.index(x, y, z);
            byte look = of(states.get(x, y, z));
            if (look == OPEN) section.open(at);
            else if (look == WATER) section.fluid(at, Column.of(MapColor.WATER.id, 3));
            else section.solid(at, look);
        }
        return section.build();
    }

    private static byte of(BlockState state) {
        Byte known = LOOKS.get(state);
        return known != null ? known : LOOKS.computeIfAbsent(state, CaveBlocks::look);
    }

    /** Its own colour if there is no getting through it. */
    private static byte look(BlockState state) {
        if (state.getFluidState().is(FluidTags.WATER) && state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) return WATER;
        var block = state.getBlock();
        boolean opens = block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock || state.is(BlockTags.CLIMBABLE);
        // Nobody dives through lava: it is a floor like any other, and it glows on the map.
        if (state.getFluidState().isEmpty() && (opens || state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty())) return OPEN;
        MapColor color = state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        return Column.of(color == MapColor.NONE ? MapColor.STONE.id : color.id, 0);
    }
}
