package dev.alan.cultivation.talisman;

import java.util.List;

/**
 * How well someone traced a talisman. Only two things count: how far off the line the brush was, and how much of the line it left out.
 * Neither the time it took nor the direction matters.
 */
public final class Tracing {
    public static final int MAX_QUALITY = 5;
    /** Anything shorter is a slip of the finger, not a stroke. */
    public static final double SLIP = 5;
    /** A part of the line counts as traced when the brush came this close. */
    private static final double REACH = 3.5;
    /** So far off, on average, costs nothing; every unit beyond that costs this many points. */
    private static final double FREE = 0.3, PER_UNIT = 20;
    /** Points needed for the second to the fifth quality. */
    private static final int[] NEEDED = {40, 62, 78, 90};
    private Tracing() {}

    /** @param off average distance from the line @param missed share of the line left out, 0 to 1 */
    public record Result(double off, double missed) {
        /** 0 to 100. */
        public int points() { return (int) Math.round(Math.clamp(100 - PER_UNIT * Math.max(0, off - FREE) - 100 * missed, 0, 100)); }

        /** From 1 to 5. The worst scrawl is still a talisman. */
        public int quality() {
            int quality = 1;
            for (int needed : NEEDED) if (points() >= needed) quality++;
            return quality;
        }
    }

    public static boolean slip(Stroke drawn) { return drawn.length() < SLIP; }

    /** Each drawn stroke is held against the one with the same number. All count the same, so that not even a short one can be dashed off. Strokes not drawn are missing altogether. */
    public static Result judge(List<Stroke> guide, List<Stroke> drawn) {
        double off = 0, missed = 0;
        int inked = 0;
        for (int i = 0; i < guide.size(); i++) {
            if (i >= drawn.size() || drawn.get(i).points().isEmpty()) {
                missed++;
                continue;
            }
            Stroke line = guide.get(i), ink = drawn.get(i);
            var places = line.even(1);
            off += ink.even(1).stream().mapToDouble(line::distance).average().orElse(0);
            missed += places.stream().filter(p -> ink.distance(p) > REACH).count() / (double) places.size();
            inked++;
        }
        return new Result(inked == 0 ? 0 : off / inked, guide.isEmpty() ? 0 : missed / guide.size());
    }
}
