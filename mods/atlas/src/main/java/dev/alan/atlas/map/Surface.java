package dev.alan.atlas.map;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;

/** Reads a chunk from above. Only on the thread the world belongs to: this touches the live world. */
public final class Surface {
    private final Map<Holder<Biome>, String> names = new IdentityHashMap<>();

    @FunctionalInterface public interface Top { int of(int x, int z); }
    /** By quarts, as the game counts biomes. */
    @FunctionalInterface public interface Biomes { @Nullable Holder<Biome> at(int x, int y, int z); }
    /** @param top the highest block that is not air */
    public record Ground(int x, int z, int minY, BlockGetter blocks, Top top, Biomes biomes) {}

    public ChunkSample sample(LevelChunk chunk) {
        return sample(new Ground(chunk.getPos().x(), chunk.getPos().z(), chunk.getMinY(), chunk, (x, z) -> chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), chunk::getNoiseBiome));
    }

    public ChunkSample sample(Ground ground) {
        var chunk = ground.blocks;
        var columns = new byte[256];
        var heights = new short[256];
        var biomes = new String[16];
        int left = ground.x << 4, top = ground.z << 4, bottom = ground.minY;
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 256; i++) {
            int x = left + (i & 15), z = top + (i >> 4), y = ground.top.of(x, z);
            var state = chunk.getBlockState(pos.set(x, y, z));
            while (y > bottom && seenThrough(state, chunk, pos)) state = chunk.getBlockState(pos.set(x, --y, z));
            int color = state.getMapColor(chunk, pos).id, depth = 0;
            if (!state.getFluidState().isEmpty()) {
                depth = 1;
                while (depth < Column.DEEPEST && y - depth >= bottom && !chunk.getBlockState(pos.set(x, y - depth, z)).getFluidState().isEmpty()) depth++;
            }
            columns[i] = Column.of(color, depth);
            heights[i] = (short) y;
        }
        for (int i = 0; i < 16; i++) {
            int x = (i & 3) * 4 + 2, z = (i >> 2) * 4 + 2;
            var there = ground.biomes.at(left + x >> 2, heights[z * 16 + x] >> 2, top + z >> 2);
            biomes[i] = there == null ? "" : names.computeIfAbsent(there, biome -> biome.unwrapKey().map(key -> key.identifier().toString()).orElse(""));
        }
        return new ChunkSample(ground.x, ground.z, columns, heights, biomes);
    }

    /** Glass, torches and the like have no colour of their own. Grass and flowers have one, but would only sprinkle the ground with dark dots. */
    private static boolean seenThrough(BlockState state, BlockGetter chunk, BlockPos pos) {
        MapColor color = state.getMapColor(chunk, pos);
        return color == MapColor.NONE || color == MapColor.PLANT && !state.is(BlockTags.BLOCKS_MOTION_IN_HEIGHTMAP) && state.getFluidState().isEmpty() && !state.is(BlockTags.CROPS);
    }
}
