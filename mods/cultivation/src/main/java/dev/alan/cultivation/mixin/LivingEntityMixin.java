package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.alan.cultivation.alchemy.CauldronSkills;
import dev.alan.cultivation.alchemy.PillEffects;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.soul.Possession;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.talisman.Charms;
import dev.alan.cultivation.treasure.TreasureBasin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Climbing with a borrowed soul, tempered bodies and the horse stance, the spirit shield of the spell path, vajra pills, the cauldron around an alchemist and the treasure basin. */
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
        if (Arrays.wards(self, source) || Charms.spares(self, source)) return false;
        Charms.credit(self, source);
        amount *= Charms.might(source);
        if (self instanceof ServerPlayer player) return BodyArts.endure(player, level, source, amount, left ->
            original.call(level, source, CauldronSkills.warded(player, source, PillEffects.hardened(player, source, SpellArts.shielded(player, source, left)))));
        return original.call(level, source, CauldronSkills.warded(self, source, PillEffects.hardened(self, source, amount)));
    }

    /** Whoever holds the horse stance stays on the ground. Runs on both sides; the client decides about its own player. */
    @WrapMethod(method = "jumpFromGround")
    private void cultivation$rooted(Operation<Void> original) { if (!((Object) this instanceof Player player) || !BodyArts.stands(player)) original.call(); }

    @WrapMethod(method = "dropAllDeathLoot")
    private void cultivation$leaving(ServerLevel level, DamageSource source, Operation<Void> original) { TreasureBasin.leaving(level, (LivingEntity) (Object) this, () -> original.call(level, source)); }

    @WrapOperation(method = "dropAllDeathLoot", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;dropFromLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;Z)V"))
    private void cultivation$looting(LivingEntity self, ServerLevel level, DamageSource source, boolean byPlayer, Operation<Void> original) { TreasureBasin.looting(level, self, () -> original.call(self, level, source, byPlayer)); }
}
