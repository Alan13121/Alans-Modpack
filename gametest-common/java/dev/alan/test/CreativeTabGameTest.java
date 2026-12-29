package dev.alan.test;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Every mod with items has a creative tab of its own that lists all of them, and the vanilla tabs hold none.
 * Asks the registries what is installed, so the same class runs in each mod alone and in the pack with all of them.
 */
public final class CreativeTabGameTest implements FabricClientGameTest {
    /** Items left out of their tab on purpose, by id, with the reason. Everything registered today is listed. */
    private static final Map<String, String> UNLISTED = Map.of("mechanism:plan_scroll", "an empty one is of no use; they are drawn with the warrant");
    /** The creative screen's own size; the title starts 8 pixels in. */
    private static final int WIDTH = 195, HEIGHT = 136, TITLE = WIDTH - 2 * 8;

    private ClientGameTestContext context;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        String before = context.computeOnClient(mc -> mc.options.languageCode);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runCommand("gamemode creative @p");
            context.waitFor(mc -> mc.player.hasInfiniteMaterials());
            open();
            contents();
            var names = new HashMap<String, String>();
            for (String language : new String[] {"en_us", "zh_tw"}) {
                context.runOnClient(mc -> mc.gui.setScreen(null));
                language(language);
                open();
                for (String mod : mods().keySet()) {
                    String name = click(mod, language);
                    check(!name.equals(names.put(mod, name)), mod + "'s tab has a name of its own in " + language + ": " + name);
                }
            }
            context.runOnClient(mc -> mc.gui.setScreen(null));
            language(before);
        }
    }

    /** The ids of the installed mods' items, by namespace. */
    private static Map<String, List<Item>> mods() {
        var mods = new TreeMap<String, List<Item>>();
        for (Item item : BuiltInRegistries.ITEM) {
            String mod = BuiltInRegistries.ITEM.getKey(item).getNamespace();
            if (!mod.equals("minecraft")) mods.computeIfAbsent(mod, key -> new ArrayList<>()).add(item);
        }
        return mods;
    }

    private static String modOf(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace(); }

    private static CreativeModeTab tab(String mod) {
        return BuiltInRegistries.CREATIVE_MODE_TAB.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(mod, "main"));
    }

    private void contents() {
        context.runOnClient(mc -> {
            var mods = mods();
            check(!mods.isEmpty(), "there are items to look for");
            int listed = 0;
            for (var entry : BuiltInRegistries.CREATIVE_MODE_TAB.entrySet()) {
                var id = entry.getKey().identifier();
                var tab = entry.getValue();
                if (tab.getType() != CreativeModeTab.Type.CATEGORY) continue;
                var strangers = tab.getDisplayItems().stream().filter(stack -> !modOf(stack).equals(id.getNamespace())).toList();
                check(strangers.isEmpty(), "tab " + id + " holds only its own items, found " + strangers);
                if (id.getNamespace().equals("minecraft")) continue;
                check(mods.containsKey(id.getNamespace()) && id.getPath().equals("main"), "tab " + id + " is its mod's only one");
            }
            for (var mod : mods.entrySet()) {
                var tab = tab(mod.getKey());
                check(tab != null, mod.getKey() + " has a tab");
                var stacks = tab.getDisplayItems();
                for (Item item : mod.getValue()) {
                    String id = BuiltInRegistries.ITEM.getKey(item).toString(), reason = UNLISTED.get(id);
                    boolean found = stacks.stream().anyMatch(stack -> stack.is(item));
                    check(found == (reason == null), id + (reason == null ? " is in its tab" : " is not in its tab: " + reason));
                }
                check(modOf(tab.getIconItem()).equals(mod.getKey()), mod.getKey() + "'s icon is one of its items");
                listed += stacks.size();
                System.out.println("CREATIVE TAB " + mod.getKey() + " " + stacks.size() + " stacks: "
                    + stacks.stream().map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()).distinct().toList());
                for (ItemStack stack : stacks) check(CreativeModeTabs.searchTab().contains(stack), "the search tab finds " + stack);
            }
            long found = CreativeModeTabs.searchTab().getDisplayItems().stream().filter(stack -> !modOf(stack).equals("minecraft")).count();
            check(found == listed, "the search tab holds the " + listed + " stacks of the mods once each, found " + found);
        });
    }

    /** Goes to the mod's tab with the mouse, through the page buttons. @return the tab's name */
    private String click(String mod, String language) {
        int page = context.computeOnClient(mc -> screen(mc).getPage(tab(mod)));
        for (int i = 0; i < 10 && context.computeOnClient(mc -> screen(mc).getCurrentPage()) != page; i++) {
            boolean forward = context.computeOnClient(mc -> screen(mc).getCurrentPage()) < page;
            press(context.computeOnClient(mc -> {
                // Fabric's two arrows: the left one goes back, the right one goes on.
                var arrows = mc.gui.screen().children().stream().filter(child -> child.getClass().getName().contains("CreativeModeTabButton")).map(child -> (AbstractWidget) child)
                    .sorted(java.util.Comparator.comparingInt(AbstractWidget::getX)).toList();
                check(arrows.size() == 2 && arrows.stream().allMatch(arrow -> arrow.visible), "the page arrows show, found " + arrows.size());
                var arrow = arrows.get(forward ? 1 : 0);
                return new double[] {arrow.getX() + arrow.getWidth() / 2.0, arrow.getY() + arrow.getHeight() / 2.0};
            }));
        }
        check(context.computeOnClient(mc -> screen(mc).getCurrentPage()) == page, "the page arrows reach the page of " + mod);
        press(context.computeOnClient(mc -> {
            var tab = tab(mod);
            double x = (mc.getWindow().getGuiScaledWidth() - WIDTH) / 2 + 27 * tab.column() + 13;
            double top = (mc.getWindow().getGuiScaledHeight() - HEIGHT) / 2;
            double y = tab.row() == CreativeModeTab.Row.TOP ? top - 14 : top + HEIGHT + 14;
            check(x > 0 && x < mc.getWindow().getGuiScaledWidth() && y > 0 && y < mc.getWindow().getGuiScaledHeight(), mod + "'s tab is on the screen");
            return new double[] {x, y};
        }));
        String name = context.computeOnClient(mc -> {
            check(screen(mc).getSelectedTab() == tab(mod), "a click opens " + mod + "'s tab");
            var title = tab(mod).getDisplayName();
            check(mc.font.width(title) <= TITLE, "the name fits the screen: " + title.getString());
            check(!title.getString().startsWith("itemGroup."), "the name is translated: " + title.getString());
            return title.getString();
        });
        context.runOnClient(mc -> mc.gui.toastManager().clear());
        context.takeScreenshot("creative-tab-" + mod + "-" + language);
        return name;
    }

    private static FabricCreativeModeInventoryScreen screen(net.minecraft.client.Minecraft mc) { return (FabricCreativeModeInventoryScreen) mc.gui.screen(); }

    private void press(double[] at) {
        double scale = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
        context.getInput().setCursorPos(at[0] * scale, at[1] * scale);
        context.waitTicks(1);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    private void open() {
        context.getInput().pressKey(options -> options.keyInventory);
        context.waitForScreen(CreativeModeInventoryScreen.class);
        context.waitTicks(2);
    }

    private void language(String code) {
        var reload = context.computeOnClient(mc -> {
            mc.getLanguageManager().setSelected(code);
            mc.options.languageCode = code;
            return mc.reloadResourcePacks();
        });
        context.waitFor(mc -> reload.isDone() && mc.gui.overlay() == null, 2400);
        context.waitTicks(5);
    }

    private static void check(boolean condition, String what) {
        if (!condition) throw new AssertionError("FAILED: " + what);
        System.out.println("CREATIVE TAB TEST OK: " + what);
    }
}
