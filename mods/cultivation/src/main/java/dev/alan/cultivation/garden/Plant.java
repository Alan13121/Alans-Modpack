package dev.alan.cultivation.garden;

import dev.alan.cultivation.spell.Element;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** The kinds of spirit plants, one for each element. */
public enum Plant implements StringRepresentable {
    TEA_TREE(Element.WOOD, 0xFF6FA858, 12000, 4, 32),
    SWORD_BAMBOO(Element.METAL, 0xFFD6E4E8, 0, 0, 0),
    MOON_LOTUS(Element.WATER, 0xFFDDE8FF, 24000, 4, 16),
    EMBER_MAPLE(Element.FIRE, 0xFFE8502A, 0, 0, 0),
    GINSENG_TREE(Element.EARTH, 0xFF8FA046, 24000, 1, 8);

    public static final com.mojang.serialization.Codec<Plant> CODEC = StringRepresentable.fromEnum(Plant::values);

    public final Element element;
    /** The colour of the leaves it sheds. */
    final int leaf;
    /** Game ticks between two harvests, how much an ancient plant yields each time, and how much waits to be picked at most. Zero for those that yield nothing. */
    public final int period, batch, most;

    Plant(Element element, int leaf, int period, int batch, int most) {
        this.element = element;
        this.leaf = leaf;
        this.period = period;
        this.batch = batch;
        this.most = most;
    }

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "cultivation.garden.plant." + getSerializedName(); }

    /** Whether it floats on water instead of standing on soil. */
    public boolean floats() { return this == MOON_LOTUS; }

    /** @param open whether a flower that closes for the day is open */
    TreeShape shape(PlantStage stage, long seed, boolean open) {
        return switch (this) {
            case TEA_TREE -> TeaTree.shape(stage, seed);
            case SWORD_BAMBOO -> SwordBamboo.shape(stage, seed);
            case MOON_LOTUS -> MoonLotus.shape(stage, seed, open);
            case EMBER_MAPLE -> EmberMaple.shape(stage, seed);
            case GINSENG_TREE -> GinsengTree.shape(stage, seed);
        };
    }
}
