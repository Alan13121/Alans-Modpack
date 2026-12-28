package dev.alan.cultivation.garden;

import dev.alan.cultivation.CultivationMod;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/** What a vine can climb: fences, gates, walls, bars, chains, trapdoors and scaffolding. They belong to whoever built them; the vine only grows on what is free around them. */
final class Trellis {
    static final TagKey<Block> BLOCKS = TagKey.create(Registries.BLOCK, CultivationMod.id("gourd_trellis"));
    /** How far from its root a vine climbs, how close a trellis has to come to the root, and how many blocks of it one vine covers. */
    static final int REACH = 12, HIGH = 14, NEAR = 2, MOST = 220;
    private Trellis() {}

    /** Every piece that hangs together with one next to the root, the nearest first, in places around the root. Empty when there is none; null while some of the land is not loaded. */
    static @Nullable IntLinkedOpenHashSet find(ServerLevel level, BlockPos root) {
        for (int x = root.getX() - REACH >> 4; x <= root.getX() + REACH >> 4; x++) for (int z = root.getZ() - REACH >> 4; z <= root.getZ() + REACH >> 4; z++) if (Garden.chunk(level, x, z) == null) return null;
        var found = new IntLinkedOpenHashSet();
        var queue = new IntArrayFIFOQueue();
        for (int out = 0; out <= NEAR; out++) for (int y = 0; y <= 4; y++) for (int x = -out; x <= out; x++) for (int z = -out; z <= out; z++)
            if (Math.max(Math.abs(x), Math.abs(z)) == out) look(level, root, x, y, z, found, queue);
        while (!queue.isEmpty() && found.size() < MOST) {
            int at = queue.dequeueInt();
            for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) look(level, root, TreeShape.x(at) + x, TreeShape.y(at) + y, TreeShape.z(at) + z, found, queue);
        }
        return found;
    }

    private static void look(ServerLevel level, BlockPos root, int x, int y, int z, IntLinkedOpenHashSet found, IntArrayFIFOQueue queue) {
        if (y < 0 || y > HIGH || Math.abs(x) > REACH || Math.abs(z) > REACH || found.size() >= MOST) return;
        int place = TreeShape.pack(x, y, z);
        if (!found.contains(place) && level.getBlockState(root.offset(x, y, z)).is(BLOCKS) && found.add(place)) queue.enqueue(place);
    }
}
