package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.sword.SwordQi;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** A glowing crescent lying across the flight direction, slightly tilted one way or the other. */
final class SwordQiRenderer extends EntityRenderer<SwordQi, SwordQiRenderer.State> {
    static final class State extends EntityRenderState { float yaw, pitch, roll; }

    private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(CultivationMod.id("textures/entity/sword_qi.png"));
    private static final float HALF_WIDTH = 1.3f, FRONT = 0.7f, BACK = -0.6f;

    SwordQiRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(SwordQi qi, State state, float partialTicks) {
        super.extractRenderState(qi, state, partialTicks);
        state.yaw = qi.getYRot();
        state.pitch = qi.getXRot();
        state.roll = qi.getId() % 2 == 0 ? 25 : -25;
        state.lightCoords = 15728880;
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.rotateDegrees(Axis.YP, -state.yaw);
        pose.rotateDegrees(Axis.XP, state.pitch);
        // Front edge raised, so the one who sent it sees the crescent and not just its edge.
        pose.rotateDegrees(Axis.XP, -30);
        pose.rotateDegrees(Axis.ZP, state.roll);
        collector.submitCustomGeometry(pose, TYPE, (matrix, buffer) -> {
            // Both faces, so it shows from above and below.
            quad(matrix, buffer, state.lightCoords, 1);
            quad(matrix, buffer, state.lightCoords, -1);
        });
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int light, int side) {
        vertex(pose, buffer, light, -HALF_WIDTH * side, FRONT, side > 0 ? 0 : 1, 0, side);
        vertex(pose, buffer, light, HALF_WIDTH * side, FRONT, side > 0 ? 1 : 0, 0, side);
        vertex(pose, buffer, light, HALF_WIDTH * side, BACK, side > 0 ? 1 : 0, 1, side);
        vertex(pose, buffer, light, -HALF_WIDTH * side, BACK, side > 0 ? 0 : 1, 1, side);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int light, float x, float z, float u, float v, int side) {
        buffer.addVertex(pose, x, 0, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, side, 0);
    }
}
