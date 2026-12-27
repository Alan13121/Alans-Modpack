package dev.alan.mineworld.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.alan.mineworld.city.CityShield;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Nothing that decorates a chunk may write into a monster city. */
@Mixin(WorldGenRegion.class)
abstract class WorldGenRegionMixin {
    @Shadow @Final private ChunkStep generatingStep;

    @ModifyReturnValue(method = "ensureCanWrite", at = @At("RETURN"))
    private boolean mineworld$shieldCities(boolean allowed, @Local(argsOnly = true) BlockPos pos) {
        return allowed && !(generatingStep.targetStatus() == ChunkStatus.FEATURES && CityShield.blocks((WorldGenRegion) (Object) this, pos));
    }
}
