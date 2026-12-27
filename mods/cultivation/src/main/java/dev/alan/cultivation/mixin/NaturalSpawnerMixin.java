package dev.alan.cultivation.mixin;

import dev.alan.cultivation.garden.PlantArts;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alan.cultivation.array.Arrays;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** No monsters appear out of nowhere inside a defensive array or around an ember maple. */
@Mixin(NaturalSpawner.class)
abstract class NaturalSpawnerMixin {
    @ModifyReturnValue(method = "isValidPositionForMob", at = @At("RETURN"))
    private static boolean cultivation$barred(boolean valid, ServerLevel level, Mob mob, double distance) { return valid && !Arrays.barsSpawning(mob) && !PlantArts.barsSpawning(mob); }
}
