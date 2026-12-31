package dev.alan.atlas.test;

import dev.alan.atlas.client.AtlasConfig;
import dev.alan.atlas.client.BigMapScreen;
import dev.alan.atlas.client.MapCost;
import dev.alan.atlas.client.MiniMapHud;
import dev.alan.atlas.map.Caves;
import java.nio.file.Files;
import java.util.Arrays;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/**
 * Together with the other mods, which only happens with {@code ATLAS_WITH_MODS=1 ./gradlew :mods:atlas:runClientGameTest}: a picture with
 * everything on the screen at once, and the worlds only they have. {@code ATLAS_PART=bench} flies 1000 blocks on a sword at full speed, again and again, with
 * and without the map, and prints how long the frames took.
 */
public final class AtlasWithModsGameTest extends MapTest {
    private static final int DISTANCE = 1000, HEIGHT = 220, VIEW = 12;
    private static final long[] FRAMES = new long[1 << 20];
    private static int frames;
    private static boolean counting;

    private TestSingleplayerContext world;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("overlays", true)) overlays();
        if (wanted("worlds", true)) worlds();
        if (wanted("bench", true)) bench();
    }

    private void overlays() {
        try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> s.setSeed("atlas")).create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            commands("gamemode survival", "time set noon", // Without their particles, which would drift right in front of the eye.
                "effect give @s minecraft:speed 1000 0 true", "effect give @s minecraft:regeneration 1000 0 true",
                "shapeshift unlockall", "cultivation path cultivation:sword", "cultivation realm 4", "cultivation mastery 12000", "give @s minecraft:diamond_sword",
                "bossbar add atlas:one \"One\"", "bossbar set atlas:one players @s", "bossbar add atlas:two \"Two\"", "bossbar set atlas:two players @s",
                "scoreboard objectives add test dummy \"Scores\"", "scoreboard objectives setdisplay sidebar test", "scoreboard players set @s test 5",
                "title @s title \"Title\"", "title @s actionbar \"Action bar\"", "say one line of chat", "say another line of chat");
            context.waitTicks(15);
            for (String language : new String[] {"en_us", "zh_tw"}) {
                language(language);
                commands("say one line of chat", "say another line of chat", "title @s title \"Title\"", "title @s actionbar \"Action bar\"");
                context.waitTicks(10);
                // Full HD in the scale the game picks itself, the test's own small window, and one so narrow that the map has to shrink.
                for (int[] window : new int[][] {{1920, 1080, 4}, {1920, 1080, 3}, {854, 480, 2}, {640, 480, 2}}) {
                    context.getInput().resizeWindow(window[0], window[1]);
                    context.runOnClient(mc -> {
                        mc.options.guiScale().set(window[2]);
                        mc.resizeGui();
                    });
                    context.waitTicks(3);
                    context.takeScreenshot("atlas-overlays-" + language + "-" + window[0] + "-" + window[2]);
                }
            }
            // The map in the corner of cultivation's plaque: that one moves up, and the form's lines with it.
            context.getInput().resizeWindow(1920, 1080);
            config(c -> c.withCorner(AtlasConfig.Corner.BOTTOM_LEFT));
            context.waitTicks(5);
            context.takeScreenshot("atlas-overlays-corner");
            config(c -> AtlasConfig.DEFAULT);
            context.getInput().resizeWindow(854, 480);
            context.runOnClient(mc -> {
                mc.options.guiScale().set(0);
                mc.resizeGui();
            });
        }
    }

    /** Two mine worlds, the grotto and a secret realm; and quests. */
    private void worlds() {
        TestWorldSave save;
        try (var world = context.worldBuilder().create()) {
            this.world = world;
            save = world.getWorldSave();
            world.getConnection().waitForChunksRender();
            commands("gamemode creative", "time set noon", "gamerule spawn_mobs false", "difficulty peaceful", "cultivation path cultivation:sword", "cultivation realm 1");
            settle();
            check(!quest("ch8/open_map") && !quest("ch8/first_marker") && !quest("ch8/death_point"), "no quest is done yet");
            openMap();
            double[] at = onMap(20, 20);
            click(at[0], at[1], com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
            press("Save");
            closeScreen();
            context.waitTicks(5);
            check(quest("ch8/open_map") && quest("ch8/first_marker") && !quest("ch8/death_point"), "opening the map and placing a marker are noticed");
            commands("gamerule immediate_respawn true", "kill");
            context.waitTicks(80);
            // Where one dies is where one comes back to in this small world, unless it is further away.
            if (!quest("ch8/death_point")) {
                var death = markers().all().getLast();
                commands("tp @s " + death.x() + " " + death.y() + " " + death.z());
                context.waitTicks(40);
            }
            check(quest("ch8/death_point"), "and so is coming back to the place of a death");

            var first = mineWorld();
            commands("mineworld leave");
            inWorld("minecraft:overworld");
            var second = mineWorld();
            check(!first.equals(second), "two mine worlds: " + first + ", " + second);
            sights();
            openMap();
            check(context.computeOnClient(mc -> ((BigMapScreen) mc.gui.screen()).worlds().stream().filter(w -> w.dimension.identifier().getNamespace().equals("mineworld")).count()) == 2, "each of them has a map");
            context.runOnClient(mc -> ((BigMapScreen) mc.gui.screen()).select(((BigMapScreen) mc.gui.screen()).worlds().stream().filter(w -> w.dimension.identifier().toString().equals(first)).findFirst().orElseThrow()));
            painted();
            context.takeScreenshot("atlas-first-mine-world");
            closeScreen();
            commands("mineworld leave");
            inWorld("minecraft:overworld");

            commands("cultivation grotto");
            inWorld("cultivation:grotto");
            settle();
            check(view() == Caves.SURFACE && known(position()[0], position()[1]), "the grotto is mapped from above");
            context.takeScreenshot("atlas-grotto");
            openMap();
            context.takeScreenshot("atlas-big-grotto");
            closeScreen();
            commands("cultivation grotto");
            inWorld("minecraft:overworld");

            commands("tp @s 100 -60 100 0 0");
            context.waitTicks(20);
            int[] inside = realm();
            context.takeScreenshot("atlas-secret-realm");
            openMap();
            context.takeScreenshot("atlas-big-secret-realm");
            closeScreen();
            commands("execute in minecraft:overworld run tp @s 100 -60 100 0 0");
            inWorld("minecraft:overworld");
            openMap();
            check(context.computeOnClient(mc -> ((BigMapScreen) mc.gui.screen()).worlds().stream().noneMatch(w -> w.dimension.identifier().getPath().equals("secret_realm"))), "a secret realm cannot be looked at from outside");
            closeScreen();
            // The same realm again, from the same gate. Only what is around the entrance may be known.
            context.runOnClient(mc -> MiniMapHud.enabled = false);
            commands("tp @s ^ ^1 ^6");
            inWorld("cultivation:secret_realm");
            check(!known(inside[0], inside[1]) && markers().all().isEmpty(), "and has to be found out anew every time");
            context.runOnClient(mc -> MiniMapHud.enabled = true);
        }
        var folder = save.getSaveDirectory().resolve("atlas");
        check(Files.isDirectory(folder.resolve("mineworld/w1")) && Files.isDirectory(folder.resolve("mineworld/w2")) && Files.isDirectory(folder.resolve("cultivation/grotto"))
            && !Files.exists(folder.resolve("cultivation/secret_realm")), "every world has its folder, but not the secret realm");
    }

    private boolean quest(String id) {
        return world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAdvancements().getOrStartProgress(
            s.getAdvancements().get(Identifier.fromNamespaceAndPath("guide", id))).isDone());
    }

    private int[] position() { return context.computeOnClient(mc -> new int[] {mc.player.getBlockX(), mc.player.getBlockZ()}); }

    private String mineWorld() {
        commands("mineworld new");
        context.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getNamespace().equals("mineworld") && mc.gui.screen() == null, 1200);
        context.waitTicks(40);
        world.getConnection().waitForChunksRender();
        settle();
        int[] at = position();
        check(view() != Caves.SURFACE && !known(at[0], at[1]) && floors(at[0], at[1]).length > 0, "a mine world is a map of caves");
        String name = context.computeOnClient(mc -> mc.level.dimension().identifier().toString());
        context.takeScreenshot("atlas-" + name.replace(':', '-'));
        return name;
    }

    private int[] realm() {
        commands("cultivation secret fire 1 gallery");
        context.waitTicks(100);
        // Into the doorway of the gate six blocks ahead.
        commands("tp @s ^ ^1 ^6");
        inWorld("cultivation:secret_realm");
        settle();
        int[] at = position();
        check(known(at[0], at[1]), "a secret realm is on the map while one is there");
        return at;
    }

    /** Real caves, to be looked at. */
    private void sights() {
        for (String biome : new String[] {"crystal_cave", "ore_nest"}) {
            commands("mineworld biome " + biome);
            context.waitTicks(40);
            settle();
            // In solid rock the command digs a room of 3x3 blocks, which the arrow hides on the picture.
            int[] at = position();
            check(floors(at[0], at[1]).length > 0, "the cave one is in is on the map: " + biome);
            context.takeScreenshot("atlas-cave-" + biome);
        }
        openMap();
        context.takeScreenshot("atlas-big-mine-world");
        closeScreen();
    }

    private void bench() {
        LevelRenderEvents.END_MAIN.register(c -> { if (counting && frames < FRAMES.length) FRAMES[frames++] = System.nanoTime(); });
        int view = context.computeOnClient(mc -> mc.options.renderDistance().get()), limit = context.computeOnClient(mc -> mc.options.framerateLimit().get());
        boolean vsync = context.computeOnClient(mc -> mc.options.enableVsync().get());
        try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> s.setSeed("atlas")).create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            context.runOnClient(mc -> {
                mc.options.renderDistance().set(VIEW);
                mc.options.framerateLimit().set(260);
                mc.options.enableVsync().set(false);
            });
            commands("gamemode survival", "time set noon", "difficulty peaceful", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false",
                "cultivation path cultivation:sword", "cultivation realm 4", "cultivation mastery 12000", "give @s minecraft:diamond_sword");
            context.waitTicks(40);
            KeyMapping flight = context.computeOnClient(mc -> Arrays.stream(mc.options.keyMappings).filter(k -> k.getName().equals("key.cultivation.art_1")).findFirst().orElseThrow());
            context.getInput().pressKey(flight);
            context.waitTicks(20);
            check(context.computeOnClient(mc -> mc.player.getAbilities().flying && mc.player.getAbilities().getFlyingSpeed() == 0.1f), "on the flying sword");
            commands("tp @s 0 " + HEIGHT + " 0");
            MiniMapHud.enabled = false;
            fly("generating", true);
            // Each kind of flight once in each direction, and neither always first.
            fly("without map, east to west", false);
            MiniMapHud.enabled = true;
            fly("with map, west to east", true);
            fly("with map, east to west", false);
            MiniMapHud.enabled = false;
            fly("without map, west to east", true);
            MiniMapHud.enabled = true;
            context.waitTicks(40);
            context.takeScreenshot("atlas-after-flight");
        } finally {
            context.runOnClient(mc -> {
                mc.options.renderDistance().set(view);
                mc.options.framerateLimit().set(limit);
                mc.options.enableVsync().set(vsync);
            });
        }
    }

    private void fly(String what, boolean east) {
        // The map may have a backlog from the flight before, and the chunks around have to be there.
        context.waitTicks(100);
        context.getInput().lookAt(east ? -90 : 90, 10);
        context.getInput().holdKey(o -> o.keyUp);
        context.getInput().holdKey(o -> o.keySprint);
        context.runOnClient(mc -> {
            MapCost.take();
            frames = 0;
            counting = true;
        });
        int ticks = context.waitFor(mc -> east ? mc.player.getX() >= DISTANCE : mc.player.getX() <= 0, 20 * 180);
        var cost = context.computeOnClient(mc -> {
            counting = false;
            return MapCost.take();
        });
        context.getInput().releaseKey(o -> o.keySprint);
        context.getInput().releaseKey(o -> o.keyUp);
        long[] times = new long[frames - 1];
        for (int i = 0; i < times.length; i++) times[i] = FRAMES[i + 1] - FRAMES[i];
        double mean = Arrays.stream(times).average().orElse(0) / 1e6;
        int late = 0;
        for (long time : times) if (time > 33_000_000) late++;
        Arrays.sort(times);
        System.out.printf("[atlas-bench] %s: %d ticks (%.1f blocks/s), %d frames, mean %.3f ms, median %.3f, p99 %.3f, p99.9 %.3f, worst %.1f, over 33 ms: %d%n",
            what, ticks, DISTANCE * 20.0 / ticks, times.length, mean, at(times, 0.5), at(times, 0.99), at(times, 0.999), at(times, 1), late);
        System.out.printf("[atlas-bench]   map on the main thread: %.4f ms per frame (reading %.4f, drawing %.4f), worst reading %.2f ms in a tick, worst drawing %.2f ms in a frame%n",
            (cost.reading() + cost.drawing()) / 1e6 / times.length, cost.reading() / 1e6 / times.length, cost.drawing() / 1e6 / times.length, cost.worstReading() / 1e6, cost.worstDrawing() / 1e6);
    }

    private static double at(long[] sorted, double part) { return sorted[(int) Math.min(sorted.length - 1, sorted.length * part)] / 1e6; }

    private void commands(String... commands) {
        for (String command : commands) world.getServer().runCommand("execute as @p at @s run " + command);
    }
}
