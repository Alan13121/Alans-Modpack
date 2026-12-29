package dev.alan.atlas.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import org.jspecify.annotations.Nullable;

/** Clouds that drift over the parts of the large map nobody has seen. */
final class Mist {
    private static final int SIZE = 128;
    private static @Nullable GpuTexture texture;
    private static @Nullable GpuTextureView view;
    private Mist() {}

    /** Two layers at different speeds. @param x how far the map has been dragged, in units of the screen */
    static void draw(GuiGraphicsExtractor g, int width, int height, double x, double y, int color) {
        if (texture == null) create();
        double time = (System.nanoTime() / 1_000_000 % 100_000_000) / 1000.0;
        layer(g, width, height, x * 0.7 + time * 3, y * 0.7, 420, 190, color);
        layer(g, width, height, x - time * 5 + 90, y + 60, 260, 110, color);
    }

    /** Clouds are wider than they are high. */
    private static void layer(GuiGraphicsExtractor g, int width, int height, double x, double y, float wide, float high, int color) {
        float u = (float) (x / wide % 1), v = (float) (y / high % 1), u1 = u + width / wide, v1 = v + height / high;
        Quads.textured(g, TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR)), color,
            0, 0, u, v, 0, height, u, v1, width, height, u1, v1, width, 0, u1, v);
        g.nextStratum();
    }

    private static void create() {
        var device = RenderSystem.getDevice();
        texture = device.createTexture("Atlas mist", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, SIZE, SIZE, 1, 1);
        view = device.createTextureView(texture);
        var random = new Random(7);
        var noise = new float[SIZE * SIZE];
        for (int cells = 4; cells <= 32; cells *= 2) {
            var grid = new float[cells * cells];
            for (int i = 0; i < grid.length; i++) grid[i] = random.nextFloat();
            for (int i = 0; i < noise.length; i++) {
                float gx = (float) (i % SIZE) * cells / SIZE, gy = (float) (i / SIZE) * cells / SIZE;
                int x0 = (int) gx, y0 = (int) gy, x1 = (x0 + 1) % cells, y1 = (y0 + 1) % cells;
                float fx = soft(gx - x0), fy = soft(gy - y0);
                float up = grid[y0 * cells + x0] * (1 - fx) + grid[y0 * cells + x1] * fx, down = grid[y1 * cells + x0] * (1 - fx) + grid[y1 * cells + x1] * fx;
                noise[i] += (up * (1 - fy) + down * fy) * 2 / cells;
            }
        }
        var pixels = ByteBuffer.allocateDirect(SIZE * SIZE * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (float value : noise) pixels.putInt(Math.round(255 * soft(Math.clamp((value - 0.4f) * 2.5f, 0, 1))) << 24 | 0xFFFFFF);
        pixels.flip();
        device.createCommandEncoder().writeToTexture(texture, pixels, 0, 0, 0, 0, SIZE, SIZE);
    }

    private static float soft(float t) { return t * t * (3 - 2 * t); }
}
