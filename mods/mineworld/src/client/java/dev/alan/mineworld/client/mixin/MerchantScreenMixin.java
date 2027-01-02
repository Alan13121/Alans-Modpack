package dev.alan.mineworld.client.mixin;

import dev.alan.mineworld.client.TradeLockButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin {
    @Inject(method = "extractContents", at = @At("TAIL"))
    private void mineworld$lockedStars(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        TradeLockButton.stars((MerchantScreen) (Object) this, graphics);
    }
}
