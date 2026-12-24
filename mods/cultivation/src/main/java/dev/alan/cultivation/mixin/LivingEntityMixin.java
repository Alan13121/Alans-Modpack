package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.alan.cultivation.alchemy.CauldronSkills;
import dev.alan.cultivation.alchemy.PillEffects;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.soul.Possession;
import dev.alan.cultivation.spell.SpellArts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Climbing with a borrowed soul, the spirit shield of the spell path, vajra pills and the cauldron around an alchemist. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    /** Whoever carries a spider's soul climbs every wall. Runs on both sides, so movement agrees. */
    @ModifyReturnValue(method = "onClimbable", at = @At("RETURN"))
    private boolean cultivation$climb(boolean climbing) {
        return climbing || (Object) this instanceof Player player && player.horizontalCollision && !player.isSpectator() && Possession.climbs(player);
    }

    @WrapMethod(method = "hurtServer")
    private boolean cultivation$shield(ServerLevel level, DamageSource source, float amount, Operation<Boolean> original) {
        var self = (LivingEntity) (Object) this;
        if (Arrays.wards(self, source)) return false;
        float left = self instanceof Player player ? SpellArts.shielded(player, source, amount) : amount;
        return original.call(level, source, CauldronSkills.warded(self, source, PillEffects.hardened(self, source, left)));
    }
}
