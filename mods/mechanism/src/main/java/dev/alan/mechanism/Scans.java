package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;

/**
 * Looks for work. All puppets of a level share what may be spent on it in one tick, and those with the same area share what has been found.
 * It goes through whole sections of chunks, most of which have nothing of the kind.
 */
final class Scans {
    private static final Map<Block, Boolean> ORES = new IdentityHashMap<>();

    enum Sort {
        SOLID(state -> !state.isAir()), ORE(Scans::ore), LOG(state -> state.is(BlockTags.LOGS)), RIPE(Crops::ripe);

        private final Predicate<BlockState> which;
        Sort(Predicate<BlockState> which) { this.which = which; }
    }

    private record Key(BlockPos min, BlockPos max, Sort sort) {}

    /** Blocks looked at in one tick, and by one puppet; searches for a place to stand and for a way there, and ticks for which a result is good. */
    private static final int CELLS = 16384, SHARE = 4096, SEARCHES = 24, ROUTES = 8, FRESH = 40, SKIPPED = 16;

    static final class Scan {
        private final Key key;
        private final List<BlockPos> found = new ArrayList<>();
        private int section;
        private boolean done, missing;
        private long time;

        private Scan(Key key) { this.key = key; }

        boolean done() { return done; }
        /** Whether part of the area is not loaded. */
        boolean missing() { return missing; }
        /** In no order. Not to be changed: others may read it too. */
        List<BlockPos> found() { return found; }

        private int go(ServerLevel level, int most) {
            int x0 = SectionPos.blockToSectionCoord(key.min.getX()), y0 = SectionPos.blockToSectionCoord(key.min.getY()), z0 = SectionPos.blockToSectionCoord(key.min.getZ());
            int wide = SectionPos.blockToSectionCoord(key.max.getX()) - x0 + 1, high = SectionPos.blockToSectionCoord(key.max.getY()) - y0 + 1, deep = SectionPos.blockToSectionCoord(key.max.getZ()) - z0 + 1;
            int used = 0;
            while (used < most) {
                if (section >= wide * high * deep) {
                    done = true;
                    time = level.getGameTime();
                    break;
                }
                int x = x0 + section % wide, z = z0 + section / wide % deep, y = y0 + section / wide / deep;
                section++;
                used += SKIPPED;
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    missing = true;
                    continue;
                }
                int index = level.getSectionIndexFromSectionY(y);
                if (index < 0 || index >= level.getSectionsCount()) continue;
                LevelChunkSection blocks = chunk.getSection(index);
                if (blocks.hasOnlyAir() || !blocks.maybeHas(key.sort.which)) continue;
                int fromX = Math.max(key.min.getX(), x << 4), toX = Math.min(key.max.getX(), (x << 4) + 15), fromY = Math.max(key.min.getY(), y << 4), toY = Math.min(key.max.getY(), (y << 4) + 15), fromZ = Math.max(key.min.getZ(), z << 4), toZ = Math.min(key.max.getZ(), (z << 4) + 15);
                for (int j = fromY; j <= toY; j++) for (int k = fromZ; k <= toZ; k++) for (int i = fromX; i <= toX; i++)
                    if (key.sort.which.test(blocks.getBlockState(i & 15, j & 15, k & 15))) found.add(new BlockPos(i, j, k));
                used += (toX - fromX + 1) * (toY - fromY + 1) * (toZ - fromZ + 1);
            }
            return used;
        }
    }

    private static final class Desk {
        private final Map<Key, Scan> scans = new HashMap<>();
        private long time = -1;
        private int cells, searches, routes;
    }

    private static final Map<ServerLevel, Desk> DESKS = new WeakHashMap<>();

    private Scans() {}

    static void clear() {
        DESKS.clear();
        ORES.clear();
    }

    private static Desk desk(ServerLevel level) {
        var desk = DESKS.computeIfAbsent(level, l -> new Desk());
        long now = level.getGameTime();
        if (desk.time != now) {
            desk.time = now;
            desk.cells = CELLS;
            desk.searches = SEARCHES;
            desk.routes = ROUTES;
            if (now % 200 == 0) desk.scans.values().removeIf(scan -> scan.done && now - scan.time > FRESH);
        }
        return desk;
    }

    /** What there is of a sort between two corners. To be asked again in the next tick as long as it is not done. @param after results from before this are too old */
    static Scan ask(ServerLevel level, BlockPos min, BlockPos max, Sort sort, long after) {
        var desk = desk(level);
        var key = new Key(min, max, sort);
        Scan scan = desk.scans.get(key);
        if (scan == null || scan.done && (level.getGameTime() - scan.time > FRESH || scan.time < after)) desk.scans.put(key, scan = new Scan(key));
        if (!scan.done && desk.cells > 0) desk.cells -= scan.go(level, Math.min(SHARE, desk.cells));
        return scan;
    }

    /** Lets somebody look at a few blocks on its own. @return how many it may look at in this tick */
    static int spend(ServerLevel level, int most) {
        var desk = desk(level);
        int cells = Math.clamp(desk.cells, 0, most);
        desk.cells -= cells;
        return cells;
    }

    /** Whether there may be one more search for a place to stand in this tick; they cost the most. */
    static boolean maySearch(ServerLevel level) { return desk(level).searches-- > 0; }

    /** Whether there may be one more search for a way in this tick. */
    static boolean mayRoute(ServerLevel level) { return desk(level).routes-- > 0; }

    static boolean ore(BlockState state) {
        return ORES.computeIfAbsent(state.getBlock(), block -> state.is(ConventionalBlockTags.ORES) || BuiltInRegistries.BLOCK.getKey(block).getPath().endsWith("_ore"));
    }
}
