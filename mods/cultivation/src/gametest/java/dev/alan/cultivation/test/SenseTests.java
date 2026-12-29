package dev.alan.cultivation.test;

import dev.alan.cultivation.client.CultivationClient;
import dev.alan.cultivation.client.SenseConfig;
import dev.alan.cultivation.client.SenseScreen;
import dev.alan.cultivation.client.SpiritSense;
import dev.alan.cultivation.sense.Foe;
import dev.alan.cultivation.sense.SenseKind;
import dev.alan.cultivation.sense.Senses;
import java.util.List;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.input.KeyEvent;

/** The spirit sense without the map: CULTIVATION_PART=sense and =sense_use. */
final class SenseTests {
    private final ClientGameTestContext context;
    private final List<String> failures;
    private TestServerContext server;

    SenseTests(ClientGameTestContext context, List<String> failures) {
        this.context = context;
        this.failures = failures;
    }

    private void check(boolean ok, String what) {
        if (!ok) failures.add(what);
        System.out.println((ok ? "[cultivation] ok: " : "[cultivation] FAILED: ") + what);
    }

    /** What is found, and what it says. */
    void found() { run(() -> { wave(); kinds(); foes(); }); }
    /** How far it reaches, and when it works. */
    void use() { run(() -> { ranges(); held(); together(); refused(); }); }

