package dev.alan.cultivation.client;

import dev.alan.cultivation.garden.SeedSources;
import dev.alan.cultivation.garden.Plant;
import dev.alan.cultivation.garden.Harvest;
import dev.alan.cultivation.garden.GardenContent;
import dev.alan.cultivation.garden.Feeding;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.Catalyst;
import dev.alan.cultivation.alchemy.CauldronType;
import dev.alan.cultivation.alchemy.Grade;
import dev.alan.cultivation.alchemy.Herb;
import dev.alan.cultivation.alchemy.Pill;
import dev.alan.cultivation.alchemy.PillItem;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.CoreEffects;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.pet.PetContent;
import dev.alan.cultivation.pet.PetLevel;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.secret.RealmLoot;
import dev.alan.cultivation.secret.SecretContent;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.treasure.Inlay;
import dev.alan.cultivation.talisman.Combo;
import dev.alan.cultivation.talisman.Talisman;
import dev.alan.cultivation.talisman.TalismanBook;
import dev.alan.cultivation.talisman.TalismanContent;
import dev.alan.cultivation.talisman.TalismanItem;
import dev.alan.cultivation.talisman.Tracing;
import dev.alan.cultivation.treasure.Treasure;
import dev.alan.cultivation.treasure.TreasureContent;
import dev.alan.cultivation.treasure.TreasureItem;
import dev.alan.lookup.api.LookupPlugin;
import dev.alan.lookup.api.LookupRegistry;
import dev.alan.lookup.api.RecipeView;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Cards for brewing pills, forging cauldrons, refining treasures, and what beasts leave behind. Loaded only when the Lookup mod is installed. */
public final class CultivationLookupPlugin implements LookupPlugin {
    @Override public void register(LookupRegistry registry) { registry.views(CultivationLookupPlugin::views); }

    private static List<RecipeView> views() {
        var views = new ArrayList<RecipeView>();
        for (Pill pill : Pill.values()) for (int grade = 1; grade <= Grade.MAX; grade++) views.add(brewing(pill, grade));
        for (CauldronType type : CauldronType.values()) views.add(forging(type));
        for (Treasure treasure : Treasure.values()) views.add(refining(treasure));
        for (Talisman talisman : Talisman.values()) {
            views.add(drawing(talisman));
            views.add(using(talisman));
        }
        for (Combo combo : Combo.values()) views.add(combining(combo));
        for (BeastKind kind : BeastKind.values()) {
            views.add(drops(kind));
            views.add(taming(kind));
        }
        for (int grade = 1; grade <= BeastGrade.MAX; grade++) views.add(core(grade));
        for (Element element : Element.values()) views.add(inlay(element));
        for (int grade = 1; grade <= BeastGrade.MAX; grade++) {
            views.add(king(grade));
            views.add(chests(grade));
        }
        for (Plant plant : Plant.WILD) views.add(seeds(plant));
        views.add(crossing());
        for (SpiritStone stone : SpiritStone.values()) if (Feeding.worth(stone) > 0) views.add(food(List.of(new ItemStack(ArrayContent.STONES.get(stone))), Component.translatable("cultivation.lookup.food.stone", Feeding.worth(stone) / 1200)));
        views.add(food(cores(), Component.translatable("cultivation.lookup.food.core")));
        return views;
    }

    private static RecipeView brewing(Pill pill, int grade) {
        var herbs = new ArrayList<ItemStack>();
        for (Herb herb : Herb.values()) if (herb.limit >= grade) herbs.add(new ItemStack(AlchemyContent.HERBS.get(herb)));
        for (Element element : Element.values()) for (int core = 1; core <= BeastGrade.MAX; core++) {
            var catalyst = Catalyst.core(element, core);
            if (catalyst.limit() >= grade) herbs.add(catalyst.stack());
        }
        var ding = new RecipeView.Slot(24, 10, List.of(new ItemStack(AlchemyContent.DING)),
            List.of(Component.translatable("cultivation.lookup.elements"), AlchemyScreen.list(pill.cost(grade))));
        var cauldrons = new ArrayList<ItemStack>();
        for (CauldronType type : CauldronType.values()) if (type.grade >= grade) cauldrons.add(new ItemStack(AlchemyContent.CAULDRONS.get(type)));
        return new RecipeView("cultivation:brewing", Component.translatable("cultivation.lookup.brewing"), new ItemStack(AlchemyContent.CAULDRONS.get(CauldronType.COPPER)),
            List.of(new RecipeView.Slot(4, 10, herbs, List.of(Component.translatable("cultivation.lookup.core_spares").withStyle(ChatFormatting.GRAY))), ding, new RecipeView.Slot(44, 10, cauldrons, List.of(Component.translatable("cultivation.lookup.cauldron").withStyle(ChatFormatting.GRAY)))),
            List.of(new RecipeView.Slot(92, 10, List.of(PillItem.stack(pill, grade, 1)))), RecipeView.Decoration.NONE, null,
            (g, font, x, y) -> {
                g.text(font, "→", x + 72, y + 14, 0xFF606060, false);
                recipe(g, font, x, y, pill);
            });
    }

