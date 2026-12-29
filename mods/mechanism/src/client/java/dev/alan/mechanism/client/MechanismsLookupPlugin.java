package dev.alan.mechanism.client;

import dev.alan.lookup.api.LookupPlugin;
import dev.alan.lookup.api.LookupRegistry;
import dev.alan.lookup.api.RecipeView;
import dev.alan.mechanism.Body;
import dev.alan.mechanism.Craft;
import dev.alan.mechanism.Jade;
import dev.alan.mechanism.Look;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Need;
import dev.alan.mechanism.Packed;
import dev.alan.mechanism.Puppets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** How to disguise a switch, what puppets are made of and where building scrolls come from, which are no recipes. */
public final class MechanismsLookupPlugin implements LookupPlugin {
    @Override public void register(LookupRegistry registry) {
        registry.views(MechanismsLookupPlugin::disguises);
        registry.views(MechanismsLookupPlugin::parts);
        registry.views(MechanismsLookupPlugin::scrolls);
    }

    /** A building scroll is drawn, and a builder reads it. */
    private static List<RecipeView> scrolls() {
        var scroll = List.of(new ItemStack(MechanismsMod.SCROLL_ITEM));
        Component name = Component.translatable("mechanism.lookup.scroll");
        return List.of(
            new RecipeView("mechanism:scroll", name, new ItemStack(MechanismsMod.WARRANT), List.of(new RecipeView.Slot(0, 18, List.of(new ItemStack(MechanismsMod.WARRANT)))), List.of(new RecipeView.Slot(94, 18, scroll)), RecipeView.Decoration.ARROW, Component.translatable("mechanism.lookup.scroll_note")),
            new RecipeView("mechanism:scroll", name, new ItemStack(MechanismsMod.WARRANT), List.of(new RecipeView.Slot(0, 18, scroll)), List.of(new RecipeView.Slot(94, 18, List.of(Puppets.item(Packed.fresh(Look.PLAIN.with(Craft.BUILD)))))), RecipeView.Decoration.ARROW, Component.translatable("mechanism.lookup.scroll_use")));
    }

    /** What each part of a puppet is made of. */
    private static List<RecipeView> parts() {
        var views = new ArrayList<RecipeView>();
        for (Body body : Body.values()) views.add(part(body.needs(), Look.PLAIN.with(body), Puppets.name(body), Component.translatable("mechanism.body.hint", body.pack)));
        for (Craft craft : Craft.values()) views.add(part(craft.needs(), Look.PLAIN.with(craft), Puppets.name(craft), Component.translatable("mechanism.craft." + craft.id() + ".hint")));
        for (Jade jade : Jade.all()) views.add(part(jade.needs(), Look.PLAIN.with(jade), Puppets.name(jade), BenchScreen.hint(jade)));
        return views;
    }

    private static RecipeView part(List<Need> needs, Look look, Component name, Component hint) {
        var in = new ArrayList<RecipeView.Slot>();
        for (int i = 0; i < needs.size(); i++) in.add(new RecipeView.Slot(i * 18, 18, needs.get(i).shown()));
        return new RecipeView("mechanism:puppet", Component.translatable("mechanism.lookup.puppet"), new ItemStack(MechanismsMod.BENCH), in, List.of(new RecipeView.Slot(94, 18, List.of(Puppets.item(Packed.fresh(look))), List.of(name, hint))), RecipeView.Decoration.ARROW, Component.translatable("mechanism.lookup.puppet_note"));
    }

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
