package dev.alan.pack.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.guide.client.ClientQuests;
import dev.alan.guide.client.HandbookScreen;
import dev.alan.guide.client.QuestScreen;
import dev.alan.guide.quest.ClaimReward;
import dev.alan.guide.quest.QuestBook;
import dev.alan.guide.quest.QuestProgress.State;
import dev.alan.guide.quest.Quests;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The quest book screen with real mouse clicks: pages, nodes, claiming, the way to the handbook, and a picture of every page. */
public final class QuestScreenGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            TestServerContext server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamerule spawn_mobs false");
            context.waitTicks(10);
            context.runOnClient(mc -> {
                QuestScreen.show("", "");
                dev.alan.guide.GuideMod.openHandbook.run();
            });
            context.waitTicks(3);
            check(state(context, "ch1/start") == State.CLAIMABLE, "the welcome quest waits for its reward to be claimed");
            check(count(server, Items.BREAD) == 0, "nothing was paid by itself");
            context.takeScreenshot("quest-01-overview");

            // Pages and nodes answer the mouse.
            click(context, s -> s.rowCenter("start"));
            check(shown(context).equals("start"), "clicking a module opens its page");
            click(context, s -> s.nodeCenter("ch1/start"));
            check(context.computeOnClient(mc -> QuestScreen.shownQuest()).equals("ch1/start"), "clicking a node picks the quest");
            context.takeScreenshot("quest-02-claimable");
            click(context, QuestScreen::claimButton);
            context.waitTicks(3);
            check(count(server, Items.BREAD) == 8 && state(context, "ch1/start") == State.DONE, "the claim button pays 8 bread, once");
            context.takeScreenshot("quest-03-claimed");
            context.runOnClient(mc -> {
                ClientPlayNetworking.send(new ClaimReward("ch1/start"));
                ClientPlayNetworking.send(new ClaimReward("ch6/form_king"));
                ClientPlayNetworking.send(new ClaimReward("no/such_quest"));
            });
            context.waitTicks(5);
            check(count(server, Items.BREAD) == 8 && count(server, Items.DIAMOND_BLOCK) == 0, "a second claim, an unfinished quest and an unknown one pay nothing");

            // Steps of a quest with several of them.
            server.runCommand("give @p minecraft:coal");
            server.runCommand("give @p minecraft:raw_copper");
            context.waitTicks(8);
            check(context.computeOnClient(mc -> ClientQuests.progress().of(quest("ch1/eight_ores")).steps()) == 2, "two of the eight ores show as two steps");
            // (Not chapter 1: the flat test world lies below Y 0, so "Into the Deep" is done from the start.)
            check(state(context, "ch2/backpack") == State.OPEN && state(context, "ch2/first_deposit") == State.LOCKED, "the first quest is open, the one after it is not yet");

            // Out of order still counts, and finishing a stage moves the module on.
            server.runCommand("advancement grant @p only guide:ch2/first_deposit");
            context.waitTicks(8);
            check(state(context, "ch2/first_deposit") == State.CLAIMABLE, "a quest done out of order can be claimed");
            check(stage(context, "alchemy") == 0, "the first stage is still open");
            server.runCommand("advancement grant @p only guide:ch2/backpack");
            context.waitTicks(8);
            check(stage(context, "alchemy") == 1, "finishing the first stage moves on to the second");
            context.takeScreenshot("quest-04-stage-toast");

            // A quest whose predecessor is on another page leads there.
            context.runOnClient(mc -> mc.gui.setScreen(null));
            open(context, "spell", "ch7/meditation");
            context.takeScreenshot("quest-05-locked-elsewhere");
            click(context, QuestScreen::parentLine);
            check(shown(context).equals("realm") && context.computeOnClient(mc -> QuestScreen.shownQuest()).equals("ch7/first_path"), "the line about the quest before leads to it");

            // The handbook chapter of a quest, and back.
            click(context, QuestScreen::readButton);
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof HandbookScreen), "read more opens the handbook");
            context.takeScreenshot("quest-06-handbook-chapter");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof QuestScreen) && shown(context).equals("realm"), "closing it returns to the same quest");

            // Claim all, with a full inventory: what does not fit lies at the player's feet.
            for (String id : new String[] {"ch4/controller", "ch4/terminal", "ch7/first_path", "ch7/foundation", "ch7/sword_qi", "ch7/spirit_stone", "ch7/first_beast"})
                server.runCommand("advancement grant @p only guide:" + id);
            server.runOnServer(s -> {
                var inventory = player(s).getInventory();
                for (int i = 0; i < 36; i++) inventory.setItem(i, new ItemStack(Items.DIRT, 64));
            });
            context.waitTicks(8);
            int levels = server.computeOnServer(s -> player(s).totalExperience);
            click(context, QuestScreen::claimAllButton);
            context.waitTicks(1);
            check(server.computeOnServer(s -> player(s).level().getEntitiesOfClass(ItemEntity.class, player(s).getBoundingBox().inflate(4)).stream()
                .anyMatch(e -> e.getItem().is(Items.GOLDEN_APPLE))), "with a full inventory the rewards drop at the player's feet");
            context.waitTicks(8);
            check(context.computeOnClient(mc -> !ClientQuests.progress().anyClaimable()), "claim all leaves nothing waiting");
            check(server.computeOnServer(s -> player(s).totalExperience) > levels, "claim all pays experience");
            check(server.computeOnServer(s -> Quests.claimAll(player(s))) == 0, "a second claim all pays nothing");
            server.runCommand("clear @p");
            server.runCommand("kill @e[type=item]");
            context.waitTicks(3);

            // Running totals from the other mods.
            check(total(context, "ch7/sword_flight").equals("0/1000") && total(context, "ch2/scholar").equals("0/20"), "totals start at nothing");
            check(total(context, "ch3/harvest").equals("0/0"), "a quest nobody counts for has no total");
            server.runOnServer(s -> {
                var bag = new ItemStack(dev.alchemy.AlchemyMod.BACKPACK);
                bag.set(dev.alchemy.AlchemyMod.DATA, new dev.alchemy.BagData(5, java.util.stream.IntStream.range(0, 12).mapToObj(i -> "test:item_" + i).toList()));
                player(s).getInventory().add(bag);
            });
            server.runOnServer(s -> dev.alan.shapeshift.api.FormsApi.collectable().subList(0, 3).forEach(id -> dev.alan.shapeshift.api.FormsApi.unlock(player(s), id)));
            server.runCommand("execute as @p run cultivation path cultivation:sword");
            server.runCommand("execute as @p run cultivation mastery 640");
            server.runCommand("execute as @p run cultivation tempering 250");
            context.waitTicks(8);
            check(total(context, "ch2/scholar").equals("12/20"), "the backpack tells how much it has learned");
            check(total(context, "ch5/ten_forms").equals("3/10") && total(context, "ch5/thirty_forms").equals("3/30"), "unlocked forms are counted");
            check(total(context, "ch5/all_forms").equals("3/" + server.computeOnServer(s -> dev.alan.shapeshift.api.FormsApi.collectable().size())), "all forms counts to as many as there are");
            check(total(context, "ch7/sword_flight").equals("640/1000") && total(context, "ch7/full_tempering").equals("250/1000"), "sword intent and tempering are counted");
            server.runCommand("execute as @p run cultivation path cultivation:spell");
            server.runCommand("execute as @p run cultivation realm 2");
            context.waitTicks(8);
            check(total(context, "ch7/sword_flight").equals("640/1000"), "sword intent stays on another path");
            check(total(context, "ch7/five_elements").equals("0/5"), "no spell is learned yet");
            server.runCommand("advancement grant @p only guide:ch7/sword_flight");
            context.waitTicks(8);
            check(total(context, "ch7/sword_flight").equals("0/0"), "a finished quest shows no total");
            server.runCommand("advancement revoke @p only guide:ch7/sword_flight");

            // The two quests about going somewhere.
            check(state(context, "ch3/abyss") != State.CLAIMABLE && state(context, "ch7/grotto") != State.CLAIMABLE, "neither place has been visited");
            server.runCommand("execute at @p run fillbiome ~-8 ~-2 ~-8 ~8 ~8 ~8 mineworld:deep_dark");
            context.waitTicks(40);   // the location trigger only looks once a second
            check(state(context, "ch3/abyss") == State.CLAIMABLE, "walking into the deep dark is noticed");
            server.runCommand("execute as @p run cultivation grotto");
            context.waitTicks(60);
            check(state(context, "ch7/grotto") == State.CLAIMABLE, "entering the grotto is noticed");
            server.runCommand("execute as @p run cultivation grotto");
            context.waitTicks(40);
            open(context, "realm", "ch7/sword_flight");
            context.takeScreenshot("quest-07-total");

            // Pictures: every page, in both languages.
            server.runCommand("advancement grant @p only guide:ch4/cell");
            server.runCommand("advancement grant @p only guide:ch7/core_used");
            context.waitTicks(8);
            pictures(context, "en");
            language(context, "zh_tw");
            pictures(context, "zh");
            language(context, "en_us");
            context.runOnClient(mc -> QuestScreen.show("", ""));
            context.setScreen(() -> null);
        }
    }

    private static void pictures(ClientGameTestContext context, String prefix) {
        open(context, "", "");
        context.takeScreenshot("quest-" + prefix + "-overview");
        for (QuestBook.Page page : QuestBook.get().pages()) {
            open(context, page.id(), QuestBook.get().quests(page).getLast().id());
            context.takeScreenshot("quest-" + prefix + "-" + page.id());
        }
    }

    private static void language(ClientGameTestContext context, String code) {
        var reload = context.computeOnClient(mc -> {
            mc.getLanguageManager().setSelected(code);
            mc.options.languageCode = code;
            return mc.reloadResourcePacks();
        });
        context.waitFor(mc -> reload.isDone() && mc.gui.overlay() == null, 2400);
        context.waitTicks(5);
    }

    private static void open(ClientGameTestContext context, String page, String quest) {
        context.setScreen(() -> {
            QuestScreen.show(page, quest);
            return new QuestScreen();
        });
        context.runOnClient(mc -> mc.gui.toastManager().clear());   // they would cover the pictures
        context.waitTicks(3);
    }

    /** Clicks a place the screen itself names, in GUI units. */
    private static void click(ClientGameTestContext context, Function<QuestScreen, int[]> where) {
        double[] cursor = context.computeOnClient(mc -> {
            int[] at = where.apply((QuestScreen) mc.gui.screen());
            double scale = mc.getWindow().getGuiScale();
            return new double[] {at[0] * scale, at[1] * scale};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private static QuestBook.Quest quest(String id) { return QuestBook.get().quest(id); }
    private static State state(ClientGameTestContext context, String id) { return context.computeOnClient(mc -> ClientQuests.progress().state(quest(id))); }
    private static String total(ClientGameTestContext context, String id) {
        return context.computeOnClient(mc -> ClientQuests.progress().of(quest(id)).count() + "/" + ClientQuests.progress().of(quest(id)).goal());
    }
    private static int stage(ClientGameTestContext context, String page) { return context.computeOnClient(mc -> ClientQuests.progress().stage(QuestBook.get().page(page))); }
    private static String shown(ClientGameTestContext context) { return context.computeOnClient(mc -> QuestScreen.shownPage()); }
    private static ServerPlayer player(net.minecraft.server.MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }
    private static int count(TestServerContext server, Item item) { return server.computeOnServer(s -> player(s).getInventory().countItem(item)); }

    private static void check(boolean condition, String what) {
        if (!condition) throw new AssertionError("FAILED: " + what);
        System.out.println("[quest-test] ok: " + what);
    }
}
