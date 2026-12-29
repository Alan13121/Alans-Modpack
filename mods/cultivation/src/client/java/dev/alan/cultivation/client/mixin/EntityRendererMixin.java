package dev.alan.cultivation.client.mixin;

import dev.alan.cultivation.client.DemonFormLayer;
import dev.alan.cultivation.client.FlightStance;
import dev.alan.cultivation.client.GoldenBodyLayer;
import dev.alan.cultivation.client.BambooHearing;
import dev.alan.cultivation.client.SoulSight;
import dev.alan.cultivation.client.SpiritSense;
import dev.alan.cultivation.client.TalismanPainter;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Outlines through walls for soul cultivators, and who is a heavenly demon or has a golden body right now, and what is stuck on anyone. */
@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void cultivation$soulSight(Entity entity, EntityRenderState state, float partialTicks, CallbackInfo info) {
        if (entity instanceof Player player) {
            DemonFormLayer.mark(state, player);
            GoldenBodyLayer.mark(state, player);
            FlightStance.mark(state, player, partialTicks);
        }
        if (entity instanceof LivingEntity) TalismanPainter.mark(state, entity);
        if (state.outlineColor == 0) state.outlineColor = SoulSight.color(entity);
        if (state.outlineColor == 0) state.outlineColor = BambooHearing.color(entity);
        if (state.outlineColor == 0) state.outlineColor = SpiritSense.color(entity);
    }
}
