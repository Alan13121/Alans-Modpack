package dev.alan.mechanism.test;

import dev.alan.mechanism.Moves;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** How long it takes to turn 4096 blocks into moving ones and back. A tick has 50 ms. */
public final class BenchGameTest extends MechanismTest {
    private static final List<Double> TICKS = Collections.synchronizedList(new ArrayList<>());
    private static final List<Long> FRAMES = Collections.synchronizedList(new ArrayList<>());

    @Override public void runTest(ClientGameTestContext context) {
        if (!wanted("bench")) return;
        this.context = context;
        long[] began = {0};
        ServerTickEvents.START_SERVER_TICK.register(server -> began[0] = System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(server -> TICKS.add((System.nanoTime() - began[0]) / 1e6));
        LevelRenderEvents.END_MAIN.register(frame -> FRAMES.add(System.nanoTime()));
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            prepare(server);
            // As many frames as it can, not as many as the screen shows.
            context.runOnClient(mc -> {
                mc.options.enableVsync().set(false);
                mc.options.framerateLimit().set(260);
            });
            server.runCommand("gamemode creative @p");
            cube(server);
            context.waitTicks(60);
            world.getConnection().waitForChunksRender();
            frames("resting");
            measure(world, "4096 plain blocks", 6);
            context.takeScreenshot("cube");
            // Every fourth layer chests, each with something in it.
            for (int y = 2; y < 16; y += 4) server.runCommand("fill -8 " + (GROUND + 1 + y) + " 6 7 " + (GROUND + 1 + y) + " 21 minecraft:barrel{Items:[{Slot:0b,id:\"minecraft:diamond\",count:64},{Slot:9b,id:\"minecraft:stick\",count:5}]}");
            context.waitTicks(40);
            frames("resting with barrels");
            measure(world, "3072 plain blocks and 1024 full barrels", 5);
            context.runOnClient(mc -> mc.options.enableVsync().set(true));
            measure(world, "the same with vertical sync", 2);
        }
    }

    private void measure(TestSingleplayerContext world, String what, int times) {
        var all = new ArrayList<Moves.Times>();
        var starts = new ArrayList<Double>();
        for (int i = 0; i < times; i++) {
            TICKS.clear();
            go(world.getServer());
            context.waitTicks(20);
            if (i == times - 1) {
                frames("moving " + what);
                context.takeScreenshot("cube-moving");
            }
            rest();
            starts.add(Collections.max(new ArrayList<>(TICKS)));
            all.add(world.getServer().computeOnServer(server -> Moves.times()));
            if (i == 0) world.getConnection().waitForChunksRender();
        }
        line(what + ", check", all, Moves.Times::check);
        line(what + ", take", all, Moves.Times::take);
        line(what + ", write to disk", all, Moves.Times::write);
        line(what + ", remove", all, Moves.Times::remove);
        line(what + ", whole start", all, t -> t.check() + t.take() + t.write() + t.remove());
        line(what + ", place", all, Moves.Times::place);
        System.out.println("[mechanism-bench] " + what + ", longest server tick of each ride: " + starts.stream().map(t -> String.format(Locale.ROOT, "%.1f", t)).toList());
    }

    private static void line(String what, List<Moves.Times> all, ToDoubleFunction<Moves.Times> part) {
        double[] sorted = all.stream().mapToDouble(part).sorted().toArray();
        System.out.println(String.format(Locale.ROOT, "[mechanism-bench] %s: first %.1f ms, median %.1f, worst %.1f %s", what, part.applyAsDouble(all.getFirst()), sorted[sorted.length / 2], sorted[sorted.length - 1],
            Arrays.toString(all.stream().mapToDouble(part).map(t -> Math.round(t * 10) / 10.0).toArray())));
    }

    private void frames(String what) {
        FRAMES.clear();
        context.waitTicks(20);
        var frames = new ArrayList<>(FRAMES);
        if (frames.size() < 2) return;
        System.out.println(String.format(Locale.ROOT, "[mechanism-bench] %s: %d frames in 20 ticks, %.2f ms each", what, frames.size(), (frames.getLast() - frames.getFirst()) / 1e6 / (frames.size() - 1)));
    }
}
