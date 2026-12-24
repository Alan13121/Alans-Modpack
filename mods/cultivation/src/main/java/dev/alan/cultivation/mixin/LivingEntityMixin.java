package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.alan.cultivation.spell.SpellArts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

/** The spirit shield of the spell path. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @WrapMethod(method = "hurtServer")
    private boolean cultivation$shield(ServerLevel level, DamageSource source, float amount, Operation<Boolean> original) {
        return original.call(level, source, (Object) this instanceof Player player ? SpellArts.shielded(player, source, amount) : amount);
    }
}
