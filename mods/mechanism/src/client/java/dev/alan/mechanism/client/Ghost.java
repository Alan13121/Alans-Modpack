package dev.alan.mechanism.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.alan.mechanism.Blueprint;
import dev.alan.mechanism.Site;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A blueprint one can see through. It is put together a little in every frame, and then stays on the graphics card until it is turned. */
final class Ghost implements AutoCloseable {
    /** How long one frame may be kept waiting for it. */
    private static final long BUDGET = 3_000_000;
    /** With more than this only the outline is left. */
    static final int MOST_QUADS = 400_000;
    private static final int TILE = 16, SEEN = 0x90C8FFFA;

    private record Tile(GpuBuffer buffer, int indices) {}

    final Blueprint plan;
    final int turn;
    private final Site site;
    private final List<BlockState> palette = new ArrayList<>();
    private final List<Tile> tiles = new ArrayList<>();
    private final RenderType type = RenderTypes.translucentMovingBlock();
    private final View view = new View();
    private @Nullable ByteBufferBuilder room;
    private @Nullable BufferBuilder builder;
    private @Nullable PreparedRenderType prepared;
    private int tile, cell, quads, most;
    private boolean done, tooMuch;
    /** The longest that a frame had to wait, and how many frames it took; for tests. */
    long worst;
    int frames;

    Ghost(Blueprint plan, Site site) {
        this.plan = plan;
        turn = site.turn();
        this.site = site.moved(BlockPos.ZERO);
        for (BlockState state : plan.palette) palette.add(state.rotate(site.rotation()));
    }

    boolean done() { return done; }
    boolean tooMuch() { return tooMuch; }
    int quads() { return quads; }

    private BlockState state(int x, int y, int z) {
        int index = site.index(x, y, z);
        return palette.get(index < 0 ? 0 : plan.kind(index));
    }

    /** Goes on putting it together. */
    private void work() {
        if (done) return;
        long begin = System.nanoTime();
        frames++;
        var mc = Minecraft.getInstance();
        var blocks = new ModelBlockRenderer(false, true, mc.getBlockColors());
        var models = mc.getModelManager().getBlockStateModelSet();
        var fluids = new FluidRenderer(mc.getModelManager().getFluidStateModelSet());
        int wide = (site.wide() + TILE - 1) / TILE, high = (site.high() + TILE - 1) / TILE, deep = (site.deep() + TILE - 1) / TILE;
        if (room == null) room = new ByteBufferBuilder(1 << 18);
        var pos = new BlockPos.MutableBlockPos();
        for (int looked = 0; tile < wide * high * deep; looked++) {
            if (looked % 32 == 31 && System.nanoTime() - begin > BUDGET) break;
            if (cell == TILE * TILE * TILE) {
                upload();
                cell = 0;
                tile++;
                continue;
            }
            int x = tile % wide * TILE + cell % TILE, z = tile / wide % deep * TILE + cell / TILE % TILE, y = tile / wide / deep * TILE + cell / TILE / TILE;
            cell++;
            BlockState state = state(x, y, z);
            if (state.isAir()) continue;
            if (builder == null) builder = new BufferBuilder(room, PrimitiveTopology.QUADS, type.format());
            pos.set(x, y, z);
            int before = quads;
            if (state.getRenderShape() == RenderShape.MODEL) blocks.tesselateBlock((atX, atY, atZ, quad, instance) -> {
                instance.multiplyColor(SEEN);
                instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
                builder.putBlockBakedQuad(atX, atY, atZ, quad, instance);
                quads++;
            }, x, y, z, view, pos, state, models.get(state), state.getSeed(pos));
            // Chests, banners and the like are drawn by something else; a box says enough.
            if (quads == before && !(state.getBlock() instanceof LiquidBlock) && !hidden(x, y, z)) box(state, x, y, z, models.getParticleMaterial(state).sprite());
            if (!state.getFluidState().isEmpty()) fluids.tesselate(view, pos, layer -> new Shifted(builder, x & ~15, y & ~15, z & ~15), state, state.getFluidState());
            if (quads > MOST_QUADS) {
                close();
                done = tooMuch = true;
                return;
            }
        }
        if (tile >= wide * high * deep) {
            done = true;
            room.close();
            room = null;
        }
        worst = Math.max(worst, System.nanoTime() - begin);
    }

    /** Whether nobody can see it from anywhere. */
    private boolean hidden(int x, int y, int z) {
        for (Direction side : Direction.values()) if (!state(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ()).isSolidRender()) return false;
        return true;
    }

