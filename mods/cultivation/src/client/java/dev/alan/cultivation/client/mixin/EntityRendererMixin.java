package dev.alan.cultivation.client.mixin;

import dev.alan.cultivation.client.SoulSight;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Outlines through walls for soul cultivators. */
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void cultivation$soulSight(Entity entity, EntityRenderState state, float partialTicks, CallbackInfo info) {
        if (state.outlineColor == 0) state.outlineColor = SoulSight.color(entity);
    }
}
