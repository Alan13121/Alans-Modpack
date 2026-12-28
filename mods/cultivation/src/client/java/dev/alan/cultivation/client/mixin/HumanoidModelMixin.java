package dev.alan.cultivation.client.mixin;

import dev.alan.cultivation.client.FlightStance;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Limbs of sword riders keep still. Armour uses the same model class and follows. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("HEAD"))
    private void cultivation$noWalking(HumanoidRenderState state, CallbackInfo info) {
        if (FlightStance.shown(state)) state.walkAnimationSpeed = 0;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void cultivation$stance(HumanoidRenderState state, CallbackInfo info) {
        if (FlightStance.shown(state)) FlightStance.pose((HumanoidModel<?>) (Object) this, state);
    }
}
