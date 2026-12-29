package dev.alan.mechanism.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Pictures of the first puppet and of the bench. */
public final class PuppetLookGameTest extends PuppetTest {
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        if (!wanted("puppet_look")) return;
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            server.runCommand("gamerule send_command_feedback false");
            prepare(server);
            server.runCommand("gamemode spectator @p");
            int g = GROUND;
            for (String command : new String[] {
                "fill -6 " + g + " 2 6 " + g + " 14 spruce_planks", "fill -6 " + (g + 1) + " 10 6 " + (g + 5) + " 10 calcite", "fill -6 " + (g + 1) + " 10 -6 " + (g + 5) + " 10 stripped_dark_oak_log",
                "setblock 1 " + (g + 1) + " 8 mechanism:puppet_bench[facing=north,part=left]", "setblock 0 " + (g + 1) + " 8 mechanism:puppet_bench[facing=north,part=right]",
                "setblock 3 " + (g + 1) + " 9 bamboo_block", "setblock -3 " + (g + 1) + " 9 lantern",
                "summon mechanism:puppet 0.5 " + (g + 1) + " 6.5 {Rotation:[180f,0f]}"}) server.runCommand(command);
            shot("puppet-front", 0.5, g + 0.3, 4.3, 0.5, g + 1.8, 6.5, 40);
            shot("puppet-side", 2.6, g + 0.6, 5.2, 0.5, g + 1.8, 6.5, 5);
            server.runCommand("time set midnight");
            shot("puppet-night", 1.5, g + 0.3, 4.5, 0.5, g + 1.8, 6.5, 20);
            server.runCommand("time set noon");
            server.runCommand("rotate @e[type=mechanism:puppet,limit=1] 20 0");
            shot("puppet-back", 1.4, g + 0.5, 4.4, 0.5, g + 1.7, 6.5, 20);
            clear(server);
            shot("bench", 1, g + 0.9, 5.6, 1, g + 1.9, 8.5, 10);
            shot("bench-above", 2.6, g + 1.6, 6.6, 1, g + 1.9, 8.5, 5);

            // At work.
            server.runCommand("fill -2 " + (g + 1) + " 20 2 " + (g + 2) + " 24 stone");
            home(server);
            server.runCommand("tp @p 5.5 " + (g + 1) + " 16.5 0 0");
            context.waitTicks(5);
            dig(server, frame(-2, g + 1, 20, 2, g + 2, 24));
            for (int i = 0; i < 6; i++) {
                follow(2.6, 0);
                context.takeScreenshot("puppet-walk-" + i);
                context.waitTicks(2);
            }
            context.waitTicks(160);
            // A picture only counts while it really digs.
            for (int i = 0; i < 8; i++) {
                follow(2.3, 0.9);
                context.takeScreenshot("puppet-dig-" + i);
                context.waitTicks(1);
            }
            context.waitTicks(200);
            server.runCommand("tp @p 5.5 " + (g + 3) + " 17.5 facing 0 " + (g + 1) + " 22");
            context.waitTicks(10);
            context.takeScreenshot("puppet-area");
        }
    }

    private void shot(String name, double x, double y, double z, double atX, double atY, double atZ, int wait) {
        look(server, x, y, z, atX, atY, atZ);
        context.waitTicks(wait);
        context.takeScreenshot(name);
    }

    /** Beside it and a little in front. */
    private void follow(double far, double up) {
        double[] at = server.computeOnServer(s -> {
            var puppet = puppet(s);
            double turn = Math.toRadians(puppet.yBodyRot - (up > 0 ? 80 : 60));
            return new double[] {puppet.getX() - Math.sin(turn) * far, puppet.getY(), puppet.getZ() + Math.cos(turn) * far, puppet.getX(), puppet.getZ()};
        });
        server.runCommand("tp @p " + at[0] + " " + (at[1] - 0.3 + up) + " " + at[2] + " facing " + at[3] + " " + (at[1] - 0.8) + " " + at[4]);
        context.waitTicks(1);
    }
}
