package dev.alan.mechanism.test;

import dev.alan.mechanism.Body;
import dev.alan.mechanism.Craft;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Jade;
import dev.alan.mechanism.Look;
import dev.alan.mechanism.Order;
import dev.alan.mechanism.Puppet;
import dev.alan.mechanism.Puppets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** What 50 puppets cost. A tick has 50 ms. */
public final class PuppetBenchGameTest extends PuppetTest {
    private static final int G = GROUND, MANY = 50;
    private static final List<Double> TICKS = Collections.synchronizedList(new ArrayList<>());

    @Override public void runTest(ClientGameTestContext context) {
        if (!wanted("puppet_bench")) return;
        this.context = context;
        long[] began = {0};
        ServerTickEvents.START_SERVER_TICK.register(server -> began[0] = System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(server -> TICKS.add((System.nanoTime() - began[0]) / 1e6));
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            prepare(server);
            server.runCommand("gamemode creative @p");
            server.runCommand("gamerule random_tick_speed 0");
            // Ten rows of five places with 12 blocks each, all around the player.
            for (int i = 0; i < MANY; i++) {
                BlockPos at = place(i);
                int x = at.getX(), z = at.getZ();
                switch (i % 5) {
                    case 0, 1 -> server.runCommand("fill " + x + " " + (G + 1) + " " + z + " " + (x + 7) + " " + (G + 6) + " " + (z + 7) + " stone");
                    case 2 -> {
                        server.runCommand("fill " + x + " " + G + " " + z + " " + (x + 7) + " " + G + " " + (z + 7) + " farmland[moisture=7]");
                        server.runCommand("fill " + x + " " + (G + 1) + " " + z + " " + (x + 7) + " " + (G + 1) + " " + (z + 7) + " wheat[age=7]");
                    }
                    case 3 -> { for (int t = 0; t < 4; t++) server.runCommand("place feature minecraft:oak " + (x + 1 + t % 2 * 5) + " " + (G + 1) + " " + (z + 1 + t / 2 * 5)); }
                    default -> {
                        server.runCommand("setblock " + x + " " + (G + 1) + " " + z + " barrel");
                        server.runCommand("setblock " + (x + 7) + " " + (G + 1) + " " + (z + 7) + " barrel");
                        for (int slot = 0; slot < 27; slot++) server.runCommand("item replace block " + x + " " + (G + 1) + " " + z + " container." + slot + " with bread 64");
                    }
                }
            }
            context.waitTicks(100);
            measure("no puppets");
            server.runOnServer(s -> {
                for (int i = 0; i < MANY; i++) {
                    BlockPos at = place(i).above();
                    Craft craft = i % 5 < 2 ? Craft.DIG : i % 5 == 2 ? Craft.GATHER : i % 5 == 3 ? Craft.FELL : Craft.CARRY;
                    Order order = craft == Craft.CARRY ? Order.NONE.with(Level.OVERWORLD, Optional.empty(), Optional.of(at.offset(7, 0, 7)), Optional.of(at)) : order(Frame.of(at, at.offset(7, 5, 7)));
                    Puppet puppet = Puppets.make(s.overworld(), at.offset(-2, 0, 3), 0, new Look(Body.BRONZE, craft, Jade.LAPIS));
                    puppet.order(order.withRest(true));
                }
            });
            context.waitTicks(60);
            measure("50 at rest");
            server.runOnServer(s -> { for (Puppet puppet : puppets(s)) puppet.order(puppet.order().withRest(false)); });
            measure("50 at work, the first 10 seconds");
            measure("50 at work, the next 10");
            context.takeScreenshot("fifty");
            measure("50 at work, and 10 more");
            System.out.println("[mechanism-bench] jobs: " + server.computeOnServer(s -> puppets(s).stream().collect(Collectors.groupingBy(p -> p.doing().getString(), Collectors.counting())).toString()));
            // All in one large area, the largest there is.
            server.runOnServer(s -> {
                BlockPos min = new BlockPos(-32, G - 2, -32);
                for (Puppet puppet : puppets(s)) {
                    puppet.order(Order.NONE);
                    Puppets.make(s.overworld(), puppet.blockPosition(), 0, new Look(Body.BRONZE, Craft.DIG, Jade.LAPIS)).order(order(Frame.of(min, min.offset(63, 63, 63))));
                    puppet.discard();
                }
            });
            measure("50 diggers in one area of 64 x 64 x 64, the first 10 seconds");
            measure("50 diggers in one area, the next 10");
        }
    }

    private static BlockPos place(int i) { return new BlockPos(i % 10 * 12 - 58, G, i / 10 * 12 + 4 - 28); }

    private void measure(String what) {
        TICKS.clear();
        context.waitTicks(200);
        double[] sorted = new ArrayList<>(TICKS).stream().mapToDouble(t -> t).sorted().toArray();
        System.out.println(String.format(Locale.ROOT, "[mechanism-bench] %s: mean %.2f ms, median %.2f, 95%% %.2f, longest %.2f, of %d ticks", what, Arrays.stream(sorted).average().orElse(0), sorted[sorted.length / 2], sorted[sorted.length * 95 / 100], sorted[sorted.length - 1], sorted.length));
    }
}
