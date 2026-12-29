package dev.alan.mechanism.test;

import dev.alan.mechanism.Speed;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Pictures of the platform on its way. */
public final class LookGameTest extends MechanismTest {
    @Override public void runTest(ClientGameTestContext context) {
        if (!wanted("look")) return;
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            prepare(server);
            lift(server, Speed.SLOW, 12);
            server.runCommand("gamemode spectator @p");
            context.waitTicks(100);
            server.runCommand("tp @p 4.2 " + (GROUND + 8) + " 0.5 32 24");
            shots(world, "day");
            server.runCommand("time set midnight");
            shots(world, "night");
            server.runCommand("tp @p 1.5 " + (GROUND + 1) + " 2 0 -45");
            context.waitTicks(10);
            go(server);
            context.waitTicks(70);
            context.takeScreenshot("lift-below");
            rest();
            // Standing on it.
            server.runCommand("gamemode survival @p");
            context.waitTicks(1);
            server.runCommand("tp @p 1.6 " + (GROUND + 13) + " " + (MIDDLE - 1.2) + " 35 32");
            context.waitTicks(10);
            context.takeScreenshot("lift-aboard-rest");
            go(server);
            context.waitTicks(50);
            context.takeScreenshot("lift-aboard-night");
            rest();
            server.runCommand("time set noon");
            go(server);
            context.waitTicks(60);
            context.takeScreenshot("lift-aboard-day");
            rest();
            context.takeScreenshot("lift-arrived");
        }
    }

    private void shots(TestSingleplayerContext world, String when) {
        context.waitTicks(20);
        world.getConnection().waitForChunksRender();
        context.takeScreenshot("lift-" + when + "-rest");
        go(world.getServer());
        context.waitTicks(55);
        context.takeScreenshot("lift-" + when + "-moving");
        rest();
        go(world.getServer());
        rest();
    }
}
