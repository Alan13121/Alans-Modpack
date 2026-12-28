package dev.alan.cultivation.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.alan.cultivation.spell.GiantForm;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Giants are quick, but their view is not stretched for it. */
@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin {
    @ModifyExpressionValue(method = "getFieldOfViewModifier", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double cultivation$giant(double speed) { return GiantForm.active((AbstractClientPlayer) (Object) this) ? speed * GiantForm.VIEW : speed; }
}
