package dev.alan.cultivation.alchemy;

import dev.alan.cultivation.spell.Element;
import java.util.Locale;

/** The five kinds of pills. Which elements go in decides which one comes out. */
public enum Pill {
    QI_GATHERING(0xBFE8FF, Elements.each(1)),
    REJUVENATION(0xE8505A, Elements.of(Element.WOOD, 2, Element.WATER, 1)),
    VAJRA(0xE8C04A, Elements.of(Element.METAL, 1, Element.EARTH, 1)),
    SWIFTNESS(0x7CE8C0, Elements.of(Element.METAL, 1, Element.WATER, 1)),
    TRIBULATION(0xB48CFF, Elements.of(Element.METAL, 1, Element.FIRE, 1).plus(Elements.of(Element.EARTH, 1)));

    /** Elements per part of the recipe, by grade. */
    private static final int[] PART = {4, 8, 16, 24, 36, 50, 70, 95, 128};

    public final int color;
    public final Elements recipe;

    Pill(int color, Elements recipe) {
        this.color = color;
        this.recipe = recipe;
    }

    public Elements cost(int grade) { return recipe.times(PART[grade - 1]); }
    public String key() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "item.cultivation." + key() + "_pill"; }
}
