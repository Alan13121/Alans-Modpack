package dev.alan.mechanism;

import java.util.List;
import java.util.Locale;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;

/** What a puppet is carved or cast of, which decides how much it can carry. */
public enum Body {
    WOOD(9), BAMBOO(18), BRONZE(27);

    public final int pack;

    Body(int pack) { this.pack = pack; }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public List<Need> needs() {
        return List.of(switch (this) {
            case WOOD -> Need.of(ItemTags.PLANKS, 8);
            case BAMBOO -> Need.of(Items.BAMBOO, 16);
            case BRONZE -> Need.of(Items.COPPER_INGOT, 8);
        });
    }
}
