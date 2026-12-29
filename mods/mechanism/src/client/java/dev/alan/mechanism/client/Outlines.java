package dev.alan.mechanism.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alan.mechanism.FloorSignBlockEntity;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Kind;
import dev.alan.mechanism.Lifts;
import dev.alan.mechanism.Mechanism;
import dev.alan.mechanism.SwitchBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What one sees with the ruler in the hand: frames, connections, and where the blocks will be. */
final class Outlines {
    private static final int GOLD = 0xFFF2C14E, JADE = 0xFF78ECE2, PALE = 0x9078ECE2, RED = 0xFFE0705A, THREAD = 0xC0F2E3B3;
    /** With more blocks than this only the outline of the preview is drawn. */
    private static final int MOST_GHOSTS = 1024;
    private static final int CHUNKS = 4;
    private static List<BlockEntity> switches = List.of();
    private static int looked = -100;

    private Outlines() {}

    static void draw(Minecraft client, LocalPlayer player) {
        try (var ignored = client.collectPerTickGizmos()) {
            var draft = Ruler.draft();
            for (Mechanism mechanism : Ruler.near()) {
                if (draft != null && draft.id() == mechanism.id()) continue;
                AABB box = Ruler.box(mechanism.now());
                boolean looking = box.inflate(0.02).clip(player.getEyePosition(), player.getEyePosition().add(player.getViewVector(1).scale(16))).isPresent();
                Gizmos.cuboid(box.inflate(0.01), GizmoStyle.stroke(looking ? JADE : PALE, looking ? 3 : 1.5f)).setAlwaysOnTop();
                if (mechanism.state().at() != 0 && !mechanism.lift()) Gizmos.cuboid(Ruler.box(mechanism.frame()).inflate(0.01), GizmoStyle.stroke(0x5078ECE2, 1.5f)).setAlwaysOnTop();
                if (box.distanceToSqr(player.position()) < 24 * 24) Gizmos.billboardText(Ruler.name(mechanism).getString(), box.getCenter().with(Direction.Axis.Y, box.maxY + 0.3), TextGizmo.Style.forColorAndCentered(JADE).withScale(0.5f)).setAlwaysOnTop();
            }
            links(player);
            if (Ruler.first() != null) {
                Gizmos.cuboid(Ruler.first(), 0.01f, GizmoStyle.stroke(GOLD, 3)).setAlwaysOnTop();
                if (player.pick(Ruler.RANGE, 1, false) instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                    var frame = Frame.of(Ruler.first(), hit.getBlockPos());
                    Gizmos.cuboid(Ruler.box(frame).inflate(0.02), GizmoStyle.strokeAndFill(frame.fits() ? GOLD : RED, 2, frame.fits() ? 0x20F2C14E : 0x30E0705A)).setAlwaysOnTop();
                }
            }
            if (draft != null) draft(draft);
        }
    }

    private static void draft(Mechanism draft) {
        Frame frame = draft.frame();
        Gizmos.cuboid(Ruler.box(frame).inflate(0.015), GizmoStyle.strokeAndFill(GOLD, 3, 0x14F2C14E)).setAlwaysOnTop();
        int shown = 0;
        for (int i = frame.skipped().nextSetBit(0); i >= 0 && shown++ < 256; i = frame.skipped().nextSetBit(i + 1)) Gizmos.cuboid(frame.at(i), -0.1f, GizmoStyle.stroke(RED, 1.5f)).setAlwaysOnTop();
        if (draft.plan().kind() == Kind.SPLIT) {
            Direction way = Direction.fromAxisAndDirection(draft.plan().way().getAxis(), Direction.AxisDirection.POSITIVE);
            double half = (frame.size(way.getAxis()) + 1) / 2;
            AABB box = Ruler.box(frame);
            Vec3 by = way.getUnitVec3().scale(draft.plan().distance());
            Vec3 cut = way.getUnitVec3().scale(half), rest = way.getUnitVec3().scale(frame.size(way.getAxis()) - half);
            ghost(box.contract(rest.x, rest.y, rest.z).move(by.reverse()));
            ghost(box.contract(-cut.x, -cut.y, -cut.z).move(by));
        } else if (draft.lift()) {
            // Where the plaques around would make it stop.
            for (BlockEntity entity : switches) if (entity instanceof FloorSignBlockEntity sign && !sign.isRemoved() && Lifts.apart(draft, sign.getBlockPos()) <= Lifts.NEAR && sign.floor() != frame.min().getY()) ghost(Ruler.box(draft.shifted(sign.floor() - frame.min().getY())));
        } else ghost(Ruler.box(draft.shifted(draft.plan().distance())));
        Vec3 middle = Ruler.box(frame).getCenter();
        if (!draft.lift()) Gizmos.arrow(middle, middle.add(draft.plan().way().getUnitVec3().scale(Math.max(1.5, draft.plan().distance()))), JADE, 3).setAlwaysOnTop();
        draft.triggers().knockAt().ifPresent(pos -> Gizmos.cuboid(pos, 0.03f, GizmoStyle.stroke(0xFFE8A0FF, 3)).setAlwaysOnTop());
        for (var signal : draft.triggers().signals()) Gizmos.cuboid(signal.pos(), 0.03f, GizmoStyle.stroke(RED, 3)).setAlwaysOnTop();
    }

