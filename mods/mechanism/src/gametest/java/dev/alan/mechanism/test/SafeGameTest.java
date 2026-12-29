package dev.alan.mechanism.test;

import dev.alan.mechanism.Speed;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Nothing gets lost and nothing twice: on the way, when somebody is in between, when the world is left on the way, and after a crash at any moment. */
public final class SafeGameTest extends MechanismTest {
    private static final int HEIGHT = 12;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("walls")) walls();
        if (!wanted("safe")) return;
        TestWorldSave save;
        Path before = null, during, after;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            save = world.getWorldSave();
            prepare(server);
            lift(server, Speed.FAST, HEIGHT);
            context.waitTicks(5);
            only(server, 0, "built");
            go(server);
            check(server.computeOnServer(s -> count(s, 0) + count(s, HEIGHT)) == 0, "on the way the blocks are nowhere else");
            rest();
            only(server, HEIGHT, "after going up");
            go(server);
            rest();
            only(server, 0, "after coming down");
            squeezed(server);

            // Three moments a crash could leave behind: the file is there but the chunks know nothing yet; all is on its way; it has arrived but the file is still there.
            aboard(server);
            before = snapshot(server, save, "before");
            context.runOnClient(mc -> {});
            go(server);
            context.waitTicks(12);
            during = snapshot(server, save, "during");
            copy(during.resolve("mechanism"), before.resolve("mechanism"));
            rest();
            after = snapshot(server, save, "after");
            copy(during.resolve("mechanism"), after.resolve("mechanism"));
            go(server);
            rest();
            // Leaving on the way.
            aboard(server);
            go(server);
            context.waitTicks(12);
        }
        try (TestSingleplayerContext world = save.open()) {
            world.getConnection().waitForChunksRender();
            context.waitTicks(10);
            only(world.getServer(), HEIGHT, "after leaving on the way");
            feet(HEIGHT, "after leaving on the way");
        }
        for (Path crash : new Path[] {before, during, after}) {
            replace(crash, save.getSaveDirectory());
            String what = "after a crash " + crash.getFileName();
            try (TestSingleplayerContext world = save.open()) {
                world.getConnection().waitForChunksRender();
                context.waitTicks(10);
                only(world.getServer(), HEIGHT, what);
                if (crash == during) feet(HEIGHT, what);
            }
            try (var files = Files.list(save.getSaveDirectory().resolve("mechanism/moves"))) {
                check(files.findAny().isEmpty(), what + ": no file is left once all is saved");
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    /** Doors that are inside a wall are nowhere in the world, so they need the same care. */
    private void walls() {
        TestWorldSave save;
        int id;
        Path during, after;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            save = world.getWorldSave();
            prepare(server);
            server.runCommand("fill -6 -60 6 6 -57 6 stone_bricks");
            server.runCommand("fill 0 -60 6 1 -59 6 oak_planks");
            server.runCommand("setblock 1 -60 6 barrel{Items:[{Slot:5b,id:\"minecraft:diamond\",count:9}]}");
            id = make(server, frame(0, -60, 6, 1, -59, 6), dev.alan.mechanism.Kind.SLIDE, plan -> plan.withClose(0).withSpeed(Speed.SLOW), java.util.function.UnaryOperator.identity());
            check(door(server) == 3 + 9, "a door with a barrel in it");
            want(server, id, true);
            context.waitTicks(15);
            check(door(server) == 0, "it is on its way");
            during = snapshot(server, save, "door-during");
            settle(server, id);
            check(door(server) == 0 && get(server, id).state().kept(), "all of it is inside the wall");
            after = snapshot(server, save, "door-after");
            want(server, id, false);
            context.waitTicks(15);
        }
        reopened(save, id, false, "leaving while it comes out");
        // The moment of the crash decides nothing: it is open afterwards, once.
        for (Path crash : new Path[] {during, after}) {
            replace(crash, save.getSaveDirectory());
            reopened(save, id, true, "after a crash " + crash.getFileName());
        }
    }

    private void want(TestServerContext server, int id, boolean open) { server.runOnServer(s -> dev.alan.mechanism.Mechanisms.want(s.overworld(), id, open, null)); }

    private void settle(TestServerContext server, int id) {
        context.waitTicks(3);
        for (int i = 0; i < 300 && server.computeOnServer(s -> dev.alan.mechanism.Mechanisms.moving(id)); i++) context.waitTick();
        context.waitTicks(3);
    }

    /** Planks and diamonds where the door is when it is closed. */
    private static int door(TestServerContext server) {
        return server.computeOnServer(s -> {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(-8, -62, 4, 8, -55, 8)) if (s.overworld().getBlockState(pos).is(Blocks.OAK_PLANKS)) count++;
            return count + (s.overworld().getBlockEntity(new BlockPos(1, -60, 6)) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel ? barrel.getItem(5).getCount() : 0);
        });
    }

    private void reopened(TestWorldSave save, int id, boolean open, String what) {
        try (TestSingleplayerContext world = save.open()) {
            world.getConnection().waitForChunksRender();
            context.waitTicks(10);
            var server = world.getServer();
            check(get(server, id).open() == open && door(server) == (open ? 0 : 12), what + ": it is " + (open ? "open" : "closed") + ", with " + door(server) + " to be seen");
            want(server, id, !open);
            settle(server, id);
            check(door(server) == (open ? 12 : 0), what + ": and moves on as if nothing had been, with " + door(server) + " to be seen");
            if (!open) return;
            want(server, id, true);
            settle(server, id);
            check(door(server) == 0, what + ": again and again");
        }
    }

    private void aboard(TestServerContext server) {
        server.runCommand("tp @p 0.5 " + (GROUND + 1) + " " + (MIDDLE + 0.5) + " 0 0");
        context.waitTicks(10);
    }

    private void feet(int floor, String what) {
        double y = context.computeOnClient(mc -> mc.player.getY());
        check(Math.abs(y - (GROUND + 1 + floor)) < 0.01 && context.computeOnClient(mc -> mc.player.getHealth()) == 20, what + ": the player stands on it, at " + y);
    }

    /** How much of the platform is there: the jade in the middle, the lanterns and what the chest holds. */
    private static int count(net.minecraft.server.MinecraftServer server, int floor) {
        var level = server.overworld();
        int y = GROUND + floor, count = 0;
        if (level.getBlockState(new BlockPos(0, y, MIDDLE)).is(Blocks.EMERALD_BLOCK)) count++;
        for (int x = -2; x <= 2; x += 4) for (int z = -2; z <= 2; z += 4) if (level.getBlockState(new BlockPos(x, y + 2, MIDDLE + z)).is(Blocks.SOUL_LANTERN)) count++;
        if (level.getBlockEntity(new BlockPos(-2, y + 1, MIDDLE)) instanceof ChestBlockEntity chest) count += chest.getItem(0).getCount() + chest.getItem(13).getCount();
        return count;
    }

    private void only(TestServerContext server, int floor, String what) {
        int here = server.computeOnServer(s -> count(s, floor)), there = server.computeOnServer(s -> count(s, HEIGHT - floor));
        int lying = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(-10, GROUND - 5, -10, 10, GROUND + 30, 20)).size());
        check(here == 1 + 4 + 7 + 64 && there == 0 && lying == 0, what + ": all of it once and in one place (" + here + " here, " + there + " there, " + lying + " on the ground)");
    }

    private void squeezed(TestServerContext server) {
        aboard(server);
        // Room for the platform, but not for somebody on it.
        server.runCommand("setblock 0 " + (GROUND + HEIGHT + 2) + " " + MIDDLE + " minecraft:stone");
        go(server);
        rest();
        only(server, 0, "with somebody in between it comes back");
        feet(0, "with somebody in between");
        server.runCommand("setblock 0 " + (GROUND + HEIGHT + 2) + " " + MIDDLE + " minecraft:air");
        // Something in the way of the platform itself.
        server.runCommand("setblock 1 " + (GROUND + 8) + " " + MIDDLE + " minecraft:stone");
        ask(server);
        context.waitTicks(5);
        check(server.computeOnServer(s -> moving(s) == null), "it does not start when something is in the way");
        only(server, 0, "blocked");
        server.runCommand("setblock 1 " + (GROUND + 8) + " " + MIDDLE + " minecraft:air");
    }

    // --- crashes

    private static Path snapshot(TestServerContext server, TestWorldSave save, String name) {
        Path from = save.getSaveDirectory(), to = from.resolveSibling(from.getFileName() + "-snapshots").resolve(name);
        server.runOnServer(s -> {
            s.saveEverything(true, true, true);
            copy(from, to);
        });
        return to;
    }

    private static void copy(Path from, Path to) {
        if (!Files.exists(from)) throw new AssertionError(from + " is not there");
        try (var files = Files.walk(from)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                if (file.getFileName().toString().equals("session.lock")) continue;
                Path target = to.resolve(from.relativize(file).toString());
                if (Files.isDirectory(file)) Files.createDirectories(target);
                else Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The save is the test's own; everything in it is replaced. */
    private static void replace(Path from, Path to) {
        for (String folder : new String[] {"dimensions", "region", "entities", "poi", "data", "players", "playerdata", "mechanism"}) {
            Path old = to.resolve(folder);
            if (!Files.exists(old)) continue;
            try (var files = Files.walk(old)) {
                for (Path file : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(file);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        copy(from, to);
    }
}
