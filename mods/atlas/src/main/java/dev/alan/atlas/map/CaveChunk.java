package dev.alan.atlas.map;

import java.util.Arrays;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * All caves of one chunk, whether or not there is a way to them. By itself the map never asks for this: it is for those who can see through rock.
 *
 * @param bottom   the lowest of the sections
 * @param sections from the bottom up, null for those nothing is known about
 * @param sky      for each column the lowest block with nothing but sky above it, null where the sky does not matter
 */
public record CaveChunk(int x, int z, int bottom, @Nullable CaveSection[] sections, int @Nullable [] sky) {
    /** Which floors are asked for, in blocks of the world. */
    @FunctionalInterface public interface Within { boolean test(int x, int y, int z); }

    /** Blocks taken out of the world on its own thread, to be thought about on another one. */
    public static final class Copy {
        private final int x, z, bottom;
        private final @Nullable PalettedContainer<BlockState>[] states;
        private final int @Nullable [] sky;

        /** @param from the lowest height of interest, @param to the highest */
        @SuppressWarnings("unchecked")
        public Copy(LevelChunk chunk, int from, int to, boolean underSky) {
            x = chunk.getPos().x();
            z = chunk.getPos().z();
            bottom = Math.max(chunk.getMinSectionY(), from >> 4);
            int top = Math.min(chunk.getMaxSectionY(), to + 1 >> 4);
            states = new PalettedContainer[Math.max(0, top - bottom + 1)];
            for (int i = 0; i < states.length; i++) {
                var section = chunk.getSection(chunk.getSectionIndexFromSectionY(bottom + i));
                states[i] = section.hasOnlyAir() ? null : section.getStates().copy();
            }
            sky = underSky ? sky(chunk) : null;
        }

        public CaveChunk reduce() {
            var sections = new CaveSection[states.length];
            for (int i = 0; i < sections.length; i++) sections[i] = states[i] == null ? CaveSection.AIR : CaveBlocks.reduce(states[i]);
            return new CaveChunk(x, z, bottom, sections, sky);
        }
    }

    /** Leaves let the sky through: below trees one is in a wood, not in a cave. */
    public static int[] sky(LevelChunk chunk) {
        var sky = new int[256];
        int left = chunk.getPos().getMinBlockX(), top = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < 256; i++) sky[i] = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, left + (i & 15), top + (i >> 4)) + 1;
        return sky;
    }

    private @Nullable CaveSection section(int y) {
        int at = (y >> 4) - bottom;
        return at < 0 || at >= sections.length ? null : sections[at];
    }

    /** Every floor with room above it, sorted. */
    public int[] floors(Within within) {
        var found = new int[256];
        int count = 0, low = bottom << 4, high = bottom + sections.length << 4;
        for (int column = 0; column < 256; column++) {
            int wx = (x << 4) + (column & 15), wz = (z << 4) + (column >> 4), end = sky == null ? high : Math.min(high, sky[column]);
            for (int y = low + 1; y < end; y++) {
                var above = section(y);
                // Nothing begins in here, neither in the sky nor in the rock.
                if (above == null) continue;
                int over = CaveSection.index(wx, y, wz);
                if (!above.open(over)) continue;
                var under = section(y - 1);
                int at = CaveSection.index(wx, y - 1, wz);
                if (under == null || under.open(at) && !(under.fluid(at) && !above.fluid(over)) || !within.test(wx, y - 1, wz)) continue;
                if (count == found.length) found = Arrays.copyOf(found, count * 2);
                found[count++] = Caves.floor(column, y - 1, above.fluid(over) ? Column.DROWNED : under.look(at));
            }
        }
        return Arrays.copyOf(found, count);
    }

    /** What the map should say now: what is there, and what it knows from before outside of what was asked for. */
    public int[] over(int[] before, Within within) {
        int[] kept = Arrays.stream(before).filter(floor -> {
            int y = Caves.y(floor);
            return section(y) == null || section(y + 1) == null || !within.test((x << 4) + (Caves.column(floor) & 15), y, (z << 4) + (Caves.column(floor) >> 4));
        }).toArray();
        return Caves.merge(floors(within), kept);
    }
}
