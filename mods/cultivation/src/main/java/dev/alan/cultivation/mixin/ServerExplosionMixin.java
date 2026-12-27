package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.talisman.Charms;
import dev.alan.cultivation.talisman.StrawMen;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Blocks inside a defensive array of three stars survive explosions, except those a player set off. */
@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin {
    @ModifyReturnValue(method = "calculateExplodedPositions", at = @At("RETURN"))
    private List<BlockPos> cultivation$shelter(List<BlockPos> blocks) {
        var self = (ServerExplosion) (Object) this;
        // What fights for a player, or for a likeness of one, leaves the land alone.
        if (Charms.charmed(self.getIndirectSourceEntity()) || StrawMen.fooled(self.getIndirectSourceEntity())) blocks.clear();
        else if (!(self.getIndirectSourceEntity() instanceof Player)) blocks.removeIf(pos -> Arrays.shelters(self.level(), pos));
        return blocks;
    }

    /** Next to their bear nobody is blown away, except by what they set off themselves. */
    @ModifyExpressionValue(method = "hurtEntities", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double cultivation$stands(double resistance, @Local Entity entity) {
        return entity instanceof ServerPlayer player && ((ServerExplosion) (Object) this).getIndirectSourceEntity() != player && Pets.guards(player, BeastKind.MOUNTAIN_BEAR) ? 1 : resistance;
    }
}
