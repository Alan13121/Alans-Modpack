package dev.alan.cultivation.tribulation;

import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.CauldronBlock;
import dev.alan.cultivation.alchemy.ElementStore;
import dev.alan.cultivation.alchemy.Grade;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** The best cauldron at hand takes part of every strike: the bound one, one that is carried, or one that stands nearby. Any path. */
public final class CauldronShelter implements TribulationDefense {
    private static final int RANGE = 4;

    @Override public float modifyDamage(Tribulation tribulation, float damage) { return damage <= 0 ? damage : damage * (1 - Grade.shelter(best(tribulation.player()))); }

    public static int best(ServerPlayer player) {
        int best = ElementStore.nativeCauldron(player).grade();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            var type = AlchemyContent.typeOf(inventory.getItem(i));
            if (type != null) best = Math.max(best, type.grade);
        }
        for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-RANGE, -RANGE, -RANGE), player.blockPosition().offset(RANGE, RANGE, RANGE)))
            if (player.level().getBlockState(pos).getBlock() instanceof CauldronBlock cauldron) best = Math.max(best, cauldron.type.grade);
        return best;
    }
}
