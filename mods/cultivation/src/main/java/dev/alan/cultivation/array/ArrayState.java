package dev.alan.cultivation.array;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The spirit energy of an array. It is counted in ticks of running time, so a full array lasts {@link #FULL} ticks. Immutable.
 * @param star     stars of the array; 0 until it has formed
 * @param qi       energy left; the array rests at 0 but stays formed
 * @param riseStar the stars being worked towards, or 0
 * @param rise     progress towards them; at {@link #FULL} the array forms, or rises, with full energy
 */
public record ArrayState(int star, int qi, int riseStar, int rise) {
    /** Three hours. */
    public static final int FULL = 3 * 60 * 60 * 20;
    /** Minutes a gathering array takes to fill an array of its own stars. */
    private static final int[] MINUTES = {1, 3, 5, 10, 20};
    /** Seconds a caster takes to fill an array of their own realm. */
    private static final int CASTER_SECONDS = 10;

    public static final ArrayState EMPTY = new ArrayState(0, 0, 0, 0);
    public static final Codec<ArrayState> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.intRange(0, SpiritStone.MAX).optionalFieldOf("star", 0).forGetter(ArrayState::star),
        Codec.intRange(0, FULL).optionalFieldOf("qi", 0).forGetter(ArrayState::qi),
        Codec.intRange(0, SpiritStone.MAX).optionalFieldOf("rise_star", 0).forGetter(ArrayState::riseStar),
        Codec.intRange(0, FULL).optionalFieldOf("rise", 0).forGetter(ArrayState::rise)
    ).apply(i, ArrayState::new));

    /** In whole percent; anything above nothing is at least one. */
    public static int percent(int amount) { return amount == 0 ? 0 : Math.max(1, (int) (amount * 100L / FULL)); }

    public boolean formed() { return star > 0; }
    public boolean running() { return star > 0 && qi > 0; }

    /** Energy a gathering array of these stars gives per tick to an array of its own kind; always more than running costs. */
    public static int gathering(int star) { return FULL / (MINUTES[Math.clamp(star, 1, SpiritStone.MAX) - 1] * 60 * 20); }

    /** Energy from a source of {@code from} stars is worth a quarter for every star the array has more, just like stones when they are combined. */
    static int worth(int amount, int from, int to) { return from >= to ? amount : amount >> 2 * (to - from); }

    /**
     * One tick: running costs energy, the gathering array and a meditating caster give some.
     * @param gathering stars of the gathering array inside, or 0
     * @param caster    stars a caster can feed (their realm), or 0
     */
    public ArrayState tick(int gathering, int caster) {
        // A gathering array weaker than the array cannot carry it.
        int eye = gathering >= star ? gathering : 0;
        int left = Math.max(0, qi - (formed() ? 1 : 0));
        if (formed()) left = Math.min(FULL, left + (eye == 0 ? 0 : gathering(eye)) + (caster == 0 ? 0 : worth(FULL / (CASTER_SECONDS * 20), caster, star)));
        int goal = Math.max(eye, caster);
        // Whatever is not an array yet keeps what has gone into it while nobody works on it.
        if (goal == 0 && !formed()) return this;
        if (goal <= star) return new ArrayState(star, left, 0, 0);
        int next = goal == riseStar ? rise : riseStar == 0 ? 0 : goal > riseStar ? worth(rise, riseStar, goal) : (int) Math.min(FULL - 1L, (long) rise << 2 * (riseStar - goal));
        next += (eye == 0 ? 0 : worth(gathering(eye), eye, goal)) + (caster == 0 ? 0 : worth(FULL / (CASTER_SECONDS * 20), caster, goal));
        return next >= FULL ? new ArrayState(goal, FULL, 0, 0) : new ArrayState(star, left, goal, next);
    }

    /** Whether a stone would be used up right now: a better one lifts the array at once, others wait until nothing of them is wasted. */
    public boolean wants(int stone) { return stone > star || worth(FULL, stone, star) <= FULL - qi; }

    public ArrayState absorb(int stone) { return stone > star ? new ArrayState(stone, FULL, 0, 0) : new ArrayState(star, Math.min(FULL, qi + worth(FULL, stone, star)), riseStar, rise); }
}
