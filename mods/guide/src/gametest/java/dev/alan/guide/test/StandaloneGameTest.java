package dev.alan.guide.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.guide.GuideMod;
import dev.alan.guide.client.ClientQuests;
import dev.alan.guide.client.HandbookScreen;
import dev.alan.guide.client.QuestScreen;
import dev.alan.guide.quest.ClaimReward;
import dev.alan.guide.quest.QuestBook;
import dev.alan.guide.quest.QuestProgress.State;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The guide without any of the mods its quests are about: a world loads, and the book holds the first chapter and nothing else.
 * With all of them the pack's tests take over.
 */
public final class StandaloneGameTest implements FabricClientGameTest {
    private static final List<String> QUESTS = List.of("ch1/deep", "ch1/eight_ores", "ch1/iron_pickaxe", "ch1/start");

    private ClientGameTestContext context;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        // Used to fail here: "Failed to load registries due to errors".
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            TestServerContext server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamerule spawn_mobs false");
            context.waitTicks(10);
            check(advancements(server).equals(QUESTS), "only the first chapter loads: " + advancements(server));

            server.runCommand("execute as @p run guidebook");
            context.waitTicks(5);
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof QuestScreen), "/guidebook opens the quest book");
            check(context.computeOnClient(mc -> QuestBook.get().pages().stream().map(QuestBook.Page::id).toList()).equals(List.of("start")), "only the first page is listed");
            check(context.computeOnClient(mc -> QuestBook.get().groups().isEmpty()), "the cultivation heading is gone with its pages");
            context.takeScreenshot("guide-alone-overview");

            click(screen -> screen.rowCenter("start"));
            click(screen -> screen.nodeCenter("ch1/start"));
            check(context.computeOnClient(mc -> QuestScreen.shownQuest()).equals("ch1/start"), "the page and its quests answer the mouse");
            check(state("ch1/start") == State.CLAIMABLE, "the welcome quest is done");
            click(QuestScreen::claimButton);
            check(count(server, Items.BREAD) == 8 && state("ch1/start") == State.DONE, "its reward is paid");
            context.takeScreenshot("guide-alone-page");

            // Quests that are not there: neither the packet nor "claim all" stumbles over them.
            context.runOnClient(mc -> ClientPlayNetworking.send(new ClaimReward("ch2/backpack")));
            for (Item item : new Item[] {Items.IRON_PICKAXE, Items.COAL, Items.COPPER_INGOT, Items.IRON_INGOT, Items.GOLD_INGOT, Items.REDSTONE, Items.LAPIS_LAZULI, Items.DIAMOND, Items.EMERALD})
                server.runOnServer(s -> player(s).getInventory().add(item.getDefaultInstance()));
            context.waitTicks(30);   // the location trigger only looks once a second
            for (String id : QUESTS) check(state(id) != State.OPEN && state(id) != State.LOCKED, id + " can be done");
            click(QuestScreen::claimAllButton);
            for (String id : QUESTS) check(state(id) == State.DONE, id + " is claimed");
            check(count(server, Items.LEATHER) == 5 && count(server, Items.TORCH) == 16 && count(server, Items.GOLD_INGOT) == 1, "claim all pays the first chapter and nothing else");
            context.runOnClient(mc -> QuestScreen.show("", ""));
            context.waitTicks(2);
            context.takeScreenshot("guide-alone-done");

            // The handbook keeps every chapter; the ones about missing mods only lack their icon.
            click(screen -> screen.rowCenter("start"));
            click(screen -> screen.nodeCenter("ch1/eight_ores"));
            click(QuestScreen::readButton);
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof HandbookScreen), "read more opens the handbook");
            int chapters = QuestBook.get().quests().stream().mapToInt(QuestBook.Quest::chapter).max().orElseThrow() + 1;
            for (int i = 0; i < chapters; i++) {
                int chapter = i;
                context.setScreen(() -> new HandbookScreen(null, chapter));
                context.waitTicks(2);
            }
            context.takeScreenshot("guide-alone-handbook");
            context.setScreen(() -> null);

            server.runCommand("reload");
            context.waitTicks(40);
            check(advancements(server).equals(QUESTS) && state("ch1/eight_ores") == State.DONE, "/reload changes nothing");
        }
    }

    private static List<String> advancements(TestServerContext server) {
        return server.computeOnServer(s -> s.getAdvancements().getAllAdvancements().stream().filter(h -> h.id().getNamespace().equals(GuideMod.MOD_ID)).map(h -> h.id().getPath()).sorted().toList());
    }

    /** Clicks a place the screen itself names, in GUI units. */
    private void click(Function<QuestScreen, int[]> where) {
        double[] cursor = context.computeOnClient(mc -> {
            int[] at = where.apply((QuestScreen) mc.gui.screen());
            double scale = mc.getWindow().getGuiScale();
            return new double[] {at[0] * scale, at[1] * scale};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(8);
    }

    private State state(String id) { return context.computeOnClient(mc -> ClientQuests.progress().state(QuestBook.get().quest(id))); }
    private static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }
    private static int count(TestServerContext server, Item item) { return server.computeOnServer(s -> player(s).getInventory().countItem(item)); }

    private static void check(boolean condition, String what) {
        if (!condition) throw new AssertionError("FAILED: " + what);
        System.out.println("GUIDE ALONE TEST OK: " + what);
    }
}
