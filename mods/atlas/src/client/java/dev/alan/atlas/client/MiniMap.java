package dev.alan.atlas.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.alan.atlas.map.Caves;
import dev.alan.atlas.map.Coords;
import dev.alan.atlas.map.Shade;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import net.minecraft.client.gui.render.TextureSetup;
import org.jspecify.annotations.Nullable;

/**
 * The texture of the minimap: 512x512 blocks around the player. It wraps around, so walking on replaces only the chunks at the far
 * edge, and drawing it is a single rectangle however it is turned or scaled.
 */
final class MiniMap {
    /** Chunks from the middle that are kept up to date. One less than half the texture, so that no two of them share a place. */
    static final int REACH = Coords.REGION_CHUNKS / 2 - 1;
    /** Blocks from the middle that may be shown: what comes in at the edge must have been painted by then. */
    static final int VISIBLE = (REACH - 2) * 16;
    private static final int TILES_PER_FRAME = 32;
    private static final long NOTHING = Long.MIN_VALUE;

    private static @Nullable GpuTexture texture;
    private static @Nullable GpuTextureView view;
    private static final ByteBuffer TILE = ByteBuffer.allocateDirect(16 * 16 * 4).order(ByteOrder.LITTLE_ENDIAN);
    /** Which chunk each place in the texture is meant for. */
    private static final long[] PLACES = new long[Coords.REGION_CHUNKS * Coords.REGION_CHUNKS];
    private static @Nullable MapSession session;
    private static int middleX, middleZ, height;
    private MiniMap() {}

    /** Brings the texture up to date, a few tiles at a time. */
    static void update(MapSession now, int chunkX, int chunkZ) {
        if (texture == null) create();
        if (session != now || Math.max(Math.abs(chunkX - middleX), Math.abs(chunkZ - middleZ)) > 4) {
            // Somewhere else entirely: rather show nothing than the wrong place.
            session = now;
            clear();
            move(chunkX, chunkZ);
        } else if (now.view() != height) {
            // Another height of the same place: the old picture stays until the new one is there, tile by tile.
            Arrays.fill(PLACES, NOTHING);
            move(chunkX, chunkZ);
        } else if (chunkX != middleX || chunkZ != middleZ) move(chunkX, chunkZ);
        if (now.tiles.isEmpty()) return;
        int left = TILES_PER_FRAME;
        for (Integer cell : now.tiles.keySet()) {
            var tile = now.tiles.remove(cell);
            if (tile == null || tile.view() != height || PLACES[cell] != Coords.key(tile.x(), tile.z())) continue;
            upload(tile);
            if (--left == 0) break;
        }
    }

    /** Draws everything anew. */
    static void again() { session = null; }

    static TextureSetup texture(boolean smooth) {
        return TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getRepeat(smooth ? FilterMode.LINEAR : FilterMode.NEAREST));
    }

    private static void move(int chunkX, int chunkZ) {
        middleX = chunkX;
        middleZ = chunkZ;
        height = session.view();
        session.center(chunkX, chunkZ);
        for (int z = chunkZ - REACH; z <= chunkZ + REACH; z++) for (int x = chunkX - REACH; x <= chunkX + REACH; x++) {
            int cell = Coords.cell(x, z);
            long key = Coords.key(x, z);
            if (PLACES[cell] == key) continue;
            PLACES[cell] = key;
            session.request(x, z);
        }
    }

    private static void upload(MapSession.Tile tile) {
        TILE.clear();
        for (int argb : tile.pixels()) TILE.putInt(rgba(argb));
        TILE.flip();
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, TILE, 0, 0,
            (tile.x() & Coords.REGION_CHUNKS - 1) * 16, (tile.z() & Coords.REGION_CHUNKS - 1) * 16, 16, 16);
    }

    private static void create() {
        var device = RenderSystem.getDevice();
        texture = device.createTexture("Atlas minimap", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, Coords.REGION, Coords.REGION, 1, 1);
        view = device.createTextureView(texture);
    }

    private static void clear() {
        Arrays.fill(PLACES, NOTHING);
        var blank = ByteBuffer.allocateDirect(Coords.REGION * Coords.REGION * 4).order(ByteOrder.LITTLE_ENDIAN);
        int silk = rgba(session.view() == Caves.SURFACE ? Shade.SILK : Shade.ROCK);
        while (blank.hasRemaining()) blank.putInt(silk);
        blank.flip();
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, blank, 0, 0, 0, 0, Coords.REGION, Coords.REGION);
    }

    /** Red comes first in the texture's memory. */
    static int rgba(int argb) { return argb & 0xFF00FF00 | argb >> 16 & 0xFF | (argb & 0xFF) << 16; }
}