    /** The proportions of the recipe; the exact amounts are in the ding's tooltip. */
    private static void recipe(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int x, int y, Pill pill) {
        int at = x + 4, line = y + 34;
        for (Element element : Element.values()) {
            long part = pill.recipe.get(element);
            if (part == 0) continue;
            var text = Component.translatable("cultivation.alchemy.amount", Component.translatable(element.translationKey()), part);
            // Five of them do not fit into one line in English.
            if (at + font.width(text) > x + 130) {
                at = x + 4;
                line += 10;
            }
            g.text(font, text, at, line, 0xFF404040, false);
            at += font.width(text) + 4;
        }
    }

    /** A beast stands for itself as its spawn egg. */
    private static RecipeView drops(BeastKind kind) {
        var cores = new ArrayList<ItemStack>();
        for (int grade = 1; grade <= BeastGrade.MAX; grade++) cores.add(InnerCoreItem.stack(kind.element, grade, 1));
        return new RecipeView("cultivation:beasts", Component.translatable("cultivation.lookup.beasts"), new ItemStack(BeastContent.EGGS.get(BeastKind.FLAME_FOX)),
            List.of(new RecipeView.Slot(24, 10, List.of(new ItemStack(BeastContent.EGGS.get(kind))), List.of(Component.translatable("cultivation.lookup.beasts.where").withStyle(ChatFormatting.GRAY)))),
            List.of(new RecipeView.Slot(92, 10, cores)), RecipeView.Decoration.NONE, Component.translatable("cultivation.lookup.beasts.always"),
            (g, font, x, y) -> g.text(font, "→", x + 62, y + 14, 0xFF606060, false));
    }

    /** What the ring is for, and what each kind is good at with someone on its back. The ring itself is an ordinary recipe. */
    private static RecipeView taming(BeastKind kind) {
        return new RecipeView("cultivation:taming", Component.translatable("cultivation.lookup.taming"), new ItemStack(PetContent.RING),
            List.of(new RecipeView.Slot(4, 4, List.of(new ItemStack(PetContent.RING))), new RecipeView.Slot(38, 4, List.of(new ItemStack(BeastContent.EGGS.get(kind))))), List.of(), RecipeView.Decoration.NONE, null, (g, font, x, y) -> {
                g.text(font, "+", x + 27, y + 8, 0xFF606060, false);
                g.text(font, Component.translatable("cultivation.lookup.taming.weak", Math.round(Pets.WEAK * 100)), x + 62, y + 8, 0xFF404040, false);
                int line = y + 23;
                for (var part : font.split(Component.translatable("cultivation.pet.ride", Component.translatable("cultivation.pet.ride." + kind.key())), 128)) {
                    if (line < y + 52) g.text(font, part, x + 4, line, 0xFF404040, false);
                    line += 9;
                }
            });
    }

