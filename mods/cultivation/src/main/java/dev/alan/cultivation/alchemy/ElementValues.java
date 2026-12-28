package dev.alan.cultivation.alchemy;

import dev.alan.cultivation.garden.GardenContent;
import static dev.alan.cultivation.spell.Element.*;

import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.beast.CoreEffects;
import dev.alan.cultivation.beast.InnerCoreItem;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What a single item turns into. Named items come first, then the first tag that fits; everything else is earth. */
public final class ElementValues {
    private record Rule(TagKey<Item> tag, Elements value) {}

    private static final Map<Item, Elements> ITEMS = new IdentityHashMap<>();
    private static final List<Rule> TAGS = new ArrayList<>();
    private static final Elements EARTH_ONLY = Elements.of(EARTH, 1);
    private ElementValues() {}

    private static void item(Elements value, Item... items) { for (Item item : items) ITEMS.put(item, value); }
    private static void tag(Elements value, String... tags) {
        for (String tag : tags) TAGS.add(new Rule(TagKey.create(Registries.ITEM, Identifier.parse(tag)), value));
    }

    static {
        // Metal
        item(Elements.of(METAL, 9, FIRE, 18), Items.NETHERITE_SCRAP, Items.ANCIENT_DEBRIS);
        item(Elements.of(METAL, 72, FIRE, 72), Items.NETHERITE_INGOT);
        item(Elements.of(METAL, 648, FIRE, 648), Items.NETHERITE_BLOCK);
        item(Elements.of(METAL, 9, EARTH, 9), Items.DIAMOND, Items.EMERALD);
        item(Elements.of(METAL, 81, EARTH, 81), Items.DIAMOND_BLOCK, Items.EMERALD_BLOCK);
        item(Elements.of(METAL, 1, EARTH, 1), Items.QUARTZ, Items.LAPIS_LAZULI, Items.AMETHYST_SHARD, Items.FLINT);
        item(Elements.of(METAL, 9, EARTH, 9), Items.LAPIS_BLOCK);
        item(Elements.of(METAL, 1, FIRE, 1), Items.REDSTONE, Items.GLOWSTONE_DUST);
        item(Elements.of(METAL, 9, FIRE, 9), Items.REDSTONE_BLOCK);
        item(Elements.of(METAL, 4, FIRE, 4), Items.GLOWSTONE);
        item(Elements.of(METAL, 8, WATER, 8), Items.ENDER_PEARL);
        // Fire
        item(Elements.of(FIRE, 2, EARTH, 1), Items.COAL, Items.CHARCOAL);
        item(Elements.of(FIRE, 18, EARTH, 9), Items.COAL_BLOCK);
        item(Elements.of(FIRE, 8), Items.BLAZE_ROD);
        item(Elements.of(FIRE, 4), Items.BLAZE_POWDER);
        item(Elements.of(FIRE, 4, EARTH, 2).plus(Elements.of(METAL, 2)), Items.LAVA_BUCKET);
        item(Elements.of(FIRE, 4, WATER, 1), Items.MAGMA_CREAM);
        item(Elements.of(FIRE, 2, EARTH, 2), Items.MAGMA_BLOCK);
        item(Elements.of(FIRE, 1, EARTH, 1), Items.NETHERRACK, Items.TORCH);
        item(Elements.of(FIRE, 2), Items.GUNPOWDER, Items.FIRE_CHARGE);
        item(Elements.of(FIRE, 8, WATER, 8), Items.DRAGON_BREATH);
        item(Elements.each(256), Items.NETHER_STAR);
        // Water
        item(Elements.of(WATER, 4), Items.WATER_BUCKET);
        item(Elements.of(WATER, 2), Items.ICE, Items.SNOW_BLOCK, Items.SLIME_BALL, Items.INK_SAC, Items.GLOW_INK_SAC);
        item(Elements.of(WATER, 1), Items.SNOWBALL);
        item(Elements.of(WATER, 18), Items.PACKED_ICE, Items.SLIME_BLOCK);
        item(Elements.of(WATER, 162), Items.BLUE_ICE);
        item(Elements.of(WATER, 12), Items.GHAST_TEAR);
        item(Elements.of(WATER, 4, EARTH, 1), Items.PRISMARINE_SHARD, Items.PRISMARINE_CRYSTALS, Items.NAUTILUS_SHELL);
        item(Elements.of(WATER, 1, EARTH, 1), Items.CLAY_BALL);
        item(Elements.of(WATER, 4, EARTH, 4), Items.CLAY);
        // Wood
        item(Elements.of(WOOD, 1, EARTH, 1), Items.SEAGRASS, Items.MOSS_BLOCK);
        item(Elements.of(WOOD, 1, WATER, 1), Items.KELP, Items.SUGAR_CANE, Items.CACTUS, Items.LILY_PAD, Items.SEA_PICKLE);
        item(Elements.of(WOOD, 1), Items.STICK, Items.BAMBOO, Items.VINE, Items.SHORT_GRASS, Items.FERN, Items.APPLE);

        tag(Elements.of(METAL, 81), "c:storage_blocks/iron", "c:storage_blocks/gold", "c:storage_blocks/copper",
            "c:storage_blocks/raw_iron", "c:storage_blocks/raw_gold", "c:storage_blocks/raw_copper");
        tag(Elements.of(METAL, 9, EARTH, 3), "c:ores");
        tag(Elements.of(METAL, 9), "c:ingots", "c:raw_materials");
        tag(Elements.of(METAL, 1), "c:nuggets");
        tag(Elements.of(WOOD, 4), "minecraft:logs");
        tag(Elements.of(WOOD, 2), "minecraft:saplings");
        tag(Elements.of(WOOD, 1), "minecraft:planks", "minecraft:leaves", "minecraft:flowers", "minecraft:wooden_slabs", "minecraft:wooden_stairs",
            "minecraft:wooden_fences", "minecraft:wooden_doors", "minecraft:wooden_trapdoors", "c:seeds", "c:crops");
        tag(Elements.of(WOOD, 1, EARTH, 1), "c:mushrooms");
        tag(Elements.of(WATER, 3), "minecraft:fishes");
    }

