package dev.alan.mechanism.client;

import dev.alan.mechanism.Body;
import dev.alan.mechanism.Craft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/** A carved figure in a cloth coat, one and a half blocks high, with pegs in its joints. It moves as if it hung on strings: quickly into a pose, then a moment of rest. */
final class PuppetModel extends EntityModel<PuppetModel.State> {
    static final class State extends LivingEntityRenderState {
        /** Ticks since it began to swing its tool. */
        float swing;
        /** What the jade in its chest shines like. */
        int jade;
        Craft craft = Craft.DIG;
        Body body = Body.WOOD;
        /** Whether something keeps it from its work. */
        boolean stuck;
        /** Where the one who looks at it is, seen from its body. */
        float towards;
    }

    private static final float PI = (float) Math.PI;

    /** Only there when the model was made with what {@link #createGear} has. */
    private final @Nullable ModelPart trowel, line, shield, crossbow;
    private final ModelPart body, head, talisman, rightArm, leftArm, rightForearm, leftForearm, pick, axe, sickle, basket, pole, rightLoad, leftLoad, sign, rightLeg, leftLeg, rightShin, leftShin, front, back, rightSide, leftSide;

    PuppetModel(ModelPart root) {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        talisman = head.getChild("talisman");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightForearm = rightArm.getChild("forearm");
        leftForearm = leftArm.getChild("forearm");
        pick = rightForearm.getChild("pick");
        axe = rightForearm.getChild("axe");
        sickle = rightForearm.getChild("sickle");
        basket = body.getChild("basket");
        pole = body.getChild("pole");
        rightLoad = pole.getChild("right_load");
        leftLoad = pole.getChild("left_load");
        sign = root.getChild("sign");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        rightShin = rightLeg.getChild("shin");
        leftShin = leftLeg.getChild("shin");
        front = body.getChild("front");
        back = body.getChild("back");
        rightSide = body.getChild("right_side");
        leftSide = body.getChild("left_side");
        boolean gear = rightForearm.hasChild("trowel");
        trowel = gear ? rightForearm.getChild("trowel") : null;
        crossbow = gear ? rightForearm.getChild("crossbow") : null;
        line = gear ? leftForearm.getChild("line") : null;
        shield = gear ? leftForearm.getChild("shield") : null;
    }

