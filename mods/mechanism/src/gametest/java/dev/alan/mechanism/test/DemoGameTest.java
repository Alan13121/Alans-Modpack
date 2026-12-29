package dev.alan.mechanism.test;

import dev.alan.mechanism.Kind;
import dev.alan.mechanism.Mechanism;
import dev.alan.mechanism.MechanismStore;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** The house of {@code /mechanism demo}: all of it works, and it can be built again in the same place. */
public final class DemoGameTest extends MechanismTest {
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        if (!wanted("demo")) return;
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            prepare(server);
            for (int i = 0; i < 2; i++) {
                as(server, "mechanism demo");
                context.waitTicks(10);
                check(server.computeOnServer(s -> MechanismStore.get(s).all().size()) == 6, "six mechanisms");
            }
            world.getConnection().waitForChunksRender();
            server.runCommand("tp @p 0.5 " + (GROUND + 1) + " -4.5 0 0");
            context.waitTicks(20);
            context.takeScreenshot("demo-front");
            server.runCommand("tp @p 0.5 " + (GROUND + 1) + " 2.5 0 0");
            context.waitTicks(12);
            context.takeScreenshot("demo-door-half");
            context.waitTicks(30);
            check(of(Kind.SPLIT).open(), "the door opens for whoever comes");
            server.runCommand("tp @p 0.5 " + (GROUND + 1) + " 8.5 0 8");
            context.waitTicks(30);
            context.takeScreenshot("demo-hall");
            // The jade button in the wall at the back.
            // It is at (-2, GROUND + 2, 20): to the right when looking south is west.
            look(server, -1.5, GROUND + 1, 17.5, -1.5, GROUND + 2.5, 20.5);
            context.waitTicks(60);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitTicks(95);
            check(of(Kind.SINK).open(), "the sequence sinks the door in the side wall");
            check(of(Kind.SECRET).wantsOpen() || of(Kind.SECRET).open(), "moves the shelves");
            context.waitTicks(80);
            check(!of(Kind.BRIDGE).open(), "and draws in the bridge");
            // Up with the platform.
            server.runCommand("tp @p -4.5 " + (GROUND + 1) + " 15.5 -90 10");
            context.waitTicks(10);
            context.takeScreenshot("demo-platform");
            context.getInput().holdKeyFor(options -> options.keyJump, 2);
            context.waitTicks(60);
            check(of(Kind.LIFT).state().at() == 6 && Math.abs(context.computeOnClient(mc -> mc.player.getY()) - (GROUND + 7)) < 0.01, "and the platform goes upstairs");
            server.runCommand("tp @p -5.5 " + (GROUND + 7) + " 12.5 120 25");
            context.waitTicks(10);
            context.takeScreenshot("demo-upstairs");
            // The floor that is stairs by now.
            check(of(Kind.STAIRS).state().at() == 5, "the floor upstairs has become stairs");
            look(server, 2.5, GROUND + 7, 9.5, 5.5, GROUND + 4, 12.5);
            context.takeScreenshot("demo-stairs");
        }
    }

    private Mechanism of(Kind kind) { return server.computeOnServer(s -> MechanismStore.get(s).all().stream().filter(each -> each.plan().kind() == kind).findFirst().orElseThrow()); }
}
