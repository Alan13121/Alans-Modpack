package dev.alan.cultivation.sword;

import java.util.Locale;

/** The four layers of sword intent. Intent decides moves; realms decide health and attack. */
public enum SwordIntent {
    SWORD_QI(200, -1), SWORD_FLIGHT(1000, 0), MYRIAD_SWORDS(4000, 1), SWORD_DOMAIN(12000, 2);

    /** Intent needed to learn the layer. */
    public final int need;
    /** The art key that triggers it; -1 for sword qi, which every full swing releases by itself. */
    public final int slot;

    SwordIntent(int need, int slot) {
        this.need = need;
        this.slot = slot;
    }

    public boolean learned(int intent) { return intent >= need; }

    /** How many layers are learned. */
    public static int layers(int intent) {
        int count = 0;
        for (SwordIntent layer : values()) if (layer.learned(intent)) count++;
        return count;
    }

    /** Practice from one hit: stronger enemies (more max health) teach more. */
    public static int gain(double maxHealth, double factor) {
        return Math.max(1, (int) Math.round((3 + maxHealth / 5) * factor));
    }

    /** A full swing at thin air. */
    public static final int AIR_GAIN = 1;

    public String translationKey() { return "cultivation.sword." + name().toLowerCase(Locale.ROOT); }
}