    private static CubeListBuilder box(int u, int v, float x, float y, float z, int w, int h, int d, float more) { return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(more)); }

    static LayerDefinition create() { return LayerDefinition.create(mesh(), 64, 64); }

    /** The same joints without a body, and in its hands what has a picture of its own: trowel and ink line, crossbow and shield. */
    static LayerDefinition createGear() {
        var mesh = mesh();
        mesh.getRoot().clearRecursively();
        PartDefinition body = mesh.getRoot().getChild("body"), right = body.getChild("right_arm").getChild("forearm"), left = body.getChild("left_arm").getChild("forearm");
        right.addOrReplaceChild("trowel", box(0, 0, -0.5f, -1, -0.5f, 1, 4, 1, 0).texOffs(8, 0).addBox(-1.5f, 3, -0.5f, 3, 5, 1, new CubeDeformation(0, 0, -0.25f)), PartPose.offset(0, 4.4f, 0));
        right.addOrReplaceChild("crossbow", box(0, 20, -0.5f, -3, -0.5f, 1, 10, 1, 0.1f).texOffs(8, 20).addBox(-1, -1, -3.4f, 2, 4, 3).texOffs(20, 20).addBox(-4.5f, 5, -0.9f, 9, 1, 1)
            .texOffs(20, 24).addBox(-5.3f, 4.2f, -0.9f, 1, 1, 1).texOffs(20, 24).addBox(4.3f, 4.2f, -0.9f, 1, 1, 1), PartPose.offset(0, 4.4f, 0));
        left.addOrReplaceChild("line", box(16, 0, -1.5f, 0, -2.5f, 3, 3, 4, 0).texOffs(32, 0).addBox(-0.5f, 0.5f, -4, 1, 2, 2), PartPose.offset(0, 4.6f, 0));
        left.addOrReplaceChild("shield", box(0, 8, -4, 0, -5, 8, 1, 9, 0).texOffs(36, 8).addBox(-1, 0.6f, -1.5f, 2, 1, 2), PartPose.offset(-0.6f, 4.9f, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static MeshDefinition mesh() {
        var mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", box(0, 14, -3, -7, -2, 6, 7, 4, 0)
            .texOffs(20, 14).addBox(-3, -7, -2, 6, 7, 4, new CubeDeformation(0.35f))
            .texOffs(0, 25).addBox(-3, -2, -2, 6, 2, 4, new CubeDeformation(0.55f))
            .texOffs(40, 14).addBox(-1, -5.8f, -2.75f, 2, 2, 1)
            .texOffs(28, 8).addBox(-1, -7.8f, -1, 2, 1, 2), PartPose.offset(0, 16, 0));
        PartDefinition head = body.addOrReplaceChild("head", box(0, 0, -3.5f, -7, -3.5f, 7, 7, 7, 0)
            .texOffs(28, 0).addBox(-1.5f, -8.8f, -0.5f, 3, 2, 3)
            .texOffs(28, 5).addBox(-3, -8.3f, 0.5f, 6, 1, 1, new CubeDeformation(-0.15f)), PartPose.offset(0, -7.5f, 0));
        head.addOrReplaceChild("talisman", box(42, 0, -1.5f, 0, 0, 3, 5, 0, 0), PartPose.offset(0, -6.8f, -3.65f));
        for (int side = -1; side <= 1; side += 2) {
            String name = side < 0 ? "right" : "left";
            PartDefinition arm = body.addOrReplaceChild(name + "_arm", box(0, 37, -1, -1, -1, 2, 4, 2, 0).texOffs(8, 37).addBox(-1, -1, -1, 2, 4, 2, new CubeDeformation(0.4f)), PartPose.offset(side * 4.4f, -6, 0));
            PartDefinition forearm = arm.addOrReplaceChild("forearm", box(16, 37, -1, 0.2f, -1, 2, 5, 2, -0.05f).texOffs(26, 31).addBox(-1.5f, -0.4f, -0.5f, 3, 1, 1), PartPose.offset(0, 3.4f, 0));
            if (side < 0) {
                forearm.addOrReplaceChild("axe", box(0, 44, -0.5f, -0.5f, -9, 1, 1, 12, 0).texOffs(30, 44).addBox(-0.5f, -0.2f, -9.4f, 1, 5, 4)
                    .texOffs(34, 37).addBox(-1, -1, -8.4f, 2, 2, 2, new CubeDeformation(-0.2f)), PartPose.offset(0, 4.4f, 0));
                forearm.addOrReplaceChild("sickle", box(0, 57, -0.5f, -0.5f, -4, 1, 1, 5, 0).texOffs(30, 53).addBox(-0.5f, -0.6f, -8.6f, 1, 1, 5, new CubeDeformation(-0.05f)).texOffs(42, 53).addBox(-0.5f, 0.3f, -9.1f, 1, 3, 1, new CubeDeformation(-0.08f)), PartPose.offset(0, 4.4f, 0));
            }
            if (side < 0) forearm.addOrReplaceChild("pick", box(0, 44, -0.5f, -0.5f, -9, 1, 1, 12, 0)
                .texOffs(26, 37).addBox(-0.5f, -4, -8.8f, 1, 8, 1)
                .texOffs(30, 37).addBox(-0.5f, -4.8f, -8.2f, 1, 1, 1, new CubeDeformation(-0.1f))
                .texOffs(30, 37).addBox(-0.5f, 3.8f, -8.2f, 1, 1, 1, new CubeDeformation(-0.1f))
                .texOffs(34, 37).addBox(-1, -1, -9.3f, 2, 2, 2, new CubeDeformation(-0.2f)), PartPose.offset(0, 4.4f, 0));
            PartDefinition leg = root.addOrReplaceChild(name + "_leg", box(0, 31, -1, 0, -1, 2, 4, 2, 0), PartPose.offset(side * 1.6f, 16, 0));
            leg.addOrReplaceChild("shin", box(8, 31, -1, 0, -1, 2, 4, 2, -0.05f).texOffs(26, 31).addBox(-1.5f, -0.5f, -0.5f, 3, 1, 1).texOffs(16, 31).addBox(-1, 1.85f, -2, 2, 2, 3, new CubeDeformation(0.15f)), PartPose.offset(0, 4, 0));
            body.addOrReplaceChild(name + "_side", box(44, 25, 0, 0, -2, 0, 4, 4, 0), PartPose.offset(side * 3.4f, 0, 0));
        }
        body.addOrReplaceChild("basket", box(42, 44, -2.5f, -6.8f, 2.6f, 5, 6, 3, 0), PartPose.ZERO);
        PartDefinition pole = body.addOrReplaceChild("pole", box(26, 62, -9, -0.5f, -0.5f, 18, 1, 1, 0), PartPose.offset(0, -7.4f, 1.2f));
        for (int side = -1; side <= 1; side += 2) pole.addOrReplaceChild(side < 0 ? "right_load" : "left_load", box(58, 44, -0.5f, 0, -0.5f, 1, 5, 1, -0.3f).texOffs(46, 53).addBox(-2, 4.5f, -2, 4, 4, 4), PartPose.offset(side * 8.2f, 0.3f, 0));
        root.addOrReplaceChild("sign", box(48, 0, -2.5f, -7, 0, 5, 7, 0, 0), PartPose.offset(0, -3, 0));
        body.addOrReplaceChild("front", box(20, 25, -3, 0, 0, 6, 4, 0, 0), PartPose.offset(0, 0, -2.4f));
        body.addOrReplaceChild("back", box(32, 25, -3, 0, 0, 6, 5, 0, 0), PartPose.offset(0, 0, 2.4f));
        return mesh;
    }

    /** Goes through the same numbers in little jerks. @param rests how many in one unit */
    private static float jerky(float x, float rests) {
        float at = x * rests, whole = Mth.floor(at), part = Math.min(1, (at - whole) * 1.7f);
        return (whole + part * part * (3 - 2 * part)) / rests;
    }

    @Override public void setupAnim(State state) {
        super.setupAnim(state);
        float going = Math.min(1, state.walkAnimationSpeed * 2.2f), step = jerky(state.walkAnimationPos * 0.95f, 8 / PI), time = state.ageInTicks;
        float sin = Mth.sin(step), cos = Mth.cos(step), breath = Mth.sin(time * 0.07f), nod = Mth.sin(jerky(time * 0.045f, 3));

        rightLeg.xRot = cos * 0.85f * going - 0.15f * going;
        leftLeg.xRot = -cos * 0.85f * going - 0.15f * going;
        rightShin.xRot = Math.max(0, sin) * 1.1f * going;
        leftShin.xRot = Math.max(0, -sin) * 1.1f * going;
        // It hardly touches the ground.
        float rise = Math.abs(sin) * 1.1f * going;
        body.y -= rise;
        rightLeg.y -= rise;
        leftLeg.y -= rise;
        body.zRot = cos * 0.07f * going + breath * 0.012f;
        body.yRot = -cos * 0.12f * going;

        head.xRot = state.xRot * PI / 180 * 0.8f + 0.06f + nod * 0.05f * (1 - going);
        head.yRot = state.yRot * PI / 180;
        head.zRot = Mth.cos(step - 0.7f) * 0.13f * going + nod * 0.07f * (1 - going);
        talisman.xRot = -0.08f - 0.35f * going - Math.max(0, breath) * 0.06f - Math.max(0, head.xRot) * 0.6f;

        leftArm.xRot = cos * 0.7f * going + breath * 0.03f;
        leftArm.zRot = -0.12f;
        leftForearm.xRot = -0.2f - 0.35f * going;
        // The pick lies on its shoulder.
        rightArm.xRot = -0.35f - cos * 0.12f * going;
        rightArm.zRot = 0.14f;
        rightForearm.xRot = -1.95f + breath * 0.03f;
        pick.zRot = 0;
        pick.visible = state.craft == Craft.DIG;
        axe.visible = state.craft == Craft.FELL;
        sickle.visible = basket.visible = state.craft == Craft.GATHER;
        pole.visible = state.craft == Craft.CARRY;
        sign.visible = state.stuck;
        sign.y += Mth.sin(time * 0.12f) * 0.8f;
        sign.yRot = state.towards + Mth.sin(time * 0.05f) * 0.3f;
        if (state.craft == Craft.GATHER) {
            rightArm.xRot = -0.15f - cos * 0.3f * going;
            rightForearm.xRot = -0.9f;
        }
        if (state.craft == Craft.CARRY) {
            // Both hands are up at the pole, and the baskets swing.
            rightArm.xRot = leftArm.xRot = -0.5f;
            rightArm.zRot = 0.75f;
            leftArm.zRot = -0.75f;
            rightForearm.xRot = leftForearm.xRot = -2.1f;
            pole.zRot = -body.zRot * 0.8f;
            rightLoad.xRot = leftLoad.xRot = Mth.cos(step - 0.9f) * 0.25f * going;
            rightLoad.zRot = leftLoad.zRot = -body.zRot + breath * 0.03f;
        }

        if (trowel != null) {
            trowel.visible = line.visible = state.craft == Craft.BUILD;
            shield.visible = crossbow.visible = state.craft == Craft.GUARD;
        }
        if (state.craft == Craft.BUILD) {
            rightArm.xRot = 0.1f - cos * 0.4f * going;
            rightForearm.xRot = -1.1f;
            leftForearm.xRot = -1.0f;
            leftArm.zRot = 0.05f;
        }
        if (state.craft == Craft.GUARD) {
            // The shield in front of it, and the crossbow ready.
            rightArm.xRot = -0.1f - cos * 0.15f * going;
            rightForearm.xRot = -0.85f + breath * 0.02f;
            leftArm.xRot = -0.35f + cos * 0.12f * going;
            leftArm.zRot = 0.25f;
            leftForearm.xRot = -1.05f;
            shoot(state);
        }

        float legs = Math.max(Math.abs(rightLeg.xRot), Math.abs(leftLeg.xRot));
        front.xRot = -0.06f - legs * 0.75f;
        back.xRot = 0.06f + legs * 0.7f;
        rightSide.zRot = 0.1f + 0.06f * going;
        leftSide.zRot = -rightSide.zRot;

        if (state.craft != Craft.GUARD) swing(state);
    }

    /** It aims, the bolt kicks, and it stays ready for a while. */
    private void shoot(State state) {
        float time = state.swing, there = 1 - ease((time - 24) / 8);
        if (time < 0 || there <= 0) return;
        float kick = Math.max(0, 1 - time / 5), aim = state.xRot * PI / 180;
        rightArm.xRot = Mth.lerp(there, rightArm.xRot, -PI / 2 + aim - 0.25f * kick);
        rightArm.zRot = Mth.lerp(there, rightArm.zRot, 0);
        rightArm.yRot = -0.1f * there;
        rightForearm.xRot = Mth.lerp(there, rightForearm.xRot, -0.06f);
        body.xRot = -0.06f * kick;
    }

    private static float ease(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** Up, down with a jerk, and back; between two swings the pick stays raised for a moment. */
    private void swing(State state) {
        float time = state.swing, there = 1 - ease((time - 14) / 6);
        if (time < 0 || there <= 0) return;
        float up = ease(time / 3.4f), down = ease((time - 3.6f) / 1.4f) * (1 - ease((time - 7) / 3));
        float aim = Mth.clamp(state.xRot * PI / 180, -0.9f, 0.9f) * 0.7f;
        rightArm.xRot = Mth.lerp(there, rightArm.xRot, Mth.lerp(down, -1.6f - 0.9f * up, -1.25f + aim));
        rightArm.zRot = Mth.lerp(there, rightArm.zRot, 0.05f);
        rightArm.yRot = -0.15f * there;
        rightForearm.xRot = Mth.lerp(there, rightForearm.xRot, Mth.lerp(down, -0.9f, -0.25f));
        pick.xRot = axe.xRot = sickle.xRot = there * Mth.lerp(down, 0.3f, 1.35f);
        leftArm.xRot = Mth.lerp(there, leftArm.xRot, Mth.lerp(down, -0.5f, -0.1f));
        leftArm.zRot = Mth.lerp(there, leftArm.zRot, Mth.lerp(down, -0.5f, -0.25f));
        body.xRot = there * Mth.lerp(down, -0.1f, 0.28f);
        body.yRot += there * Mth.lerp(down, 0.18f, -0.12f);
        head.xRot -= body.xRot * 0.6f;
        back.xRot += there * down * 0.3f;
    }
}
