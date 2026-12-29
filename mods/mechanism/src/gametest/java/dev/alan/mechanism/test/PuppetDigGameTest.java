package dev.alan.mechanism.test;

import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Kind;
import dev.alan.mechanism.MechanismStore;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Blocks;

/** The first puppet clears areas: nothing is lost, nothing outside is touched, and it never falls. */
public final class PuppetDigGameTest extends PuppetTest {
    private static final int G = GROUND;
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("puppet_dig")) world(this::hill);
        if (wanted("puppet_rock")) world(this::rock);
        if (wanted("puppet_ledge")) world(this::ledge);
        if (wanted("puppet_reload")) reload();
        if (wanted("puppet_rescue")) world(this::rescue);
    }

    private void world(Runnable part) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            prepare(server);
            server.runCommand("gamemode creative @p");
            part.run();
        }
    }

    /** A hill with all kinds of things in it. */
    private void hill() {
        for (String command : new String[] {
            "fill -2 " + (G + 1) + " 6 2 " + (G + 3) + " 10 stone",
            "setblock 0 " + (G + 3) + " 8 gravel", "setblock 1 " + (G + 2) + " 8 coal_ore", "setblock 2 " + (G + 2) + " 7 snow_block",
            "setblock -2 " + (G + 1) + " 10 obsidian", "setblock 2 " + (G + 1) + " 10 chest{Items:[{Slot:0b,id:\"minecraft:diamond\",count:7}]}",
            "setblock 0 " + (G + 4) + " 10 torch", "setblock 1 " + (G + 4) + " 10 sand",
            "setblock 4 " + (G + 1) + " 8 bookshelf", "setblock 3 " + (G + 1) + " 6 oak_fence"}) server.runCommand(command);
        // A door in the wall that is hidden in the hill when it is open.
        server.runCommand("fill -2 " + (G + 1) + " 6 -2 " + (G + 2) + " 6 bamboo_mosaic");
        int door = make(server, frame(-2, G + 1, 6, -2, G + 2, 6), Kind.SECRET, plan -> plan.withWay(net.minecraft.core.Direction.EAST).withDistance(1).withClose(0), UnaryOperator.identity());
        Frame area = frame(-2, G + 1, 6, 2, G + 4, 10);
        var before = around(server, area, 3);
        dig(server, area);
        finish(server, 3600);
        untouched(server, area, before);
        // 75 blocks of the hill: gravel, ore, snow, obsidian, chest and the two of the door are not stone, and neither do the two beside the door go.
        check(things(server).getOrDefault("cobblestone", 0) == 75 - 7 - 2, "all the cobblestone is there: " + things(server));
        check(things(server).getOrDefault("coal", 0) >= 1 && things(server).getOrDefault("snowball", 0) == 4 && things(server).getOrDefault("torch", 0) == 1 && things(server).getOrDefault("sand", 0) == 1
            && things(server).getOrDefault("gravel", 0) + things(server).getOrDefault("flint", 0) == 1, "and everything else");
        check(server.computeOnServer(s -> {
            var level = s.overworld();
            return level.getBlockState(new BlockPos(-2, G + 1, 10)).is(Blocks.OBSIDIAN) && level.getBlockEntity(new BlockPos(2, G + 1, 10)) instanceof Container chest && chest.countItem(net.minecraft.world.item.Items.DIAMOND) == 7
                && level.getBlockState(new BlockPos(-2, G + 2, 6)).is(Blocks.BAMBOO_MOSAIC) && MechanismStore.get(s).get(door) != null && level.getBlockState(new BlockPos(-1, G + 1, 6)).is(Blocks.STONE);
        }), "obsidian, the chest and the door are still there");
        check(server.computeOnServer(s -> puppet(s).blockPosition().distManhattan(s.getPlayerList().getPlayers().getFirst().blockPosition())) < 6, "it has gone home");
        clear(server);
        check(things(server).isEmpty(), "all is tidy");
    }

    /** In the middle of rock, where one can neither walk nor stand. */
    private void rock() {
        server.runCommand("fill 8 " + (G + 1) + " 4 19 " + (G + 8) + " 15 stone");
        Frame area = frame(11, G + 3, 7, 13, G + 5, 9);
        var before = around(server, area, 3);
        dig(server, area);
        finish(server, 3600);
        untouched(server, area, before);
        check(server.computeOnServer(s -> BlockPos.betweenClosedStream(area.min(), area.max()).allMatch(pos -> s.overworld().getBlockState(pos).isAir())), "the room is empty");
        check(things(server).equals(Map.of("cobblestone", 27)), "nothing is lost: " + things(server));
        clear(server);
    }

    /** A thin floor over an abyss, with a bank on one side only. */
    private void ledge() {
        server.runCommand("fill -12 " + (G + 1) + " -18 -6 " + (G + 12) + " -12 stone");
        server.runCommand("fill -5 " + (G + 12) + " -17 2 " + (G + 12) + " -14 stone");
        Frame area = frame(-5, G + 12, -17, 2, G + 12, -14);
        server.runCommand("tp @p -8.5 " + (G + 13) + " -14.5 -90 0");
        context.waitTicks(5);
        dig(server, area);
        double lowest = finish(server, 3600);
        check(lowest > G + 12.9, "it never falls: " + lowest);
        int left = server.computeOnServer(s -> (int) BlockPos.betweenClosedStream(area.min(), area.max()).filter(pos -> !s.overworld().getBlockState(pos).isAir()).count());
        check(left == 0, "the whole floor is gone: " + left);
        check(things(server).equals(Map.of("cobblestone", 32)), "nothing is lost: " + things(server));
        clear(server);
    }

    /** Leaving the world in the middle of the work. */
    private void reload() {
        Frame area = frame(-1, G + 1, 6, 2, G + 2, 9);
        TestWorldSave save;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            save = world.getWorldSave();
            prepare(server);
            server.runCommand("gamemode creative @p");
            server.runCommand("fill -1 " + (G + 1) + " 6 2 " + (G + 2) + " 9 stone");
            dig(server, area);
            for (int i = 0; i < 100 && things(server).getOrDefault("cobblestone", 0) < 10; i++) context.waitTicks(8);
        }
        try (TestSingleplayerContext world = save.open()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            int had = things(server).getOrDefault("cobblestone", 0), rest = server.computeOnServer(s -> (int) BlockPos.betweenClosedStream(area.min(), area.max()).filter(pos -> s.overworld().getBlockState(pos).is(Blocks.STONE)).count());
            check(had >= 10 && had + rest >= 32, "it still has what it had: " + had + ", and " + rest + " to go");
            finish(server, 2400);
            check(things(server).equals(Map.of("cobblestone", 32)), "it goes on where it was, and nothing is lost or there twice: " + things(server));
        }
    }

    /** Lava and the void. */
    private void rescue() {
        home(server);
        server.runCommand("fill 4 " + G + " 0 6 " + G + " 2 lava");
        dig(server, frame(0, G + 1, 6, 0, G + 1, 6));
        finish(server, 400);
        BlockPos home = server.computeOnServer(s -> puppet(s).blockPosition());
        server.runCommand("tp @e[type=mechanism:puppet] 5.5 " + (G + 1) + " 1.5");
        context.waitTicks(30);
        check(server.computeOnServer(s -> puppet(s).blockPosition()).equals(home), "out of the lava");
        server.runCommand("tp @e[type=mechanism:puppet] 5.5 -140 1.5");
        context.waitTicks(10);
        check(server.computeOnServer(s -> puppet(s).blockPosition()).equals(home), "and out of the void");
        server.runCommand("damage @e[type=mechanism:puppet,limit=1] 100 generic");
        context.waitTicks(2);
        check(server.computeOnServer(s -> puppet(s).isAlive()), "nothing hurts it");
        clear(server);
        // The bench takes two blocks and gives one item, whichever half is broken.
        for (int half = 0; half < 2; half++) {
            server.runCommand("setblock 1 " + (G + 1) + " 6 mechanism:puppet_bench[facing=north,part=left]");
            server.runCommand("setblock 0 " + (G + 1) + " 6 mechanism:puppet_bench[facing=north,part=right]");
            BlockPos pos = new BlockPos(half, G + 1, 6);
            server.runOnServer(s -> s.overworld().destroyBlock(pos, true));
            context.waitTicks(3);
            check(server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0, G + 1, 6)).isAir() && s.overworld().getBlockState(new BlockPos(1, G + 1, 6)).isAir()), "both halves are gone");
            check(things(server).equals(Map.of("puppet_bench", 1)), "and give one bench: " + things(server));
            clear(server);
        }
    }
}
