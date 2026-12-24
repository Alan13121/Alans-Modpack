package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayState;
import dev.alan.cultivation.array.ArrayType;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The glowing pattern around the plate: turning while the array runs, fading with its energy, still and faint while it forms. */
final class ArrayRenderer implements BlockEntityRenderer<ArrayBlockEntity, ArrayRenderer.State> {
    static final class State extends BlockEntityRenderState {
        ArrayType type = ArrayType.DEFENSE;
        float size, angle, alpha;
    }

    private static final int FULL_BRIGHT = 15728880;
    private static final Map<ArrayType, RenderType> PATTERNS = new EnumMap<>(ArrayType.class);
    static { for (ArrayType type : ArrayType.values()) PATTERNS.put(type, RenderTypes.entityTranslucentEmissive(CultivationMod.id("textures/entity/array/" + type.key + ".png"))); }

    ArrayRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(ArrayBlockEntity array, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(array, state, partialTicks, camera, breaking);
        var energy = array.state();
        boolean running = energy.running();
        state.type = array.type();
        state.size = 1.6f + 0.5f * Math.max(1, Math.max(energy.star(), energy.formed() ? 0 : energy.riseStar()));
        state.angle = running && array.getLevel() != null ? (array.getLevel().getGameTime() % 1440 + partialTicks) * 0.5f : 0;
        state.alpha = running ? 0.35f + 0.65f * energy.qi() / ArrayState.FULL : energy.formed() ? 0.12f : 0.4f * energy.rise() / ArrayState.FULL;
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.alpha <= 0) return;
        int color = ARGB.color((int) (state.alpha * 255), state.type.color);
        float r = state.size;
        pose.pushPose();
        pose.translate(0.5f, 0.14f, 0.5f);
        pose.rotateDegrees(Axis.YP, state.angle);
        collector.submitCustomGeometry(pose, PATTERNS.get(state.type), (matrix, buffer) -> {
            corner(matrix, buffer, color, -r, r, 0, 1);
            corner(matrix, buffer, color, r, r, 1, 1);
            corner(matrix, buffer, color, r, -r, 1, 0);
            corner(matrix, buffer, color, -r, -r, 0, 0);
        });
        pose.popPose();
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, int color, float x, float z, float u, float v) {
        buffer.addVertex(pose, x, 0, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    /** The pattern is much larger than the block. */
    @Override public boolean shouldRenderOffScreen() { return true; }
}
