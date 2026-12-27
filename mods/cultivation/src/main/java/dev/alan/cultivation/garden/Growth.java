package dev.alan.cultivation.garden;

/**
 * How old a plant is. Nothing counts ticks: what has grown is worked out from the game time, so the time nobody was near is never lost. Immutable.
 * @param grown  ticks of growth as of {@code seen}, as on ordinary ground; never more than it takes to be ancient
 * @param mature game ticks spent as an ancient plant as of {@code seen}
 * @param seen   the game time both of them belong to
 * @param speed  how many ticks of growth one game tick has been worth since then
 */
public record Growth(long grown, long mature, long seen, double speed) {
    public static final long FULL = PlantStage.ANCIENT.from, DAY = 24000;
    /** Days after which a plant is called a hundred and a thousand years old. */
    public static final int CENTURY = 100, MILLENNIUM = 1000;

    public static Growth of(long grown, long mature, long now) { return new Growth(Math.clamp(grown, 0, FULL), Math.max(0, mature), now, 1); }

    /** What has become of it by now, at the speed it has had. */
    public Growth at(long now) {
        long elapsed = now - seen;
        if (elapsed <= 0) return this;
        double would = grown + elapsed * speed;
        if (would < FULL) return new Growth(Math.round(would), mature, now, speed);
        // Whatever is left after the last step counts as age.
        return new Growth(FULL, mature + elapsed - (long) Math.ceil((FULL - grown) / speed), now, speed);
    }

    /** The same plant, growing at another speed from now on. */
    public Growth paced(long now, double next) {
        var then = at(now);
        return new Growth(then.grown, then.mature, Math.max(now, seen), next);
    }

    /** Growth given to it all at once. */
    public Growth add(long now, long ticks) {
        var then = at(now);
        return new Growth(Math.min(FULL, then.grown + ticks), then.mature, then.seen, speed);
    }

    /** At least this stage from now on. */
    public Growth reach(long now, PlantStage stage) {
        var then = at(now);
        return add(now, Math.max(0, stage.from - then.grown));
    }

    public PlantStage stage() { return PlantStage.of(grown); }

    /** Game ticks until the next stage at this speed; 0 for an ancient plant. */
    public long untilNext() { return stage() == PlantStage.ANCIENT ? 0 : (long) Math.ceil((stage().next().from - grown) / speed); }

    public int days() { return (int) Math.min(Integer.MAX_VALUE, mature / DAY); }

    /**
     * How fast a place makes a plant grow. The same as for crops: the grotto counts every random tick three times, and an array adds its own ticks on top.
     * @param grotto how many times as fast the grotto is, or 1 outside of it
     * @param array  how many times as fast the gathering array makes crops, or 1 without one
     */
    public static double speed(double grotto, double array) { return grotto + array - 1; }
}
