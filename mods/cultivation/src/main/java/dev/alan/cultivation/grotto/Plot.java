package dev.alan.cultivation.grotto;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.Cultivation;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.PathProgress;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * One player's piece of the grotto dimension: a square island around a centre, far from every other. Immutable.
 * @param index which piece it is
 * @param half  how far the island has been built, in blocks from the centre; 0 before the first visit
 */
public record Plot(int index, int half) {
    /** Blocks between two centres: far beyond any view distance. */
    public static final int SPACING = 4096;
    private static final int PER_ROW = 1000;
    /** The y of the grass. */
    public static final int GROUND = 96;
    /** How far beyond the edge of the island one can go. */
    public static final int MARGIN = 8;
    /** Half the width of the island for foundation, golden core, nascent soul and deity. */
    private static final int[] HALVES = {0, 16, 32, 64, 128};

    static final Codec<Plot> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("index").forGetter(Plot::index),
        Codec.INT.fieldOf("half").forGetter(Plot::half)).apply(i, Plot::new));

    public Plot withHalf(int half) { return new Plot(index, half); }

    public int x() { return index % PER_ROW * SPACING; }
    public int z() { return index / PER_ROW * SPACING; }
    public BlockPos centre() { return new BlockPos(x(), GROUND, z()); }

    /** Whether a place belongs to this plot, however far from the island. */
    public boolean owns(double x, double z) { return indexAt(x, z) == index; }

    /** The plot whose land this is, or -1 where there can be none. */
    public static int indexAt(double x, double z) {
        long column = Math.round(x / SPACING), row = Math.round(z / SPACING);
        return column < 0 || column >= PER_ROW || row < 0 || row > Integer.MAX_VALUE / PER_ROW - 1 ? -1 : (int) (row * PER_ROW + column);
    }

    /** The nearest coordinate to {@code at} that is still inside the border. */
    static double inside(double at, int centre, int half) { return Math.clamp(at, centre - half - MARGIN, centre + half + MARGIN); }

    /** Which ring around the centre a column is in: an island of half width h consists of rings 1 to h. */
    static int ring(int dx, int dz) { return Math.max(dx < 0 ? -dx : dx + 1, dz < 0 ? -dz : dz + 1); }

    /** How large the island is for someone who reached this much on the path that got furthest; 0 below foundation. */
    public static int halfFor(Cultivation cultivation) {
        int tier = 0;
        for (var entry : cultivation.progress().entrySet()) {
            Path path = Path.get(entry.getKey());
            if (path != null) tier = Math.max(tier, tier(path.realms(), entry.getValue()));
        }
        return HALVES[tier];
    }

    /** Realms with the same extra health are equal across paths: that is how the nine grades of alchemist compare with five realms. */
    static int tier(List<dev.alan.cultivation.Realm> ladder, PathProgress progress) {
        double health = progress.realm(ladder).health();
        return health >= 80 ? 4 : health >= 40 ? 3 : health >= 20 ? 2 : health >= 10 ? 1 : 0;
    }

    static int half(int tier) { return HALVES[tier]; }
}
