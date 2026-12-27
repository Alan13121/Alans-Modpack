package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.talisman.Charms;
import dev.alan.cultivation.talisman.StrawMen;
import dev.alan.cultivation.talisman.Support;
import dev.alan.cultivation.talisman.Traps;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Illusion arrays and talismans hide players from monsters; sealed creatures neither think nor move; whoever moves may walk into a trap. */
@Mixin(Mob.class)
abstract class MobMixin {
    @ModifyReturnValue(method = "canAttack", at = @At("RETURN"))
    private boolean cultivation$deluded(boolean can, LivingEntity target) { return can && !Support.hidden(target) && Charms.mayAttack((Mob) (Object) this, target) && StrawMen.mayAttack((Mob) (Object) this, target) && Arrays.mayAttack((Mob) (Object) this, target); }

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void cultivation$sealed(CallbackInfo info) { if (Arrays.sealed((Mob) (Object) this)) info.cancel(); }

    @Inject(method = "tick", at = @At("TAIL"))
    private void cultivation$treads(CallbackInfo info) { Traps.tread((Mob) (Object) this); }
}
