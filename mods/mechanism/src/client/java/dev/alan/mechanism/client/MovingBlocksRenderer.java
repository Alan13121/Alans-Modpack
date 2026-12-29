package dev.alan.mechanism.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.MovingBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The blocks as they are, with runes along their edges and, going up or down, an array turning beneath them. */
final class MovingBlocksRenderer extends EntityRenderer<MovingBlocks, MovingBlocksRenderer.State> {
    record Inside(Vec3 at, BlockEntityRenderState state) {}

    static final class State extends EntityRenderState {
        List<Look.Piece> pieces = List.of();
        List<Look.Rune> runes = List.of();
        final List<Inside> inside = new ArrayList<>();
        /** Which way they go, and how brightly the runes shine. */
        Vec3 way = Vec3.ZERO;
        float glow, age;
        boolean vertical;
        AABB bounds;
        /** How far from home; what is inside a wall there is not drawn. */
        double offset;
    }

    private static final RenderType RUNES = RenderTypes.eyes(MechanismsMod.id("textures/entity/runes.png")), ARRAY = RenderTypes.eyes(MechanismsMod.id("textures/entity/array.png"));
    private static final int ROWS = 4;
    private static final float WIDTH = 0.25f, OUT = 0.006f, SMALLER = 0.004f;

    MovingBlocksRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public State createRenderState() { return new State(); }
    @Override protected AABB getBoundingBoxForCulling(MovingBlocks blocks, float partialTicks) { return blocks.bounds().inflate(2); }

    /** From 0 to 1 in the first moments and back after they have arrived. */
    static float glow(MovingBlocks blocks, float partialTicks) {
        float t = blocks.elapsed() + partialTicks;
        return Mth.clamp(Math.min((t + 2) / 6, (blocks.motion().ticks() + 8 - t) / 10), 0, 1);
    }

