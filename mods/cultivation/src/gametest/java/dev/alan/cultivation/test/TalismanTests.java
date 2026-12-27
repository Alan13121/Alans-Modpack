package dev.alan.cultivation.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.client.TalismanScreen;
import dev.alan.cultivation.talisman.Stroke;
import dev.alan.cultivation.talisman.Talisman;
import dev.alan.cultivation.talisman.TalismanBook;
import dev.alan.cultivation.talisman.TalismanContent;
import dev.alan.cultivation.talisman.TalismanMenu;
import dev.alan.cultivation.treasure.TreasureItem;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Talismans: tracing them at the desk with the real mouse, what that takes and what comes of it. */
final class TalismanTests {
    private final ClientGameTestContext context;
    private final List<String> failures;
    private TestServerContext server;

    TalismanTests(ClientGameTestContext context, List<String> failures) {
        this.context = context;
        this.failures = failures;
    }

    private void check(boolean ok, String what) {
        if (!ok) failures.add(what);
        System.out.println((ok ? "[cultivation] ok: " : "[cultivation] FAILED: ") + what);
    }

    private static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }
    private void commands(String... commands) { for (String command : commands) server.runCommand(command); }

    /** @param part null for everything, talisman_desk for how the desk works, talisman_draw for every kind and quality */
    void run(String part) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            commands("gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear", "gamemode survival @p", "setworldspawn 0 120 0",
                "fill -8 119 -8 8 119 8 minecraft:grass_block", "setblock 0 120 -2 cultivation:talisman_desk");
            if (!"talisman_draw".equals(part)) {
                supplies();
                drawing();
                making();
                forged();
                costly();
                combinations();
                chinese();
            }
            if ("talisman_desk".equals(part)) return;
            everyKind();
            qualities();
        }
    }

    // --- the desk

    private void open(String... items) {
        commands("clear @p");
        for (String item : items) commands("give @p minecraft:" + item);
        commands("tp @p 0.5 120 0.5 180 40");
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof TalismanScreen), "using the desk opens it");
    }

    private void close() {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
    }

    /** Moves the mouse to this place of the window, in its own units. */
    private void move(double x, double y) {
        double[] at = context.computeOnClient(mc -> new double[] {((mc.gui.screen().width - TalismanScreen.WIDTH) / 2 + x) * mc.getWindow().getGuiScale(), ((mc.gui.screen().height - TalismanScreen.HEIGHT) / 2 + y) * mc.getWindow().getGuiScale()});
        context.getInput().setCursorPos(at[0], at[1]);
    }

    private void choose(Talisman talisman) {
        move(20, TalismanScreen.PAPER_Y + talisman.ordinal() * TalismanScreen.ROW + 7);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        check(context.computeOnClient(mc -> TalismanScreen.selected()) == talisman, "a click picks " + talisman.key);
    }

    /** One stroke with the button held, swaying to both sides by this much. */
    private void stroke(Stroke stroke, double sway) {
        int steps = Math.max(8, (int) (stroke.length() / 5));
        for (int i = 0; i <= steps; i++) {
            var p = stroke.at(i / (double) steps);
            move(TalismanScreen.PAPER_X + p.x() + sway * Math.sin(i * 1.7), TalismanScreen.PAPER_Y + p.y() + sway * Math.cos(i * 1.3));
            context.waitTick();
            if (i > 0) continue;
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTick();
        }
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    private void draw(Talisman talisman, double sway) { for (Stroke stroke : talisman.strokes) stroke(stroke, sway); }

    private void click(int sheets) { press(Component.translatable("cultivation.talisman.make", sheets)); }

    private void press(Component text) {
        double[] at = context.computeOnClient(mc -> {
            for (var child : mc.gui.screen().children()) if (child instanceof Button button && button.getMessage().getString().equals(text.getString()))
                return new double[] {(button.getX() + button.getWidth() / 2.0) * mc.getWindow().getGuiScale(), (button.getY() + button.getHeight() / 2.0) * mc.getWindow().getGuiScale()};
            throw new AssertionError("no button " + text.getString());
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
    }

    private int strokes() { return context.computeOnClient(mc -> ((TalismanScreen) mc.gui.screen()).strokes()); }
    private int judged() { return context.computeOnClient(mc -> ((TalismanScreen) mc.gui.screen()).result() == null ? 0 : ((TalismanScreen) mc.gui.screen()).result().quality()); }
    private int best(Talisman talisman) { return server.computeOnServer(s -> player(s).getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY).quality(talisman)); }

    /** How many sheets of this quality are carried. */
    private int sheets(Talisman talisman, int quality) {
        return server.computeOnServer(s -> {
            int sum = 0;
            for (var stack : player(s).getInventory()) if (stack.is(TalismanContent.ITEMS.get(talisman)) && TreasureItem.quality(stack) == quality) sum += stack.getCount();
            return sum;
        });
    }

    private int count(String item) {
        return server.computeOnServer(s -> {
            int sum = 0;
            for (var stack : player(s).getInventory()) if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals(item)) sum += stack.getCount();
            return sum;
        });
    }

    /** What the client believes, which has no slots on this screen to learn it from. */
    private boolean clientKnows(String item) {
        int there = context.computeOnClient(mc -> {
            int sum = 0;
            for (var stack : mc.player.getInventory()) if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals(item)) sum += stack.getCount();
            return sum;
        });
        return there == count(item);
    }

    private void supplies() {
        open("paper 7", "cinnabar", "string");
        choose(Talisman.BINDING);
        stroke(Talisman.BINDING.strokes.getFirst(), 0);
        check(strokes() == 0, "nothing can be drawn with too little paper");
        context.takeScreenshot("cultivation-talisman-lacking");
        close();
    }

    private void drawing() {
        open("paper 24", "cinnabar 2", "string 2", "gunpowder 2");
        choose(Talisman.BINDING);
        context.takeScreenshot("cultivation-talisman-desk");
        stroke(Talisman.BINDING.strokes.getFirst(), 0);
        check(strokes() == 1, "letting go ends a stroke");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        check(strokes() == 1, "a mere click is no stroke");
        press(Component.translatable("cultivation.talisman.restart"));
        check(strokes() == 0 && count("paper") == 24, "starting over is free");
        draw(Talisman.BINDING, 0);
        context.waitTicks(3);
        check(judged() == 5 && best(Talisman.BINDING) == 5, "following the lines gives the best quality (" + judged() + ")");
        check(sheets(Talisman.BINDING, 5) == 8 && count("paper") == 16 && count("cinnabar") == 1 && count("string") == 1, "and eight sheets for eight paper, one cinnabar and one string");
        check(clientKnows("paper") && clientKnows("cinnabar") && clientKnows("string") && clientKnows("binding_talisman"), "the client knows what is left");
        context.takeScreenshot("cultivation-talisman-binding");
        choose(Talisman.SWIFT);
        context.takeScreenshot("cultivation-talisman-swift-guide");
        choose(Talisman.FLAME);
        context.takeScreenshot("cultivation-talisman-flame-guide");
        stroke(Talisman.FLAME.strokes.get(0), 0);
        stroke(Talisman.FLAME.strokes.get(1), 0);
        context.takeScreenshot("cultivation-talisman-halfway");
        press(Component.translatable("cultivation.talisman.restart"));
        draw(Talisman.FLAME, 9);
        context.waitTicks(3);
        int poor = judged();
        check(poor >= 1 && poor <= 3 && sheets(Talisman.FLAME, poor) == 8 && best(Talisman.FLAME) == poor, "a shaky hand still makes talismans, only poorer ones (" + poor + ")");
        context.takeScreenshot("cultivation-talisman-shaky");
        close();
        open("paper 16", "cinnabar 2", "gunpowder 2");
        draw(Talisman.FLAME, 0);
        context.waitTicks(3);
        check(best(Talisman.FLAME) == 5 && sheets(Talisman.FLAME, 5) == 8, "drawing again raises the quality");
        press(Component.translatable("cultivation.talisman.again"));
        draw(Talisman.FLAME, 9);
        context.waitTicks(3);
        check(judged() < 5 && best(Talisman.FLAME) == 5 && sheets(Talisman.FLAME, 5) == 16, "and a worse one later does not lower it");
        close();
        open("paper 8", "redstone 4", "sugar");
        choose(Talisman.SWIFT);
        draw(Talisman.SWIFT, 1.5);
        context.waitTicks(3);
        check(judged() >= 4 && count("redstone") == 0, "a nearly steady hand is rewarded, and four redstone do for cinnabar (" + judged() + ")");
        context.takeScreenshot("cultivation-talisman-swift");
        close();
    }

    private void making() {
        open("paper 64", "paper 16", "cinnabar 3", "redstone 23", "string 20");
        choose(Talisman.BINDING);
        click(8);
        check(sheets(Talisman.BINDING, 5) == 8 && count("paper") == 72 && count("cinnabar") == 2, "once drawn, a button makes eight more");
        click(56);
        check(sheets(Talisman.BINDING, 5) == 64 && count("paper") == 16 && count("cinnabar") == 0 && count("redstone") == 3 && count("string") == 12, "the other as many as the supplies allow, with redstone for what cinnabar is missing");
        check(clientKnows("paper") && clientKnows("redstone") && clientKnows("binding_talisman"), "the client knows after that as well");
        close();
    }

    /** Thunder takes two things besides paper, quelling any inner core. */
    private void costly() {
        open("paper 64", "cinnabar 8", "lightning_rod 3");
        server.runOnServer(s -> player(s).setAttached(TalismanContent.BOOK, new TalismanBook(java.util.Map.of(Talisman.THUNDER, 3, Talisman.QUELL, 2))));
        choose(Talisman.THUNDER);
        context.takeScreenshot("cultivation-talisman-thunder-lacking");
        check(!server.computeOnServer(s -> player(s).containerMenu.clickMenuButton(player(s), TalismanMenu.make(Talisman.THUNDER, 1))), "a lightning rod alone is not enough for thunder");
        commands("give @p cultivation:mid_grade_spirit_stone 2");
        context.waitTicks(4);
        context.takeScreenshot("cultivation-talisman-thunder");
        click(16);
        check(sheets(Talisman.THUNDER, 3) == 16 && count("lightning_rod") == 1 && count("mid_grade_spirit_stone") == 0 && count("paper") == 48, "with two spirit stones it makes sixteen and takes one of both for eight (" + count("lightning_rod") + ", " + count("mid_grade_spirit_stone") + ")");
        server.runOnServer(s -> {
            player(s).getInventory().add(dev.alan.cultivation.beast.InnerCoreItem.stack(dev.alan.cultivation.spell.Element.FIRE, 4, 1));
            player(s).getInventory().add(dev.alan.cultivation.beast.InnerCoreItem.stack(dev.alan.cultivation.spell.Element.WATER, 1, 2));
            player(s).getInventory().add(dev.alan.cultivation.beast.InnerCoreItem.stack(dev.alan.cultivation.spell.Element.WOOD, 2, 2));
        });
        context.waitTicks(4);
        choose(Talisman.QUELL);
        context.takeScreenshot("cultivation-talisman-quell");
        for (int i = 0; i < 3; i++) click(8);
        check(sheets(Talisman.QUELL, 2) == 24 && cores(1) == 0 && cores(2) == 1 && cores(4) == 1, "the lowest cores go first (" + cores(1) + ", " + cores(2) + ", " + cores(4) + ")");
        close();
    }

    private int cores(int grade) {
        return server.computeOnServer(s -> {
            int sum = 0;
            for (var stack : player(s).getInventory()) if (stack.getItem() instanceof dev.alan.cultivation.beast.InnerCoreItem && dev.alan.cultivation.beast.InnerCoreItem.grade(stack) == grade) sum += stack.getCount();
            return sum;
        });
    }

    /** The other page: a riddle until it was set off. */
    private void combinations() {
        open("paper 64", "cinnabar 8", "string 8");
        choose(Talisman.BINDING);
        server.runOnServer(s -> player(s).setAttached(TalismanContent.BOOK, new TalismanBook(java.util.Map.of(Talisman.FLAME, 5), java.util.Set.of(dev.alan.cultivation.talisman.Combo.IMPLOSION, dev.alan.cultivation.talisman.Combo.STRAW_MAN, dev.alan.cultivation.talisman.Combo.FLYING_STONE))));
        context.waitTicks(4);
        press(Component.translatable("cultivation.talisman.page.combos"));
        check(context.computeOnClient(mc -> ((TalismanScreen) mc.gui.screen()).combos()), "a button opens the page of combinations");
        context.takeScreenshot("cultivation-talisman-combos");
        stroke(Talisman.BINDING.strokes.getFirst(), 0);
        check(strokes() == 0, "nothing can be drawn there");
        press(Component.translatable("cultivation.talisman.page.draw"));
        stroke(Talisman.BINDING.strokes.getFirst(), 0);
        check(strokes() == 1 && context.computeOnClient(mc -> !((TalismanScreen) mc.gui.screen()).combos()), "and it leads back to the paper");
        close();
    }

    /** Buttons no honest screen would send. */
    private void forged() {
        open("paper 64", "cinnabar 64", "string 64", "sugar 64");
        server.runOnServer(s -> player(s).setAttached(TalismanContent.BOOK, TalismanBook.EMPTY));
        for (int id : new int[] {-1, 0, 6, 9, TalismanMenu.drawn(Talisman.BINDING, 0), TalismanMenu.drawn(Talisman.SWIFT, 6), Talisman.values().length * 10 + 1, 999, TalismanMenu.make(Talisman.BINDING, 1), TalismanMenu.make(Talisman.BINDING, 0), 1000 + Talisman.values().length * 10 + 1, Integer.MAX_VALUE, Integer.MIN_VALUE})
            check(!server.computeOnServer(s -> player(s).containerMenu.clickMenuButton(player(s), id)), "the server refuses button " + id);
        check(count("paper") == 64 && server.computeOnServer(s -> player(s).getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY).best().isEmpty()), "and nothing came of them");
        check(server.computeOnServer(s -> player(s).containerMenu.clickMenuButton(player(s), TalismanMenu.drawn(Talisman.BINDING, 2))), "an honest one works");
        check(!server.computeOnServer(s -> player(s).containerMenu.clickMenuButton(player(s), TalismanMenu.make(Talisman.BINDING, 9))), "but not more than a stack at once");
        commands("clear @p minecraft:paper");
        check(!server.computeOnServer(s -> player(s).containerMenu.clickMenuButton(player(s), TalismanMenu.drawn(Talisman.BINDING, 5))) && best(Talisman.BINDING) == 2, "a drawing without paper is not remembered");
        close();
    }

    /** Whatever its strokes are like, a steady hand can do all of them. */
    private void everyKind() {
        server.runOnServer(s -> player(s).setAttached(TalismanContent.BOOK, TalismanBook.EMPTY));
        for (Talisman talisman : Talisman.values()) {
            open("paper 8", "cinnabar");
            server.runOnServer(s -> { for (var material : talisman.materials()) player(s).getInventory().add(new net.minecraft.world.item.ItemStack(material)); });
            context.waitTicks(3);
            choose(talisman);
            draw(talisman, 0);
            context.waitTicks(3);
            check(judged() == 5 && sheets(talisman, 5) == 8 && server.computeOnServer(s -> talisman.materials().stream().allMatch(m -> TalismanMenu.count(player(s), m) == 0)), "drawing " + talisman.key + " (" + judged() + ")");
            context.takeScreenshot("cultivation-talisman-kind-" + talisman.key);
            close();
        }
    }

    /** One picture of each quality, by a hand that shakes more and more. */
    private void qualities() {
        var seen = new java.util.TreeSet<Integer>();
        for (double sway : new double[] {0, 2.1, 2.7, 4.5, 9, 2.4, 3.5, 5, 6, 14}) {
            if (seen.size() == 5) break;
            open("paper 8", "cinnabar", "string");
            choose(Talisman.BINDING);
            draw(Talisman.BINDING, sway);
            context.waitTicks(3);
            if (seen.add(judged())) context.takeScreenshot("cultivation-talisman-quality-" + judged());
            close();
        }
        check(seen.equals(java.util.Set.of(1, 2, 3, 4, 5)), "every quality can come of a drawing " + seen);
    }

    /** The block itself and the screen in the other language, to look at. */
    private void chinese() {
        commands("clear @p", "tp @p 1.6 120 0.2 150 30");
        context.waitTicks(10);
        context.takeScreenshot("cultivation-talisman-block");
        String before = context.computeOnClient(mc -> mc.getLanguageManager().getSelected());
        language("zh_tw");
        open("paper 64", "cinnabar 8", "string 8");
        draw(Talisman.BINDING, 3);
        context.waitTicks(3);
        context.takeScreenshot("cultivation-talisman-chinese-done");
        press(Component.translatable("cultivation.talisman.again"));
        context.takeScreenshot("cultivation-talisman-chinese");
        press(Component.translatable("cultivation.talisman.page.combos"));
        context.takeScreenshot("cultivation-talisman-chinese-combos");
        server.runOnServer(s -> player(s).setAttached(TalismanContent.BOOK, new TalismanBook(java.util.Map.of(Talisman.BINDING, 3), java.util.Set.of(dev.alan.cultivation.talisman.Combo.values()))));
        context.waitTicks(4);
        context.takeScreenshot("cultivation-talisman-chinese-combos-all");
        close();
        language(before);
    }

    private void language(String code) {
        var reload = context.computeOnClient(mc -> {
            mc.getLanguageManager().setSelected(code);
            return mc.reloadResourcePacks();
        });
        context.waitFor(mc -> reload.isDone() && mc.gui.overlay() == null, 1200);
    }
}
