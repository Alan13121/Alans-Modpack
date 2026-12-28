package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.client.mixin.ItemStackRenderStateAccessor;
import dev.alan.cultivation.sword.Formation;
import dev.alan.cultivation.sword.Growth;
import dev.alan.cultivation.sword.NativeSwords;
import dev.alan.cultivation.sword.SwordEntity;
import dev.alan.cultivation.treasure.Inlay;
import net.minecraft.client.Minecraft;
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
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** Draws flying swords. Those that keep formation follow the owner's own smooth position, so they never lag behind. */
final class SwordRenderer extends EntityRenderer<SwordEntity, SwordRenderer.State> {
    static final class State extends EntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        SwordEntity.Role role = SwordEntity.Role.HUNTER;
        boolean striking;
        float yaw, pitch, fan;
        /** How many swords it has devoured shows in here, 0 to {@link Growth#LAST_STAGE}. */
        int stage;
        /** For the giant sword; at its usual size 1. */
        float size = 1, roll;
        boolean gliding;
        /** How the native sword is held while it is not flying. */
        @Nullable Quaternionf turn;
        /** Of its core, or white. */
        int color = WHITE;
        double time;
        /** Seen by its own owner, through their own eyes, and close to them. */
        boolean own;
    }

    private static final int WHITE = 0xFFFFFF;
    private static final RenderType AURA = RenderTypes.entityTranslucentEmissive(CultivationMod.id("textures/entity/sword_aura.png")), TAIL = RenderTypes.entityTranslucentEmissive(CultivationMod.id("textures/entity/sword_tail.png")),
        PALE_AURA = RenderTypes.entityTranslucentEmissive(CultivationMod.id("textures/entity/sword_aura_pale.png")), PALE_TAIL = RenderTypes.entityTranslucentEmissive(CultivationMod.id("textures/entity/sword_tail_pale.png"));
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
        Inlay inlay = Inlay.of(sword.item());
        state.color = inlay == null ? WHITE : inlay.element().color;
        if (inlay != null) dye(state.item, ARGB.srgbLerp(0.65f, 0xFFFFFFFF, 0xFF000000 | state.color));
        state.turn = null;
        state.striking = sword.striking();
        state.yaw = sword.getYRot(partialTicks);
        state.pitch = sword.getXRot(partialTicks);
        state.time = sword.level().getGameTime() + partialTicks;
        state.stage = Growth.stage(NativeSwords.devoured(sword.item()));
        state.size = sword.size(partialTicks);
        state.roll = sword.roll(partialTicks);
        state.own = !state.striking && state.role != SwordEntity.Role.DOMAIN && ownEyes(sword);
        // At one's back it is out of sight, but a large one would reach past the head and into the picture.
        if (state.own && (state.role == SwordEntity.Role.HUNTER || state.role == SwordEntity.Role.NATIVE && !sword.spirit().out())) state.item.clear();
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
                state.turn = sword.spirit().turn(body, partialTicks);
                at = sword.spirit().place(at, Formation.sheathed(at, body, time), partialTicks);
            }
        }
        state.x = at.x;
        state.y = at.y;
        state.z = at.z;
    }

    private static boolean ownEyes(SwordEntity sword) {
        var client = Minecraft.getInstance();
        return client.options.getCameraType().isFirstPerson() && client.getCameraEntity() != null && sword.owner() == client.getCameraEntity();
    }

    private static void dye(ItemStackRenderState item, int color) {
        var layers = (ItemStackRenderStateAccessor) item;
        for (int i = 0; i < layers.cultivation$count(); i++) {
            var tints = layers.cultivation$layers()[i].tintLayers();
            // Pictures of items ask for the colour with the number of their layer.
            while (tints.size() < 2) tints.add(color);
        }
    }

    /** Light around the blade, which points along z here, a tail behind it, and small swords around it. */
    private static void splendour(State state, PoseStack pose, SubmitNodeCollector collector) {
        float beat = 1 + 0.08f * (float) Math.sin(state.time * 0.15);
        boolean dyed = state.color != WHITE;
        // A core shines through a plain blade as well.
        int light = Math.max(state.stage, 1), aura = AURA_ALPHA[light] << 24 | state.color;
        collector.submitCustomGeometry(pose, dyed ? PALE_AURA : AURA, (matrix, buffer) -> {
            for (int side = 0; side < 2; side++) strip(matrix, buffer, side == 0, -0.95f * beat, 0.95f * beat, AURA_WIDTH[light] * beat, aura);
        });
        float length = TAIL_LENGTH[state.stage];
        if (state.gliding && length > 0 && state.size <= 1.01f) collector.submitCustomGeometry(pose, dyed ? PALE_TAIL : TAIL, (matrix, buffer) -> {
            for (int side = 0; side < 2; side++) strip(matrix, buffer, side == 0, -length, 0.3f, AURA_WIDTH[state.stage] * 0.6f, 0xE0000000 | state.color);
        });
        // Around every one of a whole swarm they would only be a blur.
        if (state.stage < 3 || state.role == SwordEntity.Role.HUNTER || state.role == SwordEntity.Role.DOMAIN) return;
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
            // First the blade points along z, on edge.
            boolean waiting = state.role == SwordEntity.Role.HUNTER && !state.striking;
            if (state.turn != null) pose.rotate(state.turn);
            else {
                pose.rotateDegrees(Axis.YP, -state.yaw);
                if (waiting) {
                    // Upright behind the back, facing the viewer, tips spread outwards.
                    pose.rotateDegrees(Axis.ZP, -state.fan);
                    pose.rotateDegrees(Axis.XP, -90);
                    pose.rotateDegrees(Axis.ZP, 90);
                } else pose.rotateDegrees(Axis.XP, state.pitch);
                pose.rotateDegrees(Axis.ZP, state.roll);
            }
            float size = Math.max(state.size, SIZE[state.stage]) * (state.role == SwordEntity.Role.MOUNT ? 1.7f : waiting ? 0.9f : 1);
            pose.scale(size, size, size);
            // Its light is wider than the way to its owner's eyes.
            if (!state.own && (state.stage > 0 || state.color != WHITE)) splendour(state, pose, collector);
            // The ridden sword lies flat.
            if (state.role == SwordEntity.Role.MOUNT) pose.rotateDegrees(Axis.ZP, 90);
            pose.rotateDegrees(Axis.YP, -90);
            pose.rotateDegrees(Axis.ZP, -45);
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
        }
        super.submit(state, pose, collector, camera);
    }
}