    @Override public void extractRenderState(MovingBlocks blocks, State state, float partialTicks) {
        super.extractRenderState(blocks, state, partialTicks);
        state.inside.clear();
        if (blocks.cells() == null || !(blocks.level() instanceof ClientLevel level)) {
            state.pieces = List.of();
            state.runes = List.of();
            return;
        }
        double offset = blocks.offset(partialTicks);
        int whole = (int) Math.round(offset);
        var way = blocks.direction();
        var look = Look.of(blocks, level);
        state.way = way.getUnitVec3();
        state.pieces = look.pieces(way, whole, level);
        state.runes = look.runes;
        state.glow = glow(blocks, partialTicks);
        state.age = blocks.tickCount + partialTicks;
        state.vertical = way.getAxis() == Direction.Axis.Y;
        state.bounds = blocks.cells().bounds;
        state.offset = offset;
        var dispatcher = Minecraft.getInstance().getBlockEntityRenderDispatcher();
        for (var each : look.inside) {
            if (each.cell().hidden(offset)) continue;
            var entity = each.entity();
            var renderer = dispatcher.getRenderer(entity);
            if (renderer == null) continue;
            BlockEntityRenderState inside = dispatcher.tryExtractRenderState(entity, partialTicks, null, renderer.shouldRenderOffScreen());
            if (inside != null) state.inside.add(new Inside(Vec3.atLowerCornerOf(entity.getBlockPos()).add(state.way.scale(each.cell().reach(offset))), inside));
        }
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.pieces.isEmpty()) return;
        // From here on positions are those the blocks were taken from.
        pose.pushPose();
        pose.translate(-state.x, -state.y, -state.z);
        for (Look.Piece piece : state.pieces) {
            if (piece.cell.hidden(state.offset)) continue;
            BlockPos pos = piece.blockPos;
            pose.pushPose();
            Vec3 by = state.way.scale(piece.cell.reach(state.offset));
            pose.translate(pos.getX() - piece.shift.getX() + by.x, pos.getY() - piece.shift.getY() + by.y, pos.getZ() - piece.shift.getZ() + by.z);
            // A little smaller, so that sides which slide along a wall do not flicker.
            pose.translate(SMALLER / 2, SMALLER / 2, SMALLER / 2);
            pose.scale(1 - SMALLER, 1 - SMALLER, 1 - SMALLER);
            collector.submitMovingBlock(pose, piece, state.outlineColor);
            pose.popPose();
        }
        for (Inside inside : state.inside) {
            pose.pushPose();
            pose.translate(inside.at.x, inside.at.y, inside.at.z);
            Minecraft.getInstance().getBlockEntityRenderDispatcher().submit(inside.state, pose, collector, camera);
            pose.popPose();
        }
        if (state.glow > 0) {
            // Near the middle, so that the numbers stay small.
            Vec3 middle = state.bounds.getBottomCenter();
            pose.translate(middle.x, middle.y, middle.z);
            collector.submitCustomGeometry(pose, RUNES, (last, buffer) -> { for (Look.Rune rune : state.runes) if (!rune.cell().hidden(state.offset)) rune(last, buffer, rune, middle, state); });
            Vec3 by = state.way.scale(state.offset);
            pose.translate(by.x, by.y, by.z);
            if (state.vertical) collector.submitCustomGeometry(pose, ARRAY, (last, buffer) -> array(last, buffer, state));
        }
        pose.popPose();
    }

    private static void rune(PoseStack.Pose pose, VertexConsumer buffer, Look.Rune rune, Vec3 middle, State state) {
        Direction side = rune.side(), edge = rune.edge();
        // Along the edge, in the direction that makes the strip face outwards; the back is not drawn.
        var along = edge.getUnitVec3().cross(side.getUnitVec3());
        Vec3 corner = Vec3.atCenterOf(rune.cell().pos()).add(state.way.scale(rune.cell().reach(state.offset))).subtract(middle).add(side.getUnitVec3().scale(0.5 + OUT)).add(edge.getUnitVec3().scale(0.5));
        int hash = Mth.murmurHash3Mixer(rune.cell().pos().hashCode() * 31 + side.ordinal() * 7 + edge.ordinal());
        float top = (float) Math.floorMod(hash, ROWS) / ROWS, bottom = top + 1f / ROWS;
        double place = rune.cell().pos().getX() + rune.cell().pos().getY() + rune.cell().pos().getZ();
        int alpha = (int) (255 * state.glow * (0.72 + 0.28 * Math.sin(state.age * 0.22 + place * 0.9)));
        Vec3 half = along.scale(0.5), inner = edge.getUnitVec3().scale(-WIDTH);
        vertex(pose, buffer, corner.subtract(half), 0, top, alpha, side);
        vertex(pose, buffer, corner.subtract(half).add(inner), 0, bottom, alpha, side);
        vertex(pose, buffer, corner.add(half).add(inner), 1, bottom, alpha, side);
        vertex(pose, buffer, corner.add(half), 1, top, alpha, side);
    }

    private static void array(PoseStack.Pose pose, VertexConsumer buffer, State state) {
        double radius = (Math.max(state.bounds.getXsize(), state.bounds.getZsize()) + 1.6) / 2 * Math.sqrt(2);
        int alpha = (int) (215 * state.glow);
        for (int face = 0; face < 2; face++)
            for (int i = 0; i < 4; i++) {
                int corner = face == 0 ? i : 3 - i;
                double angle = state.age * 0.025 + Math.PI / 2 * corner;
                vertex(pose, buffer, new Vec3(Math.cos(angle) * radius, -0.05, Math.sin(angle) * radius), corner == 1 || corner == 2 ? 1 : 0, corner >= 2 ? 1 : 0, alpha, face == 0 ? Direction.DOWN : Direction.UP);
            }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 at, float u, float v, int alpha, Direction side) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(255, 255, 255, alpha).setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(pose, side.getStepX(), side.getStepY(), side.getStepZ());
    }
}
