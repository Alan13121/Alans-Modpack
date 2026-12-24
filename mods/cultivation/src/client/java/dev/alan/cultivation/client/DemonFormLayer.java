package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.demon.DemonContent;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** Horns and bat wings of the heavenly demon, on whatever skin the player wears. */
public final class DemonFormLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final RenderStateDataKey<Boolean> SHOWN = RenderStateDataKey.create(() -> "cultivation:demon_form");
    private static final RenderType TYPE = RenderTypes.entityCutout(CultivationMod.id("textures/entity/heavenly_demon.png"));
    private final ModelPart horns, right, left;

    DemonFormLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
        var root = model().bakeRoot();
        horns = root.getChild("horns");
        right = root.getChild("right_wing");
        left = root.getChild("left_wing");
    }

    /** Render states are used again, so everyone else has to be unmarked. */
    public static void mark(EntityRenderState state, Player player) { state.setData(SHOWN, player.hasAttached(DemonContent.FORM)); }

    /** Pixels, y down, z to the back. The picture is 64 x 64: horns at the top left, one wing below. */
    private static LayerDefinition model() {
        var mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot(), horns = root.addOrReplaceChild("horns", CubeListBuilder.create(), PartPose.ZERO);
        for (int side = -1; side <= 1; side += 2) {
            var base = horns.addOrReplaceChild(side < 0 ? "right" : "left", CubeListBuilder.create().texOffs(0, 0).addBox(-1, -4, -1, 2, 4, 2),
                PartPose.offsetAndRotation(side * 3, -7.5f, -2, -0.35f, 0, side * 0.55f));
            base.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(10, 0).addBox(-0.5f, -5, -0.5f, 1, 5, 1), PartPose.offsetAndRotation(0, -3.6f, 0, 0.5f, 0, side * -0.7f));
        }
        for (int side = -1; side <= 1; side += 2)
            root.addOrReplaceChild(side < 0 ? "right_wing" : "left_wing", CubeListBuilder.create().mirror(side > 0)
                .texOffs(0, 16).addBox(side < 0 ? -22 : 0, -10, 0, 22, 24, 0)
                .texOffs(20, 0).addBox(side < 0 ? -12 : 0, -6.5f, -0.5f, 12, 1, 1), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || !state.getDataOrDefault(SHOWN, false)) return;
        pose.pushPose();
        getParentModel().root().translateAndRotate(pose);
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        collector.submitModelPart(horns, pose, TYPE, light, OverlayTexture.NO_OVERLAY, null);
        pose.popPose();
        getParentModel().body.translateAndRotate(pose);
        float beat = 14 * Mth.sin(state.ageInTicks * 0.18f);
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * 1.5f / 16, 3f / 16, 2.3f / 16);
            pose.rotateDegrees(Axis.YP, side * -(24 + beat));
            pose.rotateDegrees(Axis.ZP, side * -8);
            collector.submitModelPart(side < 0 ? right : left, pose, TYPE, light, OverlayTexture.NO_OVERLAY, null);
            pose.popPose();
        }
        pose.popPose();
    }
}
