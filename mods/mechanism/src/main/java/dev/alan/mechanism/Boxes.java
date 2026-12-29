package dev.alan.mechanism;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.jspecify.annotations.Nullable;

/** Chests and whatever else holds things. Puppets use them the way hoppers do: in at the top, out at the bottom. */
final class Boxes {
    private Boxes() {}

    /** Only where the chunk is loaded. */
    static @Nullable Container at(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.hasBlockEntity() || state.getBlock() instanceof WorldlyContainerHolder ? HopperBlockEntity.getContainerAt(level, pos) : null;
    }

    /** @return what had no room */
    static ItemStack put(Container box, ItemStack stack) { return HopperBlockEntity.addItem(null, box, stack, Direction.UP); }

    /** Takes things out as long as they fit into the pack. @param hands how many share them: it leaves something for the others @return whether there was anything */
    static boolean fill(Container box, Puppet puppet, Predicate<ItemStack> which, int hands) {
        boolean any = false;
        int stacks = Integer.MAX_VALUE;
        if (hands > 1) {
            stacks = 0;
            for (int slot = 0; slot < box.getContainerSize(); slot++) if (!box.getItem(slot).isEmpty() && which.test(box.getItem(slot))) stacks++;
            stacks = (stacks + hands - 1) / hands;
        }
        int[] slots = box instanceof WorldlyContainer worldly ? worldly.getSlotsForFace(Direction.DOWN) : null;
        for (int i = 0; i < (slots == null ? box.getContainerSize() : slots.length) && stacks > 0; i++) {
            int slot = slots == null ? i : slots[i];
            ItemStack there = box.getItem(slot);
            if (there.isEmpty() || !which.test(there) || !box.canTakeItem(puppet.pack(), slot, there) || box instanceof WorldlyContainer worldly && !worldly.canTakeItemThroughFace(slot, there, Direction.DOWN)) continue;
            int count = puppet.room(there);
            if (count <= 0) continue;
            ItemStack rest = puppet.pack().addItem(box.removeItem(slot, count));
            // There was room for it, so this is only for boxes that give more than they were asked for.
            if (!rest.isEmpty()) Puppet.leave((ServerLevel) puppet.level(), puppet.position(), rest);
            any = true;
            stacks--;
        }
        if (any) box.setChanged();
        return any;
    }
}
