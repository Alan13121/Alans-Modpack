package dev.alan.mechanism.mixin;

import dev.alan.mechanism.MovingBlocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whoever stands on moving blocks does not float. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "noBlocksAround", at = @At("RETURN"), cancellable = true)
    private void mechanism$standsOnMovingBlocks(Entity entity, CallbackInfoReturnable<Boolean> info) {
        if (info.getReturnValue() && MovingBlocks.near(entity)) info.setReturnValue(false);
    }

    @Inject(method = "forceSendPlayerSupportBlocks", at = @At("HEAD"), cancellable = true)
    private void mechanism$nothingIsMissing(CallbackInfo info) {
        if (MovingBlocks.near(player)) info.cancel();
    }
}
