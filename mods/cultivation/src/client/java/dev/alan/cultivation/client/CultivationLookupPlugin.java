package dev.alan.cultivation.client;

import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.CauldronType;
import dev.alan.cultivation.alchemy.Grade;
import dev.alan.cultivation.alchemy.Herb;
import dev.alan.cultivation.alchemy.Pill;
import dev.alan.cultivation.alchemy.PillItem;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.spell.Element;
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

/** Cards for brewing pills, forging cauldrons and refining treasures. Loaded only when the Lookup mod is installed. */
public final class CultivationLookupPlugin implements LookupPlugin {
    @Override public void register(LookupRegistry registry) { registry.views(CultivationLookupPlugin::views); }

    private static List<RecipeView> views() {
        var views = new ArrayList<RecipeView>();
        for (Pill pill : Pill.values()) for (int grade = 1; grade <= Grade.MAX; grade++) views.add(brewing(pill, grade));
        for (CauldronType type : CauldronType.values()) views.add(forging(type));
        for (Treasure treasure : Treasure.values()) views.add(refining(treasure));
        return views;
    }

    private static RecipeView brewing(Pill pill, int grade) {
        var herbs = new ArrayList<ItemStack>();
        for (Herb herb : Herb.values()) if (herb.limit >= grade) herbs.add(new ItemStack(AlchemyContent.HERBS.get(herb)));
        var ding = new RecipeView.Slot(24, 10, List.of(new ItemStack(AlchemyContent.DING)),
            List.of(Component.translatable("cultivation.lookup.elements"), AlchemyScreen.list(pill.cost(grade))));
        var cauldrons = new ArrayList<ItemStack>();
        for (CauldronType type : CauldronType.values()) if (type.grade >= grade) cauldrons.add(new ItemStack(AlchemyContent.CAULDRONS.get(type)));
        return new RecipeView("cultivation:brewing", Component.translatable("cultivation.lookup.brewing"), new ItemStack(AlchemyContent.CAULDRONS.get(CauldronType.COPPER)),
            List.of(new RecipeView.Slot(4, 10, herbs), ding, new RecipeView.Slot(44, 10, cauldrons, List.of(Component.translatable("cultivation.lookup.cauldron").withStyle(ChatFormatting.GRAY)))),
            List.of(new RecipeView.Slot(92, 10, List.of(PillItem.stack(pill, grade, 1)))), RecipeView.Decoration.NONE, null,
            (g, font, x, y) -> {
                g.text(font, "→", x + 72, y + 14, 0xFF606060, false);
                recipe(g, font, x, y, pill);
            });
    }

    /** The proportions of the recipe; the exact amounts are in the ding's tooltip. */
    private static void recipe(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int x, int y, Pill pill) {
        int at = x + 4;
        for (Element element : Element.values()) {
            long part = pill.recipe.get(element);
            if (part == 0) continue;
            var text = Component.translatable("cultivation.alchemy.amount", Component.translatable(element.translationKey()), part);
            g.text(font, text, at, y + 38, 0xFF404040, false);
            at += font.width(text) + 4;
        }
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
