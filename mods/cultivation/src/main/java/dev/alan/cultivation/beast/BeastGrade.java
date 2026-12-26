package dev.alan.cultivation.beast;

import net.minecraft.network.chat.Component;

/** What the grades of a beast stand for: 1 to 5, matching the realms from Qi Condensation to Deity. */
public final class BeastGrade {
    public static final int MAX = 5;
    /** The grade the entity types themselves are built on. Main souls and possession go by the type, so every beast counts as this one there. */
    public static final int USUAL = 3;
    private static final int[] HEALTH = {30, 70, 150, 300, 500}, ATTACK = {4, 8, 13, 20, 30}, EXPERIENCE = {5, 10, 20, 35, 50};
    private static final double[] SCALE = {1, 1.2, 1.4, 1.7, 2};
    /** Chances in percent, by grade. */
    private static final int[] OVERWORLD = {70, 25, 5, 0, 0}, NETHER = {0, 50, 40, 10, 0}, END = {0, 0, 40, 45, 15};

    /** Where wild beasts live. */
    public enum Land {
        OVERWORLD(BeastGrade.OVERWORLD), NETHER(BeastGrade.NETHER), END(BeastGrade.END);

        private final int[] chances;

        Land(int[] chances) { this.chances = chances; }
    }

    private BeastGrade() {}

    public static int clamp(int grade) { return Math.clamp(grade, 1, MAX); }
    public static int health(int grade) { return HEALTH[clamp(grade) - 1]; }
    public static int attack(int grade) { return ATTACK[clamp(grade) - 1]; }
    public static int experience(int grade) { return EXPERIENCE[clamp(grade) - 1]; }
    public static double scale(int grade) { return SCALE[clamp(grade) - 1]; }

    /**
     * The grade of a wild beast.
     * @param roll   0 to 99
     * @param mortal whether someone nearby has not begun to cultivate: they only meet the weakest
     */
    public static int wild(Land land, int roll, boolean mortal) {
        if (mortal) return 1;
        for (int grade = 1, sum = 0; grade <= MAX; grade++) {
            sum += land.chances[grade - 1];
            if (roll < sum) return grade;
        }
        throw new IllegalArgumentException("roll " + roll);
    }

    public static Component name(int grade) { return Component.translatable("cultivation.beast.grade." + clamp(grade)); }
}
