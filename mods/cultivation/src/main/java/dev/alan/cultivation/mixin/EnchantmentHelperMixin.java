package dev.alan.cultivation.mixin;

import dev.alan.cultivation.sword.SwordArts;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Loot asks what the killer has in the hand. When the native sword did it, the native sword is what counts. */
@Mixin(EnchantmentHelper.class)
abstract class EnchantmentHelperMixin {
    @Inject(method = "getEnchantmentLevel", at = @At("HEAD"), cancellable = true)
    private static void cultivation$nativeSword(Holder<Enchantment> enchantment, LivingEntity entity, CallbackInfoReturnable<Integer> result) {
        var sword = SwordArts.striking(entity);
        if (sword != null && enchantment.value().matchingSlot(EquipmentSlot.MAINHAND)) result.setReturnValue(EnchantmentHelper.getItemEnchantmentLevel(enchantment, sword));
    }
}
