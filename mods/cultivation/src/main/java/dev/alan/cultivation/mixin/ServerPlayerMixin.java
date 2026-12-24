package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.alan.cultivation.bag.Refill;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Storage bags refill what has been eaten, drunk or worn out. */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    @WrapMethod(method = "completeUsingItem")
    private void cultivation$finish(Operation<Void> original) {
        var self = (ServerPlayer) (Object) this;
        Refill.watch(self, self.getUsedItemHand(), () -> original.call());
    }

    @Inject(method = "onEquippedItemBroken", at = @At("HEAD"))
    private void cultivation$broken(ItemStack item, EquipmentSlot slot, CallbackInfo info) {
        var self = (ServerPlayer) (Object) this;
        if (slot == EquipmentSlot.MAINHAND) Refill.broken(self, InteractionHand.MAIN_HAND, item);
        else if (slot == EquipmentSlot.OFFHAND) Refill.broken(self, InteractionHand.OFF_HAND, item);
    }
}
