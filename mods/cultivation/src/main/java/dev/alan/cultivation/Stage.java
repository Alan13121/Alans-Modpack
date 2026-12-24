package dev.alan.cultivation;

import java.util.Locale;

/** How far along a realm someone is. The further, the weaker the lightning of the next tribulation. */
public enum Stage {
    EARLY(0, 2f), MIDDLE(0.3, 1.5f), LATE(0.6, 1f), PEAK(1, 0.6f);

    /** Share of the realm's cultivation needed to reach this stage. */
    public final double share;
    /** Multiplier on tribulation lightning damage. */
    public final float lightning;

    Stage(double share, float lightning) {
        this.share = share;
        this.lightning = lightning;
    }

    public static Stage of(int cultivation, int need) {
        Stage result = EARLY;
        for (Stage stage : values()) if (cultivation >= stage.share * need) result = stage;
        return result;
    }

    /** For alchemists: how many of the five kinds of pills they have brewed at their own grade. */
    public static Stage ofKinds(int kinds) { return kinds >= 5 ? PEAK : kinds == 4 ? LATE : kinds >= 2 ? MIDDLE : EARLY; }

    public String translationKey() { return "cultivation.stage." + name().toLowerCase(Locale.ROOT); }
}