    private void box(BlockState state, int x, int y, int z, TextureAtlasSprite sprite) {
        var shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (shape.isEmpty()) return;
        AABB box = shape.bounds().move(x, y, z);
        for (Direction side : Direction.values()) {
            int light = side == Direction.UP ? 0xFF : side == Direction.DOWN ? 0x80 : side.getAxis() == Direction.Axis.X ? 0x99 : 0xCC;
            int colour = SEEN & 0xFF000000 | 0xC8 * light / 255 << 16 | light << 8 | 0xFA * light / 255;
            for (int corner = 0; corner < 4; corner++) {
                // Around the side, against the clock when looked at from outside.
                boolean one = corner == 1 || corner == 2, two = corner >= 2;
                if (side.getAxisDirection() == Direction.AxisDirection.NEGATIVE) one = !one;
                double atX, atY, atZ;
                switch (side.getAxis()) {
                    case X -> { atX = side == Direction.EAST ? box.maxX : box.minX; atY = one ? box.maxY : box.minY; atZ = two ? box.maxZ : box.minZ; }
                    case Y -> { atY = side == Direction.UP ? box.maxY : box.minY; atZ = one ? box.maxZ : box.minZ; atX = two ? box.maxX : box.minX; }
                    default -> { atZ = side == Direction.SOUTH ? box.maxZ : box.minZ; atX = one ? box.maxX : box.minX; atY = two ? box.maxY : box.minY; }
                }
                builder.addVertex((float) atX, (float) atY, (float) atZ, colour, one ? sprite.getU1() : sprite.getU0(), two ? sprite.getV1() : sprite.getV0(), OverlayTexture.NO_OVERLAY, LightCoordsUtil.FULL_BRIGHT, side.getStepX(), side.getStepY(), side.getStepZ());
            }
            quads++;
        }
    }

    private void upload() {
        if (builder == null) return;
        try (var mesh = builder.build()) {
            if (mesh != null) {
                tiles.add(new Tile(RenderSystem.getDevice().createBuffer(() -> "Blueprint", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer()), mesh.drawState().indexCount()));
                most = Math.max(most, mesh.drawState().indexCount());
            }
        }
        builder = null;
    }

    /** Before the frame is drawn, while it may still write to the graphics card. */
    void prepare(BlockPos at, Vec3 eye) {
        work();
        if (tiles.isEmpty()) return;
        var stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        // A little nearer to the eye than what is there already, on the same spot of the screen.
        stack.scale(0.9985f);
        stack.translate((float) (at.getX() - eye.x), (float) (at.getY() - eye.y), (float) (at.getZ() - eye.z));
        prepared = type.prepare();
        stack.popMatrix();
        RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(most);
    }

    void render(@Nullable RenderPass pass) {
        if (prepared == null) return;
        if (pass != null) draw(pass);
        else {
            var target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            try (var own = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Blueprint", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) { draw(own); }
        }
        prepared = null;
    }

    private void draw(RenderPass pass) {
        var index = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).type();
        for (Tile tile : tiles) prepared.drawFromBuffer(new StagedVertexBuffer.ExecuteInfo(tile.buffer, null, index, 0, 0, tile.indices, PrimitiveTopology.QUADS), pass);
    }

    @Override public void close() {
        for (Tile tile : tiles) tile.buffer.close();
        tiles.clear();
        builder = null;
        prepared = null;
        if (room != null) room.close();
        room = null;
    }

    /** What the models see around them: only the blueprint, in bright light. */
    private final class View implements BlockAndTintGetter {
        @Override public CardinalLighting cardinalLighting() { return CardinalLighting.DEFAULT; }
        @Override public LevelLightEngine getLightEngine() { return LevelLightEngine.EMPTY; }
        @Override public int getBrightness(LightLayer layer, BlockPos pos) { return 15; }
        @Override public int getRawBrightness(BlockPos pos, int darkening) { return 15; }
        @Override public int getBlockTint(BlockPos pos, ColorResolver colour) {
            var mc = Minecraft.getInstance();
            return mc.level == null || mc.player == null ? -1 : mc.level.getBlockTint(mc.player.blockPosition(), colour);
        }
        @Override public @Nullable BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public BlockState getBlockState(BlockPos pos) { return state(pos.getX(), pos.getY(), pos.getZ()); }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public int getHeight() { return 64; }
        @Override public int getMinY() { return 0; }
    }

    /** Fluids count from the corner of their sixteen blocks. */
    private final class Shifted implements VertexConsumer {
        private final VertexConsumer to;
        private final int x, y, z;
        private int corners;

        Shifted(VertexConsumer to, int x, int y, int z) {
            this.to = to;
            this.x = x;
            this.y = y;
            this.z = z;
        }
        @Override public VertexConsumer addVertex(float atX, float atY, float atZ) {
            to.addVertex(atX + x, atY + y, atZ + z);
            if (++corners % 4 == 0) quads++;
            return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { to.setColor(r * 0xC8 / 255, g, b * 0xFA / 255, a * 0x90 / 255); return this; }
        @Override public VertexConsumer setColor(int colour) { return setColor(colour >> 16 & 255, colour >> 8 & 255, colour & 255, colour >>> 24); }
        @Override public VertexConsumer setUv(float u, float v) { to.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { to.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { to.setUv2(u, v); return this; }
        @Override public VertexConsumer setUv3(float u, float v) { to.setUv3(u, v); return this; }
        @Override public VertexConsumer setNormal(float nx, float ny, float nz) { to.setNormal(nx, ny, nz); return this; }
        @Override public VertexConsumer setLineWidth(float width) { to.setLineWidth(width); return this; }
    }
}
