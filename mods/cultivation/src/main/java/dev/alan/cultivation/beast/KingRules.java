package dev.alan.cultivation.beast;

/** The numbers of a beast king, by its grade and by how many fight it. */
public final class KingRules {
    /** A king is this many times as large as the vanilla mob it looks like. */
    public static final double SIZE = 3;
    /** How much further its moves reach. */
    public static final double FARTHER = 6;
    /** Vanilla allows no more than 1024. */
    public static final int MOST = 1000;
    private static final int[] HEALTH = {60, 140, 300, 600, 1000}, ATTACK = {6, 12, 20, 30, 45};
    private KingRules() {}

    public static int health(int grade, int players) { return Math.min(MOST, HEALTH[BeastGrade.clamp(grade) - 1] * (1 + Math.max(1, players)) / 2); }
    public static int attack(int grade) { return ATTACK[BeastGrade.clamp(grade) - 1]; }

    /** The most a single hit takes, as a share of its full health. A king of the fifth grade has no more health to gain, so a crowd takes less with each hit instead. */
    public static float cap(int grade, int players) {
        return grade < BeastGrade.MAX || players <= 1 ? 0.05f : players == 2 ? 0.04f : players == 3 ? 0.03f : 0.025f;
    }
}
