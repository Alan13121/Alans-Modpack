package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alan.cultivation.array.Arrays;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Illusion arrays hide players from monsters; sealed creatures neither think nor move. */
@Mixin(Mob.class)
abstract class MobMixin {
    @ModifyReturnValue(method = "canAttack", at = @At("RETURN"))
    private boolean cultivation$deluded(boolean can, LivingEntity target) { return can && Arrays.mayAttack((Mob) (Object) this, target); }

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void cultivation$sealed(CallbackInfo info) { if (Arrays.sealed((Mob) (Object) this)) info.cancel(); }
}
