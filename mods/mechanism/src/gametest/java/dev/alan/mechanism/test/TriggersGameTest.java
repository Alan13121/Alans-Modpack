package dev.alan.mechanism.test;

import dev.alan.mechanism.Kind;
import dev.alan.mechanism.Mechanism;
import dev.alan.mechanism.MechanismStore;
import dev.alan.mechanism.Mechanisms;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.Sequence;
import dev.alan.mechanism.Speed;
import dev.alan.mechanism.Step;
import dev.alan.mechanism.SwitchBlockEntity;
import dev.alan.mechanism.Triggers;
import java.util.List;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;

/** Everything that can set a mechanism going, and what it can set going itself. */
public final class TriggersGameTest extends MechanismTest {
    private static final int Y = GROUND + 1, Z = 14;
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        boolean triggers = wanted("triggers"), switches = wanted("switches");
        if (!triggers && !switches) return;
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            prepare(server);
            if (triggers) {
                near();
                redstoneIn();
                redstoneOut();
                clock();
            }
            if (switches) {
                button();
                leverAndPlate();
                sequence();
            }
        }
    }

    private void set(int x, int y, int z, String block) { server.runCommand("setblock " + x + " " + y + " " + z + " " + block); }
    private boolean open(int id) { return get(server, id).open(); }

    private void until(int id, boolean open, int ticks, String what) {
        for (int i = 0; i < ticks && open(id) != open; i++) context.waitTick();
        check(open(id) == open, what);
        // It has to be at rest before the next thing is tried.
        for (int i = 0; i < 100 && server.computeOnServer(s -> Mechanisms.moving(id)); i++) context.waitTick();
    }

    private void stays(int id, boolean open, int ticks, String what) {
        for (int i = 0; i < ticks; i++) {
            context.waitTick();
            if (open(id) != open) break;
        }
        check(open(id) == open, what);
    }

    /** A small door that sinks into the ground. */
    private int door(int x, int close, UnaryOperator<Triggers> triggers) {
        server.runCommand("fill " + x + " " + Y + " " + Z + " " + x + " " + (Y + 1) + " " + Z + " oak_planks");
        // The one of the test before would otherwise hear the same signals and take the blocks; players cannot make two in one place.
        server.runOnServer(s -> {
            for (Mechanism old : List.copyOf(MechanismStore.get(s).all())) if (old.frame().has(new BlockPos(x, Y, Z))) Mechanisms.remove(s.getPlayerList().getPlayers().getFirst(), old.id());
        });
        int id = make(server, frame(x, Y, Z, x, Y + 1, Z), Kind.SINK, plan -> plan.withClose(close).withSpeed(Speed.FAST), triggers);
        // Its first look around is over before anything happens to it.
        context.waitTicks(4);
        return id;
    }

    private void near() {
        int id = door(0, 1, triggers -> triggers.withNear(3)), pigs = door(6, 0, triggers -> triggers.withNear(2).withWho(Triggers.Who.ALL));
        stays(id, false, 20, "nobody is near");
        server.runCommand("tp @p 0.5 " + Y + " " + (Z - 2) + " 0 0");
        until(id, true, 40, "it opens when somebody comes near");
        server.runCommand("tp @p 0.5 " + Y + " " + (Z + 0.5) + " 0 0");
        stays(id, true, 60, "and does not close on them");
        home(server);
        until(id, false, 80, "but when they have gone");
        server.runCommand("summon pig 6.5 " + Y + " " + (Z - 1) + " {NoAI:1b}");
        until(pigs, true, 40, "some open for animals");
        server.runCommand("kill @e[type=pig]");
        until(pigs, false, 60, "and close as soon as they are gone, if they have no time of their own");
    }

    private void redstoneIn() {
        int id = door(0, 0, UnaryOperator.identity()), deaf = door(-6, 0, triggers -> triggers.withRedstone(false));
        // A vanilla lever on the ground next to it.
        set(1, Y, Z, "lever[face=floor,powered=true]");
        set(-5, Y, Z, "redstone_block");
        until(id, true, 40, "a vanilla lever opens it");
        set(1, Y, Z, "lever[face=floor,powered=false]");
        until(id, false, 40, "and closes it");
        check(!open(deaf), "some do not care");
        set(1, Y, Z, "air");
        set(-5, Y, Z, "air");
    }

    private void redstoneOut() {
        BlockPos moving = new BlockPos(3, Y, Z - 4), open = new BlockPos(5, Y, Z - 4);
        set(3, Y, Z - 4, "stone");
        set(4, Y, Z - 4, "redstone_lamp");
        set(5, Y, Z - 4, "redstone_lamp");
        int id = door(0, 0, triggers -> triggers.withSignals(List.of(new Triggers.Signal(moving, false), new Triggers.Signal(open, true))));
        check(!lit(4) && !lit(5), "no signal while it is closed");
        server.runOnServer(s -> Mechanisms.want(s.overworld(), id, true, null));
        for (int i = 0; i < 10 && !lit(4); i++) context.waitTick();
        check(lit(4), "a signal while it moves");
        until(id, true, 60, "it is open");
        context.waitTicks(8);
        check(!lit(4) || lit(5), "and another while it is open");
        check(lit(5), "the lamp itself can be the block");
        server.runOnServer(s -> Mechanisms.want(s.overworld(), id, false, null));
        until(id, false, 60, "it is closed");
        context.waitTicks(8);
        check(!lit(4) && !lit(5), "then all is dark again");
    }

    private boolean lit(int x) { return server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(x, Y, Z - 4)).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT)); }

    private void clock() {
        int id = door(0, 0, triggers -> triggers.withClock(Triggers.Clock.NIGHT));
        stays(id, false, 20, "closed by day");
        server.runCommand("time set midnight");
        until(id, true, 60, "open at night");
        server.runCommand("time set noon");
        until(id, false, 60, "and closed again in the morning");
    }

    private void hidden(int x, int y, int z, String block, int... links) {
        set(x, y, z, "mechanism:" + block);
        server.runOnServer(s -> {});
        for (int link : links) {
            context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Link(new BlockPos(x, y, z), link)));
            context.waitTicks(3);
        }
    }

    private SwitchBlockEntity entity(net.minecraft.server.MinecraftServer s, BlockPos pos) { return (SwitchBlockEntity) s.overworld().getBlockEntity(pos); }

    private void button() {
        int[] ids = new int[5];
        for (int i = 0; i < 5; i++) ids[i] = door(-4 + 2 * i, 0, UnaryOperator.identity());
        hidden(0, Y + 1, 3, "hidden_button", ids);
        BlockPos at = new BlockPos(0, Y + 1, 3);
        check(server.computeOnServer(s -> entity(s, at).links().size()) == 5, "one button is connected with five doors, without a wire");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:bookshelf 3");
        server.runCommand("tp @p 0.5 " + Y + " 0.5 0 0");
        context.waitTicks(10);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
        check(server.computeOnServer(s -> entity(s, at).look() != null && entity(s, at).look().is(Blocks.BOOKSHELF) && s.getPlayerList().getPlayers().getFirst().getMainHandItem().getCount() == 3), "clicked with shelves it looks like shelves, and none is used up");
        check(!open(ids[0]), "and that does not press it");
        context.takeScreenshot("hidden-button");
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(2);
        for (int id : ids) until(id, true, 60, "the second click opens door " + id);
        context.waitTicks(15);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(2);
        for (int id : ids) until(id, false, 60, "and the third closes it");
        server.runCommand("clear @p");
        // Where nothing is loaded it waits.
        server.runCommand("execute in minecraft:overworld run forceload add 1000 1000");
        context.waitTicks(20);
        server.runCommand("setblock 1000 100 1000 gold_block");
        int far = make(server, frame(1000, 100, 1000, 1000, 100, 1000), Kind.SLIDE, plan -> plan.withClose(0).withWay(Direction.UP), UnaryOperator.identity());
        server.runCommand("forceload remove all");
        for (int i = 0; i < 200 && server.computeOnServer(s -> s.overworld().hasChunk(62, 62)); i++) context.waitTick();
        check(!server.computeOnServer(s -> s.overworld().hasChunk(62, 62)), "a chunk far away is not loaded");
        server.runOnServer(s -> Mechanisms.toggle(s.overworld(), far, null));
        context.waitTicks(10);
        check(!open(far) && get(server, far).wantsOpen(), "a mechanism there remembers what it was asked");
        server.runCommand("forceload add 1000 1000");
        until(far, true, 200, "and does it once it is loaded");
        server.runCommand("forceload remove all");
        set(0, Y + 1, 3, "air");
    }

    private void leverAndPlate() {
        int lever = door(0, 1, UnaryOperator.identity()), plate = door(2, 0, UnaryOperator.identity());
        hidden(0, Y + 1, 3, "hidden_lever", lever);
        hidden(3, GROUND, 0, "hidden_plate", plate);
        home(server);
        context.getInput().pressKey(options -> options.keyUse);
        until(lever, true, 60, "a lever opens it");
        stays(lever, true, 60, "and keeps it open longer than its time");
        context.getInput().pressKey(options -> options.keyUse);
        until(lever, false, 60, "until it is pulled back");
        server.runCommand("tp @p 3.5 " + Y + " 0.5 0 0");
        until(plate, true, 60, "a plate opens it when somebody steps on it");
        stays(plate, true, 30, "and keeps it open");
        home(server);
        until(plate, false, 80, "until they step off");
        set(0, Y + 1, 3, "air");
        set(3, GROUND, 0, "stone");
    }

    private void sequence() {
        int one = door(0, 0, UnaryOperator.identity()), two = door(2, 0, UnaryOperator.identity());
        BlockPos at = new BlockPos(0, Y + 1, 3), lamp = new BlockPos(4, Y, Z - 4);
        set(4, Y, Z - 4, "redstone_lamp");
        hidden(0, Y + 1, 3, "hidden_button");
        var steps = List.of(new Step(Step.Act.OPEN, one, 0, BlockPos.ZERO), new Step(Step.Act.WAIT, 0, 50, BlockPos.ZERO), new Step(Step.Act.SIGNAL, 0, 30, lamp), new Step(Step.Act.SOUND, 0, 1, lamp), new Step(Step.Act.OPEN, two, 0, BlockPos.ZERO));
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Write(at, new Sequence(steps, 1, true), false)));
        context.waitTicks(5);
        home(server);
        context.getInput().pressKey(options -> options.keyUse);
        until(one, true, 45, "a sequence begins with its first step");
        check(!open(two) && !lit(4), "and waits");
        until(two, true, 80, "before it goes on");
        check(lit(4), "giving a signal");
        context.waitTicks(45);
        check(!lit(4), "which ends");
        context.getInput().pressKey(options -> options.keyUse);
        until(two, false, 45, "pressed again it goes backwards");
        check(open(one), "one after the other");
        until(one, false, 100, "to where it began");
        // For ever, until it is pressed again.
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Write(at, new Sequence(List.of(new Step(Step.Act.TOGGLE, one, 0, BlockPos.ZERO), new Step(Step.Act.WAIT, 0, 40, BlockPos.ZERO)), 0, false), false)));
        context.waitTicks(20);
        context.getInput().pressKey(options -> options.keyUse);
        for (int i = 0; i < 2; i++) {
            until(one, true, 70, "round and round");
            until(one, false, 70, "and round");
        }
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(60);
        boolean now = open(one);
        stays(one, now, 100, "until the button is pressed again");
    }
}
