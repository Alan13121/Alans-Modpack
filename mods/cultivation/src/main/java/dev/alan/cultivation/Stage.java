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

    public String translationKey() { return "cultivation.stage." + name().toLowerCase(Locale.ROOT); }
}
