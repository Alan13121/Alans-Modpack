package dev.alan.mechanism.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alan.mechanism.FloorSignBlock;
import dev.alan.mechanism.FloorSignBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** The name of a storey, written on its plaque. */
final class SignRenderer implements BlockEntityRenderer<FloorSignBlockEntity, SignRenderer.State> {
    static final class State extends BlockEntityRenderState {
        String name = "";
        float turn;
        boolean lit;
    }

    /** How much room there is, in blocks. */
    private static final float WIDE = 0.48f, LARGEST = 0.028f;
    private final Font font;

    SignRenderer(BlockEntityRendererProvider.Context context) { font = context.font(); }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(FloorSignBlockEntity sign, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(sign, state, partialTicks, camera, breaking);
        state.name = sign.name();
        state.turn = -sign.getBlockState().getValue(FloorSignBlock.FACING).toYRot();
        state.lit = sign.getBlockState().getValue(FloorSignBlock.LIT);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.name.isEmpty()) return;
        FormattedCharSequence text = Component.literal(state.name).getVisualOrderText();
        int wide = font.width(text);
        float scale = Math.min(LARGEST, WIDE / wide);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(new Matrix4f().rotationY((float) Math.toRadians(state.turn)));
        pose.translate(0, 0, -0.5 + 2 / 16.0 + 0.003);
        pose.scale(scale, -scale, scale);
        collector.submitText(pose, -wide / 2f, -4, text, false, Font.DisplayMode.POLYGON_OFFSET, state.lit ? 0xF000F0 : state.lightCoords, state.lit ? 0xFF0F5A50 : 0xFF3E2614, 0, 0);
        pose.popPose();
    }
}
