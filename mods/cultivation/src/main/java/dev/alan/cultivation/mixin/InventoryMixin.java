package dev.alan.cultivation.mixin;

import dev.alan.cultivation.bag.Bags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bound storage bags are not dropped on death. */
@Mixin(Inventory.class)
abstract class InventoryMixin {
    @Shadow @Final public Player player;

    @Inject(method = "dropAll", at = @At("HEAD"))
    private void cultivation$keepBags(CallbackInfo info) { if (player instanceof ServerPlayer server) Bags.keep(server); }
}
