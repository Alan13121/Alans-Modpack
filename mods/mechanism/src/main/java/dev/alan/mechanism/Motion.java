package dev.alan.mechanism;

/**
 * Where moving blocks are at any time, along a line: gathers speed gently, glides, and slows down again.
 * Server and client work it out for themselves, so nothing has to be sent on the way.
 * @param from where they start, in blocks from their home
 * @param ticks how long they take
 */
public record Motion(double from, double to, int ticks) {
    /** Ticks to gather speed, and as many to lose it. */
    static final int RAMP = 8;

    public static Motion of(double from, double to, Speed speed) {
        return new Motion(from, to, Math.max(2 * RAMP, (int) Math.ceil(Math.abs(to - from) / speed.perTick - 1e-9) + RAMP));
    }

    public double at(double tick) {
        if (tick <= 0) return from;
        if (tick >= ticks) return to;
        double speed = 1.0 / (ticks - RAMP), done;
        if (tick < RAMP) done = speed * tick * tick / (2 * RAMP);
        else if (tick > ticks - RAMP) done = 1 - speed * (ticks - tick) * (ticks - tick) / (2 * RAMP);
        else done = speed * (tick - RAMP / 2.0);
        return from + (to - from) * done;
    }
}
