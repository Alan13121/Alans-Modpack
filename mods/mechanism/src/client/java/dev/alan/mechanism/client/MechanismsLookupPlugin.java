package dev.alan.mechanism.client;

import dev.alan.lookup.api.LookupPlugin;
import dev.alan.lookup.api.LookupRegistry;
import dev.alan.lookup.api.RecipeView;
import dev.alan.mechanism.MechanismsMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** How to disguise a switch, which is no recipe. */
public final class MechanismsLookupPlugin implements LookupPlugin {
    @Override public void register(LookupRegistry registry) { registry.views(MechanismsLookupPlugin::disguises); }

    private static List<RecipeView> disguises() {
        var views = new ArrayList<RecipeView>();
        var looks = List.of(new ItemStack(Items.BOOKSHELF), new ItemStack(Items.STONE_BRICKS), new ItemStack(Items.OAK_PLANKS), new ItemStack(Items.GRASS_BLOCK), new ItemStack(Items.DEEPSLATE_TILES));
        for (var block : List.of(MechanismsMod.BUTTON, MechanismsMod.PLATE, MechanismsMod.LEVER)) {
            var item = List.of(new ItemStack(block));
            views.add(new RecipeView("mechanism:disguise", Component.translatable("mechanism.lookup.disguise"), new ItemStack(MechanismsMod.BUTTON),
                List.of(new RecipeView.Slot(0, 18, item), new RecipeView.Slot(18, 18, looks)), List.of(new RecipeView.Slot(94, 18, item)), RecipeView.Decoration.ARROW, Component.translatable("mechanism.lookup.disguise_note")));
        }
        return views;
    }
}
