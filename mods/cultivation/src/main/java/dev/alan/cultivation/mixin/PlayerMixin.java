package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.alan.cultivation.bag.Refill;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.secret.ThunderPool;
import dev.alan.cultivation.treasure.FlyingBoat;
import dev.alan.cultivation.treasure.GodWhip;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Storage bags refill what has been given to a creature; bare fists and the horse stance of the body path; cores in a whip; sneaking in a flying boat steers it down instead of getting off. */
@Mixin(Player.class)
abstract class PlayerMixin {
    @WrapMethod(method = "interactOn")
    private InteractionResult cultivation$interact(Entity entity, InteractionHand hand, Vec3 location, Operation<InteractionResult> original) {
        return (Object) this instanceof ServerPlayer player ? Refill.watch(player, hand, () -> original.call(entity, hand, location)) : original.call(entity, hand, location);
    }

    /** Iron fists, or fists that hold back. */
    @ModifyExpressionValue(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double cultivation$punch(double damage) { return (Object) this instanceof ServerPlayer player ? BodyArts.punch(player, damage) : damage; }

    /** What the core in a god-striking whip adds to an ordinary blow. */
    @WrapOperation(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurtOrSimulate(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean cultivation$inlaid(Entity target, DamageSource source, float damage, Operation<Boolean> original) {
        return (Object) this instanceof ServerPlayer player ? GodWhip.blow(player, target, () -> original.call(target, source, damage)) : original.call(target, source, damage);
    }

    /** The horse stance keeps a last breath, and so does the thunder pool of a secret realm. */
    @ModifyArg(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"))
    private float cultivation$lastBreath(float health, @Local(argsOnly = true) DamageSource source) {
        var self = (Player) (Object) this;
        return ThunderPool.floor(self, BodyArts.floor(self, source, health));
    }

    @ModifyReturnValue(method = "getSpeed", at = @At("RETURN"))
    private float cultivation$rooted(float speed) { return BodyArts.stands((Player) (Object) this) ? 0 : speed; }

    @ModifyReturnValue(method = "wantsToStopRiding", at = @At("RETURN"))
    private boolean cultivation$aboard(boolean wants) { return wants && !FlyingBoat.keepsAboard((Player) (Object) this); }
}
