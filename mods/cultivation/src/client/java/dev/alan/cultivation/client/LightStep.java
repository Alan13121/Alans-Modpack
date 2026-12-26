package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.body.BodyArts;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The spell path's second jump, and the body path's endless ones. The client moves the player, as it does for every jump. */
final class LightStep {
    private static boolean held, used;
    /** An ordinary jump leaves the ground in the same tick as the key press; that press must not count twice. */
    private static boolean wasGrounded = true;
    private LightStep() {}

    static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null) return;
        boolean down = client.options.keyJump.isDown() && client.gui.screen() == null, pressed = down && !held;
        boolean grounded = player.onGround();
        if (grounded) used = false;
        if (pressed && !grounded && !wasGrounded && (!used || BodyArts.steps(player)) && allowed(player)) {
            used = true;
            var motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x, player.getAttributeValue(Attributes.JUMP_STRENGTH) * 1.2, motion.z);
            player.resetFallDistance();
            ClientPlayNetworking.send(new CultivationPayloads.AirJump());
        }
        held = down;
        wasGrounded = grounded;
    }

    private static boolean allowed(LocalPlayer player) {
        return (Cultivations.path(player) == CultivationMod.SPELL || BodyArts.steps(player)) && !ShapeshiftLink.transformed(player) && !player.isSpectator() && !player.getAbilities().mayfly
            && !player.isPassenger() && !player.isInWater() && !player.isInLava() && !player.onClimbable() && !player.isFallFlying();
    }
}
