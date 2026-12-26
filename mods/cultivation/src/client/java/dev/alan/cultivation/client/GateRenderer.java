package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alan.cultivation.secret.GateCoreBlock;
import dev.alan.cultivation.secret.GateCoreBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** At night a pillar of light stands on a gate, so that it can be found from afar: pale while nobody has opened it, afterwards in the colour of its realm. */
final class GateRenderer implements BlockEntityRenderer<GateCoreBlockEntity, GateRenderer.State> {
    static final class State extends BlockEntityRenderState {
        boolean shines;
        int color;
        float time, width;
    }

    private static final int PALE = 0xFF9FE8EC, HEIGHT = 2048;

    GateRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(GateCoreBlockEntity core, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(core, state, partialTicks, camera, breaking);
        var level = core.getLevel();
        state.shines = level != null && level.isDarkOutside();
        if (!state.shines) return;
        var block = core.getBlockState();
        state.color = block.getValue(GateCoreBlock.OPEN) ? 0xFF000000 | block.getValue(GateCoreBlock.ELEMENT).color : PALE;
        state.time = Math.floorMod(level.getGameTime(), 40) + partialTicks;
        state.width = Math.max(1, (float) camera.subtract(Vec3.atCenterOf(core.getBlockPos())).horizontalDistance() / 96);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.shines) return;
        pose.pushPose();
        // From the top of the lintel.
        pose.translate(0, 2, 0);
        BeaconRenderer.submitBeaconBeam(pose, collector, BeaconRenderer.BEAM_LOCATION, 1, state.time, 0, HEIGHT, state.color, 0.12f * state.width, 0.2f * state.width);
        pose.popPose();
    }

    @Override public boolean shouldRenderOffScreen() { return true; }
    @Override public int getViewDistance() { return Minecraft.getInstance().options.getEffectiveRenderDistance() * 16; }
    @Override public boolean shouldRender(GateCoreBlockEntity core, Vec3 camera) {
        return Vec3.atCenterOf(core.getBlockPos()).multiply(1, 0, 1).closerThan(camera.multiply(1, 0, 1), getViewDistance());
    }
}
