package dev.alan.cultivation.mixin;

import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.sword.SwordArts;
import net.minecraft.network.protocol.game.ServerboundPunchPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hears every swing. Runs on the server thread, before the attack charge is reset. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handlePunch", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"))
    private void cultivation$onSwing(ServerboundPunchPacket packet, CallbackInfo info) {
        SwordArts.onSwing(player);
        BodyArts.onSwing(player);
    }
}