    /** What a core of one grade is good for; the details per path are in its tooltip. */
    private static RecipeView core(int grade) {
        var cores = new ArrayList<ItemStack>();
        for (Element element : Element.values()) cores.add(InnerCoreItem.stack(element, grade, 1));
        return new RecipeView("cultivation:core", Component.translatable("cultivation.lookup.core"), InnerCoreItem.stack(Element.FIRE, 3, 1),
            List.of(new RecipeView.Slot(4, 18, cores, List.of(Component.translatable("cultivation.lookup.core.feed_same").withStyle(ChatFormatting.GRAY)))), List.of(), RecipeView.Decoration.NONE, null, (g, font, x, y) -> {
                g.text(font, Component.translatable("cultivation.lookup.core.swallow", CoreEffects.cultivation(grade)), x + 28, y + 1, 0xFF404040, false);
                g.text(font, Component.translatable("cultivation.lookup.core.brew", Grade.name(Catalyst.core(Element.FIRE, grade).limit())), x + 28, y + 12, 0xFF404040, false);
                g.text(font, Component.translatable("cultivation.lookup.core.dissolve", CoreEffects.elements(grade)), x + 28, y + 23, 0xFF404040, false);
                g.text(font, Component.translatable("cultivation.lookup.core.inlay"), x + 28, y + 34, 0xFF404040, false);
                g.text(font, Component.translatable("cultivation.lookup.core.feed", PetLevel.core(grade, false)), x + 28, y + 45, 0xFF404040, false);
            });
    }

    /** What a core of one element does in a treasure, from the first grade to the fifth. */
    private static RecipeView inlay(Element element) {
        var cores = new ArrayList<ItemStack>();
        var treasures = new ArrayList<ItemStack>();
        var amounts = new ArrayList<String>();
        for (int grade = 1; grade <= BeastGrade.MAX; grade++) {
            cores.add(InnerCoreItem.stack(element, grade, 1));
            amounts.add(new Inlay(element, grade).amount());
        }
        for (Treasure treasure : Treasure.values()) if (treasure.inlayable()) treasures.add(TreasureItem.stack(treasure, 1));
        return new RecipeView("cultivation:core", Component.translatable("cultivation.lookup.core"), InnerCoreItem.stack(Element.FIRE, 3, 1),
            List.of(new RecipeView.Slot(4, 6, cores), new RecipeView.Slot(38, 6, treasures)), List.of(), RecipeView.Decoration.NONE, null, (g, font, x, y) -> {
                g.text(font, "+", x + 27, y + 10, 0xFF606060, false);
                g.text(font, Component.translatable("cultivation.lookup.inlay." + element.getSerializedName()), x + 4, y + 28, 0xFF404040, false);
                g.text(font, String.join(" / ", amounts), x + 4, y + 40, 0xFF404040, false);
            });
    }

    /** What everybody who fought the king of a secret realm receives. */
    private static RecipeView king(int grade) {
        var cores = new ArrayList<ItemStack>();
        for (Element element : Element.values()) cores.add(InnerCoreItem.stack(element, grade, RealmLoot.CORES));
        var treasures = new ArrayList<ItemStack>();
        for (Treasure treasure : Treasure.values()) treasures.add(TreasureItem.stack(treasure, grade));
        var cauldrons = new ArrayList<ItemStack>();
        for (CauldronType type : RealmLoot.cauldrons(grade)) cauldrons.add(new ItemStack(AlchemyContent.CAULDRONS.get(type)));
        return new RecipeView("cultivation:beast_king", Component.translatable("cultivation.lookup.king"), new ItemStack(SecretContent.CORE_ITEM),
            List.of(new RecipeView.Slot(4, 10, List.of(new ItemStack(SecretContent.CORE_ITEM)), List.of(Component.translatable("cultivation.lookup.king.where", BeastGrade.name(grade)).withStyle(ChatFormatting.GRAY)))),
            List.of(new RecipeView.Slot(44, 10, cores), new RecipeView.Slot(64, 10, List.of(RealmLoot.crown(grade))),
                new RecipeView.Slot(84, 10, treasures, chance(RealmLoot.TREASURE)), new RecipeView.Slot(104, 10, cauldrons, chance(RealmLoot.CAULDRON))),
            RecipeView.Decoration.NONE, Component.translatable("cultivation.lookup.king.each", BeastGrade.name(grade)), (g, font, x, y) -> g.text(font, "→", x + 28, y + 14, 0xFF606060, false));
    }

