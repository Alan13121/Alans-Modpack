package dev.alan.cultivation.mixin;

import dev.alan.cultivation.bag.Bags;
import java.util.UUID;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Tells storage bags what must stay on the ground: things only for show, and things meant for someone else. */
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin implements Bags.Pickup {
    @Shadow private int pickupDelay;
    @Shadow private UUID target;

    @Override public boolean cultivation$notFor(Player player) { return pickupDelay == 32767 || target != null && !target.equals(player.getUUID()); }
}
