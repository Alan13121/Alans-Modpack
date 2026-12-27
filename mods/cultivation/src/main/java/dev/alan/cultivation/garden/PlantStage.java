package dev.alan.cultivation.garden;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** How far a spirit plant has come. Each stage is reached after so many minutes on ordinary ground, counted from the seed. */
public enum PlantStage implements StringRepresentable {
    SEED(0), SEEDLING(10), SAPLING(40), GREAT(100), ANCIENT(180);

    public static final com.mojang.serialization.Codec<PlantStage> CODEC = StringRepresentable.fromEnum(PlantStage::values);

    /** Ticks of growth this stage takes to reach. */
    public final long from;

    PlantStage(int minutes) { from = minutes * 1200L; }

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "cultivation.garden.stage." + getSerializedName(); }

    public static PlantStage of(long grown) {
        PlantStage stage = SEED;
        for (PlantStage next : values()) if (grown >= next.from) stage = next;
        return stage;
    }

    /** The one after it; the last stage is its own. */
    public PlantStage next() { return values()[Math.min(ordinal() + 1, values().length - 1)]; }
}