    /** Where to look for a seed: every place is a picture whose tooltip says the rest. */
    private static RecipeView seeds(Plant plant) {
        var places = new ArrayList<RecipeView.Slot>();
        switch (plant) {
            case TEA_TREE -> {
                place(places, new ItemStack(AlchemyContent.HERBS.get(Herb.SPIRIT_GRASS)), Component.translatable("cultivation.lookup.seeds.garden_wood"));
                place(places, new ItemStack(AlchemyContent.HERBS.get(Herb.BLOOD_GINSENG)), Component.translatable("cultivation.lookup.seeds.garden", SeedSources.GARDEN));
            }
            case SWORD_BAMBOO -> place(places, new ItemStack(Items.IRON_SWORD), Component.translatable("cultivation.lookup.seeds.gallery"));
            case MOON_LOTUS -> place(places, new ItemStack(Items.FISHING_ROD), Component.translatable("cultivation.lookup.seeds.fishing", SeedSources.FISHING));
            case EMBER_MAPLE -> place(places, new ItemStack(Items.NETHER_BRICKS), Component.translatable("cultivation.lookup.seeds.fortress", SeedSources.FORTRESS));
            case GINSENG_TREE -> place(places, new ItemStack(Items.GOLDEN_HELMET), Component.translatable("cultivation.lookup.seeds.palace"));
        }
        for (BeastKind kind : BeastKind.values()) if (SeedSources.carried(kind) == plant) {
            var chances = new ArrayList<String>();
            for (int grade = 1; grade <= BeastGrade.MAX; grade++) chances.add(String.valueOf(SeedSources.beastChance(grade)));
            place(places, new ItemStack(BeastContent.EGGS.get(kind)), Component.translatable("cultivation.lookup.seeds.beast", String.join("/", chances)));
        }
        place(places, new ItemStack(GardenContent.PARTS.get(plant).log()), Component.translatable("cultivation.lookup.seeds.own", Math.round(Harvest.SEED_CHANCE * 100)));
        return new RecipeView("cultivation:seeds", Component.translatable("cultivation.lookup.seeds"), new ItemStack(GardenContent.SEEDS.get(Plant.TEA_TREE)), places,
            List.of(new RecipeView.Slot(92, 10, List.of(new ItemStack(GardenContent.SEEDS.get(plant))))), RecipeView.Decoration.NONE, null, (g, font, x, y) -> {
                g.text(font, "→", x + 76, y + 14, 0xFF606060, false);
                g.text(font, Component.translatable("cultivation.lookup.seeds.point"), x + 4, y + 36, 0xFF404040, false);
            });
    }

    private static void place(List<RecipeView.Slot> places, ItemStack stack, Component where) {
        places.add(new RecipeView.Slot(4 + 20 * places.size(), 10, List.of(stack), List.of(where.copy().withStyle(ChatFormatting.GRAY))));
    }

    /** That two plants can be crossed, and how. What comes of it is for everybody to find out. */
    private static RecipeView crossing() {
        var roots = new ArrayList<ItemStack>();
        for (Plant plant : Plant.WILD) roots.add(new ItemStack(GardenContent.SEEDS.get(plant)));
        var others = new ArrayList<>(roots);
        java.util.Collections.rotate(others, -1);
        return new RecipeView("cultivation:crossing", Component.translatable("cultivation.lookup.crossing"), new ItemStack(GardenContent.PARTS.get(Plant.TEA_TREE).glow()),
            List.of(new RecipeView.Slot(4, 4, roots), new RecipeView.Slot(38, 4, others)), List.of(), RecipeView.Decoration.NONE, null, (g, font, x, y) -> {
                g.text(font, "+", x + 27, y + 8, 0xFF606060, false);
                g.text(font, "→  ?", x + 62, y + 8, 0xFF606060, false);
                int line = y + 26;
                for (var part : font.split(Component.translatable("cultivation.lookup.crossing.how", dev.alan.cultivation.garden.Breeding.RANGE, dev.alan.cultivation.garden.Breeding.TIME / 1200), 106)) {
                    g.text(font, part, x + 4, line, 0xFF404040, false);
                    line += 10;
                }
            });
    }

    /** What makes a plant grow faster. */
    private static RecipeView food(List<ItemStack> stacks, Component worth) {
        var roots = new ArrayList<ItemStack>();
        for (Plant plant : Plant.WILD) roots.add(new ItemStack(GardenContent.SEEDS.get(plant)));
        return new RecipeView("cultivation:plant_food", Component.translatable("cultivation.lookup.food"), new ItemStack(GardenContent.SEEDS.get(Plant.TEA_TREE)),
            List.of(new RecipeView.Slot(4, 4, stacks), new RecipeView.Slot(38, 4, roots)), List.of(), RecipeView.Decoration.NONE, null, (g, font, x, y) -> {
                g.text(font, "→", x + 26, y + 8, 0xFF606060, false);
                int line = y + 28;
                for (var part : font.split(worth, 106)) {
                    g.text(font, part, x + 4, line, 0xFF404040, false);
                    line += 10;
                }
            });
    }