    /** Elements in one item of the stack, or none when it must not be dissolved: alchemy goods, and anything with something inside. */
    public static Elements of(ItemStack stack) {
        if (stack.is(BeastContent.CORE)) return Elements.of(InnerCoreItem.element(stack), CoreEffects.elements(InnerCoreItem.grade(stack)));
        if (stack.isEmpty() || stack.has(AlchemyContent.GRADE) || stack.has(AlchemyContent.ELEMENTS) || stack.getItem() instanceof dev.alan.cultivation.bag.StorageBagItem || AlchemyContent.typeOf(stack) != null) return Elements.NONE;
        // What a spirit plant yields would make alchemy too cheap.
        if (stack.is(GardenContent.TEA_LEAF) || stack.is(GardenContent.DEW) || stack.getItem() instanceof dev.alan.cultivation.garden.GourdItem || stack.is(GardenContent.FRUIT)) return Elements.NONE;
        var container = stack.get(DataComponents.CONTAINER);
        if (container != null && container.nonEmptyItemCopyStream().findAny().isPresent()) return Elements.NONE;
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && !bundle.isEmpty()) return Elements.NONE;
        Elements value = ITEMS.get(stack.getItem());
        if (value != null) return value;
        for (Rule rule : TAGS) if (stack.is(rule.tag)) return rule.value;
        return EARTH_ONLY;
    }

    /** Worn, enchanted or named things are only taken when the player insists by hand. */
    public static boolean precious(ItemStack stack) { return stack.getMaxStackSize() == 1 && !stack.is(Items.LAVA_BUCKET) && !stack.is(Items.WATER_BUCKET) || stack.isEnchanted() || stack.has(DataComponents.CUSTOM_NAME); }
}
