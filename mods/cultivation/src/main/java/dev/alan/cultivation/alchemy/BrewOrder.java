package dev.alan.cultivation.alchemy;

import org.jspecify.annotations.Nullable;

/** One press of the brew button, packed into a menu button number. */
public record BrewOrder(Pill pill, Catalyst catalyst, int grade, int count) {
    public static final int MAX_COUNT = 64;
    private static final int PILLS = Pill.values().length, CATALYSTS = Catalyst.ALL.size();
    static final int CODES = PILLS * CATALYSTS * Grade.MAX * MAX_COUNT;

    public int encode() { return (((count - 1) * Grade.MAX + grade - 1) * CATALYSTS + catalyst.index()) * PILLS + pill.ordinal(); }

    public static @Nullable BrewOrder decode(int code) {
        if (code < 0 || code >= CODES) return null;
        int rest = code / PILLS;
        return new BrewOrder(Pill.values()[code % PILLS], Catalyst.ALL.get(rest % CATALYSTS), rest / CATALYSTS % Grade.MAX + 1, rest / CATALYSTS / Grade.MAX + 1);
    }

    public Elements cost() { return catalyst.cost(pill, grade).times(count); }
}
