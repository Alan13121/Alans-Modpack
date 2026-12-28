package dev.alan.cultivation.sword;

import java.util.HashMap;
import java.util.Map;
import java.util.function.ToIntFunction;

/** The numbers behind the native sword: what intent makes of its damage, and what it takes from the swords it devours. */
public final class Growth {
    /** Intent, and what it multiplies the damage by; in between it grows evenly. */
    private static final int[] INTENT = {0, 200, 1000, 4000, 12000};
    private static final double[] FACTOR = {1, 1.25, 1.5, 2, 3};
    /** What every further 12000 adds, without an end. */
    private static final double BEYOND = 0.5;
    /** Swords devoured for each of the finer looks. */
    private static final int[] STAGES = {3, 10, 25, 50};
    public static final int LAST_STAGE = STAGES.length;
    private Growth() {}

    public static double factor(int intent) {
        int last = INTENT.length - 1;
        if (intent >= INTENT[last]) return FACTOR[last] + BEYOND * (intent - INTENT[last]) / INTENT[last];
        for (int i = last; i > 0; i--) if (intent >= INTENT[i - 1])
            return FACTOR[i - 1] + (FACTOR[i] - FACTOR[i - 1]) * (intent - INTENT[i - 1]) / (INTENT[i] - INTENT[i - 1]);
        return FACTOR[0];
    }

    /** The level of one enchantment afterwards: the higher of both, or one more when they are equal, up to the usual limit. */
    public static int learn(int mine, int theirs, int limit) {
        if (mine != theirs || mine <= 0) return Math.max(mine, theirs);
        return mine >= limit ? mine : mine + 1;
    }

    /** All enchantments afterwards. Those that usually exclude each other do not mind. */
    public static <E> Map<E, Integer> merge(Map<E, Integer> mine, Map<E, Integer> theirs, ToIntFunction<E> limit) {
        var merged = new HashMap<>(mine);
        theirs.forEach((enchantment, level) -> merged.put(enchantment, learn(mine.getOrDefault(enchantment, 0), level, limit.applyAsInt(enchantment))));
        return merged;
    }

    /** Whether the sword becomes one of the other's material. */
    public static boolean better(double mine, double theirs) { return theirs > mine + 1e-6; }

    /** How it looks, 0 to {@link #LAST_STAGE}. */
    public static int stage(int devoured) {
        int stage = 0;
        while (stage < LAST_STAGE && devoured >= STAGES[stage]) stage++;
        return stage;
    }

    /** How many swords are missing for the next look, or 0 at the last one. */
    public static int missing(int devoured) {
        int stage = stage(devoured);
        return stage == LAST_STAGE ? 0 : STAGES[stage] - devoured;
    }
}
