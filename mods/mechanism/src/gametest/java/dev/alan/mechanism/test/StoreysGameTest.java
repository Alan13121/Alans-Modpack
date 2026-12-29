package dev.alan.mechanism.test;

import dev.alan.mechanism.FloorSignBlock;
import dev.alan.mechanism.FloorSignBlockEntity;
import dev.alan.mechanism.Kind;
import dev.alan.mechanism.Lifts;
import dev.alan.mechanism.Mechanisms;
import dev.alan.mechanism.MechanismStore;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.Speed;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/** A lift with three storeys, a sign and a door on each: by the signs, by the list, by jumping and sneaking. */
public final class StoreysGameTest extends MechanismTest {
    private static final int[] FLOORS = {0, 5, 11};
    private static final String[] NAMES = {"Cellar", "Hall", "Roof"};
    private TestServerContext server;
    private int lift;
    private final int[] doors = new int[3];

    @Override public void runTest(ClientGameTestContext context) {
        if (!wanted("storeys")) return;
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            prepare(server);
            build();
            check(server.computeOnServer(s -> Lifts.storeys(s.overworld(), MechanismStore.get(s).get(lift)).stream().map(storey -> storey.name() + storey.at()).toList().toString()).equals("[Cellar0, Hall5, Roof11]"), "three storeys, from the lowest to the highest");
            aboard();
            // Jumping, one storey at a time, and no further than the top.
            for (int storey = 1; storey <= 3; storey++) {
                context.getInput().holdKeyFor(options -> options.keyJump, 2);
                arrive(Math.min(storey, 2), "jumping");
            }
            for (int storey = 1; storey >= 0; storey--) {
                context.getInput().holdKeyFor(options -> options.keyShift, 3);
                arrive(storey, "sneaking");
            }
            // The list.
            as(server, "tp @s ~ ~ ~ 0 80");
            context.waitTicks(3);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitFor(mc -> mc.gui.screen() != null, 40);
            context.waitTicks(2);
            context.takeScreenshot("storeys");
            context.runOnClient(mc -> mc.gui.screen().children().stream().filter(child -> child instanceof net.minecraft.client.gui.components.Button button && button.getMessage().getString().equals("Roof")).map(net.minecraft.client.gui.components.Button.class::cast)
                .findFirst().orElseThrow(() -> new AssertionError("no button for the roof")).onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0)));
            arrive(2, "choosing from the list");
            // Steering can be switched off.
            server.runOnServer(s -> {
                var all = MechanismStore.get(s).get(lift);
                Mechanisms.save(s.getPlayerList().getPlayers().getFirst(), new dev.alan.mechanism.Mechanism(all.id(), all.owner(), all.dimension(), all.frame(), all.plan().withSteer(false), all.triggers(), all.state()));
            });
            context.getInput().holdKeyFor(options -> options.keyShift, 3);
            context.waitTicks(20);
            check(!server.computeOnServer(s -> Mechanisms.moving(lift)) && get(server, lift).state().at() == FLOORS[2], "with steering off, sneaking does nothing");
            // Calling it from below with a click on the sign.
            home(server);
            look(server, 2.5, GROUND + 1, MIDDLE - 2.5, 3.5, GROUND + 2.5, MIDDLE + 0.9);
            context.getInput().pressKey(options -> options.keyUse);
            arrive(0, "clicking on the sign", false);
            // Nobody else decides where it goes.
            context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.GoTo(lift, FLOORS[1])));
            context.waitTicks(20);
            check(get(server, lift).state().at() == 0, "whoever is not on it cannot send it away");
            // A signal takes it further.
            server.runCommand("setblock 0 " + (GROUND - 1) + " " + MIDDLE + " redstone_block");
            arrive(1, "redstone", false);
        }
    }

    private void build() {
        int g = GROUND, m = MIDDLE;
        server.runCommand("fill -6 " + (g + 1) + " 1 6 " + (g + 20) + " 12 air");
        for (int i = 0; i < 3; i++) {
            int y = g + FLOORS[i];
            server.runCommand("fill -5 " + y + " " + (m - 3) + " 5 " + y + " " + (m + 4) + " spruce_planks");
            server.runCommand("fill -1 " + y + " " + (m - 1) + " 1 " + y + " " + (m + 1) + " " + (i == 0 ? "bamboo_mosaic" : "air"));
            server.runCommand("setblock 3 " + (y + 2) + " " + (m + 1) + " stripped_spruce_log");
            server.runCommand("setblock 3 " + (y + 2) + " " + m + " mechanism:floor_sign[facing=north]");
            // A door on every storey.
            server.runCommand("fill -4 " + (y + 1) + " " + (m + 2) + " -4 " + (y + 2) + " " + (m + 2) + " oak_planks");
            doors[i] = make(server, frame(-4, y + 1, m + 2, -4, y + 2, m + 2), Kind.SLIDE, plan -> plan.withClose(0).withWay(net.minecraft.core.Direction.UP).withDistance(2).withSpeed(Speed.FAST), UnaryOperator.identity());
        }
        lift = make(server, frame(-1, g, m - 1, 1, g, m + 1), Kind.LIFT, UnaryOperator.identity(), UnaryOperator.identity());
        for (int i = 0; i < 3; i++) {
            var pos = new BlockPos(3, g + FLOORS[i] + 2, m);
            int storey = i;
            context.runOnClient(mc -> {
                ClientPlayNetworking.send(new Payloads.SaveSign(pos, NAMES[storey], pos.getY() - 2));
                ClientPlayNetworking.send(new Payloads.Link(pos, doors[storey]));
            });
            context.waitTicks(3);
        }
        context.waitTicks(30);
    }

    private void aboard() {
        server.runCommand("tp @p 0.5 " + (GROUND + 1) + " " + (MIDDLE + 0.5) + " 0 0");
        context.waitTicks(10);
    }

    private void arrive(int storey, String how) { arrive(storey, how, true); }

    private void arrive(int storey, String how, boolean riding) {
        for (int i = 0; i < 300 && (server.computeOnServer(s -> Mechanisms.moving(lift)) || get(server, lift).state().at() != FLOORS[storey]); i++) context.waitTick();
        context.waitTicks(25);
        check(get(server, lift).state().at() == FLOORS[storey], how + " takes it to storey " + storey);
        if (riding) {
            double y = context.computeOnClient(mc -> mc.player.getY());
            check(Math.abs(y - (GROUND + 1 + FLOORS[storey])) < 0.01, "with the player on it, at " + y);
        }
        for (int i = 0; i < 3; i++) {
            int each = i;
            boolean lit = server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(3, GROUND + FLOORS[each] + 2, MIDDLE)).getValue(FloorSignBlock.LIT));
            check(lit == (i == storey) && get(server, doors[i]).open() == (i == storey), "sign and door " + i + " are " + (i == storey ? "on" : "off"));
        }
        check(server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0, GROUND + FLOORS[storey], MIDDLE)).is(Blocks.BAMBOO_MOSAIC)), "the platform is level with the floor");
        check(server.computeOnServer(s -> ((FloorSignBlockEntity) s.overworld().getBlockEntity(new BlockPos(3, GROUND + FLOORS[storey] + 2, MIDDLE))).name()).equals(NAMES[storey]), "the sign says " + NAMES[storey]);
    }
}
