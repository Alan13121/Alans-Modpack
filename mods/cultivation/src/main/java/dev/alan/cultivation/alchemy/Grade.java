package dev.alan.cultivation.alchemy;

import net.minecraft.network.chat.Component;

/** Grades run from 1 to 9, for pills, cauldrons and alchemists alike. */
public final class Grade {
    public static final int MAX = 9;
    /** The best pill anyone who is not an alchemist can brew. */
    public static final int LAYMAN = 3;
    private Grade() {}

    public static Component name(int grade) { return Component.translatable("cultivation.grade." + grade); }

    /** Chance that a cauldron of one grade brews a pill of another: certain up to its own, then halved per step. */
    public static double chance(int cauldron, int pill) { return pill <= cauldron ? 1 : Math.pow(0.5, pill - cauldron); }

    /** Chance that a certain brew comes out double. */
    public static double doubling(int cauldron) { return 0.11 * cauldron; }

    /** Share of tribulation lightning a cauldron takes on itself. */
    public static float shelter(int cauldron) { return 0.1f * cauldron; }
}
