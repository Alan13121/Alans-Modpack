package dev.alan.cultivation.garden;

import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.spell.Element;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import org.jspecify.annotations.Nullable;

/** Where seeds of spirit plants are found. Chances are in percent. */
public final class SeedSources {
    private static final int[] BEASTS = {5, 8, 12, 20, 35};
    /** A tea tree seed in the herb garden of a realm whose element is not wood; a catch at the fishing rod; a chest in a nether fortress. */
    public static final int GARDEN = 10, FISHING = 2, FORTRESS = 15;
    private SeedSources() {}

    static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            if (table.is(BuiltInLootTables.FISHING) && hits(FISHING, context.getRandom())) drops.add(seed(Plant.MOON_LOTUS));
            if (table.is(BuiltInLootTables.NETHER_BRIDGE) && hits(FORTRESS, context.getRandom())) drops.add(seed(Plant.EMBER_MAPLE));
        });
    }

    private static boolean hits(int percent, RandomSource random) { return random.nextInt(100) < percent; }
    private static ItemStack seed(Plant plant) { return new ItemStack(GardenContent.SEEDS.get(plant)); }

    public static int beastChance(int grade) { return BEASTS[Math.clamp(grade, 1, BEASTS.length) - 1]; }

    /** The plant whose seeds a kind of beast carries: that of its own element. The spider's grows in realms instead. */
    public static @Nullable Plant carried(BeastKind kind) {
        for (Plant plant : Plant.values()) if (plant.element == kind.element && plant != Plant.TEA_TREE) return plant;
        return null;
    }

    public static ItemStack fromBeast(BeastKind kind, int grade, RandomSource random) {
        var plant = carried(kind);
        return plant != null && hits(beastChance(grade), random) ? seed(plant) : ItemStack.EMPTY;
    }

    public static boolean inGarden(Element element, RandomSource random) { return element == Element.WOOD || hits(GARDEN, random); }

    /** What the herb garden's chest holds. */
    public static List<ItemStack> garden() { return new ArrayList<>(List.of(seed(Plant.TEA_TREE))); }
    /** At the end of the corridor of flying swords. */
    public static ItemStack gallery() { return seed(Plant.SWORD_BAMBOO); }
    /** In the palace of a realm of the fifth grade. */
    public static ItemStack palace() { return seed(Plant.GINSENG_TREE); }
}
