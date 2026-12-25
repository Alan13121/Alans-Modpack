package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.alan.cultivation.bag.Refill;
import dev.alan.cultivation.treasure.FlyingBoat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Storage bags refill what has been given to a creature; sneaking in a flying boat steers it down instead of getting off. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @WrapMethod(method = "interactOn")
    private InteractionResult cultivation$interact(Entity entity, InteractionHand hand, Vec3 location, Operation<InteractionResult> original) {
        return (Object) this instanceof ServerPlayer player ? Refill.watch(player, hand, () -> original.call(entity, hand, location)) : original.call(entity, hand, location);
    }

    @ModifyReturnValue(method = "wantsToStopRiding", at = @At("RETURN"))
    private boolean cultivation$aboard(boolean wants) { return wants && !FlyingBoat.keepsAboard((Player) (Object) this); }
}
