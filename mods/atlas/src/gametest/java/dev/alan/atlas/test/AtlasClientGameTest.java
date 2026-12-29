package dev.alan.atlas.test;

import dev.alan.atlas.client.AtlasConfig;
import dev.alan.atlas.client.MapSession;
import dev.alan.atlas.map.Column;
import dev.alan.atlas.map.MapStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.world.level.material.MapColor;

/** The map with no other mod around: what it records, that worlds stay apart, and that it is still there when a save is opened again. */
public final class AtlasClientGameTest extends MapTest {
    private static final byte RED = Column.of(MapColor.COLOR_RED.id, 0), GOLD = Column.of(MapColor.GOLD.id, 0);

    @Override public void runTest(ClientGameTestContext context) {
        if (!wanted("map", false)) return;
        this.context = context;
        TestWorldSave save;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            save = world.getWorldSave();
            records(world);
            otherWorlds(world);
            farAway(world);
        }
        again(save);
        secondSave();
        natural();
    }

    private void records(TestSingleplayerContext world) {
        var server = world.getServer();
        for (String command : new String[] {"gamemode creative @p", "time set noon", "gamerule spawn_mobs false"}) server.runCommand(command);
        settle();
        byte ground = look(3, 3);
        check(Column.color(ground) == MapColor.GRASS.id, "the grass around is on the map (" + ground + ")");
        check(look(5000, 5000) == Column.UNKNOWN, "far away is not");
        int y = context.computeOnClient(mc -> mc.player.getBlockY());
        server.runCommand("fill 2 " + (y - 1) + " 2 9 " + (y - 1) + " 9 minecraft:red_wool");
        settle();
        check(look(3, 3) == RED && look(9, 9) == RED && look(10, 10) == ground, "building shows on the map");
        server.runCommand("fill 2 " + (y + 4) + " 2 9 " + (y + 4) + " 9 minecraft:glass");
        settle();
        check(look(3, 3) == RED, "one can see through glass");
        server.runCommand("fill 12 " + y + " 12 14 " + y + " 14 minecraft:short_grass");
        settle();
        check(look(13, 13) == ground, "grass that grows on the ground does not hide it");
        // A tower to look at.
        server.runCommand("fill -20 " + (y - 1) + " -20 -10 " + (y + 6) + " -10 minecraft:stone");
        settle();
        context.takeScreenshot("atlas-flat");
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F3);
        context.waitTicks(3);
        context.takeScreenshot("atlas-hidden-by-f3");
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F3);
    }

    private void otherWorlds(TestSingleplayerContext world) {
        var server = world.getServer();
        go(world.getServer(), "minecraft:the_end", 0, 100, 0);
        server.runCommand("execute in minecraft:the_end run fill 2 120 2 9 120 9 minecraft:gold_block");
        settle();
        check(look(3, 3) == GOLD, "the End has a map of its own");
        check(look(400, 3) != RED, "and nothing from the overworld is on it");
        go(world.getServer(), "minecraft:the_nether", 0, 100, 0);
        check(look(3, 3) == Column.UNKNOWN, "the ceiling of the Nether is not recorded");
        go(world.getServer(), "minecraft:overworld", 0, 120, 0);
        settle();
        check(look(3, 3) == RED, "back in the overworld its map is back");
    }

    /** Leaves from there, so that what the map says about the start can only come from the file. */
    private void farAway(TestSingleplayerContext world) {
        world.getServer().runCommand("tp @p 3000 120 0");
        context.waitTicks(40);
        settle();
        check(Column.color(look(3000, 0)) == MapColor.GRASS.id, "the map goes on where the player went");
        check(memory() <= MapStore.KEPT, "few regions stay in memory");
    }

    private void again(TestWorldSave save) {
        Path folder = save.getSaveDirectory().resolve("atlas/minecraft");
        check(Files.isRegularFile(folder.resolve("overworld/r.0.0.atlas")) && Files.isRegularFile(folder.resolve("the_end/r.0.0.atlas")), "the maps lie in the save as soon as it is left: " + folder);
        check(context.computeOnClient(mc -> MapSession.current() == null), "and nothing is recorded any more");
        try (TestSingleplayerContext reopened = save.open()) {
            reopened.getConnection().waitForChunksRender();
            settle();
            check(context.computeOnClient(mc -> mc.level.getChunkSource().getChunk(0, 0, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false)) == null, "the start is not loaded");
            check(look(3, 3) == RED && look(3000, 0) != Column.UNKNOWN, "a save opened again has its map");
        }
    }

    private void secondSave() {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            settle();
            check(Column.color(look(3, 3)) == MapColor.GRASS.id && look(3000, 0) == Column.UNKNOWN, "another save starts with an empty map");
        }
    }

    /** Real terrain, to be looked at. */
    private void natural() {
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> s.setSeed("atlas")).create()) {
            world.getConnection().waitForChunksRender();
            for (String command : new String[] {"gamemode spectator @p", "time set noon", "tp @p 0 160 0"}) world.getServer().runCommand(command);
            context.waitTicks(100);
            settle();
            for (int blocks : new int[] {64, 128, 256}) {
                context.runOnClient(mc -> AtlasConfig.change(c -> c.withBlocks(blocks)));
                context.waitTicks(3);
                context.takeScreenshot("atlas-natural-" + blocks);
            }
            context.runOnClient(mc -> AtlasConfig.change(c -> AtlasConfig.DEFAULT));
            commands(world.getServer(), "atlas reveal");
            for (int i = 0; i < 200 && !(known(250, 250) && known(-250, -250) && known(250, -250)); i++) context.waitTicks(10);
            openMap();
            for (int i = 0; i < 5; i++) {
                painted();
                context.takeScreenshot("atlas-big-natural-" + i);
                context.runOnClient(mc -> mc.gui.screen().mouseScrolled(mc.gui.screen().width / 2.0, mc.gui.screen().height / 2.0, 0, -1));
            }
            context.runOnClient(mc -> { for (int i = 0; i < 3; i++) mc.gui.screen().mouseScrolled(mc.gui.screen().width / 2.0, mc.gui.screen().height / 2.0, 0, 1); });
            language("zh_tw");
            for (int[] size : new int[][] {{1920, 1080, 4}, {1920, 1080, 3}, {640, 480, 2}}) {
                window(size[0], size[1], size[2]);
                painted();
                context.takeScreenshot("atlas-big-zh-" + size[0] + "-" + size[2]);
            }
            window(854, 480, 0);
            language("en_us");
            closeScreen();
        }
    }

    private int memory() { return context.computeOnClient(mc -> MapSession.current().regionsInMemory().orTimeout(10, TimeUnit.SECONDS).join()); }
}
