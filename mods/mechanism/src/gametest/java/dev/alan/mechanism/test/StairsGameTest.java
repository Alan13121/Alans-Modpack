package dev.alan.mechanism.test;

import dev.alan.mechanism.Kind;
import dev.alan.mechanism.Mechanisms;
import dev.alan.mechanism.MovingBlocks;
import dev.alan.mechanism.Speed;
import dev.alan.mechanism.Steps;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;

/** A floor that becomes stairs: every step in its place, somebody on it, walls, and leaving the world on the way. */
public final class StairsGameTest extends MechanismTest {
    /** The floor above, over a room of five blocks. The stairs are the five by five in the middle of it. */
    private static final int FLOOR = GROUND + 6, DEEP = 5, SIDE = 2;

    private int id;
    private static volatile boolean watching;
    private static double high, low, jerk;
    private static int air;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("stairs")) world(this::steps);
        if (wanted("stairs_ride")) world(this::ride);
        if (wanted("stairs_reload")) reload();
    }

    private interface Scene { void run(TestServerContext server); }

    private void world(Scene scene) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            prepare(world.getServer());
            scene.run(world.getServer());
        }
    }

    private void room(TestServerContext server, UnaryOperator<dev.alan.mechanism.Mechanism.Plan> plan) {
        int m = MIDDLE;
        for (String command : new String[] {
            "fill -6 " + (GROUND + 1) + " " + (m - 6) + " 6 " + (FLOOR + 6) + " " + (m + 6) + " air",
            "fill -6 " + FLOOR + " " + (m - 6) + " 6 " + FLOOR + " " + (m + 6) + " spruce_planks",
            "fill -2 " + FLOOR + " " + (m - 2) + " 2 " + FLOOR + " " + (m + 2) + " oak_planks",
            "setblock 0 " + FLOOR + " " + m + " emerald_block",
            // On one step a barrel and a carpet, below another one a lantern.
            "setblock 2 " + (FLOOR + 1) + " " + (m + 2) + " red_carpet",
            "setblock -2 " + FLOOR + " " + (m + 2) + " barrel{Items:[{Slot:5b,id:\"minecraft:diamond\",count:9}]}",
            "setblock 2 " + (FLOOR - 1) + " " + m + " lantern[hanging=true]"}) server.runCommand(command);
        // What has fallen off when the last room was cleared away.
        context.waitTicks(3);
        server.runCommand("kill @e[type=item]");
        id = make(server, frame(-SIDE, FLOOR, m - SIDE, SIDE, FLOOR, m + SIDE), Kind.STAIRS, plan, UnaryOperator.identity());
        context.waitTicks(5);
    }

    private void want(TestServerContext server, boolean open) { server.runOnServer(s -> Mechanisms.want(s.overworld(), id, open, null)); }

    private void settle(TestServerContext server) {
        context.waitTicks(3);
        for (int i = 0; i < 400 && server.computeOnServer(s -> Mechanisms.moving(id)); i++) context.waitTick();
        context.waitTicks(8);
    }

    /** Whether every block is where its step belongs, and everything is there once. */
    private void placed(TestServerContext server, boolean open, int deep, String what) {
        var mechanism = get(server, id);
        String wrong = server.computeOnServer(s -> {
            var level = s.overworld();
            var text = new StringBuilder();
            int planks = 0, hidden = 0;
            for (BlockPos home : mechanism.frame().all()) {
                int step = Steps.of(mechanism.frame(), deep, mechanism.plan().turn(), home), far = open ? step : 0;
                BlockPos at = home.relative(mechanism.plan().way(), far);
                var state = level.getBlockState(at);
                boolean pillar = home.getX() == 0 && home.getZ() == MIDDLE, barrel = home.getX() == -2 && home.getZ() == MIDDLE + 2;
                if (at.getY() <= GROUND) {
                    hidden++;
                    if (state.is(Blocks.OAK_PLANKS) || state.is(Blocks.BARREL)) text.append(" in the ground ").append(at);
                } else if (pillar ? !state.is(Blocks.EMERALD_BLOCK) || step != 0 : barrel ? !(level.getBlockEntity(at) instanceof BarrelBlockEntity box) || box.getItem(5).getCount() != 9 : !state.is(Blocks.OAK_PLANKS)) text.append(' ').append(at).append(' ').append(state);
                if (home.getX() == 2 && home.getZ() == MIDDLE + 2 && at.getY() > GROUND && !level.getBlockState(at.above()).is(net.minecraft.tags.BlockTags.WOOL_CARPETS)) text.append(" no carpet at ").append(at.above());
            }
            for (BlockPos pos : BlockPos.betweenClosed(-6, GROUND - 6, MIDDLE - 6, 6, FLOOR + 12, MIDDLE + 6)) if (level.getBlockState(pos).is(Blocks.OAK_PLANKS)) planks++;
            if (planks + hidden < 23 || planks > 23) text.append(" planks ").append(planks).append(" hidden ").append(hidden);
            int lying = level.getEntitiesOfClass(ItemEntity.class, new AABB(-10, GROUND - 5, -10, 10, FLOOR + 10, 20)).size();
            if (lying > 0) text.append(" lying ").append(lying);
            return text.toString();
        });
        check(wrong.isEmpty(), what + wrong);
        check(mechanism.state().at() == (open ? deep : 0), what + ", and it knows");
    }

    private void lantern(TestServerContext server, int y, String what) {
        check(server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(2, y, MIDDLE)).is(Blocks.LANTERN)), what);
    }

    // --- places

    private void steps(TestServerContext server) {
        server.runCommand("gamemode creative @p");
        for (int turn = 0; turn < Steps.TURNS; turn += 3) {
            int now = turn;
            room(server, plan -> plan.withClose(0).withSpeed(Speed.FAST).withTurn(now));
            check(get(server, id).plan().distance() == DEEP, "as deep as the room is high");
            look(server, -3.4, FLOOR + 1, MIDDLE - 3.4, 0.5, FLOOR - 2.5, MIDDLE + 0.5);
            if (turn == 0) context.takeScreenshot("stairs-floor");
            want(server, true);
            if (turn == 0) {
                context.waitTicks(16);
                check(server.computeOnServer(s -> moving(s) != null), "on their way");
                context.takeScreenshot("stairs-moving");
            }
            settle(server);
            if (turn == 0) context.takeScreenshot("stairs-open");
            placed(server, true, DEEP, "turn " + turn + ": every block is on its step");
            int step = Steps.of(get(server, id).frame(), DEEP, turn, new BlockPos(2, FLOOR, MIDDLE));
            if (step < DEEP) lantern(server, FLOOR - 1 - step, "the lantern has come along");
            if (turn == 0) {
                look(server, 5.5, GROUND + 1, MIDDLE - 5.5, -1, GROUND + 3.5, MIDDLE);
                context.takeScreenshot("stairs-below");
            }
            want(server, false);
            settle(server);
            placed(server, false, DEEP, "turn " + turn + ": and flat again");
            lantern(server, FLOOR - 1, "the lantern hangs where it was");
            remove(server);
        }

        // Up instead of down.
        room(server, plan -> plan.withClose(0).withSpeed(Speed.FAST).withWay(Direction.UP));
        want(server, true);
        settle(server);
        placed(server, true, DEEP, "up: every block is on its step");
        look(server, -5.5, FLOOR + 3, MIDDLE - 5.5, 0, FLOOR + 3, MIDDLE);
        context.takeScreenshot("stairs-up");
        want(server, false);
        settle(server);
        placed(server, false, DEEP, "up: and flat again");
        remove(server);

        // Deeper than the room: the last steps are in the ground.
        room(server, plan -> plan.withClose(0).withSpeed(Speed.FAST).withDistance(8));
        want(server, true);
        settle(server);
        check(get(server, id).state().kept(), "some of them are in the ground");
        placed(server, true, 8, "into the ground");
        want(server, false);
        settle(server);
        placed(server, false, 8, "and out of the ground");
        remove(server);

        room(server, plan -> plan.withClose(0).withSpeed(Speed.FAST).withDistance(8).withInto(false));
        want(server, true);
        context.waitTicks(10);
        placed(server, false, 8, "it does not start if it must not go into the ground");
        remove(server);
    }

    private void remove(TestServerContext server) {
        // Only its owner's wish is needed; the blocks stay.
        server.runOnServer(s -> Mechanisms.remove(s.getPlayerList().getPlayers().getFirst(), id));
        context.waitTicks(3);
    }

    // --- riding

    /** Where a step is that goes this far, in the middle of its block. */
    private double[] on(TestServerContext server, int want) {
        var mechanism = get(server, id);
        for (BlockPos home : mechanism.frame().all()) {
            // Not on the carpet, and not on the barrel.
            if (Math.abs(home.getX()) == 2 && home.getZ() == MIDDLE + 2) continue;
            if (Steps.of(mechanism.frame(), mechanism.plan().distance(), mechanism.plan().turn(), home) == want) return new double[] {home.getX() + 0.5, home.getZ() + 0.5};
        }
        throw new AssertionError("no step " + want);
    }

    private double feet() { return context.computeOnClient(mc -> mc.player.getY()); }

    private void ride(TestServerContext server) {
        ClientTickEvents.END_LEVEL_TICK.register(level -> {
            var mc = net.minecraft.client.Minecraft.getInstance();
            MovingBlocks blocks = moving(mc);
            if (!watching || blocks == null || mc.player == null) return;
            if (!mc.player.onGround()) air++;
            high = Math.max(high, mc.player.getY());
            low = Math.min(low, mc.player.getY());
            jerk = Math.max(jerk, Math.abs(mc.player.getY() - mc.player.yo));
        });
        room(server, plan -> plan.withClose(0).withSpeed(Speed.MEDIUM));
        for (int step : new int[] {1, 3, DEEP}) {
            double[] at = on(server, step);
            trip(server, at[0], at[1], step, "on step " + step);
        }
        // With one foot on each of two steps, and with the pillar in the middle.
        var frame = get(server, id).frame();
        for (int x = -2; x < 2; x++) {
            int one = Steps.of(frame, DEEP, 0, new BlockPos(x, FLOOR, MIDDLE - 2)), two = Steps.of(frame, DEEP, 0, new BlockPos(x + 1, FLOOR, MIDDLE - 2));
            if (one != two) {
                trip(server, x + 1, MIDDLE - 1.5, Math.min(one, two), "between " + one + " and " + two);
                break;
            }
        }
        trip(server, 1, MIDDLE + 0.5, 0, "half on the pillar");

        // Whoever is below has to have room.
        double[] last = on(server, DEEP);
        server.runCommand("tp @p " + last[0] + " " + (GROUND + 1) + " " + last[1] + " 0 0");
        context.waitTicks(10);
        want(server, true);
        settle(server);
        context.waitTicks(20);
        placed(server, false, DEEP, "somebody stands below: it goes back");
        check(Math.abs(feet() - (GROUND + 1)) < 0.01 && context.computeOnClient(mc -> mc.player.getHealth()) == 20, "and nobody is hurt");

        // Up and down on foot, once around.
        server.runCommand("tp @p 5.5 " + (FLOOR + 1) + " 0.5 0 0");
        context.waitTicks(5);
        want(server, true);
        settle(server);
        placed(server, true, DEEP, "open without somebody in between");
        // A pig comes along as well.
        double[] at = on(server, 4);
        server.runCommand("summon pig " + at[0] + " " + (FLOOR - 3) + " " + at[1] + " {PersistenceRequired:1b}");
        server.runCommand("attribute @n[type=pig] minecraft:movement_speed base set 0");
        context.waitTicks(20);
        want(server, false);
        settle(server);
        placed(server, false, DEEP, "closed with a pig on it");
        double pig = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, new AABB(-6, GROUND, MIDDLE - 6, 6, FLOOR + 6, MIDDLE + 6)).getFirst().getY());
        check(Math.abs(pig - FLOOR - 1) < 0.01, "the pig stands on the floor, at " + pig);
    }

    private void trip(TestServerContext server, double x, double z, int step, String what) {
        server.runCommand("tp @p " + x + " " + (FLOOR + 1) + " " + z + " 0 30");
        context.waitTicks(10);
        for (boolean open : new boolean[] {true, false}) {
            high = -1000;
            low = 1000;
            jerk = air = 0;
            watching = true;
            want(server, open);
            settle(server);
            watching = false;
            double want = FLOOR + 1 - (open ? step : 0);
            System.out.println(String.format(Locale.ROOT, "[mechanism-test] %s %s: from %.3f to %.3f, at most %.3f in a tick, %d ticks in the air, now %.3f", what, open ? "down" : "up", high, low, jerk, air, feet()));
            check(Math.abs(feet() - want) < 0.01, what + ": " + (open ? "down" : "up") + " with it, at " + feet());
            check(air == 0 && jerk < 0.25 && context.computeOnClient(mc -> mc.player.getHealth()) == 20, what + ": without a jolt, and unhurt");
            placed(server, open, DEEP, what + ": all in place");
        }
    }

    // --- leaving

    private void reload() {
        TestWorldSave save;
        Path during, after;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            save = world.getWorldSave();
            prepare(server);
            room(server, plan -> plan.withClose(0).withSpeed(Speed.SLOW).withDistance(7));
            aboard(server, 3);
            want(server, true);
            context.waitTicks(20);
            check(server.computeOnServer(s -> moving(s) != null), "it is on its way");
            during = SafeGameTest.snapshot(server, save, "stairs-during");
            settle(server);
            placed(server, true, 7, "open");
            after = SafeGameTest.snapshot(server, save, "stairs-after");
            want(server, false);
            context.waitTicks(20);
        }
        reopened(save, false, "leaving while it closes");
        for (Path crash : new Path[] {during, after}) {
            SafeGameTest.replace(crash, save.getSaveDirectory());
            reopened(save, true, "after a crash " + crash.getFileName());
        }
    }

    private void aboard(TestServerContext server, int step) {
        double[] at = on(server, step);
        server.runCommand("tp @p " + at[0] + " " + (FLOOR + 1) + " " + at[1] + " 0 30");
        context.waitTicks(10);
    }

    private void reopened(TestWorldSave save, boolean open, String what) {
        try (TestSingleplayerContext world = save.open()) {
            world.getConnection().waitForChunksRender();
            context.waitTicks(10);
            var server = world.getServer();
            placed(server, open, 7, what);
            check(Math.abs(feet() - (FLOOR + 1 - (open ? 3 : 0))) < 0.01, what + ": the player stands on the step, at " + feet());
            want(server, !open);
            settle(server);
            placed(server, !open, 7, what + ": and it moves on");
            want(server, open);
            settle(server);
            placed(server, open, 7, what + ": and back");
        }
    }
}
