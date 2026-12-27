package dev.alan.cultivation.garden;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.CultivationMod;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.List;
import java.util.stream.LongStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** What is left of trees whose root is gone, one list for each dimension. It vanishes within moments, or as soon as its chunk is loaded again, and is saved until then. */
final class FallenTrees extends SavedData {
    private record Entry(long chunk, LongStream places) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.LONG.fieldOf("chunk").forGetter(Entry::chunk), Codec.LONG_STREAM.fieldOf("places").forGetter(Entry::places)).apply(i, Entry::new));
    }

    private static final Codec<FallenTrees> CODEC = Entry.CODEC.listOf().xmap(FallenTrees::new,
        s -> s.chunks.long2ObjectEntrySet().stream().map(e -> new Entry(e.getLongKey(), LongStream.of(e.getValue().toLongArray()))).toList());
    private static final SavedDataType<FallenTrees> TYPE = new SavedDataType<>(CultivationMod.id("fallen_trees"), () -> new FallenTrees(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    /** Blocks that vanish in one tick. */
    private static final int PACE = 128;

    private final Long2ObjectOpenHashMap<LongLinkedOpenHashSet> chunks = new Long2ObjectOpenHashMap<>();

    private FallenTrees(List<Entry> entries) { for (Entry entry : entries) chunks.put(entry.chunk, new LongLinkedOpenHashSet(entry.places.toArray())); }

    static FallenTrees get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(TYPE); }

    void add(BlockPos pos) {
        chunks.computeIfAbsent(ChunkPos.pack(pos), c -> new LongLinkedOpenHashSet()).add(pos.asLong());
        setDirty();
    }

    boolean has(BlockPos pos) {
        var here = chunks.isEmpty() ? null : chunks.get(ChunkPos.pack(pos));
        return here != null && here.contains(pos.asLong());
    }

    /** Another root has use for this place. */
    void forget(BlockPos pos) {
        var here = chunks.isEmpty() ? null : chunks.get(ChunkPos.pack(pos));
        if (here == null || !here.remove(pos.asLong())) return;
        if (here.isEmpty()) chunks.remove(ChunkPos.pack(pos));
        setDirty();
    }

    void tick(ServerLevel level) {
        if (chunks.isEmpty()) return;
        int left = PACE;
        for (long key : new LongArrayList(chunks.keySet())) {
            if (left <= 0) return;
            var chunk = Garden.chunk(level, ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null) continue;
            var here = chunks.get(key);
            for (; left > 0 && !here.isEmpty(); left--) {
                BlockPos pos = BlockPos.of(here.removeFirstLong());
                // Whatever a player has put there since stays.
                if (!SpiritLogBlock.grown(chunk.getBlockState(pos))) continue;
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                if (left % 6 == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0.3, 0.3, 0.3, 0);
            }
            if (here.isEmpty()) chunks.remove(key);
            setDirty();
        }
    }
}
