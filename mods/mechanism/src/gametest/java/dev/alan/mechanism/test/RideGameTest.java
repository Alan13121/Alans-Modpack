package dev.alan.mechanism.test;

import dev.alan.mechanism.Speed;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;

/** Rides the platform at every speed and measures, each tick and each frame, how far everybody is from the floor they stand on. */
public final class RideGameTest extends MechanismTest {
    private static final int HEIGHT = 24;

    /** What happened during one ride. */
    private static final class Log {
        /** Distance of the feet from the floor, at the end of each tick and as drawn in each frame. */
        double tick, frame, camera = Double.NaN, cameraLow = Double.MAX_VALUE, cameraHigh = -Double.MAX_VALUE, pig, item, fastest;
        int ticks, frames, air;
        final List<Float> parts = new ArrayList<>();
    }

    private static volatile Log log;
    private static double base;

    @Override public void runTest(ClientGameTestContext context) {
        boolean slow = wanted("slow"), medium = wanted("medium"), fast = wanted("fast"), moves = wanted("moves");
        if (!slow && !medium && !fast && !moves) return;
        this.context = context;
        ClientTickEvents.END_LEVEL_TICK.register(level -> {
            Log log = RideGameTest.log;
            var mc = net.minecraft.client.Minecraft.getInstance();
            var blocks = moving(mc);
            if (log == null || blocks == null || mc.player == null) return;
            log.ticks++;
            if (!mc.player.onGround()) log.air++;
            log.tick = Math.max(log.tick, Math.abs(mc.player.getY() - base - blocks.offset()));
            log.frame = Math.max(log.frame, Math.abs(mc.player.yo - base - blocks.previousOffset()));
            log.fastest = Math.max(log.fastest, Math.abs(blocks.offset() - blocks.previousOffset()));
            for (Entity e : level.entitiesForRendering()) {
                double off = Math.max(Math.abs(e.getY() - base - blocks.offset()), Math.abs(e.yo - base - blocks.previousOffset()));
                if (e instanceof Pig) {
                    if (off > 0.05 && log.pig <= 0.05) System.out.println("[mechanism-ride] stray " + e + " on ground " + e.onGround() + " previous " + e.yo + ", floor " + (base + blocks.offset()) + " after " + blocks.elapsed());
                    log.pig = Math.max(log.pig, off);
                }
                else if (e instanceof ItemEntity) {
                    if (off > 0.05 && log.item <= 0.05) System.out.println("[mechanism-ride] stray " + e + " on ground " + e.onGround() + " no physics " + e.noPhysics + " previous " + e.yo + ", floor " + (base + blocks.offset()) + " after " + blocks.elapsed());
                    log.item = Math.max(log.item, off);
                }
            }
        });
        LevelExtractionEvents.END_EXTRACTION.register(frame -> {
            Log log = RideGameTest.log;
            var mc = net.minecraft.client.Minecraft.getInstance();
            var blocks = moving(mc);
            if (log == null || blocks == null) return;
            float part = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            double eye = mc.gameRenderer.mainCamera().position().y - blocks.offset(part) - base;
            log.frames++;
            if (!log.parts.contains(part)) log.parts.add(part);
            log.cameraLow = Math.min(log.cameraLow, eye);
            log.cameraHigh = Math.max(log.cameraHigh, eye);
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            prepare(world.getServer());
            if (slow) still(world.getServer(), Speed.SLOW);
            if (medium) still(world.getServer(), Speed.MEDIUM);
            if (fast) still(world.getServer(), Speed.FAST);
            if (moves) moves(world.getServer());
        }
    }

    private float health() { return context.computeOnClient(mc -> mc.player.getHealth()); }

    private void aboard(TestServerContext server, double x, double z) {
        server.runCommand("tp @p " + x + " " + (GROUND + 1) + " " + z + " 0 20");
        context.waitTicks(10);
    }

    private Log ride(TestServerContext server, Runnable meanwhile) {
        // What moving blocks tell is how far they are from home.
        base = GROUND + 1;
        log = new Log();
        go(server);
        meanwhile.run();
        rest();
        Log done = log;
        log = null;
        return done;
    }

    private void still(TestServerContext server, Speed speed) {
        home(server);
        server.runCommand("kill @e[type=!player]");
        // What the pig of the last round has dropped.
        context.waitTicks(25);
        server.runCommand("kill @e[type=item]");
        lift(server, speed, HEIGHT);
        aboard(server, 0.5, MIDDLE + 0.5);
        server.runCommand("summon pig 1.5 " + (GROUND + 1) + " " + (MIDDLE + 1.5) + " {NoAI:0b,PersistenceRequired:1b}");
        // Things on the ground only look around every fourth tick, each at a different one.
        for (int i = 0; i < 4; i++) server.runCommand("summon item " + (-1 + i * 0.4) + " " + (GROUND + 1) + " " + (MIDDLE + 1.5) + " {Item:{id:\"minecraft:stick\",count:1},PickupDelay:32767}");
        server.runCommand("attribute @n[type=pig] minecraft:movement_speed base set 0");
        context.waitTicks(20);
        for (boolean up : new boolean[] {true, false}) {
            Log log = ride(server, () -> {});
            System.out.println(String.format(Locale.ROOT, "[mechanism-ride] %s %s: fastest %.2f blocks/s, %d ticks, %d in the air, feet off by %.9f (tick) %.9f (previous), %d frames at %d partial ticks, camera sways %.9f, pig %.6f, item %.6f",
                speed.getSerializedName(), up ? "up" : "down", log.fastest * 20, log.ticks, log.air, log.tick, log.frame, log.frames, log.parts.size(), log.cameraHigh - log.cameraLow, log.pig, log.item));
            double y = context.computeOnClient(mc -> mc.player.getY());
            check(y == (up ? GROUND + 1 + HEIGHT : GROUND + 1), speed.getSerializedName() + ": arrives with the platform, at " + y);
            check(log.tick < 1e-6 && log.frame < 1e-6, speed.getSerializedName() + ": the feet never leave the floor");
            check(log.air == 0, speed.getSerializedName() + ": stands on the ground all the time");
            check(log.cameraHigh - log.cameraLow < 1e-4, speed.getSerializedName() + ": the camera does not sway");
            check(health() == 20, speed.getSerializedName() + ": nobody is hurt");
            System.out.println(server.<String, RuntimeException>computeOnServer(s -> {
                var all = new StringBuilder("[mechanism-ride] " + speed.getSerializedName() + " on the server:");
                for (Entity e : s.overworld().getAllEntities()) all.append(' ').append(e).append(e.onGround() ? " on ground;" : " in the air;");
                return all.toString();
            }));
            check(server.computeOnServer(s -> {
                double floor = up ? GROUND + 1 + HEIGHT : GROUND + 1;
                var pig = s.overworld().getEntitiesOfClass(Pig.class, new net.minecraft.world.phys.AABB(-5, floor - 1, 0, 5, floor + 1, 12));
                var item = s.overworld().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(-5, floor - 1, 0, 5, floor + 1, 12));
                return pig.size() == 1 && Math.abs(pig.getFirst().getY() - floor) < 0.01 && pig.getFirst().getHealth() == pig.getFirst().getMaxHealth() && item.size() == 4;
            }), speed.getSerializedName() + ": the pig and four sticks came along");
            check(log.pig < 0.05 && log.item < 0.05, speed.getSerializedName() + ": and were drawn on the floor (" + log.pig + ", " + log.item + ")");
        }
    }

