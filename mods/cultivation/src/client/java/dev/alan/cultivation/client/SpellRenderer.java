package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.CauldronType;
import dev.alan.cultivation.spell.SpellEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Draws spells: most are stretched blocks, the leaf, the phoenix and the mud are pictures. */
final class SpellRenderer extends EntityRenderer<SpellEntity, SpellRenderer.State> {
    static final class State extends EntityRenderState {
        final BlockModelRenderState block = new BlockModelRenderState();
        SpellEntity.Kind kind = SpellEntity.Kind.NEEDLE;
        float yaw, pitch, size, age;
        int index;
    }

    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
    private static final RenderType LEAF = RenderTypes.entityCutout(texture("leaf_blade")), MUD = RenderTypes.entityTranslucent(texture("mud")),
        WING = RenderTypes.entityTranslucentEmissive(texture("phoenix_wing")), BODY = RenderTypes.entityTranslucentEmissive(texture("phoenix_body"));
    private final BlockModelResolver blocks;

    SpellRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockModelResolver();
    }

    private static net.minecraft.resources.Identifier texture(String name) { return CultivationMod.id("textures/entity/" + name + ".png"); }

    private static Block block(SpellEntity.Kind kind, int index) {
        return switch (kind) {
            case CAULDRON, WARD -> AlchemyContent.CAULDRONS.get(CauldronType.values()[Math.clamp(index, 0, CauldronType.values().length - 1)]);
            case NEEDLE -> Blocks.GOLD_BLOCK;
            case FIREBALL, METEOR, MOLTEN, DRAGON -> Blocks.MAGMA_BLOCK;
            case ICE_LANCE -> Blocks.BLUE_ICE;
            case SPIKE -> Blocks.POINTED_DRIPSTONE;
            case VINE -> Blocks.CAVE_VINES_PLANT;
            case HAND -> Blocks.NETHER_WART_BLOCK;
            case LEAF, MUD, PHOENIX -> null;
        };
    }

    @Override public State createRenderState() { return new State(); }
    @Override protected boolean affectedByCulling(SpellEntity spell) { return false; }

    @Override protected int getBlockLightLevel(SpellEntity spell, BlockPos pos) {
        return switch (spell.kind()) {
            case SPIKE, VINE, MUD -> super.getBlockLightLevel(spell, pos);
            default -> 15;
        };
    }

    @Override public void extractRenderState(SpellEntity spell, State state, float partialTicks) {
        super.extractRenderState(spell, state, partialTicks);
        state.kind = spell.kind();
        state.size = spell.size();
        state.index = spell.index();
        state.age = spell.tickCount + partialTicks;
        state.yaw = spell.getYRot(partialTicks);
        state.pitch = spell.getXRot(partialTicks);
        Block block = block(state.kind, state.index);
        if (block == null) state.block.clear();
        else blocks.update(state.block, block.defaultBlockState(), CONTEXT);
        if ((state.kind == SpellEntity.Kind.LEAF || state.kind == SpellEntity.Kind.WARD) && spell.owner() != null) {
            Vec3 at = spell.owner().getPosition(partialTicks);
            state.x = at.x;
            state.y = at.y;
            state.z = at.z;
        }
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        float s = state.size;
        // Grows out of the ground at the start and sinks back at the end.
        float rise = Mth.clamp(Math.min(state.age / 4, (state.kind.life - state.age) / 5), 0, 1);
        switch (state.kind) {
            case NEEDLE -> bolt(state, pose, collector, 0.07f * s, 1.1f * s);
            case ICE_LANCE -> bolt(state, pose, collector, 0.24f * s, 1.9f * s);
            case FIREBALL -> tumble(state, pose, collector, 0.8f * s);
            case MOLTEN -> tumble(state, pose, collector, 0.35f * s);
            case METEOR -> tumble(state, pose, collector, 1.7f * s);
            // Upside down and huge on its way down, so its mouth swallows what is below.
            case CAULDRON -> {
                pose.rotateDegrees(Axis.XP, 180);
                pose.translate(0, -2.5f * s, 0);
                cube(state, pose, collector, 5 * s, 5 * s, 5 * s, 0.5f);
            }
            case WARD -> ward(state, pose, collector, s * rise);
            case HAND -> hand(state, pose, collector, s);
            case DRAGON -> dragon(state, pose, collector, s);
            case SPIKE -> {
                pose.rotateDegrees(Axis.YP, state.index * 47);
                pose.translate(0, (rise - 1) * s, 0);
                cube(state, pose, collector, s * 0.9f, s * 1.3f, s * 0.9f, 0);
            }
            case VINE -> {
                for (int i = 0; i < 3; i++) {
                    pose.rotateDegrees(Axis.YP, 60);
                    cube(state, pose, collector, s, s * 1.2f * rise, s, 0);
                }
            }
            case LEAF -> leaf(state, pose, collector);
            case PHOENIX -> phoenix(state, pose, collector);
            case MUD -> {
                float r = s * rise;
                collector.submitCustomGeometry(pose, MUD, (m, b) -> quad(m, b, state.lightCoords, -r, 0, -r, r, 0, -r, r, 0, r, -r, 0, r));
            }
        }
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }

    private static void bolt(State state, PoseStack pose, SubmitNodeCollector collector, float thick, float length) {
        pose.rotateDegrees(Axis.YP, -state.yaw);
        pose.rotateDegrees(Axis.XP, state.pitch);
        cube(state, pose, collector, thick, thick, length, 0.5f);
    }

    private static void tumble(State state, PoseStack pose, SubmitNodeCollector collector, float size) {
        pose.rotateDegrees(Axis.YP, state.age * 17);
        pose.rotateDegrees(Axis.XP, state.age * 23);
        cube(state, pose, collector, size, size, size, 0.5f);
        // A second cube at an angle rounds the first one off.
        pose.rotateDegrees(Axis.YP, 45);
        pose.rotateDegrees(Axis.XP, 45);
        cube(state, pose, collector, size * 0.85f, size * 0.85f, size * 0.85f, 0.5f);
    }

    /** @param sunk how much of the height lies below the entity: 0.5 centres the block */
    private static void cube(State state, PoseStack pose, SubmitNodeCollector collector, float x, float y, float z, float sunk) {
        pose.pushPose();
        pose.scale(x, y, z);
        pose.translate(-0.5f, -sunk, -0.5f);
        state.block.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
    }

    /** Four small cauldrons circling whoever they guard: the owner has to see where they are going. */
    private static void ward(State state, PoseStack pose, SubmitNodeCollector collector, float s) {
        pose.rotateDegrees(Axis.YP, state.age * 6);
        for (int i = 0; i < 4; i++) {
            pose.rotateDegrees(Axis.YP, 90);
            pose.pushPose();
            pose.translate(1.5f, 0.7f + 0.15f * Mth.sin(state.age * 0.15f + i * 1.6f), 0);
            cube(state, pose, collector, 0.6f * s, 0.6f * s, 0.6f * s, 0.5f);
            pose.popPose();
        }
    }

    /** An open hand on its way out, palm first; it closes once it has something. */
    private static void hand(State state, PoseStack pose, SubmitNodeCollector collector, float s) {
        pose.rotateDegrees(Axis.YP, -state.yaw);
        pose.rotateDegrees(Axis.XP, state.pitch);
        float grip = 12 + 62 * Mth.clamp((state.age - 6) / 4, 0, 1);
        // The palm stands behind the prey, the fingers reach past it on every side.
        pose.translate(0, 0, -0.75f * s);
        cube(state, pose, collector, 1.3f * s, 1f * s, 0.35f * s, 0.5f);
        pose.pushPose();
        pose.translate(0, 0, -0.7f * s);
        cube(state, pose, collector, 0.6f * s, 0.6f * s, 1.1f * s, 0.5f);
        pose.popPose();
        for (int i = 0; i < 5; i++) {
            pose.pushPose();
            // Four fingers along the top edge, the thumb comes from below.
            if (i == 4) {
                pose.rotateDegrees(Axis.ZP, 180);
                pose.translate(0.35f * s, 0, 0);
            } else pose.translate((i - 1.5f) * 0.38f * s, 0, 0);
            pose.translate(0, 0.45f * s, 0.1f * s);
            pose.rotateDegrees(Axis.XP, grip * 0.55f - 25);
            finger(state, pose, collector, 0.24f * s, 0.85f * s);
            pose.translate(0, 0, 0.8f * s);
            pose.rotateDegrees(Axis.XP, grip * 0.8f);
            finger(state, pose, collector, 0.2f * s, 0.7f * s);
            pose.popPose();
        }
    }

    private static void finger(State state, PoseStack pose, SubmitNodeCollector collector, float thick, float length) {
        pose.pushPose();
        pose.translate(0, 0, length / 2);
        cube(state, pose, collector, thick, thick, length, 0.5f);
        pose.popPose();
    }

    /** A head and a tail of ever smaller pieces that swings from side to side. */
    private static void dragon(State state, PoseStack pose, SubmitNodeCollector collector, float s) {
        pose.rotateDegrees(Axis.YP, -state.yaw);
        pose.rotateDegrees(Axis.XP, state.pitch);
        for (int i = 0; i < 9; i++) {
            float size = (i == 0 ? 0.55f : 0.42f - i * 0.035f) * s, swing = Math.min(1, i / 3f) * 0.35f;
            pose.pushPose();
            pose.translate(Mth.sin(state.age * 0.7f - i * 0.8f) * swing, Mth.cos(state.age * 0.5f - i * 0.7f) * swing * 0.6f, -i * 0.36f * s);
            cube(state, pose, collector, size, size, size * 1.1f, 0.5f);
            pose.popPose();
        }
    }

    private static void leaf(State state, PoseStack pose, SubmitNodeCollector collector) {
        float s = state.size, out = Math.min(1, state.age / 6);
        pose.rotateDegrees(Axis.YP, state.index * 45 + state.age * 22);
        pose.translate(2.4f * s * out, (0.9f + 0.35f * Mth.sin(state.age * 0.25f + state.index)) * s, 0);
        pose.rotateDegrees(Axis.ZP, state.index % 2 == 0 ? 25 : -25);
        float w = 0.3f * s, l = 0.65f * s;
        collector.submitCustomGeometry(pose, LEAF, (m, b) -> quad(m, b, state.lightCoords, -w, 0, -l, w, 0, -l, w, 0, l, -w, 0, l));
    }

    private static void phoenix(State state, PoseStack pose, SubmitNodeCollector collector) {
        float s = state.size, flap = 28 * Mth.sin(state.age * 0.9f) + 8;
        pose.rotateDegrees(Axis.YP, -state.yaw);
        pose.rotateDegrees(Axis.XP, state.pitch);
        // Raised at the front, so the one who sent it sees the wings and not just their edge.
        pose.rotateDegrees(Axis.XP, -28);
        // Head at the front (+Z); lying flat and standing on edge, so it has a shape from every side.
        collector.submitCustomGeometry(pose, BODY, (m, b) -> quad(m, b, state.lightCoords, -0.6f * s, 0, 1.2f * s, 0.6f * s, 0, 1.2f * s, 0.6f * s, 0, -2.2f * s, -0.6f * s, 0, -2.2f * s));
        collector.submitCustomGeometry(pose, BODY, (m, b) -> quad(m, b, state.lightCoords, 0, -0.6f * s, 1.2f * s, 0, 0.6f * s, 1.2f * s, 0, 0.6f * s, -2.2f * s, 0, -0.6f * s, -2.2f * s));
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.rotateDegrees(Axis.ZP, flap * side);
            float w = 2.4f * s * side;
            collector.submitCustomGeometry(pose, WING, (m, b) -> quad(m, b, state.lightCoords, 0, 0, 0.8f * s, w, 0, 0.8f * s, w, 0, -1.1f * s, 0, 0, -1.1f * s));
            pose.popPose();
        }
    }

    /** Four corners: top left, top right, bottom right, bottom left of the picture. Drawn from both sides. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int light, float... c) {
        for (int i = 0; i < 4; i++) vertex(pose, buffer, light, c, i, 1);
        for (int i = 3; i >= 0; i--) vertex(pose, buffer, light, c, i, -1);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int light, float[] c, int i, int side) {
        buffer.addVertex(pose, c[i * 3], c[i * 3 + 1] + side * 0.002f, c[i * 3 + 2]).setColor(-1).setUv(i == 1 || i == 2 ? 1 : 0, i >= 2 ? 1 : 0)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
}
