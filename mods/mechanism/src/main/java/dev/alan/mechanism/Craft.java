package dev.alan.mechanism;

import java.util.List;
import java.util.Locale;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;

/** What a puppet has in its hands, and so what it does. */
public enum Craft {
    DIG, FELL, GATHER, CARRY, BUILD, GUARD;

    /** Those that make the quest of the four jobs. */
    static final int FIRST = 4;

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public List<Need> needs() {
        return switch (this) {
            case DIG, FELL -> List.of(Need.of(Items.COPPER_INGOT, 3), Need.of(Items.STICK, 2));
            case GATHER -> List.of(Need.of(Items.COPPER_INGOT, 2), Need.of(Items.STICK, 2), Need.of(Items.BAMBOO, 4));
            case CARRY -> List.of(Need.of(Items.BAMBOO, 4), Need.of(Items.STRING, 2));
            // An ink line and a trowel; a shield of wood and a repeating crossbow.
            case BUILD -> List.of(Need.of(Items.COPPER_INGOT, 2), Need.of(Items.STRING, 2), Need.of(Items.INK_SAC, 1));
            case GUARD -> List.of(Need.of(ItemTags.PLANKS, 6), Need.of(Items.STRING, 3), Need.of(Items.COPPER_INGOT, 2));
        };
    }
}
