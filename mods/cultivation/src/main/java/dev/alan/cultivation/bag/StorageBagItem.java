package dev.alan.cultivation.bag;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Opens on use; while sneaking it draws in what lies around instead. */
public final class StorageBagItem extends Item {
    public final BagTier tier;

    public StorageBagItem(BagTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) {
            if (player.isShiftKeyDown()) Bags.collect(server, player.getItemInHand(hand));
            else Bags.open(server, player.getItemInHand(hand));
        }
        return InteractionResult.SUCCESS;
    }
}
