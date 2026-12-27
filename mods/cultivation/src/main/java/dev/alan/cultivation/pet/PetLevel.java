package dev.alan.cultivation.pet;

import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.KingRules;

/** The numbers of spirit pets: levels, grades and how fast they carry someone. Pure functions. */
public final class PetLevel {
    public static final int PER_GRADE = 10, MAX = PER_GRADE * BeastGrade.MAX;
    /** The size of a king, as a multiple of the first grade: a quarter more than the fifth. */
    public static final double KING_SCALE = 2.5;
    /** What a level takes, and what a core gives, by grade. */
    private static final int[] NEED = {50, 150, 400, 1000, 2500}, CORE = {50, 150, 400, 1000, 2500};
    private static final double[] SWIFTER = {1, 1.1, 1.2, 1.3, 1.5};
    /** The vanilla pull of the earth on living things, and what the air leaves of their upward speed. */
    static final double GRAVITY = 0.08, DRAG = 0.98;
    private PetLevel() {}

    public static int clamp(int level) { return Math.clamp(level, 1, MAX); }
    public static int grade(int level) { return (clamp(level) - 1) / PER_GRADE + 1; }
    /** The first level of a grade. */
    public static int first(int grade) { return (BeastGrade.clamp(grade) - 1) * PER_GRADE + 1; }

    /** Whether a pet of this level has become a king. */
    public static boolean king(int level) { return level >= MAX; }
    public static double scale(int level) { return king(level) ? KING_SCALE : BeastGrade.scale(grade(level)); }

    /** Even steps from the first level of a grade to that of the next one; in the last grade to what a king has. */
    private static double between(int level, double from, double to) { return from + (to - from) * ((clamp(level) - 1) % PER_GRADE) / (grade(level) == BeastGrade.MAX ? PER_GRADE - 1 : PER_GRADE); }
    public static int health(int level) {
        int grade = grade(level);
        return (int) Math.round(between(level, BeastGrade.health(grade), grade == BeastGrade.MAX ? KingRules.health(grade, 1) : BeastGrade.health(grade + 1)));
    }
    public static double attack(int level) {
        int grade = grade(level);
        return between(level, BeastGrade.attack(grade), grade == BeastGrade.MAX ? KingRules.attack(grade) : BeastGrade.attack(grade + 1));
    }

    /** The experience that leads from this level to the next, or 0 at the last one. */
    public static int need(int level) { return clamp(level) == MAX ? 0 : NEED[grade(level) - 1]; }
    /** The experience in a core. @param same whether it is of the pet's own element */
    public static int core(int grade, boolean same) { return CORE[BeastGrade.clamp(grade) - 1] * (same ? 2 : 1); }
    /** The experience for a defeated enemy. */
    public static int prey(float maxHealth) { return Math.max(1, Math.round(maxHealth / 2)); }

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
