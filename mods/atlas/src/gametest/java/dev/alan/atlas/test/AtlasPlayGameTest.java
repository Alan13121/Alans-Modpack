package dev.alan.atlas.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.atlas.AtlasPayloads;
import dev.alan.atlas.client.AtlasConfig;
import dev.alan.atlas.client.BigMapScreen;
import dev.alan.atlas.client.MapCost;
import dev.alan.atlas.client.MapSession;
import dev.alan.atlas.client.MarkerScreen;
import dev.alan.atlas.client.QuickMenuScreen;
import dev.alan.atlas.client.SettingsScreen;
import dev.alan.atlas.map.Caves;
import dev.alan.atlas.map.Column;
import dev.alan.atlas.map.Marker;
import java.nio.file.Files;
import java.util.Optional;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** The parts one touches, and caves: keys, screens, markers, deaths, travelling. Without other mods. */
public final class AtlasPlayGameTest extends MapTest {
    private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT, RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("play", false)) play();
        if (wanted("server", false)) byServers();
        if (wanted("caves", false)) underground();
        if (wanted("widest", false)) try (var world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            prepare();
            widest();
        }
    }

    private void prepare() {
        config(c -> AtlasConfig.DEFAULT);
        commands(server, "gamemode creative", "time set noon", "gamerule spawn_mobs false", "gamerule immediate_respawn true", "gamerule max_block_modifications 1000000");
        settle();
    }

    private void play() {
        TestWorldSave save;
        try (var world = context.worldBuilder().create()) {
            server = world.getServer();
            save = world.getWorldSave();
            world.getConnection().waitForChunksRender();
            prepare();
            keys();
            markersByHand();
            settings();
            deaths();
        }
        try (var world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            settle();
            check(markers().all().stream().anyMatch(m -> m.name().equals("Home") && m.color() == 5 && m.icon() == 1), "the markers are there when the save is opened again");
        }
        config(c -> AtlasConfig.DEFAULT);
    }

    private void byServers() {
        try (var world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            prepare();
            fromCommands();
        }
        foreignServer();
    }

    private void underground() {
        TestWorldSave save;
        try (var world = context.worldBuilder().create()) {
            server = world.getServer();
            save = world.getWorldSave();
            world.getConnection().waitForChunksRender();
            prepare();
            caves();
            nether();
            travel();
        }
        try (var world = save.open()) {
            world.getConnection().waitForChunksRender();
            settle();
            check(has(floors(1004, 4), 119), "caves are there when the save is opened again");
        }
    }

    private @Nullable Class<?> screen() { return context.computeOnClient(mc -> mc.gui.screen() == null ? null : mc.gui.screen().getClass()); }

    private void keys() {
        openMap();
        context.takeScreenshot("atlas-big-flat");
        context.getInput().pressKey(dev.alan.atlas.client.MapKey.KEY);
        context.waitTicks(3);
        check(screen() == null, "a tap opens the large map, and another one closes it");
        context.waitTicks(10);
        check(screen() == null, "and it stays closed");
        // Five seconds on the key.
        context.getInput().holdKey(dev.alan.atlas.client.MapKey.KEY);
        context.waitTicks(4);
        check(screen() == null, "nothing happens before it is clear that the key is held");
        context.getInput().releaseKey(dev.alan.atlas.client.MapKey.KEY);
        context.waitFor(mc -> mc.gui.screen() instanceof BigMapScreen);
        closeScreen();
        hold(20);
        Object first = context.computeOnClient(mc -> mc.gui.screen());
        check(first instanceof QuickMenuScreen, "holding it opens the quick menu");
        for (int i = 0; i < 80; i++) {
            context.waitTick();
            context.runOnClient(mc -> mc.keyboardHandler.keyPress(mc.getWindow().handle(), -1, new net.minecraft.client.input.KeyEvent(InputConstants.KEY_GRAVE, 0, 0)));
            if (context.computeOnClient(mc -> mc.gui.screen()) != first) throw new AssertionError("the quick menu did not stay open, tick " + i);
        }
        context.getInput().releaseKey(dev.alan.atlas.client.MapKey.KEY);
        context.waitTicks(10);
        check(context.computeOnClient(mc -> mc.gui.screen()) == first, "holding the key for five seconds does one thing, once");
        context.takeScreenshot("atlas-quick-menu");
        press("Range");
        check(context.computeOnClient(mc -> AtlasConfig.get().blocks()) == 256 && screen() == QuickMenuScreen.class, "the range changes and the menu stays");
        config(c -> c.withBlocks(128));
        press("Mark");
        check(screen() == null && markers().all().size() == 1, "marking this place from the quick menu");
        // A key that is still down when a screen closes does not open the next one.
        hold(20);
        closeScreen();
        for (int i = 0; i < 40; i++) {
            context.waitTick();
            context.runOnClient(mc -> mc.keyboardHandler.keyPress(mc.getWindow().handle(), -1, new net.minecraft.client.input.KeyEvent(InputConstants.KEY_GRAVE, 0, 0)));
        }
        check(screen() == null, "the key has to be let go of before it counts again");
        context.getInput().releaseKey(dev.alan.atlas.client.MapKey.KEY);
        context.waitTicks(5);
        check(screen() == null, "and letting go of it is no tap");
    }

    private void markersByHand() {
        openMap();
        double[] at = onMap(30, -20);
        click(at[0], at[1], RIGHT);
        check(screen() == MarkerScreen.class, "a right click on the map makes a marker");
        context.runOnClient(mc -> mc.gui.screen().children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).forEach(c -> ((net.minecraft.client.gui.components.EditBox) c).setValue("")));
        context.getInput().typeChars("Home");
        // The sixth colour and the second sign.
        int left = context.computeOnClient(mc -> (mc.gui.screen().width - 200) / 2), top = context.computeOnClient(mc -> (mc.gui.screen().height - 128) / 2);
        click(left + 12 + 5 * 22 + 10, top + 50, LEFT);
        click(left + 12 + 22 + 10, top + 76, LEFT);
        context.takeScreenshot("atlas-marker");
        press("Save");
        check(screen() == BigMapScreen.class, "back on the map");
        Marker home = markers().all().getLast();
        check(home.name().equals("Home") && Math.abs(home.x() - 30) <= 1 && Math.abs(home.z() + 20) <= 1 && home.color() == 5 && home.icon() == 1, "with name, colour and sign (" + home + ")");
        int y = context.computeOnClient(mc -> mc.player.getBlockY());
        check(home.y() == y, "at the height of the ground there (" + home.y() + ", " + y + ")");
        painted();
        context.takeScreenshot("atlas-big-markers");
        closeScreen();
        commands(server, "atlas markers");
        context.waitTicks(5);
        check(markers().all().size() == 2 + Marker.ICONS, "demo markers");
        // Towards the marker called Home.
        context.getInput().lookAt((float) Math.toDegrees(Math.atan2(-(home.x() + 0.5 - 0.5), home.z() + 0.5 - 0.5)), -8);
        context.waitTicks(5);
        context.takeScreenshot("atlas-beams");
        config(c -> c.withMarkers(false));
        context.waitTicks(3);
        context.takeScreenshot("atlas-beams-hidden");
        config(c -> c.withMarkers(true));
    }

    private void settings() {
        hold(12);
        context.getInput().releaseKey(dev.alan.atlas.client.MapKey.KEY);
        context.waitTicks(2);
        press("More settings");
        check(screen() == SettingsScreen.class, "settings from the quick menu");
        context.takeScreenshot("atlas-settings");
        press("Shape");
        press("Up is");
        press("Corner");
        check(context.computeOnClient(mc -> AtlasConfig.get().round() && AtlasConfig.get().turning() && AtlasConfig.get().corner() == AtlasConfig.Corner.TOP_RIGHT), "the buttons change the settings");
        check(context.computeOnClient(mc -> Files.isRegularFile(FabricLoader.getInstance().getConfigDir().resolve("atlas.json"))), "which are saved");
        press("Done");
        check(screen() == null, "back in the game");
        context.getInput().lookAt(45, 10);
        for (var corner : AtlasConfig.Corner.values()) {
            config(c -> c.withCorner(corner).withRound(corner.ordinal() % 2 == 1).withTurning(corner.ordinal() >= 2).withSize(corner.ordinal() == 3 ? 160 : 96));
            context.waitTicks(5);
            context.takeScreenshot("atlas-corner-" + corner.name().toLowerCase(java.util.Locale.ROOT));
        }
        config(c -> AtlasConfig.DEFAULT);
        context.getInput().pressKey(InputConstants.KEY_F1);
        context.waitTicks(3);
        context.takeScreenshot("atlas-hidden-by-f1");
        context.getInput().pressKey(InputConstants.KEY_F1);
    }

    /** A block of stone high up: a hall, a passage to a second hall, and a third one nobody can get to. */
    private void caves() {
        commands(server, "tp @s 1004 125 4");
        context.waitTicks(40);
        for (String fill : new String[] {"980 110 -20 1060 135 28 minecraft:stone", "1000 120 0 1010 124 10 minecraft:air", "1011 120 5 1030 121 5 minecraft:air", "1031 118 0 1040 124 10 minecraft:air",
            "1000 120 14 1010 124 24 minecraft:air", "1003 119 2 1005 119 6 minecraft:water", "1000 112 0 1010 114 10 minecraft:air"}) server.runCommand("fill " + fill);
        commands(server, "tp @s 1008 120 8");
        context.waitTicks(40);
        settle();
        check(view() == 120, "inside a cave the map shows caves by itself (" + view() + ")");
        check(has(floors(1008, 8), 119) && has(floors(1020, 5), 119) && has(floors(1035, 5), 117), "the hall, the passage and the second hall are on the map");
        check(has(floors(1004, 4), 119), "and the pool");
        check(floors(1005, 20).length == 0, "the hall without a way in is not");
        check(!has(floors(1008, 8), 111), "nor is the one below the floor");
        context.takeScreenshot("atlas-cave");
        server.runCommand("fill 1005 120 11 1005 121 13 minecraft:air");
        settle();
        check(has(floors(1005, 20), 119), "it is as soon as there is a way");
        openMap();
        check(context.computeOnClient(mc -> ((BigMapScreen) mc.gui.screen()).look()) == 120, "the large map begins at the same height");
        context.takeScreenshot("atlas-big-cave");
        context.runOnClient(mc -> ((BigMapScreen) mc.gui.screen()).look(40));
        painted();
        context.takeScreenshot("atlas-big-cave-elsewhere");
        press("Caves");
        painted();
        context.takeScreenshot("atlas-big-surface");
        closeScreen();
        config(c -> c.withCaves(AtlasConfig.Caving.SURFACE));
        context.waitTicks(3);
        check(view() == Caves.SURFACE, "locked to the surface");
        config(c -> c.withCaves(AtlasConfig.Caving.CAVES));
        context.waitTicks(3);
        check(view() == 120, "locked to caves");
        config(c -> c.withCaves(AtlasConfig.Caving.AUTO));
        commands(server, "tp @s 1008 136 8");
        context.waitTicks(40);
        check(view() == Caves.SURFACE, "outside it shows the surface again");
        check(floors(990, 0).length == 0, "and the surface is no cave");
    }

    /** The most there can be to look through: nothing but air on all sides, below a roof so high that the whole reach is open. */
    private void widest() {
        commands(server, "gamemode spectator", "tp @s 0 -10 0", "fill -64 40 -64 64 40 64 minecraft:stone");
        context.waitTicks(20);
        config(c -> c.withCaves(AtlasConfig.Caving.CAVES));
        settle();
        context.runOnClient(mc -> {
            MapCost.take();
            MapCost.floods();
        });
        int ticks = 200;
        for (int i = 0; i < ticks; i += 2) {
            commands(server, "tp @s " + (8 * (i / 20 % 2)) + " -10 0");
            context.waitTicks(2);
        }
        var cost = context.computeOnClient(mc -> MapCost.take());
        double[] floods = context.computeOnClient(mc -> MapCost.floods());
        System.out.printf("[atlas-bench] widest cave: %.0f searches in %d ticks, mean %.1f ms, longest %.1f ms, up to %.0f blocks; on the main thread %.3f ms a tick, worst %.2f ms%n",
            floods[0], ticks, floods[1], floods[2], floods[3], cost.reading() / 1e6 / ticks, cost.worstReading() / 1e6);
        check(floods[0] > 3 && floods[3] > 700_000 && floods[2] < 500, "even the widest cave is found faster than one walks");
        context.takeScreenshot("atlas-widest-cave");
        config(c -> AtlasConfig.DEFAULT);
    }

    private void nether() {
        go(server, "minecraft:the_nether", 0, 60, 0);
        commands(server, "fill -8 60 -8 8 66 8 minecraft:air", "fill -8 59 -8 8 59 8 minecraft:netherrack", "tp @s 0 60 0");
        settle();
        check(view() != Caves.SURFACE && has(floors(3, 3), 59) && !known(3, 3), "the Nether is a cave map from the start");
        context.takeScreenshot("atlas-nether");
        config(c -> c.withCaves(AtlasConfig.Caving.SURFACE));
        context.waitTicks(3);
        check(view() != Caves.SURFACE, "even when caves are switched off");
        config(c -> c.withCaves(AtlasConfig.Caving.AUTO));
        openMap();
        check(context.computeOnClient(mc -> ((BigMapScreen) mc.gui.screen()).worlds().size()) == 2, "the large map knows two worlds");
        press("The Nether");
        context.waitTicks(3);
        context.takeScreenshot("atlas-worlds");
        press("Overworld");
        painted();
        check(context.computeOnClient(mc -> ((BigMapScreen) mc.gui.screen()).world().dimension == Level.OVERWORLD), "and shows the other one");
        context.takeScreenshot("atlas-other-world");
        press("To me");
        painted();
        check(context.computeOnClient(mc -> ((BigMapScreen) mc.gui.screen()).world().dimension == Level.NETHER), "and comes back");
        closeScreen();
    }

    private void travel() {
        go(server, "minecraft:overworld", 0, 100, 0);
        permitted(true);
        openMap();
        double[] at = onMap(40, 25);
        click(at[0], at[1], LEFT);
        context.waitFor(mc -> mc.player.getBlockX() != 0, 100);
        context.waitTicks(5);
        int[] now = position();
        check(screen() == null && Math.abs(now[0] - 40) <= 1 && Math.abs(now[2] - 25) <= 1 && now[1] < 0, "a click takes an operator there (" + now[0] + " " + now[1] + " " + now[2] + ")");
        // Into the hall of stone, at the height the caves were shown.
        send(Level.OVERWORLD, 1008, 8, 119);
        now = position();
        check(now[0] == 1008 && now[1] == 120, "to the floor of a cave (" + now[1] + ")");
        send(Level.NETHER, 2, 2, 59);
        inWorld("minecraft:the_nether");
        check(position()[1] == 60, "and into another world");
        send(Level.OVERWORLD, 40, 25, null);
        inWorld("minecraft:overworld");
        permitted(false);
        now = position();
        openMap();
        at = onMap(60, 25);
        click(at[0], at[1], LEFT);
        context.waitTicks(10);
        check(screen() == BigMapScreen.class && position()[0] == now[0], "without permission a click does nothing");
        closeScreen();
        send(Level.OVERWORLD, 200, 200, null);
        check(position()[0] == now[0], "and the server refuses, whatever the client says");
        permitted(true);
    }

    private void send(net.minecraft.resources.ResourceKey<Level> to, int x, int z, @Nullable Integer y) {
        context.runOnClient(mc -> ClientPlayNetworking.send(new AtlasPayloads.Travel(to, x, z, Optional.ofNullable(y))));
        context.waitTicks(10);
    }

    private int[] position() { return context.computeOnClient(mc -> new int[] {mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()}); }

    private void permitted(boolean yes) {
        server.runOnServer(s -> {
            ((net.minecraft.world.level.storage.PrimaryLevelData) s.getWorldData()).setAllowCommands(yes);
            s.getPlayerList().sendPlayerPermissionLevel(s.getPlayerList().getPlayers().getFirst());
        });
        context.waitTicks(5);
    }

    private void deaths() {
        int before = markers().all().size();
        commands(server, "gamemode survival", "tp @s 300 -50 300");
        context.waitTicks(40);
        int[] at = position();
        commands(server, "kill");
        context.waitTicks(60);
        check(markers().all().size() == before + 1 && markers().all().getLast().death() && markers().all().getLast().x() == at[0], "the place of a death is marked (" + markers().all().getLast() + ")");
        context.takeScreenshot("atlas-after-death");
        commands(server, "gamemode creative", "tp @s 300 -50 320");
        context.waitTicks(40);
        check(markers().all().size() == before + 1, "it stays until one is back");
        commands(server, "tp @s 303 " + at[1] + " 300");
        context.waitTicks(40);
        check(markers().all().size() == before && markers().all().stream().noneMatch(Marker::death), "and is gone then, but no other marker is");
        // Into the void: marked is the last place with ground below.
        commands(server, "gamemode survival", "tp @s 500 -59 500");
        context.waitTicks(40);
        at = position();
        commands(server, "tp @s 510 -120 500");
        context.waitFor(mc -> MapSession.current().world.markers().all().size() == before + 1, 400);
        Marker lost = markers().all().getLast();
        check(lost.x() == at[0] && lost.y() == at[1], "a death in the void is marked where one stood last (" + lost + ")");
        context.waitTicks(40);
        commands(server, "gamemode creative");
    }

    private void fromCommands() {
        commands(server, "atlas markers", "atlas reveal");
        for (int i = 0; i < 100 && !(known(250, 250) && known(-250, -250)); i++) context.waitTicks(10);
        check(known(250, 250) && known(-250, -250) && known(-250, 250), "the land around can be revealed");
        openMap();
        context.runOnClient(mc -> {
            for (int i = 0; i < 2; i++) mc.gui.screen().mouseScrolled(mc.gui.screen().width / 2.0, mc.gui.screen().height / 2.0, 0, -1);
        });
        painted();
        context.takeScreenshot("atlas-big-revealed");
        closeScreen();
        commands(server, "atlas clear");
        context.waitTicks(5);
        settle();
        check(!known(250, 250) && known(3, 3) && markers().all().isEmpty(), "and forgotten again, but for what is in sight");
    }

    /** A server that does not have the mod does not listen to it. Its map lies in the game's folder. */
    private void foreignServer() {
        var done = ServerPlayNetworking.unregisterGlobalReceiver(AtlasPayloads.Done.TYPE.id());
        var travel = ServerPlayNetworking.unregisterGlobalReceiver(AtlasPayloads.Travel.TYPE.id());
        // Nor does it say anything the map could not have asked for.
        var found = ClientPlayNetworking.unregisterGlobalReceiver(AtlasPayloads.Found.TYPE.id());
        var company = ClientPlayNetworking.unregisterGlobalReceiver(AtlasPayloads.Company.TYPE.id());
        try (var dedicated = context.worldBuilder().createServer(new Properties()); var connection = dedicated.connect()) {
            connection.waitForChunksRender();
            settle();
            check(!context.computeOnClient(mc -> ClientPlayNetworking.canSend(AtlasPayloads.Done.TYPE)), "this server knows nothing of the map");
            check(known(3, 3) && !known(1008, 8) && markers().all().isEmpty(), "it still works, with a map of its own");
            openMap();
            double[] at = onMap(20, 20);
            click(at[0], at[1], LEFT);
            check(screen() == BigMapScreen.class, "there is no travelling");
            click(at[0], at[1], RIGHT);
            press("Save");
            closeScreen();
            check(markers().all().size() == 1, "but there are markers");

            dedicated.runCommand("difficulty normal");
            dedicated.runCommand("execute as @p at @s run summon minecraft:husk ~4 ~ ~ {NoAI:1b,CustomName:\"husk\"}");
            context.waitTicks(20);
            check(context.computeOnClient(mc -> dev.alan.atlas.client.LiveIcons.all().stream().anyMatch(i -> i.name().getString().equals("husk"))), "and enemies in sight");
            check(context.computeOnClient(mc -> dev.alan.atlas.client.FoundPlaces.in(mc.level.dimension()).isEmpty()), "and no places");
        } finally {
            ServerPlayNetworking.registerGlobalReceiver(AtlasPayloads.Done.TYPE, cast(done));
            ServerPlayNetworking.registerGlobalReceiver(AtlasPayloads.Travel.TYPE, cast(travel));
            ClientPlayNetworking.registerGlobalReceiver(AtlasPayloads.Found.TYPE, heard(found));
            ClientPlayNetworking.registerGlobalReceiver(AtlasPayloads.Company.TYPE, heard(company));
        }
        try (var all = Files.walk(FabricLoader.getInstance().getGameDir().resolve("atlas/servers"))) {
            check(all.anyMatch(f -> f.toString().replace('\\', '/').endsWith("minecraft/overworld/r.0.0.atlas")), "which is kept by the server's address");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload> ClientPlayNetworking.PlayPayloadHandler<T> heard(@Nullable Object handler) {
        return (ClientPlayNetworking.PlayPayloadHandler<T>) handler;
    }

    @SuppressWarnings("unchecked")
    private static <T> T cast(Object handler) { return (T) handler; }
}
