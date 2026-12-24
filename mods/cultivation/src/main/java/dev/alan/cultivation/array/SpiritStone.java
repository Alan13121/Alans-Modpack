package dev.alan.cultivation.array;

import org.jspecify.annotations.Nullable;

/** The five grades of spirit stone. A stone powers an array of as many stars as its grade. */
public enum SpiritStone {
    LOW("low_grade_spirit_stone"), MID("mid_grade_spirit_stone"), HIGH("high_grade_spirit_stone"), SUPREME("supreme_spirit_stone"), IMMORTAL("immortal_spirit_stone");

    public static final int MAX = 5;
    public final String key;

    SpiritStone(String key) { this.key = key; }

    public int star() { return ordinal() + 1; }

    /** Cultivation one stone gives a meditating cultivator. Immortal stones are too rare to eat by accident: they give none. */
    public int cultivation() { return this == IMMORTAL ? 0 : 50 << 2 * ordinal(); }

    public static @Nullable SpiritStone ofStar(int star) { return star >= 1 && star <= MAX ? values()[star - 1] : null; }
}
