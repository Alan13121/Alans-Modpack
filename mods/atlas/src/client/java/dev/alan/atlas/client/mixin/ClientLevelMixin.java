package dev.alan.atlas.client.mixin;

import dev.alan.atlas.client.BlockChanges;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Building and digging show on the map. */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Inject(method = "sendBlockUpdated", at = @At("TAIL"))
    private void atlas$changed(BlockPos pos, BlockState old, BlockState current, int flags, CallbackInfo info) {
        if (old != current) BlockChanges.at((ClientLevel) (Object) this, pos);
    }
}