    private void run(Runnable what) {
        int view = context.computeOnClient(mc -> mc.options.renderDistance().get());
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(mc -> {
                mc.options.renderDistance().set(14);
                // Or the server never hears of it, and sends no more than before.
                mc.options.broadcastOptions();
            });
            commands("gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear", "gamemode creative @p", "gamerule mob_drops false", "tp @p 0.5 -60 0.5 -90 0");
            context.waitTicks(100);
            // Chunks come a few at a time, and nobody is told of monsters in those that are not there yet.
            context.waitFor(mc -> mc.level.getChunkSource().getLoadedChunksCount() > 600, 2400);
            what.run();
        } finally {
            context.runOnClient(mc -> mc.options.renderDistance().set(view));
        }
    }

    /** East of the player, behind a wall: what is close lights up first, and everything goes dark again. */
    private void wave() {
        commands("cultivation path cultivation:sword", "cultivation realm 0", "fill 3 -60 -6 3 -50 6 stone",
            "summon husk 8 -60 0 {NoAI:1b,Tags:[\"a\"]}", "summon cow 14 -60 0 {NoAI:1b,Tags:[\"b\"]}", "summon husk 22 -60 0 {NoAI:1b,Tags:[\"c\"],active_effects:[{id:\"minecraft:invisibility\",duration:-1,show_particles:0b}]}",
            "summon item 12 -60 3 {Item:{id:\"minecraft:diamond\"},Age:-32768,PickupDelay:32767}", "summon armor_stand 9 -60 3", "summon husk 45 -60 0 {NoAI:1b,Tags:[\"d\"]}",
            "setblock 10 -60 -3 chest", "setblock 20 -60 -3 barrel", "setblock 28 -60 0 trapped_chest", "setblock 40 -60 0 chest", "setblock 12 -60 -5 stone");
        context.waitTicks(20);
        check(lit().isEmpty() && blocks() == 0, "nothing is lit before the key is pressed");
        context.getInput().pressKey(CultivationClient.SENSE);
        int close = 0, far = 0, first = 0, last = 0;
        for (int tick = 1; tick <= 60; tick++) {
            context.waitTick();
            if (close == 0 && kind("a") != null) close = tick;
            if (far == 0 && kind("c") != null) far = tick;
            if (first == 0 && blocks() > 0) first = tick;
            if (last == 0 && blocks() == 3) last = tick;
            if (tick == 12) context.takeScreenshot("cultivation-sense-wave-flat");
        }
        check(close > 0 && far >= close + 8 && first > 0 && last >= first + 10, "what is close is lit first (husks " + close + ", " + far + "; chests " + first + ", " + last + ")");
        check(kind("a") == SenseKind.ENEMY && kind("c") == SenseKind.ENEMY && kind("b") == SenseKind.CREATURE, "enemies behind the wall, also invisible ones, and other creatures " + lit());
        check(lit().getOrDefault(SenseKind.ITEM, 0) == 1 && lit().values().stream().mapToInt(i -> i).sum() == 4 && blocks() == 3, "one item, no armor stand, three chests and barrels " + lit() + " " + blocks());
        check(kind("d") == null, "nothing beyond the 32 blocks of qi condensation");
        context.takeScreenshot("cultivation-sense-lit");
        commands("setblock 20 -60 -3 air", "tp @e[tag=b] 14 -60 5");
        context.waitTicks(15);
        check(blocks() == 2 && kind("b") == SenseKind.CREATURE, "a barrel that is gone goes dark, and who moves stays lit");
        context.waitTicks(100);
        check(kind("a") != null && blocks() == 2, "still lit after nine seconds");
        context.waitTicks(80);
        check(lit().isEmpty() && blocks() == 0, "dark again after ten");
    }

    /** Ores and plants from foundation on, and only what is switched on. */
    private void kinds() {
        commands("kill @e[type=!player]", "setblock 9 -60 2 cultivation:low_grade_spirit_stone_ore", "setblock 9 -59 2 diamond_ore", "setblock 9 -58 2 iron_ore", "setblock 9 -60 5 ancient_debris",
            "execute positioned 17.5 -60 0.5 rotated -90 0 as @p run cultivation plant tea_tree 1", "cultivation realm 0");
        press();
        check(blocks(SenseKind.CHEST) > 0 && blocks(SenseKind.ORE) == 0 && blocks(SenseKind.PLANT) == 0, "qi condensation finds neither ores nor plants");
        commands("cultivation realm 1");
        press();
        check(blocks(SenseKind.ORE) == 3 && blocks(SenseKind.PLANT) == 1, "foundation finds spirit stones, diamonds and debris, no iron, and the root of a plant (" + blocks(SenseKind.ORE) + ", " + blocks(SenseKind.PLANT) + ")");
        context.takeScreenshot("cultivation-sense-ores");
        context.runOnClient(mc -> SenseConfig.toggle(SenseKind.ORE));
        check(context.computeOnClient(mc -> SenseConfig.read()) == (SenseKind.ALL & ~(1 << SenseKind.ORE.ordinal())), "what is switched off is written down");
        context.waitTicks(210);
        press();
        check(blocks(SenseKind.ORE) == 0 && blocks(SenseKind.PLANT) == 1, "and is left out");
        context.runOnClient(mc -> SenseConfig.toggle(SenseKind.ORE));
        check(context.computeOnClient(mc -> SenseConfig.read()) == SenseKind.ALL, "until it is switched on again");
        context.getInput().pressKey(CultivationClient.MENU);
        context.waitTicks(10);
        context.takeScreenshot("cultivation-sense-button");
        context.clickScreenButton("cultivation.sense.title");
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof SenseScreen), "the screen of the switches opens from the cultivation screen");
        context.takeScreenshot("cultivation-sense-screen");
        language("zh_tw");
        context.takeScreenshot("cultivation-sense-screen-zh");
        language("en_us");
        context.runOnClient(mc -> mc.gui.setScreen(null));
        context.waitTicks(200);
    }

    /** Life and target are told from nascent soul on, and never whom an enemy hunts if that one hides. */
    private void foes() {
        commands("kill @e[type=!player]", "cultivation realm 2", "summon husk 8 -60 0 {NoAI:1b,Health:7f,Tags:[\"a\"]}", "summon husk 40 -60 0 {NoAI:1b,Tags:[\"b\"]}");
        context.waitTicks(10);
        press();
        check(foe("a") == null, "a golden core does not know the life of an enemy");
        commands("cultivation realm 3");
        press();
        check(foe("a") != null && foe("a").health() == 7 && !foe("a").you() && foe("a").target().isEmpty() && foe("b") != null, "a nascent soul does, near and far (" + foe("a") + ")");
        // Nobody can be after a player in creative.
        commands("gamemode survival @p");
        target("a", null);
        context.waitTicks(15);
        check(foe("a").you(), "and that it is after them");
        commands("gamemode creative @p", "summon villager 9 -60 5 {NoAI:1b,Tags:[\"v\"]}");
        context.waitTicks(5);
        target("b", "v");
        context.waitTicks(15);
        check(foe("b").target().map(n -> n.getString().equals("Villager")).orElse(false), "or after somebody else (" + foe("b") + ")");
        context.takeScreenshot("cultivation-sense-foes");
        context.waitTicks(220);
        check(foe("a") == null, "no longer than the light lasts");
    }

    private void target(String who, String whom) {
        server.runOnServer(s -> {
            net.minecraft.world.entity.LivingEntity target = s.getPlayerList().getPlayers().getFirst();
            net.minecraft.world.entity.Mob mob = null;
            for (var entity : s.overworld().getAllEntities()) {
                if (entity.entityTags().contains(who)) mob = (net.minecraft.world.entity.Mob) entity;
                if (whom != null && entity.entityTags().contains(whom)) target = (net.minecraft.world.entity.LivingEntity) entity;
            }
            mob.setTarget(target);
        });
    }

    private Foe foe(String tag) {
        int id = id(tag);
        return context.computeOnClient(mc -> mc.level.getEntity(id) == null ? null : SpiritSense.foe(mc.level.getEntity(id)));
    }

    /** Husks every 15 blocks, up in the air so that none is hidden, and how many each realm finds. */
    private void ranges() {
        commands("kill @e[type=!player]", "fill 3 -60 -6 45 -50 6 air");
        for (int d = 15; d <= 195; d += 15) commands("summon husk " + d + ".5 -58 0.5 {NoAI:1b,NoGravity:1b,PersistenceRequired:1b}");
        context.waitTicks(20);
        int[] usual = {32, 48, 64, 96, 128};
        for (int realm = 0; realm < 5; realm++) {
            commands("cultivation path cultivation:sword", "cultivation realm " + realm);
            finds(usual[realm], "realm " + realm);
        }
        commands("cultivation alchemist 7", "cultivation path cultivation:pill", "cultivation realm 6");
        finds(96, "seventh grade");
        commands("give @p cultivation:soul_banner", "cultivation path cultivation:soul", "cultivation realm 2");
        finds(96, "soul path, golden core");
        long[] cost = context.computeOnClient(mc -> SpiritSense.cost());
        System.out.printf("[sense-bench] flat world: all %.2f ms, worst tick %.2f ms, %d sections%n", cost[0] / 1e6, cost[1] / 1e6, cost[2]);
    }

    private void finds(int range, String who) {
        context.waitTicks(5);
        press();
        // What an earlier wave has found is still lit: only the time tells which are new.
        int found = context.computeOnClient(mc -> {
            long newest = SpiritSense.entities().stream().mapToLong(SpiritSense.Touched::at).max().orElse(0);
            return (int) SpiritSense.entities().stream().filter(t -> t.at() > newest - Senses.WAVE).count();
        });
        // Husks at 15.5, 30.5, … from a player at 0.5. The game itself does not tell clients of monsters further than 128 away.
        check(found == Math.min(range, 128) / 15, who + " reaches " + range + " blocks (" + found + " husks)");
    }

    /** With the repeats the system sends, which the test's own input leaves out. */
    private void held() {
        commands("cultivation path cultivation:sword", "cultivation realm 4");
        context.waitTicks(210);
        var event = new KeyEvent(CultivationClient.SENSE.getDefaultKey().getValue(), 0, 0);
        context.getInput().holdKey(CultivationClient.SENSE);
        int begun = 0;
        long before = -1;
        for (int i = 0; i < 100; i++) {
            context.waitTick();
            if (i > 5) context.runOnClient(mc -> mc.keyboardHandler.keyPress(mc.getWindow().handle(), -1, event));
            long at = context.computeOnClient(mc -> SpiritSense.started());
            if (at != before) begun++;
            before = at;
        }
        context.getInput().releaseKey(CultivationClient.SENSE);
        context.waitTicks(3);
        // The first look counts whatever wave there was before.
        check(begun <= 2, "held for five seconds it is one wave (" + (begun - 1) + ")");
        long one = context.computeOnClient(mc -> SpiritSense.started());
        context.getInput().pressKey(CultivationClient.SENSE);
        context.waitTicks(4);
        long two = context.computeOnClient(mc -> SpiritSense.started());
        context.getInput().pressKey(CultivationClient.SENSE);
        context.waitTicks(4);
        check(two > one && context.computeOnClient(mc -> SpiritSense.started()) > two, "pressed again it starts anew, without waiting");
    }

    /** While flying on a sword, steering one, or riding a pet: one does not get in the way of the other. */
    private void together() {
        commands("kill @e[type=!player]", "cultivation path cultivation:sword", "cultivation realm 4", "cultivation mastery 12000", "item replace entity @p weapon.mainhand with diamond_sword", "tp @p 0.5 -40 0.5 -90 0");
        context.getInput().pressKey(CultivationClient.ARTS[0]);
        context.waitTicks(15);
        check(flies(), "on a sword");
        check(starts() && flies(), "the sense works in flight, and the flight goes on");
        context.getInput().pressKey(CultivationClient.ARTS[0]);
        context.waitTicks(15);
        commands("gamemode creative @p", "tp @p 0.5 -60 0.5 -90 0", "cultivation sword 25");
        context.waitTicks(10);
        context.getInput().holdKey(CultivationClient.ARTS[3]);
        context.waitTicks(15);
        int swords = swords();
        check(swords > 0 && starts() && swords() == swords, "nor does it end the steering of a sword (" + swords + ")");
        context.getInput().releaseKey(CultivationClient.ARTS[3]);
        context.waitTicks(20);
        commands("cultivation pet goldrend_wolf 50");
        context.waitTicks(10);
        context.getInput().pressKey(CultivationClient.PET);
        context.waitTicks(40);
        server.runOnServer(s -> {
            var player = s.getPlayerList().getPlayers().getFirst();
            player.startRiding(dev.alan.cultivation.pet.Pets.body(player));
        });
        context.waitTicks(10);
        String pet = vehicle();
        check(pet != null && starts() && pet.equals(vehicle()), "nor the ride on a pet");
        context.waitTicks(35);
        check(context.computeOnClient(mc -> mc.player.getVehicle() != null && SpiritSense.color(mc.player.getVehicle()) == 0), "whose outline would only be in the way");
        server.runCommand("ride @p dismount");
        context.waitTicks(5);
        context.getInput().pressKey(CultivationClient.PET);
        context.waitTicks(20);
    }

    private boolean flies() { return server.computeOnServer(s -> dev.alan.cultivation.sword.SwordFlight.active(s.getPlayerList().getPlayers().getFirst())); }
    private String vehicle() { return context.computeOnClient(mc -> mc.player.getVehicle() == null ? null : mc.player.getVehicle().getStringUUID()); }
    private int swords() { return server.computeOnServer(s -> s.overworld().getEntities(dev.alan.cultivation.CultivationMod.FLYING_SWORD, e -> !e.isRemoved()).size()); }

    /** Presses the key and says whether a wave began. */
    private boolean starts() {
        long before = context.computeOnClient(mc -> SpiritSense.started());
        context.getInput().pressKey(CultivationClient.SENSE);
        context.waitTicks(5);
        return context.computeOnClient(mc -> SpiritSense.started()) > before;
    }

    private void refused() {
        context.waitTicks(240);
        commands("shapeshift unlockall", "shapeshift into minecraft:cow");
        context.waitTicks(10);
        check(context.computeOnClient(mc -> dev.alan.cultivation.ShapeshiftLink.transformed(mc.player)), "the player is a cow");
        press();
        check(lit().isEmpty(), "transformed one senses nothing");
        commands("shapeshift human", "cultivation reset");
        context.waitTicks(10);
        check(!context.computeOnClient(mc -> dev.alan.cultivation.ShapeshiftLink.transformed(mc.player)), "human again");
        press();
        check(lit().isEmpty(), "and neither does a mortal");
    }

    private void press() {
        context.getInput().pressKey(CultivationClient.SENSE);
        context.waitTicks(40);
    }

    private TreeMap<SenseKind, Integer> lit() {
        return context.computeOnClient(mc -> {
            var out = new TreeMap<SenseKind, Integer>();
            for (var touched : SpiritSense.entities()) out.merge(touched.kind(), 1, Integer::sum);
            return out;
        });
    }

    private void language(String language) {
        context.runOnClient(mc -> {
            mc.getLanguageManager().setSelected(language);
            mc.options.languageCode = language;
            mc.reloadResourcePacks();
        });
        context.waitTicks(5);
        context.waitFor(mc -> mc.gui.overlay() == null, 1200);
        context.runOnClient(mc -> mc.resizeGui());
        context.waitTicks(3);
    }

    private int blocks(SenseKind kind) { return context.computeOnClient(mc -> (int) SpiritSense.blocks().stream().filter(b -> b.kind() == kind).count()); }
    private int blocks() { return context.computeOnClient(mc -> SpiritSense.blocks().size()); }

    private SenseKind kind(String tag) {
        int id = id(tag);
        return context.computeOnClient(mc -> SpiritSense.entities().stream().filter(t -> t.entity().getId() == id).map(SpiritSense.Touched::kind).findFirst().orElse(null));
    }

    private int id(String tag) {
        return server.computeOnServer(s -> {
            for (var entity : s.overworld().getAllEntities()) if (entity.entityTags().contains(tag)) return entity.getId();
            return -1;
        });
    }

    private void commands(String... commands) { for (String command : commands) server.runCommand(command.startsWith("cultivation") || command.startsWith("shapeshift") ? "execute as @p at @s run " + command : command); }
}