    private static void ghost(AABB box) { Gizmos.cuboid(box.deflate(0.02), GizmoStyle.strokeAndFill(JADE, 1.5f, 0x1878ECE2)).setAlwaysOnTop(); }

    /** Threads from the switches and signs around to what they are connected to. */
    private static void links(LocalPlayer player) {
        if (Math.abs(player.tickCount - looked) >= 20) {
            looked = player.tickCount;
            var found = new ArrayList<BlockEntity>();
            int x = SectionPos.blockToSectionCoord(player.getBlockX()), z = SectionPos.blockToSectionCoord(player.getBlockZ());
            for (int i = -CHUNKS; i <= CHUNKS; i++) for (int j = -CHUNKS; j <= CHUNKS; j++)
                if (player.level().hasChunk(x + i, z + j)) for (BlockEntity entity : player.level().getChunk(x + i, z + j).getBlockEntities().values()) if (entity instanceof SwitchBlockEntity || entity instanceof FloorSignBlockEntity) found.add(entity);
            switches = found;
        }
        for (BlockEntity entity : switches) {
            if (entity.isRemoved() || entity.getLevel() != player.level()) continue;
            boolean chosen = entity.getBlockPos().equals(Ruler.from());
            Gizmos.cuboid(entity.getBlockPos(), 0.02f, GizmoStyle.stroke(chosen ? GOLD : THREAD, chosen ? 4 : 1.5f)).setAlwaysOnTop();
            List<Integer> links = entity instanceof SwitchBlockEntity one ? one.links() : ((FloorSignBlockEntity) entity).doors();
            for (int link : links) {
                var mechanism = Ruler.near(link);
                if (mechanism != null) Gizmos.line(Vec3.atCenterOf(entity.getBlockPos()), Ruler.box(mechanism.frame()).getCenter(), chosen ? GOLD : THREAD, chosen ? 3 : 1.5f).setAlwaysOnTop();
            }
        }
    }

    // --- the blocks as they will be

    static void submit(LevelRenderContext context) {
        var mc = Minecraft.getInstance();
        var draft = Ruler.draft();
        if (draft == null || mc.level == null || !Ruler.held(mc.player) || draft.state().at() != 0 || draft.lift()) return;
        var frame = draft.frame();
        var ghosts = new ArrayList<BlockPos>();
        for (BlockPos pos : BlockPos.betweenClosed(frame.min(), frame.max())) {
            if (!frame.has(pos) || draft.stays(pos) || mc.level.getBlockState(pos).getRenderShape() != RenderShape.MODEL) continue;
            boolean seen = false;
            // Steps come apart, so all of their sides can be seen.
            for (Direction side : Direction.values()) seen |= draft.stairs() || !frame.has(pos.relative(side)) || !mc.level.getBlockState(pos.relative(side)).isSolidRender();
            if (seen) ghosts.add(pos.immutable());
            if (ghosts.size() > MOST_GHOSTS) return;
        }
        if (ghosts.isEmpty()) return;
        Vec3 eye = context.levelState().cameraRenderState.pos;
        PoseStack pose = context.poseStack();
        int distance = draft.plan().distance();
        var level = mc.level;
        // Near the frame, so that the numbers stay small.
        BlockPos middle = frame.min();
        pose.pushPose();
        pose.translate(middle.getX() - eye.x, middle.getY() - eye.y, middle.getZ() - eye.z);
        context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.translucentMovingBlock(), (last, buffer) -> {
            var renderer = new ModelBlockRenderer(false, false, mc.getBlockColors());
            var models = mc.getModelManager().getBlockStateModelSet();
            var each = new PoseStack();
            for (BlockPos home : ghosts) {
                BlockState state = level.getBlockState(home);
                BlockPos there = home.relative(draft.way(home), draft.reach(home, distance));
                if (level.getBlockState(there).isSolidRender()) continue;
                each.setIdentity();
                each.mulPose(last.pose());
                each.translate((double) there.getX() - middle.getX() + 0.001, (double) there.getY() - middle.getY() + 0.001, (double) there.getZ() - middle.getZ() + 0.001);
                each.scale(0.998f, 0.998f, 0.998f);
                renderer.tesselateBlock((x, y, z, quad, instance) -> {
                    instance.multiplyColor(0x90C8FFFA);
                    buffer.putBakedQuad(each.last(), quad, instance);
                }, 0, 0, 0, level, there, state, models.get(state), state.getSeed(home));
            }
        });
        pose.popPose();
    }
}
