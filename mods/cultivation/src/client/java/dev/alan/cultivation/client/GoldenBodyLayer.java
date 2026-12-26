package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.body.BodyArts;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/** Golden light that flows over the skin while the golden body is on. */
public final class GoldenBodyLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final RenderStateDataKey<Boolean> SHOWN = RenderStateDataKey.create(() -> "cultivation:golden_body");
    private static final Identifier TEXTURE = CultivationMod.id("textures/entity/golden_body.png");

    GoldenBodyLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) { super(renderer); }

    /** Render states are used again, so everyone else has to be unmarked. */
    public static void mark(EntityRenderState state, Player player) { state.setData(SHOWN, BodyArts.shining(player)); }

    @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !state.getDataOrDefault(SHOWN, false)) return;
        float t = state.ageInTicks;
        collector.order(1).submitModel(getParentModel(), state, pose, RenderTypes.energySwirl(TEXTURE, t * 0.004f % 1, t * 0.007f % 1), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, null, state.outlineColor);
    }
}
