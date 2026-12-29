package dev.alan.mechanism.client;

import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.SwitchBlock;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Switches look like the block they are disguised as. */
final class Disguise extends WrapperBlockStateModel {
    private Disguise(BlockStateModel plain) { super(plain); }

    static void register() {
        ModelLoadingPlugin.register(plugins -> plugins.modifyBlockModelAfterBake().register((model, context) -> context.state().getBlock() instanceof SwitchBlock ? new Disguise(model) : model));
        // Grass and leaves get their colour from where they are.
        BlockColorRegistry.register(List.of(tint(0), tint(1)), MechanismsMod.BUTTON, MechanismsMod.PLATE, MechanismsMod.LEVER);
    }

    private static BlockTintSource tint(int index) {
        return new BlockTintSource() {
            @Override public int color(BlockState state) { return -1; }
            @Override public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                BlockState look = look(level, pos);
                if (look == null) return -1;
                var sources = Minecraft.getInstance().getBlockColors().getTintSources(look);
                return index < sources.size() && sources.get(index) != null ? sources.get(index).colorInWorld(look, level, pos) : -1;
            }
        };
    }

    private static @Nullable BlockState look(BlockAndTintGetter level, BlockPos pos) { return level.getBlockEntityRenderData(pos) instanceof BlockState look && !(look.getBlock() instanceof SwitchBlock) ? look : null; }
    private static BlockStateModel model(BlockState look) { return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(look); }

    @Override public void emitQuads(QuadEmitter out, BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, Predicate<@Nullable Direction> hidden) {
        BlockState look = look(level, pos);
        if (look == null) super.emitQuads(out, level, pos, state, random, hidden);
        else model(look).emitQuads(out, level, pos, look, random, hidden);
    }

    @Override public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        BlockState look = look(level, pos);
        return look == null ? super.createGeometryKey(level, pos, state, random) : model(look).createGeometryKey(level, pos, look, random);
    }

    @Override public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        BlockState look = look(level, pos);
        return look == null ? super.particleMaterial(level, pos, state) : model(look).particleMaterial(level, pos, look);
    }

    @Override public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        BlockState look = look(level, pos);
        return look == null ? super.materialFlags(level, pos, state, random) : model(look).materialFlags(level, pos, look, random);
    }
}
