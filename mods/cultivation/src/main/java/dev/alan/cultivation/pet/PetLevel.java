package dev.alan.cultivation.pet;

import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.BeastKind;

/** The numbers of spirit pets: levels, grades and how fast they carry someone. Pure functions. */
public final class PetLevel {
    public static final int PER_GRADE = 10, MAX = PER_GRADE * BeastGrade.MAX;
    private static final double[] SWIFTER = {1, 1.1, 1.2, 1.3, 1.5};
    /** The vanilla pull of the earth on living things, and what the air leaves of their upward speed. */
    static final double GRAVITY = 0.08, DRAG = 0.98;
    private PetLevel() {}

    public static int clamp(int level) { return Math.clamp(level, 1, MAX); }
    public static int grade(int level) { return (clamp(level) - 1) / PER_GRADE + 1; }
    /** The first level of a grade. */
    public static int first(int grade) { return (BeastGrade.clamp(grade) - 1) * PER_GRADE + 1; }

    /** Blocks per second while ridden. @param water whether it swims */
    public static double speed(BeastKind kind, int grade, boolean water) {
        double base = switch (kind) {
            case GOLDREND_WOLF -> 14;
            case FLAME_FOX -> 12;
            case VINE_SPIDER -> 10;
            case MOUNTAIN_BEAR -> 9;
            case DARKWATER_TURTLE -> water ? 16 : 6;
        };
        return base * SWIFTER[BeastGrade.clamp(grade) - 1];
    }

    /** How many blocks high it jumps with a rider. */
    public static double jump(BeastKind kind) { return kind == BeastKind.FLAME_FOX ? 4.1 : 1.4; }
    /** What it walks up without jumping. */
    public static double step(BeastKind kind) { return kind == BeastKind.MOUNTAIN_BEAR ? 2 : 1; }

    /** The upward speed in blocks per tick that reaches a height. */
    public static double leap(double height) {
        double low = 0, high = 4;
        for (int i = 0; i < 40; i++) {
            double middle = (low + high) / 2;
            if (rise(middle) < height) low = middle;
            else high = middle;
        }
        return high;
    }

    private static double rise(double speed) {
        double height = 0;
        for (; speed > 0; speed = (speed - GRAVITY) * DRAG) height += speed;
        return height;
    }
}
