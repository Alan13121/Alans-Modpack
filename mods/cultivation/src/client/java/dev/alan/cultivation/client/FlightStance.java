package dev.alan.cultivation.client;

import dev.alan.cultivation.sword.SwordEntity;
import dev.alan.cultivation.sword.SwordFlight;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** Whoever rides a sword stands on it, one foot before the other, and leans into the wind instead of walking on air. */
public final class FlightStance {
    /** How far forward, in degrees; absent for everyone who does not ride a sword. */
    private static final RenderStateDataKey<Float> LEAN = RenderStateDataKey.create(() -> "cultivation:sword_stance");
    /** Degrees at {@link #FULL} blocks a tick, and flying backwards. */
    private static final float MOST = 24, BACK = -8, FULL = 1;
    /** How much of the way to the right lean is made up in a tick. */
    private static final float SETTLE = 0.25f;
    /** The sword of someone else may be this far off the picture of its rider. */
    private static final double NEAR = 6;
    private static final float STRIDE = 0.3f, ARMS_BACK = 0.25f, ARMS_OUT = 0.14f;

    private static final class Balance { int tick; float lean, leanO; }

    private static final Map<Player, Balance> BALANCES = new WeakHashMap<>();
    private FlightStance() {}

    /** Render states are used again, so everyone else has to be unmarked. */
    public static void mark(EntityRenderState state, Player player, float partialTicks) {
        if (!rides(player)) {
            BALANCES.remove(player);
            state.setData(LEAN, null);
            return;
        }
        Balance balance = BALANCES.computeIfAbsent(player, p -> {
            var fresh = new Balance();
            fresh.tick = p.tickCount;
            return fresh;
        });
        if (balance.tick != player.tickCount) {
            balance.tick = player.tickCount;
            balance.leanO = balance.lean;
            balance.lean += (lean(player.getX() - player.xo, player.getZ() - player.zo, player.yBodyRot) - balance.lean) * SETTLE;
        }
        state.setData(LEAN, Mth.lerp(partialTicks, balance.leanO, balance.lean));
    }

    /** Only what goes the way the body faces counts. */
    static float lean(double dx, double dz, float bodyYaw) {
        double yaw = Math.toRadians(bodyYaw), forward = -Math.sin(yaw) * dx + Math.cos(yaw) * dz;
        return Mth.clamp((float) forward / FULL * MOST, BACK, MOST);
    }

    private static boolean rides(Player player) {
        if (player.isSpectator()) return false;
        // The arts of others are not known here, but their swords are.
        return player == Minecraft.getInstance().player ? SwordFlight.shown(player)
            : !player.level().getEntitiesOfClass(SwordEntity.class, player.getBoundingBox().inflate(NEAR), s -> s.role() == SwordEntity.Role.MOUNT && s.owner() == player).isEmpty();
    }

    public static boolean shown(EntityRenderState state) { return state.getData(LEAN) != null; }
    /** In degrees. */
    public static float lean(EntityRenderState state) { return state.getDataOrDefault(LEAN, 0f); }

    /** After everything else about the model has been set; arms that are busy are left alone. */
    public static void pose(HumanoidModel<?> model, HumanoidRenderState state) {
        model.rightLeg.xRot = STRIDE;
        model.leftLeg.xRot = -STRIDE;
        // The head looks where it looked before.
        model.head.xRot -= lean(state) * Mth.DEG_TO_RAD;
        if (state.currentSwing != null || state.isUsingItem) return;
        if (rests(state.rightArmPose)) {
            model.rightArm.xRot += ARMS_BACK;
            model.rightArm.zRot += ARMS_OUT;
        }
        if (rests(state.leftArmPose)) {
            model.leftArm.xRot += ARMS_BACK;
            model.leftArm.zRot -= ARMS_OUT;
        }
    }

    private static boolean rests(HumanoidModel.ArmPose pose) { return pose == HumanoidModel.ArmPose.EMPTY || pose == HumanoidModel.ArmPose.ITEM; }
}
