package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.alan.cultivation.sword.Formation;
import dev.alan.cultivation.sword.SwordEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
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
    }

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
        if (state.striking || !(sword.owner() instanceof LivingEntity owner)) return;
        Vec3 at = owner.getPosition(partialTicks);
        float body = Mth.rotLerp(partialTicks, owner.yBodyRotO, owner.yBodyRot);
        double time = sword.level().getGameTime() + partialTicks;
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
        }
        state.x = at.x;
        state.y = at.y;
        state.z = at.z;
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
                // Tip forward; the ridden sword lies flat, the others stand on edge.
                pose.rotateDegrees(Axis.YP, -90);
                if (state.role == SwordEntity.Role.MOUNT) {
                    pose.rotateDegrees(Axis.XP, 90);
                    pose.scale(1.7f, 1.7f, 1.7f);
                }
                pose.rotateDegrees(Axis.ZP, -45);
            }
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
        }
        super.submit(state, pose, collector, camera);
    }
}
