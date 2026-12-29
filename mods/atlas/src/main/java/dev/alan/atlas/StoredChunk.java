package dev.alan.atlas;

import dev.alan.atlas.map.CaveBlocks;
import dev.alan.atlas.map.CaveChunk;
import dev.alan.atlas.map.CaveSection;
import dev.alan.atlas.map.Surface;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

/**
 * A chunk as it is in the save, read without putting it into the world. Nothing in there can happen because somebody looks: no chunk is generated or kept
 * loaded, nothing spawns, nothing grows. Never changes, so any thread may use it.
 */
final class StoredChunk implements BlockGetter {
    private final ChunkPos pos;
    private final int minY, height;
    /** From the bottom up, null for nothing but air. */
    private final @Nullable LevelChunkSection[] sections;

    private StoredChunk(LevelHeightAccessor world, SerializableChunkData data) {
        pos = data.chunkPos();
        minY = world.getMinY();
        height = world.getHeight();
        sections = new LevelChunkSection[world.getSectionsCount()];
        for (var section : data.sectionData()) {
            int at = section.y() - world.getMinSectionY();
            if (section.chunkSection() != null && at >= 0 && at < sections.length) sections[at] = section.chunkSection();
        }
    }

    /** Empty for a chunk that has never been finished. Done in the background, whatever thread asks. */
    static CompletableFuture<Optional<StoredChunk>> read(ServerLevel level, ChunkPos pos) {
        var source = level.getChunkSource();
        var context = ChunkMap.getChunkDataFixContextTag(level.dimension(), source.getGenerator().getTypeNameForDataFixer());
        var factory = level.palettedContainerFactory();
        var world = LevelHeightAccessor.create(level.getMinY(), level.getHeight());
        return source.chunkMap.read(pos).thenApplyAsync(found -> found.flatMap(tag -> {
            CompoundTag now = source.chunkMap.upgradeChunkTag(tag, -1, context, SharedConstants.getCurrentVersion().dataVersion().version());
            if (SerializableChunkData.getChunkStatusFromTag(now) != ChunkStatus.FULL) return Optional.empty();
            return Optional.ofNullable(SerializableChunkData.parse(world, factory, now)).map(data -> new StoredChunk(world, data));
        }), Util.backgroundExecutor());
    }

    Surface.Ground ground() {
        return new Surface.Ground(pos.x(), pos.z(), minY, this, (x, z) -> top(x, z, Heightmap.Types.WORLD_SURFACE.isOpaque()), this::biome);
    }

    CaveChunk caves(boolean underSky) {
        var reduced = new CaveSection[sections.length];
        for (int i = 0; i < reduced.length; i++) reduced[i] = sections[i] == null || sections[i].hasOnlyAir() ? CaveSection.AIR : CaveBlocks.reduce(sections[i].getStates());
        int[] sky = null;
        if (underSky) {
            sky = new int[256];
            for (int i = 0; i < 256; i++) sky[i] = top((pos.x() << 4) + (i & 15), (pos.z() << 4) + (i >> 4), Heightmap.Types.MOTION_BLOCKING_NO_LEAVES.isOpaque()) + 1;
        }
        return new CaveChunk(pos.x(), pos.z(), minY >> 4, reduced, sky);
    }

    private int top(int x, int z, Predicate<BlockState> counts) {
        for (int i = sections.length - 1; i >= 0; i--) {
            if (sections[i] == null || sections[i].hasOnlyAir()) continue;
            for (int y = 15; y >= 0; y--) if (counts.test(sections[i].getBlockState(x & 15, y, z & 15))) return minY + (i << 4) + y;
        }
        return minY - 1;
    }

    private @Nullable Holder<Biome> biome(int x, int y, int z) {
        int quart = Math.clamp(y - (minY >> 2), 0, (height >> 2) - 1);
        var section = sections[quart >> 2];
        return section == null ? null : section.getNoiseBiome(x & 3, quart & 3, z & 3);
    }

    @Override public @Nullable BlockEntity getBlockEntity(BlockPos at) { return null; }
    @Override public BlockState getBlockState(BlockPos at) {
        int i = at.getY() - minY >> 4;
        return i < 0 || i >= sections.length || sections[i] == null ? Blocks.AIR.defaultBlockState() : sections[i].getBlockState(at.getX() & 15, at.getY() & 15, at.getZ() & 15);
    }
    @Override public FluidState getFluidState(BlockPos at) { return getBlockState(at).getFluidState(); }
    @Override public int getHeight() { return height; }
    @Override public int getMinY() { return minY; }
}