    private static List<Component> chance(int percent) { return List.of(Component.translatable("cultivation.lookup.chance", percent).withStyle(ChatFormatting.GRAY)); }

    /** What lies in the chests of a secret realm. */
    private static RecipeView chests(int grade) {
        var herbs = new ArrayList<ItemStack>();
        for (Herb herb : RealmLoot.herbs(grade)) herbs.add(new ItemStack(AlchemyContent.HERBS.get(herb)));
        var pills = new ArrayList<ItemStack>();
        for (Pill pill : Pill.values()) pills.add(PillItem.stack(pill, RealmLoot.alchemy(grade), 1));
        return new RecipeView("cultivation:realm_chest", Component.translatable("cultivation.lookup.realm_chest"), new ItemStack(Items.CHEST),
            List.of(new RecipeView.Slot(4, 10, List.of(new ItemStack(SecretContent.CORE_ITEM)), List.of(Component.translatable("cultivation.lookup.king.where", BeastGrade.name(grade)).withStyle(ChatFormatting.GRAY)))),
            List.of(new RecipeView.Slot(44, 10, herbs), new RecipeView.Slot(64, 10, pills), new RecipeView.Slot(84, 10, List.of(RealmLoot.stones(grade, 1))),
                new RecipeView.Slot(104, 10, List.of(new ItemStack(SecretContent.JADE_SLIP)), List.of(Component.translatable("cultivation.lookup.realm_chest.slip").withStyle(ChatFormatting.GRAY)))),
            RecipeView.Decoration.NONE, Component.translatable("cultivation.lookup.realm_chest.more", BeastGrade.name(grade)), (g, font, x, y) -> g.text(font, "→", x + 28, y + 14, 0xFF606060, false));
    }

    private static RecipeView refining(Treasure treasure) {
        var stones = new ArrayList<ItemStack>();
        var results = new ArrayList<ItemStack>();
        for (SpiritStone stone : SpiritStone.values()) {
            if (!treasure.graded && stone != SpiritStone.LOW) break;
            stones.add(new ItemStack(ArrayContent.STONES.get(stone)));
            results.add(TreasureItem.stack(treasure, stone.star()));
        }
        return new RecipeView("cultivation:refining", Component.translatable("cultivation.lookup.refining"), new ItemStack(TreasureContent.FORGE),
            List.of(new RecipeView.Slot(4, 10, treasure.mains()), new RecipeView.Slot(24, 10, List.of(new ItemStack(treasure.side, treasure.sideCount))), new RecipeView.Slot(44, 10, stones)),
            List.of(new RecipeView.Slot(92, 10, results)), RecipeView.Decoration.NONE, Component.translatable(treasure.graded ? "cultivation.lookup.refining.graded" : "cultivation.lookup.refining.plain"),
            (g, font, x, y) -> g.text(font, "→", x + 72, y + 14, 0xFF606060, false));
    }

    /** What eight sheets take, in every quality they may turn out. */
    private static RecipeView drawing(Talisman talisman) {
        var inputs = new ArrayList<>(List.of(new RecipeView.Slot(4, 10, List.of(new ItemStack(Items.PAPER, Talisman.PAPER))),
                new RecipeView.Slot(24, 10, List.of(new ItemStack(Items.CINNABAR), new ItemStack(Items.REDSTONE, Talisman.REDSTONE)), List.of(Component.translatable("cultivation.lookup.talisman.cinnabar").withStyle(ChatFormatting.GRAY)))));
        // Two of its own go one below the other.
        int y0 = talisman.materials().size() > 1 ? 1 : 10;
        for (var material : talisman.materials()) {
            inputs.add(material instanceof InnerCoreItem ? new RecipeView.Slot(44, y0, cores(), List.of(Component.translatable("cultivation.talisman.any_core").withStyle(ChatFormatting.GRAY)))
                : new RecipeView.Slot(44, y0, List.of(new ItemStack(material))));
            y0 += 18;
        }
        return new RecipeView("cultivation:talisman", Component.translatable("cultivation.lookup.talisman"), new ItemStack(TalismanContent.DESK), inputs,
            List.of(new RecipeView.Slot(92, 10, sheets(talisman, Talisman.SHEETS))), RecipeView.Decoration.NONE, Component.translatable("cultivation.lookup.talisman.drawn"),
            (g, font, x, y) -> g.text(font, "→", x + 72, y + 14, 0xFF606060, false));
    }

