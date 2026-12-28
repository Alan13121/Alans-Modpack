package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.sword.Formation;
import dev.alan.cultivation.sword.Growth;
import dev.alan.cultivation.sword.NativeSwords;
import dev.alan.cultivation.sword.SwordEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Draws flying swords. Those that keep formation follow the owner's own smooth position, so they never lag behind. */
final class SwordRenderer extends EntityRenderer<SwordEntity, SwordRenderer.State> {
    static final class State extends EntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        SwordEntity.Role role = SwordEntity.Role.HUNTER;
        boolean striking;
        float yaw, pitch, fan;
        /** How many swords it has devoured shows in here, 0 to {@link Growth#LAST_STAGE}. */
        int stage;
        boolean gliding;
        double time;
    }

    private static final RenderType AURA = RenderTypes.entityTranslucentEmissive(CultivationMod.id("textures/entity/sword_aura.png")), TAIL = RenderTypes.entityTranslucentEmissive(CultivationMod.id("textures/entity/sword_tail.png"));
    /** By stage. */
    private static final float[] SIZE = {1, 1, 1.25f, 1.25f, 1.6f}, AURA_WIDTH = {0, 0.32f, 0.4f, 0.45f, 0.85f}, TAIL_LENGTH = {0, 0, 2.5f, 3, 7};
    private static final int[] AURA_ALPHA = {0, 110, 140, 160, 225};
    /** Small images of itself that circle the blade. */
    private static final int SHADOWS = 4;

    private final ItemModelResolver items;

    SwordRenderer(EntityRendererProvider.Context context) {
        super(context);
        items = context.getItemModelResolver();
    }

    @Override public State createRenderState() { return new State(); }
    @Override protected int getBlockLightLevel(SwordEntity sword, BlockPos pos) { return 15; }
    /** The entity itself may be a few ticks behind the picture. */
    @Override protected boolean affectedByCulling(SwordEntity sword) { return false; }

    @Override public void extractRenderState(SwordEntity sword, State state, float partialTicks) {
        super.extractRenderState(sword, state, partialTicks);
        // NONE keeps the plain sprite: hilt at the lower left, tip at the upper right.
        items.updateForNonLiving(state.item, sword.item(), ItemDisplayContext.NONE, sword);
        state.role = sword.role();
        state.striking = sword.striking();
        state.yaw = sword.getYRot(partialTicks);
        state.pitch = sword.getXRot(partialTicks);
        state.time = sword.level().getGameTime() + partialTicks;
        state.stage = state.role == SwordEntity.Role.NATIVE || state.role == SwordEntity.Role.MOUNT ? Growth.stage(NativeSwords.devoured(sword.item())) : 0;
        state.gliding = state.striking && sword.position().distanceToSqr(sword.xo, sword.yo, sword.zo) > 0.04;
        if (state.striking || !(sword.owner() instanceof LivingEntity owner)) return;
        Vec3 at = owner.getPosition(partialTicks);
        float body = Mth.rotLerp(partialTicks, owner.yBodyRotO, owner.yBodyRot);
        double time = state.time;
        state.pitch = 0;
        switch (state.role) {
            case MOUNT -> {
                state.yaw = body;
                at = at.add(0, -0.08, 0);
            }
            case HUNTER -> {
                state.yaw = body;
                state.fan = Formation.fan(sword.index(), sword.count());
                at = Formation.waiting(at, body, sword.index(), sword.count(), time);
            }
            case DOMAIN -> {
                // Tangent to the circle, pointing where the sword is going.
                state.yaw = (float) Math.toDegrees(Formation.circleAngle(sword.index(), sword.count(), time));
                at = Formation.circling(at, sword.index(), sword.count(), time);
            }
            case NATIVE -> {
                state.yaw = body;
                at = Formation.sheathed(at, body, time);
            }
        }
        state.x = at.x;
        state.y = at.y;
        state.z = at.z;
    }

    /** Light around the blade, which points along z here, a tail behind it, and small swords around it. */
    private static void splendour(State state, PoseStack pose, SubmitNodeCollector collector) {
        float beat = 1 + 0.08f * (float) Math.sin(state.time * 0.15);
        int aura = AURA_ALPHA[state.stage] << 24 | 0xFFFFFF;
        collector.submitCustomGeometry(pose, AURA, (matrix, buffer) -> {
            for (int side = 0; side < 2; side++) strip(matrix, buffer, side == 0, -0.95f * beat, 0.95f * beat, AURA_WIDTH[state.stage] * beat, aura);
        });
        float length = TAIL_LENGTH[state.stage];
        if (state.gliding && length > 0) collector.submitCustomGeometry(pose, TAIL, (matrix, buffer) -> {
            for (int side = 0; side < 2; side++) strip(matrix, buffer, side == 0, -length, 0.3f, AURA_WIDTH[state.stage] * 0.6f, 0xE0FFFFFF);
        });
        if (state.stage < 3) return;
        for (int i = 0; i < SHADOWS; i++) {
            pose.pushPose();
            pose.rotateDegrees(Axis.ZP, (float) (state.time * 6 + i * 360.0 / SHADOWS));
            pose.translate(0.55f, 0, 0.1f * (float) Math.sin(state.time * 0.1 + i));
            pose.scale(0.38f, 0.38f, 0.38f);
            pose.rotateDegrees(Axis.YP, -90);
            pose.rotateDegrees(Axis.ZP, -45);
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
        }
    }

    /** A strip along z, lying or standing, seen from both sides. The far end is the bottom of the picture. */
    private static void strip(PoseStack.Pose pose, VertexConsumer buffer, boolean lying, float back, float front, float half, int color) {
        for (int face = -1; face <= 1; face += 2) {
            corner(pose, buffer, lying, -half * face, front, face > 0 ? 0 : 1, 0, face, color);
            corner(pose, buffer, lying, half * face, front, face > 0 ? 1 : 0, 0, face, color);
            corner(pose, buffer, lying, half * face, back, face > 0 ? 1 : 0, 1, face, color);
            corner(pose, buffer, lying, -half * face, back, face > 0 ? 0 : 1, 1, face, color);
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, boolean lying, float across, float z, float u, float v, int face, int color) {
        buffer.addVertex(pose, lying ? across : 0, lying ? 0 : across, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880)
            .setNormal(pose, lying ? 0 : face, lying ? face : 0, 0);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.item.isEmpty()) {
            pose.pushPose();
            pose.rotateDegrees(Axis.YP, -state.yaw);
            if (state.role == SwordEntity.Role.HUNTER && !state.striking) {
                // Upright behind the back, facing the viewer, tips spread outwards.
                pose.rotateDegrees(Axis.ZP, -state.fan);
                pose.rotateDegrees(Axis.ZP, 45);
                pose.scale(0.9f, 0.9f, 0.9f);
            } else {
                pose.rotateDegrees(Axis.XP, state.pitch);
                if (state.role == SwordEntity.Role.NATIVE && !state.striking) {
                    // Across the back, the hilt over the right shoulder.
                    pose.rotateDegrees(Axis.ZP, -50);
                    pose.rotateDegrees(Axis.YP, 90);
                }
                float size = SIZE[state.stage] * (state.role == SwordEntity.Role.MOUNT ? 1.7f : 1);
                pose.scale(size, size, size);
                if (state.stage > 0) splendour(state, pose, collector);
                // Tip forward; the ridden sword lies flat, the others stand on edge.
                if (state.role == SwordEntity.Role.MOUNT) pose.rotateDegrees(Axis.ZP, 90);
                pose.rotateDegrees(Axis.YP, -90);
                pose.rotateDegrees(Axis.ZP, -45);
            }
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
        }
        super.submit(state, pose, collector, camera);
    }
}
