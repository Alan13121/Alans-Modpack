package dev.alan.cultivation.garden;

import dev.alan.cultivation.spell.Element;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/** The kinds of spirit plants: one for each element that seeds can be found of, and those that only come from two others growing side by side. */
public enum Plant implements StringRepresentable {
    TEA_TREE(Element.WOOD, 0xFF6FA858, 12000, 4, 32),
    SWORD_BAMBOO(Element.METAL, 0xFFD6E4E8, 0, 0, 0),
    MOON_LOTUS(Element.WATER, 0xFFDDE8FF, 24000, 4, 16),
    EMBER_MAPLE(Element.FIRE, 0xFFE8502A, 0, 0, 0),
    GINSENG_TREE(Element.EARTH, 0xFF8FA046, 24000, 1, 8),
    JIANMU(Element.WOOD, 0xFF5FB89A, 0, 0, 0),
    GOURD_VINE(Element.FIRE, 0xFF9CC854, 24000, 1, 6),
    LISTENING_BAMBOO(Element.METAL, 0xFF9CD8B8, SWORD_BAMBOO),
    SOUL_LOTUS(Element.WATER, 0xFFC4B4FF, MOON_LOTUS),
    FALLING_PEAR(Element.WOOD, 0xFFFFFFFF, TEA_TREE),
    DUSK_OSMANTHUS(Element.FIRE, 0xFFFFC94A, EMBER_MAPLE),
    JADE_FLUTE_BAMBOO(Element.WATER, 0xFFDDF4E0, SWORD_BAMBOO),
    FIRECRACKER_BAMBOO(Element.FIRE, 0xFFF0503A, SWORD_BAMBOO),
    RAINBOW_BAMBOO(Element.EARTH, 0xFFFFA8E0, SWORD_BAMBOO),
    FIREFLY_LOCUST(Element.EARTH, 0xFFF2EEC0, GINSENG_TREE);

    public static final com.mojang.serialization.Codec<Plant> CODEC = StringRepresentable.fromEnum(Plant::values);

    /** Those that are found; the others have to be bred. */
    public static final List<Plant> WILD = List.of(TEA_TREE, SWORD_BAMBOO, MOON_LOTUS, EMBER_MAPLE, GINSENG_TREE);

    public final Element element;
    /** The colour of the leaves it sheds. */
    final int leaf;
    /** Game ticks between two harvests, how much an ancient plant yields each time, and how much waits to be picked at most. Zero for those that yield nothing. */
    public final int period, batch, most;

    /** The parent whose shape it has, or null for one that has a shape of its own. */
    private final @Nullable Plant like;

    Plant(Element element, int leaf, int period, int batch, int most) { this(element, leaf, period, batch, most, null); }
    Plant(Element element, int leaf, Plant like) { this(element, leaf, 0, 0, 0, like); }

    Plant(Element element, int leaf, int period, int batch, int most, @Nullable Plant like) {
        this.like = like;
        this.element = element;
        this.leaf = leaf;
        this.period = period;
        this.batch = batch;
        this.most = most;
    }

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "cultivation.garden.plant." + getSerializedName(); }

    /** The plant whose shape this one has, which may be itself. */
    public Plant family() { return like == null ? this : like; }

    public boolean wild() { return WILD.contains(this); }

    /** Whether it floats on water instead of standing on soil. */
    public boolean floats() { return family() == MOON_LOTUS; }

    /** Whether it looks different by day and by night: a flower that opens, or leaves that begin to glow. */
    boolean turns() { return floats() || this == DUSK_OSMANTHUS; }

    /** Whether its harvest hangs there as blocks. */
    public boolean fruits() { return this == GINSENG_TREE || this == GOURD_VINE; }

    /** No stage of it reaches further sideways than this, or higher. */
    public int reach() { return this == JIANMU ? Jianmu.REACH : TreeShape.REACH; }
    public int top() { return this == JIANMU ? Jianmu.TOP : TreeShape.TOP; }
    /** Blocks it grows in a tick: the largest would take far too long at the pace of the others. */
    int pace() { return this == JIANMU ? 64 : 24; }
    /** Without room for this share of the next stage a plant stays as it is. A vine makes do with whatever is free. */
    double share() { return this == GOURD_VINE ? 0.25 : 0.6; }

    TreeShape shape(PlantStage stage, long seed, boolean open) { return shape(stage, seed, open, IntList.of()); }

    /** @param open whether it is as it looks at night, for one that {@linkplain #turns() turns}, @param trellis what a vine finds to climb */
    TreeShape shape(PlantStage stage, long seed, boolean open, IntList trellis) {
        return switch (family()) {
            case TEA_TREE -> TeaTree.shape(stage, seed);
            case SWORD_BAMBOO -> SwordBamboo.shape(stage, seed);
            case MOON_LOTUS -> MoonLotus.shape(stage, seed, open);
            case EMBER_MAPLE -> {
                var maple = EmberMaple.shape(stage, seed);
                if (this == DUSK_OSMANTHUS && open) maple.light();
                yield maple;
            }
            case GINSENG_TREE -> GinsengTree.shape(stage, seed);
            case JIANMU -> Jianmu.shape(stage, seed);
            case GOURD_VINE -> GourdVine.shape(stage, seed, trellis);
            default -> throw new IllegalStateException(name());
        };
    }
}
