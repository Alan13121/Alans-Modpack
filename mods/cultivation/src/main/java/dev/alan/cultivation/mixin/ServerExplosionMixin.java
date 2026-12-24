package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alan.cultivation.array.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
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
        if (!(self.getIndirectSourceEntity() instanceof Player)) blocks.removeIf(pos -> Arrays.shelters(self.level(), pos));
        return blocks;
    }
}
