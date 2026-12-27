package dev.alan.cultivation.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.pet.SpiritPet;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** On the back of a darkwater turtle the eyes need no time to get used to the water. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @ModifyReturnValue(method = "getWaterVision", at = @At("RETURN"))
    private float cultivation$clear(float vision) {
        return vision > 0 && ((LocalPlayer) (Object) this).getVehicle() instanceof SpiritPet pet && pet.kind() == BeastKind.DARKWATER_TURTLE ? 1 : vision;
    }
}
