package dev.alan.cultivation.sense;

import java.util.Collection;
import java.util.Locale;

/** What the spirit sense finds, from which realm on, and the colour of its outline. Each can be switched off. */
public enum SenseKind {
    ENEMY(Senses.QI, 0xFFFF5A4E), CREATURE(Senses.QI, 0xFF9FE4FF), ITEM(Senses.QI, 0xFFFFC94A), CHEST(Senses.QI, 0xFFFFC94A),
    ORE(Senses.FOUNDATION, 0xFF3FE0E8), PLANT(Senses.FOUNDATION, 0xFF6BE05A),
    /** Caves nobody has found a way to yet: only on the map. */
    CAVE(Senses.CORE, 0xFFB8AFA0);

    public static final int ALL = (1 << values().length) - 1;
    /** One of the five realms, see {@link Senses#tier}. */
    public final int tier, color;

    SenseKind(int tier, int color) {
        this.tier = tier;
        this.color = color;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "cultivation.sense.kind." + id(); }

    public boolean in(int kinds) { return (kinds >> ordinal() & 1) != 0; }

    /** What somebody of this realm finds of all that they want to. */
    public static int found(int tier, int wanted) {
        int kinds = 0;
        for (SenseKind kind : values()) if (tier >= kind.tier && kind.in(wanted)) kinds |= 1 << kind.ordinal();
        return kinds;
    }

    /** All but these. */
    public static int without(Collection<String> ids) {
        int kinds = ALL;
        for (SenseKind kind : values()) if (ids.contains(kind.id())) kinds &= ~(1 << kind.ordinal());
        return kinds;
    }
}
