package dev.alan.mechanism.client.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.alan.mechanism.client.Drawing;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The preview of a blueprint comes after everything else one can see through, from buffers of its own: sending so many blocks anew in every frame would take far too long. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Inject(method = "executeClassicTransparency", at = @At("TAIL"))
    private void mechanism$draw(ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame frame, RenderPass pass, CallbackInfo info) { Drawing.render(pass); }

    @Inject(method = "executeOit", at = @At("TAIL"))
    private void mechanism$drawAfterwards(ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame frame, CallbackInfo info) { Drawing.render(null); }
}
