package dev.alan.cultivation.client;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.sense.Senses;
import java.util.Arrays;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The pale wave that runs out from the one who uses the spirit sense: a sphere that sweeps over whatever it meets, and crests that run over the ground
 * like on water. A fainter picture of the crests shows through walls, or nobody in a cave would see any of it.
 */
final class SenseWave {
    private static final int COLOR = 0x8FF2E4, AROUND = 96, UP = 24;
    /** How far the ripples are behind each other, as a part of the range, and how strong each of them is. */
    private static final float BEHIND = 0.055f;
    private static final float[] STRENGTH = {1, 0.55f, 0.3f};
    private static final float SHELL = 0.14f, CREST = 0.75f, HIDDEN = 0.3f;
    /** Like the game's own for coloured surfaces, but in front of everything. */
    private static final RenderType THROUGH = RenderType.create("cultivation_sense", RenderSetup.builder(RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
        .withLocation(CultivationMod.id("pipeline/sense")).withCull(false).withDepthStencilState(Optional.empty()).build())).createRenderSetup());
    /** The ground this much higher or lower than the feet is not the ground one stands on. */
    private static final int LEVEL = 24;
    /** With this much above the feet one is under a roof or in a cave. */
    private static final int BELOW = 3;
    private SenseWave() {}

    static void submit(LevelRenderContext context) {
        var client = Minecraft.getInstance();
        if (!SpiritSense.waving() || client.level == null) return;
        float age = SpiritSense.age(client.isPaused() ? 0 : context.levelState().worldPartialTicks), part = age / Senses.WAVE;
        if (part <= 0 || part >= 1) return;
        // Strong at first, gone at the end.
        float fade = Math.min(1, (1 - part) * 2.2f);
        var middle = SpiritSense.middle();
        var eye = context.levelState().cameraRenderState.pos;
        int range = SpiritSense.range();
        var pose = context.poseStack();
        pose.pushPose();
        pose.translate(middle.x - eye.x, middle.y - eye.y, middle.z - eye.z);
        for (int i = 0; i < STRENGTH.length; i++) {
            float radius = (float) Senses.front(age, range) - i * BEHIND * range;
            if (radius < 0.5f) continue;
            float strength = STRENGTH[i] * fade;
            float high = Math.max(0.8f, range * 0.035f);
            context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.debugQuads(), (matrix, buffer) -> {
                shell(matrix, buffer, radius, SHELL * strength);
                crest(client, matrix, buffer, radius, high, CREST * strength);
            });
            context.submitNodeCollector().submitCustomGeometry(pose, THROUGH, (matrix, buffer) -> crest(client, matrix, buffer, radius, high, HIDDEN * strength));
        }
        pose.popPose();
    }

    private static int color(float alpha) { return Math.round(Math.clamp(alpha, 0, 1) * 255) << 24 | COLOR; }

    /** Fainter towards the sky, where there is nothing to sweep over. */
    private static void shell(PoseStack.Pose pose, VertexConsumer buffer, float radius, float alpha) {
        for (int j = 0; j < UP; j++) {
            double low = Math.PI * (j / (double) UP - 0.5), high = Math.PI * ((j + 1) / (double) UP - 0.5);
            int below = color(alpha * strength(low)), above = color(alpha * strength(high));
            for (int i = 0; i < AROUND; i++) {
                double a = Math.TAU * i / AROUND, b = Math.TAU * (i + 1) / AROUND;
                sphere(pose, buffer, radius, a, low, below);
                sphere(pose, buffer, radius, b, low, below);
                sphere(pose, buffer, radius, b, high, above);
                sphere(pose, buffer, radius, a, high, above);
            }
        }
    }

    private static float strength(double up) { return up <= 0 ? 1 : (float) Math.max(0, 1 - up / (Math.PI / 2) * 1.6); }

    private static void sphere(PoseStack.Pose pose, VertexConsumer buffer, float radius, double around, double up, int color) {
        buffer.addVertex(pose, (float) (Math.cos(around) * Math.cos(up) * radius), (float) (Math.sin(up) * radius), (float) (Math.sin(around) * Math.cos(up) * radius)).setColor(color);
    }

    /** Stands on the ground, bright at its foot and clear at its top, with a slope behind it. */
    private static void crest(Minecraft client, PoseStack.Pose pose, VertexConsumer buffer, float radius, float high, float alpha) {
        int foot = color(alpha), clear = color(0), steps = AROUND * 2;
        float inner = Math.max(0, radius - high);
        float[] ground = ground(client, radius, steps);
        for (int i = 0; i < steps; i++) {
            double a = Math.TAU * i / steps, b = Math.TAU * (i + 1) / steps;
            float ya = ground[i], yb = ground[(i + 1) % steps];
            point(pose, buffer, radius, a, ya, foot);
            point(pose, buffer, radius, b, yb, foot);
            point(pose, buffer, radius, b, yb + high, clear);
            point(pose, buffer, radius, a, ya + high, clear);
            point(pose, buffer, inner, a, ya, clear);
            point(pose, buffer, inner, b, yb, clear);
            point(pose, buffer, radius, b, yb, foot);
            point(pose, buffer, radius, a, ya, foot);
        }
    }

    private static void point(PoseStack.Pose pose, VertexConsumer buffer, float radius, double around, float y, int color) {
        buffer.addVertex(pose, (float) Math.cos(around) * radius, y, (float) Math.sin(around) * radius).setColor(color);
    }

    /** How high the ground is all around, from the middle of the wave. Whoever is below the surface has a level wave around the feet. */
    private static float[] ground(Minecraft client, float radius, int steps) {
        var middle = SpiritSense.middle();
        double feet = middle.y - 1.6;
        float[] raw = new float[steps], out = new float[steps];
        boolean outside = surface(client, middle.x, middle.z) - feet < BELOW;
        for (int i = 0; i < steps; i++) {
            double around = Math.TAU * i / steps;
            int surface = outside ? surface(client, middle.x + Math.cos(around) * radius, middle.z + Math.sin(around) * radius) : 0;
            raw[i] = (float) ((outside && Math.abs(surface - feet) <= LEVEL ? surface : feet) + 0.1 - middle.y);
        }
        if (!outside) return raw;
        // The one in the middle of five neighbours: trunks and posts are not the ground.
        float[] five = new float[5];
        for (int i = 0; i < steps; i++) {
            for (int j = 0; j < 5; j++) five[j] = raw[Math.floorMod(i + j - 2, steps)];
            Arrays.sort(five);
            out[i] = five[2];
        }
        return out;
    }

    private static int surface(Minecraft client, double x, double z) { return client.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)); }
}