    /** Of every element and grade, the lowest first. */
    private static List<ItemStack> cores() {
        var all = new ArrayList<ItemStack>();
        for (int grade = 1; grade <= BeastGrade.MAX; grade++) for (Element element : Element.values()) all.add(InnerCoreItem.stack(element, grade, 1));
        return all;
    }

    /** What two of them become. Until this player has set it off, only one of the two, as on the desk. */
    private static RecipeView combining(Combo combo) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean known = player != null && player.getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY).knows(combo);
        var inputs = new ArrayList<>(List.of(new RecipeView.Slot(4, 2, sheets(combo.first, 1))));
        if (known) inputs.add(new RecipeView.Slot(34, 2, sheets(combo.second, 1)));
        return new RecipeView("cultivation:combo", Component.translatable("cultivation.lookup.combo"), new ItemStack(TalismanContent.DESK), inputs, List.of(), RecipeView.Decoration.NONE, null, (g, font, x, y) -> {
            g.text(font, "+", x + 25, y + 6, 0xFF606060, false);
            if (!known) g.text(font, "?", x + 39, y + 6, 0xFF404040, false);
            g.text(font, Component.translatable(known ? combo.translationKey() : "cultivation.combo.unknown"), x + 58, y + 6, 0xFF404040, false);
            if (!known) return;
            int line = y + 22;
            for (var part : font.split(Component.translatable(combo.translationKey() + ".effect"), 130)) {
                if (line < y + 54) g.text(font, part, x + 4, line, 0xFF404040, false);
                line += 9;
            }
        });
    }

    private static List<ItemStack> sheets(Talisman talisman, int count) {
        var all = new ArrayList<ItemStack>();
        for (int quality = 1; quality <= Tracing.MAX_QUALITY; quality++) all.add(TalismanItem.stack(talisman, quality, count));
        return all;
    }

    /** What it does, from the lowest quality to the highest, and where it sticks. */
    private static RecipeView using(Talisman talisman) {
        return new RecipeView("cultivation:talisman", Component.translatable("cultivation.lookup.talisman"), new ItemStack(TalismanContent.DESK),
            List.of(new RecipeView.Slot(4, 2, sheets(talisman, 1))), List.of(), RecipeView.Decoration.NONE, null, (g, font, x, y) -> {
                int line = y + 2;
                for (var part : font.split(TalismanItem.place(talisman), 104)) {
                    g.text(font, part, x + 26, line, 0xFF404040, false);
                    line += 9;
                }
                line = Math.max(line, y + 21);
                for (var part : font.split(TalismanItem.effect(talisman), 130)) {
                    if (line < y + 54) g.text(font, part, x + 4, line, 0xFF404040, false);
                    line += 9;
                }
            });
    }

    private static RecipeView forging(CauldronType type) {
        var inputs = new ArrayList<RecipeView.Slot>();
        int x = 4;
        for (var material : type.materials()) {
            inputs.add(new RecipeView.Slot(x, 10, List.of(new ItemStack(material.item(), material.count()))));
            x += 18;
        }
        inputs.add(new RecipeView.Slot(x, 10, List.of(new ItemStack(AlchemyContent.DING)),
            List.of(Component.translatable("cultivation.lookup.elements"), AlchemyScreen.list(type.elements()))));
        return new RecipeView("cultivation:forging", Component.translatable("cultivation.lookup.forging"), new ItemStack(AlchemyContent.DING), inputs,
            List.of(new RecipeView.Slot(92, 10, List.of(new ItemStack(AlchemyContent.CAULDRONS.get(type))))), RecipeView.Decoration.NONE,
            Component.translatable("cultivation.lookup.each", type.elements().get(Element.WOOD)),
            (g, font, px, py) -> g.text(font, "→", px + 79, py + 14, 0xFF606060, false));
    }
}
