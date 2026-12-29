package dev.alan.cultivation.client.mixin;

import dev.alan.cultivation.client.SpiritSense;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game does not draw what is small and far away, or in a cave nobody has looked into yet. What the spirit sense has touched is drawn there too. */
@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
    @Inject(method = "isEntityVisible", at = @At("HEAD"), cancellable = true)
    private void cultivation$sensed(Entity entity, Frustum frustum, double x, double y, double z, float partialTicks, long fade, CallbackInfoReturnable<Boolean> info) {
        if (SpiritSense.color(entity) != 0 && frustum.isVisible(entity.getBoundingBox().inflate(0.5))) info.setReturnValue(true);
    }
}
