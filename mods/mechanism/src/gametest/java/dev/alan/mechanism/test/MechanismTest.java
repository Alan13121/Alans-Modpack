package dev.alan.mechanism.test;

import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Kind;
import dev.alan.mechanism.Mechanism;
import dev.alan.mechanism.MechanismStore;
import dev.alan.mechanism.Mechanisms;
import dev.alan.mechanism.MovingBlocks;
import dev.alan.mechanism.MovingHolder;
import dev.alan.mechanism.Speed;
import dev.alan.mechanism.Triggers;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

/** What the tests have in common. The world is flat, the ground is at {@link #GROUND}. */
abstract class MechanismTest implements FabricClientGameTest {
    /** The top block of the flat test world; the player is put at (0.5, GROUND + 1, 0.5) looking south, so a trial platform's middle is at (0, GROUND, 6). */
    static final int GROUND = -61, MIDDLE = 6;
    protected ClientGameTestContext context;

    /** MECHANISM_PART=slow, =medium, =fast, =moves, =look, =safe or =bench runs only that part. They can run at the same time. */
    static boolean wanted(String part) {
        String only = System.getenv("MECHANISM_PART");
        return only == null || only.equals(part);
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        System.out.println("[mechanism-test] ok: " + what);
    }

    static @Nullable MovingBlocks moving(Minecraft mc) {
        if (mc.level == null) return null;
        for (MovingBlocks blocks : MovingHolder.of(mc.level)) if (!blocks.isRemoved() && blocks.cells() != null) return blocks;
        return null;
    }

    static @Nullable MovingBlocks moving(MinecraftServer server) {
        for (MovingBlocks blocks : MovingHolder.of(server.overworld())) if (!blocks.isRemoved()) return blocks;
        return null;
    }

    protected void prepare(TestServerContext server) {
        for (String command : new String[] {"gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false", "time set noon", "gamerule max_block_modifications 1000000", "gamemode survival @p"}) server.runCommand(command);
        home(server);
    }

    protected void home(TestServerContext server) {
        server.runCommand("tp @p 0.5 " + (GROUND + 1) + " 0.5 0 0");
        context.waitTicks(10);
    }

    /** Looks at a point; the command itself would look from the feet. */
    protected void look(TestServerContext server, double x, double y, double z, double atX, double atY, double atZ) {
        server.runCommand("tp @p " + x + " " + y + " " + z + " facing " + atX + " " + (atY - 1.62) + " " + atZ);
        context.waitTicks(5);
    }

    protected void as(TestServerContext server, String command) { server.runCommand("execute as @p at @s run " + command); }

    // --- mechanisms made without the ruler

    /** The lift that {@link #go} sends up and down. */
    private int lift, height;

    protected static Frame frame(int x, int y, int z, int toX, int toY, int toZ) { return Frame.of(new BlockPos(x, y, z), new BlockPos(toX, toY, toZ)); }

    protected static int make(TestServerContext server, Frame frame, Kind kind, UnaryOperator<Mechanism.Plan> plan, UnaryOperator<Triggers> triggers) {
        return server.computeOnServer(s -> Mechanisms.make(s.overworld(), s.getPlayerList().getPlayers().getFirst().getUUID(), frame, plan.apply(Mechanism.Plan.usual("", kind, frame)), triggers.apply(Triggers.PLAIN)));
    }

    protected static Mechanism get(TestServerContext server, int id) { return server.computeOnServer(s -> MechanismStore.get(s).get(id)); }

    /** Bamboo, dark wood and jade, with lanterns and a chest, between two floors. */
    protected void lift(TestServerContext server, Speed speed, int height) {
        int g = GROUND, m = MIDDLE;
        for (String command : new String[] {
            "fill -4 " + (g + 1) + " " + (m - 4) + " 4 " + (g + height + 5) + " " + (m + 4) + " air",
            "fill -4 " + (g + height) + " " + (m - 4) + " 4 " + (g + height) + " " + (m + 4) + " spruce_planks",
            "fill -2 " + (g + height) + " " + (m - 2) + " 2 " + (g + height) + " " + (m + 2) + " air",
            "fill -4 " + g + " " + (m - 4) + " 4 " + g + " " + (m + 4) + " spruce_planks",
            "fill -2 " + g + " " + (m - 2) + " 2 " + g + " " + (m + 2) + " dark_oak_planks",
            "fill -1 " + g + " " + (m - 1) + " 1 " + g + " " + (m + 1) + " bamboo_mosaic",
            "setblock 0 " + g + " " + m + " emerald_block",
            "setblock -2 " + (g + 1) + " " + m + " chest[facing=east]{Items:[{Slot:0b,id:\"minecraft:diamond\",count:7},{Slot:13b,id:\"minecraft:bamboo\",count:64}]}"}) server.runCommand(command);
        for (int x = -2; x <= 2; x += 4) for (int z = -2; z <= 2; z += 4) {
            server.runCommand("setblock " + x + " " + (g + 1) + " " + (m + z) + " bamboo_fence");
            server.runCommand("setblock " + x + " " + (g + 2) + " " + (m + z) + " soul_lantern");
        }
        lift = make(server, frame(-2, g, m - 2, 2, g + 3, m + 2), Kind.LIFT, plan -> plan.withSpeed(speed), UnaryOperator.identity());
        this.height = height;
    }

    /** As many blocks as there may be: 16 × 16 × 16. */
    protected void cube(TestServerContext server) {
        for (int y = 0; y < 16; y++) server.runCommand("fill -8 " + (GROUND + 1 + y) + " 6 7 " + (GROUND + 1 + y) + " 21 " + (y % 4 == 0 ? "dark_oak_planks" : y % 4 == 2 ? "smooth_sandstone" : "bamboo_mosaic"));
        lift = make(server, frame(-8, GROUND + 1, 6, 7, GROUND + 16, 21), Kind.LIFT, plan -> plan.withSpeed(Speed.MEDIUM), UnaryOperator.identity());
        height = 8;
    }

    protected void ask(TestServerContext server) { server.runOnServer(s -> Mechanisms.send(s.overworld(), lift, MechanismStore.get(s).get(lift).state().at() == 0 ? height : 0)); }

    protected void go(TestServerContext server) {
        ask(server);
        context.waitFor(mc -> moving(mc) != null, 40);
    }

    protected void rest() {
        context.waitFor(mc -> moving(mc) == null, 1200);
        context.waitTicks(3);
    }
}
