package dev.alan.cultivation.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.grotto.Grottos;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Crops and herbs grow faster in the grotto: each of their random ticks counts several times. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @WrapOperation(method = "tickChunk", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private void cultivation$grow(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        original.call(state, level, pos, random);
        if (!Grottos.in(level)) return;
        for (int i = 1; i < Grottos.GROWTH; i++) {
            // The tick before may have changed it.
            BlockState now = level.getBlockState(pos);
            if (!now.isRandomlyTicking() || !now.is(Arrays.GROWS)) return;
            original.call(now, level, pos, random);
        }
    }
}