    /** Walking and jumping on the fastest one. */
    private void moves(TestServerContext server) {
        home(server);
        lift(server, Speed.FAST, HEIGHT);
        aboard(server, 0.5, MIDDLE - 0.5);
        Log walk = ride(server, () -> {
            for (int i = 0; i < 4; i++) {
                context.getInput().holdKeyFor(options -> options.keyUp, 6);
                context.getInput().holdKeyFor(options -> options.keyDown, 6);
            }
        });
        System.out.println(String.format(Locale.ROOT, "[mechanism-ride] walking: feet off by %.9f, %d ticks in the air", walk.tick, walk.air));
        check(walk.tick < 1e-6 && walk.air == 0, "one can walk about on it");
        aboardUp(server);
        double[] high = {0};
        Log jump = ride(server, () -> {
            for (int i = 0; i < 40; i++) {
                if (i % 14 == 6) context.getInput().holdKeyFor(options -> options.keyJump, 2);
                else context.waitTick();
            }
        });
        System.out.println(String.format(Locale.ROOT, "[mechanism-ride] jumping: at most %.3f above the floor, %d ticks in the air", jump.tick, jump.air));
        check(jump.tick > 1.2 && jump.tick < 1.3, "a jump is as high as on the ground");
        check(context.computeOnClient(mc -> mc.player.getY()) == GROUND + 1 && health() == 20, "and lands on the platform unhurt");
    }

    private void aboardUp(TestServerContext server) {
        server.runCommand("tp @p 0.5 " + (GROUND + 1 + HEIGHT) + " " + (MIDDLE + 0.5) + " 0 20");
        context.waitTicks(10);
    }
}
