package dev.alan.cultivation.alchemy;

import org.jspecify.annotations.Nullable;

/** One press of the brew button, packed into a menu button number. */
public record BrewOrder(Pill pill, Herb herb, int grade, int count) {
    public static final int MAX_COUNT = 64;
    private static final int PILLS = Pill.values().length, HERBS = Herb.values().length;
    static final int CODES = PILLS * HERBS * Grade.MAX * MAX_COUNT;

    public int encode() { return (((count - 1) * Grade.MAX + grade - 1) * HERBS + herb.ordinal()) * PILLS + pill.ordinal(); }

    public static @Nullable BrewOrder decode(int code) {
        if (code < 0 || code >= CODES) return null;
        int rest = code / PILLS;
        return new BrewOrder(Pill.values()[code % PILLS], Herb.values()[rest % HERBS], rest / HERBS % Grade.MAX + 1, rest / HERBS / Grade.MAX + 1);
    }

    public Elements cost() { return pill.cost(grade).times(count); }
}
