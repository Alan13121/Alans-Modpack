package dev.alan.atlas.test;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.atlas.AtlasPayloads;
import dev.alan.atlas.FarSight;
import dev.alan.atlas.api.Companion;
import dev.alan.atlas.client.AtlasConfig;
import dev.alan.atlas.client.FarView;
import dev.alan.atlas.client.LiveIcons;
import dev.alan.atlas.client.MarkerScreen;
import dev.alan.atlas.client.api.MapIcon;
import dev.alan.atlas.map.Sign;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;

/** What the spirit sense of the cultivation mod puts on the map, how its wave looks, and what it costs. */
public final class AtlasSenseGameTest extends MapTest {
    private TestServerContext server;
    private KeyMapping key;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("sense", true)) sense();
        if (wanted("perceived", true)) perceived();
        if (wanted("farsight", true)) farsight();
        if (wanted("senseload", true)) load();
        if (wanted("senseplants", true)) plants();
    }

    private void run(String... commands) { commands(server, commands); }

    private void press() {
        if (key == null) key = context.computeOnClient(mc -> Arrays.stream(mc.options.keyMappings).filter(k -> k.getName().equals("key.cultivation.sense")).findFirst().orElseThrow());
        context.getInput().pressKey(key);
    }

    private List<MapIcon> icons() { return context.computeOnClient(mc -> LiveIcons.all()); }
    private long count(int color) { return icons().stream().filter(i -> i.color() == color).count(); }

    private void sense() {
        try (var world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            config(c -> AtlasConfig.DEFAULT);
            run("gamemode creative", "time set noon", "gamerule spawn_mobs false", "gamerule mob_drops false", "gamerule max_block_modifications 1000000", "gamerule advance_time false", "cultivation path cultivation:sword", "cultivation realm 0", "tp @s 0.5 -60 0.5 -90 0",
                "fill 3 -60 -6 3 -50 6 stone", "summon husk 10 -60 0 {NoAI:1b}", "summon husk -8 -60 8 {NoAI:1b}", "summon cow 14 -60 4 {NoAI:1b}", "setblock 10 -60 -4 chest");
            // Long enough for whoever was seen before the wall stood to be forgotten.
            context.waitTicks(90);
            check(count(0xE0241C) == 1 && icons().size() == 1, "before: only the husk in plain view, not the one behind the wall " + icons());
            press();
            context.waitTicks(40);
            check(count(0xE0241C) == 2 && icons().stream().filter(i -> i.sign() == Sign.CHEST).count() == 1 && icons().size() == 4, "after: both husks once, the cow and the chest (" + icons().size() + ")");
            context.takeScreenshot("atlas-sense-minimap");
            openMap();
            context.takeScreenshot("atlas-sense-bigmap");
            closeScreen();
            context.waitTicks(200);
            check(count(0xE0241C) == 1 && icons().size() == 1, "ten seconds later only the one in plain view is left");
            check(done("ch7/spirit_sense") && !done("ch7/ten_enemies"), "the first time is a quest, two enemies are not yet");
            for (int i = 0; i < 7; i++) run("summon husk 20 -60 " + (2 * i - 6) + " {NoAI:1b}");
            press();
            context.waitTicks(5);
            check(!done("ch7/ten_enemies"), "nor are nine");
            run("summon husk 22 -60 0 {NoAI:1b}");
            press();
            context.waitTicks(5);
            check(done("ch7/ten_enemies"), "ten are");
            caves();
        }
    }

    /** A hall nobody can get to, below the one the player is in. */
    private void caves() {
        run("kill @e[type=!player]", "tp @s 1004 125 4");
        context.waitTicks(40);
        run("fill 980 100 -20 1060 135 28 minecraft:stone", "fill 1000 120 0 1010 124 10 minecraft:air", "fill 1000 112 0 1010 114 10 minecraft:air", "fill 1040 112 0 1050 114 10 minecraft:air", "tp @s 1005 120 5", "cultivation realm 1");
        context.waitTicks(40);
        settle();
        press();
        context.waitTicks(40);
        settle();
        check(has(floors(1005, 5), 119) && !has(floors(1005, 5), 111) && floors(1045, 5).length == 0, "the closed halls are not on the map, not even for the sense of foundation " + Arrays.toString(floors(1005, 5)) + Arrays.toString(floors(1045, 5)) + view());
        run("cultivation realm 2");
        press();
        context.waitTicks(45);
        settle();
        check(has(floors(1005, 5), 119) && has(floors(1005, 5), 111) && has(floors(1045, 5), 111), "a golden core finds both");
        openMap();
        context.runOnClient(mc -> ((dev.alan.atlas.client.BigMapScreen) mc.gui.screen()).look(112));
        painted();
        context.takeScreenshot("atlas-sense-caves");
        closeScreen();
        context.waitTicks(220);
        run("tp @s 1005 136 5");
        context.waitTicks(30);
        run("tp @s 1008 120 8");
        context.waitTicks(40);
        settle();
        check(has(floors(1005, 5), 111) && has(floors(1045, 5), 111), "and they stay, also when one comes again");
    }

    // --- what is perceived in other ways

    private void perceived() {
        try (var world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            config(c -> AtlasConfig.DEFAULT);
            run("gamemode creative", "time set noon", "gamerule spawn_mobs false", "gamerule mob_drops false", "gamerule max_block_modifications 1000000", "gamerule advance_time false", "give @s cultivation:soul_banner", "cultivation path cultivation:sword", "cultivation realm 0", "tp @s 0.5 -60 0.5 -90 0",
                "fill 3 -60 -6 3 -50 6 stone", "summon husk 10 -60 0 {NoAI:1b}", "summon husk -8 -60 8 {NoAI:1b}", "summon cow 14 -60 4 {NoAI:1b}", "setblock 10 -60 -4 chest", "setblock 12 -60 -4 cultivation:low_grade_spirit_stone_ore");
            context.waitTicks(90);
            check(icons().size() == 1, "before: only the husk in plain view");
            run("cultivation path cultivation:soul", "cultivation realm 2");
            context.waitTicks(10);
            check(count(0xE0241C) == 2 && icons().size() == 3, "the sight of souls puts both husks, once each, and the cow on the map " + icons());
            press();
            context.waitTicks(60);
            check(count(0xE0241C) == 2 && icons().size() == 5, "the spirit sense only adds the chest and the ore (" + icons().size() + ")");
            run("effect give @s cultivation:sight_tea 1000");
            context.waitTicks(20);
            check(icons().size() == 5, "and tea nothing to that (" + icons().size() + ")");
            context.waitTicks(180);
            run("cultivation path cultivation:sword", "cultivation realm 0");
            context.waitTicks(20);
            check(count(0xE0241C) == 1 && icons().stream().filter(i -> i.sign() == Sign.CHEST).count() == 1 && icons().size() == 3, "tea alone: chest and ore, besides the husk in plain view " + icons());
            run("execute positioned 8.5 -60 0.5 rotated -90 0 run cultivation beast goldrend_wolf 1", "execute as @e[type=!player] run data merge entity @s {NoAI:1b}");
            context.waitTicks(10);
            check(icons().stream().filter(i -> i.sign() == Sign.BEAST).count() == 1 && icons().size() == 4, "and beasts " + icons());
            context.takeScreenshot("atlas-tea");
            run("effect clear @s", "kill @e[type=!player]", "setblock 10 -60 -4 air", "setblock 12 -60 -4 air");
            context.waitTicks(80);
            check(icons().isEmpty(), "nothing is left " + icons());

            // A bamboo that listens.
            run("tp @s 0.5 -60 0.5 90 0", "cultivation plant listening_bamboo 4", "tp @s 0.5 -60 0.5 -90 0");
            context.waitTicks(20);
            run("summon husk 14 -60 0 {NoAI:1b,PersistenceRequired:1b}", "summon cow 14 -60 4 {NoAI:1b}");
            context.waitTicks(80);
            check(count(0xE0241C) == 1 && icons().size() == 1, "whom the bamboo hears is on the map, though behind the wall " + icons());
            press();
            context.waitTicks(40);
            check(count(0xE0241C) == 1 && icons().size() == 2, "still once, with the cow " + icons());
            run("kill @e[type=!player]");
            context.waitTicks(80);

            // Another player: known for who they are, taken for what they look like, or hidden.
            server.runOnServer(s -> {
                var other = FakePlayer.get(s.overworld(), new GameProfile(new UUID(1, 2), "Friend"));
                other.setPos(12, -60, 0);
                // Or clients do not know who that is, and leave them out.
                s.getPlayerList().broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(other)));
                s.overworld().addNewPlayer(other);
            });
            context.waitTicks(20);
            press();
            context.waitTicks(40);
            check(named("Friend") == 1 && icons().size() == 1, "a player is there once, as a companion " + icons());
            friend(f -> server.runOnServer(s -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withEntity(f), "shapeshift into minecraft:zombie")));
            context.waitTicks(20);
            press();
            context.waitTicks(40);
            check(named("Friend") == 0 && named("Zombie") == 1 && icons().size() == 1 && count(0xE0241C) == 1, "in the shape of a zombie they are one " + icons());
            friend(f -> server.runOnServer(s -> f.setInvisible(true)));
            context.waitTicks(20);
            press();
            context.waitTicks(40);
            check(icons().isEmpty(), "invisible they are not there at all " + icons());
        } finally {
            config(c -> AtlasConfig.DEFAULT);
        }
    }

    private long named(String name) { return icons().stream().filter(i -> i.name().getString().equals(name)).count(); }
    private void friend(java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> what) {
        what.accept(server.computeOnServer(s -> s.overworld().players().stream().filter(FakePlayer.class::isInstance).findFirst().orElseThrow()));
    }

    // --- far sight

    private boolean loaded(int x, int z) { return server.computeOnServer(s -> s.overworld().getChunkSource().getChunkNow(x, z) != null); }
    private int chunks() { return server.computeOnServer(s -> s.overworld().getChunkSource().getLoadedChunksCount()); }
    private int looking() { return server.computeOnServer(s -> FarSight.looking()); }
    private List<Companion> seen() { return context.computeOnClient(mc -> FarView.seen()); }
    private long seen(String name) { return seen().stream().filter(c -> c.name().getString().equals(name)).count(); }

    /** As the client would, but for a place it does not offer. */
    private void ask(String dimension, int x, int z) {
        context.runOnClient(mc -> ClientPlayNetworking.send(new AtlasPayloads.Look(ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimension)), Optional.of(new ChunkPos(x, z)))));
        context.waitTicks(4);
    }

    private void rightClick(int x, int z) {
        double[] at = onMap(x, z);
        click(at[0], at[1], InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(10);
    }

    private void far() {
        openMap();
        rightClick(8, 8);
        press("Look with");
        context.waitTicks(40);
    }

    private void farsight() {
        try (var world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            config(c -> AtlasConfig.DEFAULT);
            run("gamemode creative", "time set noon", "gamerule spawn_mobs false", "gamerule mob_drops false", "gamerule max_block_modifications 1000000", "gamerule advance_time false", "gamerule random_tick_speed 0", "cultivation path cultivation:sword", "cultivation realm 3", "tp @s 8.5 -60 8.5 -90 0");
            context.waitTicks(40);
            settle();
            byte before = look(8, 8);
            run("tp @s 300.5 -60 8.5 90 0");
            for (int i = 0; i < 60 && loaded(0, 0); i++) context.waitTicks(10);
            context.waitTicks(20);
            // Something happens there while nobody looks.
            run("forceload add 0 0 15 15");
            context.waitTicks(20);
            run("fill 0 -61 0 15 -61 15 gold_block", "fill 4 -60 20 8 -58 24 stone", "summon husk 5 -60 5 {PersistenceRequired:1b}", "summon husk 9 -60 5 {PersistenceRequired:1b}", "summon cow 5 -60 9", "forceload remove all");
            for (int i = 0; i < 60 && loaded(0, 0); i++) context.waitTicks(10);
            context.waitTicks(40);
            check(!loaded(0, 0) && look(8, 8) == before, "nobody has told the map");

            openMap();
            rightClick(8, 8);
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof MarkerScreen), "below deity a right click is for a marker, as always");
            closeScreen();
            ask("minecraft:overworld", 0, 0);
            check(looking() == 0, "and the server refuses to look");

            run("cultivation realm 4");
            openMap();
            rightClick(1000, 8);
            context.waitTicks(5);
            closeScreen();
            openMap();
            rightClick(8, 8);
            context.takeScreenshot("atlas-far-choice");
            press("Place a marker");
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof MarkerScreen) && looking() == 0, "a deity can still place a marker");
            closeScreen();

            int count = chunks();
            openMap();
            rightClick(8, 8);
            press("Look with");
            int most = 0;
            for (int i = 0; i < 60; i++) {
                context.waitTick();
                most = Math.max(most, chunks());
            }
            byte after = look(8, 8);
            check(looking() == 1 && after != before, "the map learns of the gold (" + looking() + ", " + before + ", " + after + ", " + seen() + ")");
            check(seen("Husk") == 2 && seen("Cow") == 1 && seen().size() == 3, "and of those who are there " + seen());
            check(!loaded(0, 0) && most <= count, "without anything being loaded (" + count + ", " + most + ")");
            check(done("ch8/far_sight"), "that is a quest");
            context.takeScreenshot("atlas-far");
            double[] cow = onMap((int) seen().stream().filter(c -> c.name().getString().equals("Cow")).findFirst().orElseThrow().at().x, (int) seen().stream().filter(c -> c.name().getString().equals("Cow")).findFirst().orElseThrow().at().z);
            double scale = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
            context.getInput().setCursorPos(cow[0] * scale, cow[1] * scale);
            context.waitTicks(3);
            context.takeScreenshot("atlas-far-name");
            closeScreen();
            context.waitTicks(5);
            check(looking() == 0 && seen().isEmpty(), "closing the map ends it");

            // So far away that the chunk is no longer in memory, and only the save knows it.
            run("tp @s 700.5 -60 8.5 90 0");
            for (int i = 0; i < 60 && server.computeOnServer(s -> s.overworld().getChunkSource().chunkMap.getUpdatingChunkIfPresent(new ChunkPos(0, 0).pack()) != null); i++) context.waitTicks(10);
            context.waitTicks(20);
            ask("minecraft:overworld", 0, 0);
            context.waitTicks(30);
            check(server.computeOnServer(s -> s.overworld().getChunkSource().chunkMap.getUpdatingChunkIfPresent(new ChunkPos(0, 0).pack()) == null) && looking() == 1, "a chunk that is only in the save is read, and stays there");
            check(Arrays.stream(new int[] {4, 6}).allMatch(x -> look(x, 20) != before), "with all that was built");
            context.waitTicks(60);
            run("tp @s 300.5 -60 8.5 90 0");
            context.waitTicks(40);

            // Somebody else keeps it loaded: then it is live.
            run("forceload add -32 -32 47 47");
            context.waitTicks(40);
            far();
            check(seen("Husk") == 2 && loaded(0, 0), "a place that is loaded");
            run("fill 0 -61 0 15 -61 15 lapis_block", "summon pig 3 -60 3 {NoAI:1b}", "kill @e[type=husk]");
            context.waitTicks(50);
            check(look(8, 8) != after && seen("Pig") == 1 && seen("Husk") == 0, "is shown as it changes " + seen());
            run("forceload remove all");
            closeScreen();
            context.waitTicks(5);

            // Never generated.
            ask("minecraft:overworld", 3000, 3000);
            context.waitTicks(40);
            check(server.computeOnServer(s -> s.overworld().getChunkSource().chunkMap.read(new ChunkPos(3000, 3000)).join().isEmpty()) && !loaded(3000, 3000), "what does not exist yet is not made");
            context.waitTicks(40);
            check(looking() == 0, "and without a word from the client it ends");

            // The other ways it ends.
            far();
            run("gamemode survival", "kill @s");
            context.waitTicks(5);
            check(looking() == 0, "death ends it");
            context.waitFor(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.DeathScreen);
            context.runOnClient(mc -> {
                mc.player.respawn();
                mc.gui.setScreen(null);
            });
            context.waitTicks(20);
            run("gamemode creative", "tp @s 300.5 -60 8.5 90 0");
            context.waitTicks(60);
            far();
            check(looking() == 1, "once more");
            run("shapeshift unlockall", "shapeshift into minecraft:cow");
            context.waitTicks(25);
            check(looking() == 0, "a changed shape ends it");
            closeScreen();
            run("shapeshift human");
            context.waitTicks(20);
            far();
            check(looking() == 1, "and again");
            run("execute in minecraft:the_nether run tp @s 0 100 0");
            context.waitTicks(20);
            check(looking() == 0, "so does another world");
            closeScreen();
            ask("minecraft:overworld", 0, 0);
            check(looking() == 0, "nobody looks from one world into another");
            run("execute in minecraft:overworld run tp @s 0.5 -60 0.5 0 0");
            inWorld("minecraft:overworld");
            ask("cultivation:secret_realm", 0, 0);
            check(looking() == 0, "nor into a secret realm");

            run("cultivation grotto");
            inWorld("cultivation:grotto");
            int[] here = context.computeOnClient(mc -> new int[] {mc.player.getBlockX() >> 4, mc.player.getBlockZ() >> 4});
            ask("cultivation:grotto", here[0] + 2, here[1]);
            check(looking() == 1, "one's own grotto may be looked at");
            ask("cultivation:grotto", here[0] + 256, here[1]);
            check(looking() == 0, "that of somebody else not");
            run("cultivation grotto");
            inWorld("minecraft:overworld");
            run("cultivation secret fire 1 gallery");
            context.waitTicks(20);
            ask("minecraft:overworld", 0, 0);
            check(looking() == 1, "looking once more");
        }
        check(FarSight.looking() == 0, "leaving the game ends it as well");
    }

    private boolean done(String id) {
        return server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAdvancements().getOrStartProgress(s.getAdvancements().get(Identifier.fromNamespaceAndPath("guide", id))).isDone());
    }

    // --- what it costs

    /** Far more herbs than any garden has. */
    private void plants() {
        try (var world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            run("gamemode creative", "time set noon", "gamerule spawn_mobs false", "gamerule mob_drops false", "gamerule max_block_modifications 1000000", "gamerule random_tick_speed 0", "tp @s 0.5 -60 0.5 -90 0", "give @s cultivation:soul_banner");
            for (int x = -80; x < 80; x += 40) for (int z = -80; z < 80; z += 40) run("fill " + x + " -60 " + z + " " + (x + 39) + " -60 " + (z + 39) + " cultivation:spirit_grass", "setblock " + (x + 20) + " -60 " + (z + 20) + " cultivation:tea_tree_root");
            context.waitTicks(60);
            for (String path : new String[] {"sword", "soul"}) {
                run("cultivation path cultivation:" + path, "cultivation realm 4");
                measure("25600 herbs, " + path);
                context.waitTicks(30);
                int fps = context.computeOnClient(mc -> mc.getFps());
                System.out.println("[sense-bench] with everything lit: " + fps + " fps");
            }
            context.takeScreenshot("atlas-sense-plants");
        }
    }

    /** In real country, with pictures of the wave on its way, and in a mine world. */
    private void load() {
        int view = context.computeOnClient(mc -> mc.options.renderDistance().get());
        try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> s.setSeed("atlas")).create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(mc -> {
                mc.options.renderDistance().set(12);
                // Or the server never hears of it, and sends no more than before.
                mc.options.broadcastOptions();
            });
            run("gamemode creative", "time set noon", "gamerule advance_time false", "weather clear", "gamerule spawn_mobs false", "gamerule mob_drops false", "gamerule max_block_modifications 1000000", "give @s cultivation:soul_banner", "cultivation path cultivation:sword", "cultivation realm 4");
            context.waitTicks(100);
            context.waitFor(mc -> mc.level.getChunkSource().getLoadedChunksCount() > 450, 2400);
            for (int i = 0; i < 4; i++) run("summon husk ~" + (12 + 12 * i) + " ~8 ~" + (6 * i - 8), "summon cow ~" + (10 + 14 * i) + " ~8 ~" + (8 - 5 * i));
            context.waitTicks(40);
            context.getInput().lookAt(-90, 8);
            for (int tick : new int[] {5, 10, 18}) picture("land", tick);
            context.waitTicks(40);
            context.takeScreenshot("atlas-sense-land-after");
            run("time set midnight");
            for (int tick : new int[] {10}) picture("night", tick);
            run("time set noon");
            measure("land, 128");
            run("cultivation path cultivation:soul", "cultivation realm 4");
            measure("land, 192");

            run("cultivation path cultivation:sword", "cultivation realm 4", "mineworld new");
            context.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getNamespace().equals("mineworld") && mc.gui.screen() == null, 1200);
            context.waitTicks(40);
            run("mineworld biome crystal_cave");
            context.waitTicks(100);
            context.waitFor(mc -> mc.level.getChunkSource().getLoadedChunksCount() > 450, 2400);
            run("effect give @s minecraft:night_vision 1000 0 true", "fill ~14 ~ ~-2 ~18 ~3 ~2 air", "summon husk ~15 ~ ~ {NoAI:1b,NoGravity:1b}", "summon cow ~16 ~ ~-2 {NoAI:1b,NoGravity:1b}", "setblock ~16 ~ ~2 chest");
            context.waitTicks(20);
            context.getInput().lookAt(-90, 5);
            for (int tick : new int[] {3, 7, 14}) picture("cave", tick);
            context.waitTicks(40);
            context.takeScreenshot("atlas-sense-cave-after");
            measure("mine world, 128");
            run("cultivation path cultivation:soul", "cultivation realm 4");
            measure("mine world, 192");
        } finally {
            context.runOnClient(mc -> mc.options.renderDistance().set(view));
        }
    }

    private void picture(String where, int tick) {
        // Until nothing is lit any more.
        context.waitTicks(210);
        press();
        context.waitTicks(tick);
        context.takeScreenshot("atlas-sense-" + where + "-" + tick);
    }

    private void measure(String where) {
        context.waitTicks(20);
        for (int i = 0; i < 3; i++) {
            press();
            context.waitTicks(45);
            long[] cost = context.computeOnClient(mc -> {
                // The other mods are only there when the game runs, not when this is compiled.
                try { return (long[]) Class.forName("dev.alan.cultivation.client.SpiritSense").getMethod("cost").invoke(null); }
                catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            });
            System.out.printf("[sense-bench] %s: all %.2f ms, worst tick %.2f ms, %d sections, in the background %.2f ms%n", where, cost[0] / 1e6, cost[1] / 1e6, cost[2], cost[3] / 1e6);
            check(cost[2] > 100 && cost[1] < 8_000_000, "no tick of the wave takes long: " + where);
        }
    }
}
