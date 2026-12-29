package dev.alan.atlas.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * Four-cornered shapes that need not be upright rectangles, any number of them at once. The corners of each go counter-clockwise from the
 * top left: x and y, then u and v if there is a texture.
 */
record Quads(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2fc pose, float[] corners, int color, @Nullable ScreenRectangle scissorArea,
             @Nullable ScreenRectangle bounds) implements GuiElementRenderState {
    /** A single colour. */
    static void plain(GuiGraphicsExtractor g, int color, float... corners) { add(g, RenderPipelines.GUI, TextureSetup.noTexture(), color, corners); }

    static void textured(GuiGraphicsExtractor g, TextureSetup texture, float... corners) { textured(g, texture, -1, corners); }
    static void textured(GuiGraphicsExtractor g, TextureSetup texture, int color, float... corners) { add(g, RenderPipelines.GUI_TEXTURED, texture, color, corners); }

    private static void add(GuiGraphicsExtractor g, RenderPipeline pipeline, TextureSetup texture, int color, float[] corners) {
        int step = texture.texure0() == null ? 2 : 4;
        float left = corners[0], right = left, top = corners[1], bottom = top;
        for (int i = step; i < corners.length; i += step) {
            left = Math.min(left, corners[i]);
            right = Math.max(right, corners[i]);
            top = Math.min(top, corners[i + 1]);
            bottom = Math.max(bottom, corners[i + 1]);
        }
        var pose = new Matrix3x2f(g.pose());
        int x = (int) Math.floor(left), y = (int) Math.floor(top);
        var bounds = new ScreenRectangle(x, y, (int) Math.ceil(right) - x, (int) Math.ceil(bottom) - y).transformMaxBounds(pose);
        g.guiRenderState.addGuiElement(new Quads(pipeline, texture, pose, corners, color, g.scissorStack.peek(), bounds));
    }

    @Override public void buildVertices(VertexConsumer out) {
        boolean plain = textureSetup.texure0() == null;
        for (int i = 0; i < corners.length; i += plain ? 2 : 4) {
            var vertex = out.addVertexWith2DPose(pose, corners[i], corners[i + 1]);
            if (!plain) vertex.setUv(corners[i + 2], corners[i + 3]);
            vertex.setColor(color);
        }
    }
}
