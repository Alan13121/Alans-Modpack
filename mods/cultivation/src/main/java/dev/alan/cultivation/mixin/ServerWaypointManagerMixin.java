package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.secret.SecretRealms;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.waypoints.ServerWaypointManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** No locator bar in the grotto dimension and the secret realms: it would show the way to everybody else's island. */
@Mixin(ServerWaypointManager.class)
abstract class ServerWaypointManagerMixin {
    @ModifyReturnValue(method = "isLocatorBarEnabledFor", at = @At("RETURN"))
    private static boolean cultivation$hidden(boolean enabled, ServerPlayer player) { return enabled && !Grottos.in(player.level()) && !SecretRealms.in(player.level()); }
}
