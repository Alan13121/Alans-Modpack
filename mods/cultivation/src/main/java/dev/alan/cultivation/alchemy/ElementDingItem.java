package dev.alan.cultivation.alchemy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The portable store of the five elements. Dropped, it keeps what is inside. */
public final class ElementDingItem extends Item {
    public ElementDingItem(Properties properties) { super(properties); }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) {
            // With a bound cauldron there is only one store: pour everything over.
            if (ElementStore.nativeCauldron(player).bound()) ElementStore.meld(server, false);
            AlchemyMenu.open(server, null, ElementStore::exists);
        }
        return InteractionResult.SUCCESS;
    }
}
