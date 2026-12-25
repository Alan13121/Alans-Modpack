package dev.alan.mineworld.mixin;

import dev.alan.mineworld.DynamicLevels;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every mine world has its own seed, so the ore layouts differ. */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Inject(method = "getSeed", at = @At("HEAD"), cancellable = true)
    private void mineworld$seed(CallbackInfoReturnable<Long> cir) {
        Long seed = DynamicLevels.seedOf(((ServerLevel) (Object) this).dimension());
        if (seed != null) cir.setReturnValue(seed);
    }

    /** The search behind /locate takes the seed of the save directly, not getSeed(), and so missed structures of a mine world. */
    @ModifyArg(method = "<init>", index = 8, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/levelgen/structure/StructureCheck;<init>(Lnet/minecraft/world/level/chunk/storage/ChunkScanAccess;Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/world/level/biome/BiomeSource;JLcom/mojang/datafixers/DataFixer;)V"))
    private long mineworld$structureCheckSeed(long saveSeed) {
        Long seed = DynamicLevels.seedOf(((ServerLevel) (Object) this).dimension());
        return seed != null ? seed : saveSeed;
    }
}
