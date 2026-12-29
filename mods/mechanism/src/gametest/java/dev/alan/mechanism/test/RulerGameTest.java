package dev.alan.mechanism.test;

import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Kind;
import dev.alan.mechanism.Mechanism;
import dev.alan.mechanism.MechanismStore;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.SwitchBlockEntity;
import dev.alan.mechanism.Triggers;
import dev.alan.mechanism.client.MechanismScreen;
import dev.alan.mechanism.client.Ruler;
import dev.alan.mechanism.client.SequenceScreen;
import dev.alan.mechanism.client.SignScreen;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** With the ruler in the hand as a player would: two corners, pulling, leaving blocks out, setting up, connecting, changing and taking apart. */
public final class RulerGameTest extends MechanismTest {
    private static final int Y = GROUND + 1, Z = 9;
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        if (!wanted("ruler")) return;
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            prepare(server);
            server.runCommand("fill -6 " + Y + " " + Z + " 6 " + (Y + 4) + " " + Z + " stone_bricks");
            server.runCommand("fill -1 " + Y + " " + Z + " 1 " + (Y + 2) + " " + Z + " dark_oak_planks");
            server.runCommand("item replace entity @p weapon.mainhand with mechanism:ruler");
            context.waitTicks(20);
            framing();
            changing();
            connecting();
            refusing();
            preview();
        }
    }

    private void look(double x, double y, double z) {
        look(server, 0.5, Y, 0.5, x, y, z);
    }

    private void click(int x, int y, int z) {
        look(x + 0.5, y + 0.5, z);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
    }

    private void sneaking(Runnable what) {
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        what.run();
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(3);
    }

    private Mechanism draft() { return context.computeOnClient(mc -> Ruler.draft()); }
    private int count() { return server.computeOnServer(s -> MechanismStore.get(s).all().size()); }
    private boolean showing(Class<? extends Screen> screen) { return context.computeOnClient(mc -> screen.isInstance(mc.gui.screen())); }

    private void framing() {
        click(-1, Y, Z);
        look(1.5, Y + 1.5, Z);
        context.takeScreenshot("ruler-first");
        click(1, Y + 1, Z);
        check(draft() != null && draft().frame().equals(Frame.of(new BlockPos(-1, Y, Z), new BlockPos(1, Y + 1, Z))), "two clicks make a frame");
        // Pulling the right-hand side by one, from the front, needs a look at that side; the front itself is pulled towards the player.
        look(0.5, Y + 1, Z);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(3);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(3);
        check(showing(MechanismScreen.class), "a click on the frame opens the sheet");
        context.setScreen(() -> null);
        // From above, the top is pulled up.
        server.runCommand("fill -6 " + (Y + 3) + " " + Z + " 6 " + (Y + 4) + " " + Z + " air");
        server.runCommand("setblock 0 " + (Y + 4) + " 4 glass");
        look(server, 0.5, Y + 5, 4.5, 0.5, Y + 2, Z + 0.5);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(3);
        look(server, 0.5, Y + 5, 4.5, 0.5, Y + 3, Z + 0.5);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(3);
        check(draft().frame().max().getY() == Y + 2 && context.computeOnClient(mc -> mc.gui.screen() == null), "holding and looking up pulls the top up by one, to " + draft().frame().max().getY());
        server.runCommand("fill -6 " + (Y + 3) + " " + Z + " 6 " + (Y + 4) + " " + Z + " stone_bricks");
        server.runCommand("setblock 0 " + (Y + 4) + " 4 air");
        // Left-click leaves one out.
        look(1.5, Y + 2.5, Z);
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(3);
        check(!draft().frame().has(new BlockPos(1, Y + 2, Z)) && server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(1, Y + 2, Z)).is(Blocks.DARK_OAK_PLANKS)), "a left click leaves a block out, and breaks nothing");
        context.takeScreenshot("ruler-frame");
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(3);
        check(draft().frame().has(new BlockPos(1, Y + 2, Z)), "another takes it in again");
        look(0.5, Y + 1, Z);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        check(showing(MechanismScreen.class), "the sheet again");
        for (Kind kind : Kind.values()) {
            if (draft().plan().kind() != kind) context.clickScreenButton(kind.key() + ".short");
            context.waitTicks(3);
            check(draft().plan().kind() == kind && draft().triggers().equals(Triggers.usual(kind)), "a button for " + kind + ", with the trigger it usually has");
            context.takeScreenshot("ruler-" + kind.getSerializedName());
        }
        context.clickScreenButton("mechanism.screen.triggers");
        context.waitTicks(3);
        context.takeScreenshot("ruler-triggers-secret");
        context.clickScreenButton("mechanism.screen.shape");
        context.waitTicks(3);
        context.clickScreenButton(Kind.SPLIT.key() + ".short");
        context.waitTicks(3);
        context.clickScreenButton("mechanism.screen.make");
        context.waitTicks(15);
        check(count() == 1 && draft() == null && context.computeOnClient(mc -> mc.gui.screen() == null && Ruler.near().size() == 1), "done: the mechanism is there and the frame is forgotten");
        look(0.5, Y + 1.5, Z);
        context.takeScreenshot("ruler-made");
        // Nothing else had to be set: it opens for whoever comes, and closes behind them.
        server.runCommand("tp @p 0.5 " + Y + " 6.5 0 0");
        context.waitTicks(40);
        check(server.computeOnServer(s -> MechanismStore.get(s).all().iterator().next().open()), "a new door opens for whoever comes near");
        server.runCommand("tp @p 0.5 " + Y + " 0.5 0 0");
        context.waitTicks(110);
        check(!server.computeOnServer(s -> MechanismStore.get(s).all().iterator().next().open()), "and closes by itself");
    }

    private void changing() {
        look(0.5, Y + 1.5, Z);
        sneaking(() -> context.getInput().pressKey(options -> options.keyUse));
        check(showing(MechanismScreen.class) && draft() != null && draft().id() != 0, "sneaking, a click on it opens it again");
        context.clickScreenButton("mechanism.screen.try");
        context.waitTicks(12);
        context.takeScreenshot("ruler-trying");
        context.waitTicks(40);
        check(server.computeOnServer(s -> MechanismStore.get(s).all().iterator().next().open()), "it can be tried at once");
        // Another kind while it is open: it comes home first.
        context.clickScreenButton(Kind.SINK.key() + ".short");
        context.waitTicks(3);
        context.clickScreenButton("mechanism.screen.save");
        context.waitTicks(15);
        check(server.computeOnServer(s -> {
            var mechanism = MechanismStore.get(s).all().iterator().next();
            return mechanism.plan().kind() == Kind.SINK && !mechanism.open() && s.overworld().getBlockState(new BlockPos(-1, Y, Z)).is(Blocks.DARK_OAK_PLANKS) && s.overworld().getBlockState(new BlockPos(1, Y + 2, Z)).is(Blocks.DARK_OAK_PLANKS);
        }), "changing it while it is open brings all blocks home first");
    }

    private void connecting() {
        server.runCommand("setblock 4 " + (Y + 1) + " " + (Z - 1) + " mechanism:hidden_button");
        context.waitTicks(5);
        click(4, Y + 1, Z - 1);
        click(0, Y + 1, Z);
        context.waitTicks(10);
        check(server.computeOnServer(s -> ((SwitchBlockEntity) s.overworld().getBlockEntity(new BlockPos(4, Y + 1, Z - 1))).links().size()) == 1, "a click on the button and one on the door connect them");
        look(2.5, Y + 1.5, Z);
        context.waitTicks(25);
        context.takeScreenshot("ruler-links");
        // Anything else ends it.
        click(-5, Y + 4, Z);
        look(4.5, Y + 1.5, Z - 1);
        sneaking(() -> context.getInput().pressKey(options -> options.keyUse));
        check(showing(SequenceScreen.class), "sneaking, a click on the button opens its sequence");
        for (int i = 0; i < 3; i++) {
            context.clickScreenButton("mechanism.sequence.add");
            context.waitTicks(2);
        }
        context.takeScreenshot("sequence");
        context.clickScreenButton("mechanism.screen.save");
        context.waitTicks(5);
        check(server.computeOnServer(s -> ((SwitchBlockEntity) s.overworld().getBlockEntity(new BlockPos(4, Y + 1, Z - 1))).sequence().steps().size()) == 3, "three steps are saved");
        // Signs.
        server.runCommand("setblock -4 " + (Y + 1) + " " + (Z - 1) + " mechanism:floor_sign[facing=north]");
        context.waitTicks(5);
        look(-3.5, Y + 1.85, Z);
        sneaking(() -> context.getInput().pressKey(options -> options.keyUse));
        check(showing(SignScreen.class), "sneaking, a click on a sign lets one name it");
        context.getInput().typeChars("Moon Hall");
        context.waitTicks(2);
        context.takeScreenshot("sign-screen");
        context.setScreen(() -> null);
        context.waitTicks(10);
        server.runCommand("tp @p -3.5 " + Y + " 5.5 0 0");
        context.waitTicks(5);
        context.takeScreenshot("sign");
    }

    /** Where there is room, the blocks themselves can be seen where they will be. */
    private void preview() {
        server.runCommand("fill -6 " + Y + " " + (Z - 1) + " 6 " + (Y + 4) + " " + Z + " air");
        server.runCommand("fill 0 " + Y + " " + Z + " 1 " + (Y + 2) + " " + Z + " bookshelf");
        context.waitTicks(5);
        click(0, Y, Z);
        click(1, Y + 2, Z);
        context.waitTicks(60);
        context.takeScreenshot("ruler-ghost");
        look(0.5, Y + 2, Z);
        sneaking(() -> context.getInput().pressKey(options -> options.keyAttack));
        check(draft() == null, "sneaking, a left click drops the frame");
    }

    /** What a changed client might send. */
    private void refusing() {
        int before = count();
        var here = new BlockPos(3, Y + 3, Z);
        send(here, here, Kind.SLIDE, Direction.EAST);
        context.waitTicks(8);
        check(count() == before + 1, "a fair request is granted");
        send(new BlockPos(-1, Y, Z), here, Kind.SLIDE, Direction.EAST);
        send(new BlockPos(5, Y, Z), new BlockPos(5, Y + 40, Z), Kind.SLIDE, Direction.EAST);
        send(new BlockPos(5, Y, Z), new BlockPos(5, Y, Z), Kind.LIFT, Direction.EAST);
        send(new BlockPos(300, Y - 1, 300), new BlockPos(301, Y - 1, 300), Kind.SLIDE, Direction.EAST);
        send(new BlockPos(5, -64, Z), new BlockPos(5, -64, Z), Kind.SLIDE, Direction.EAST);
        send(new BlockPos(5, Y + 9, Z), new BlockPos(5, Y + 9, Z), Kind.SLIDE, Direction.EAST);
        context.waitTicks(10);
        check(count() == before + 1, "none that overlaps, is too large, goes a wrong way, is far away, holds bedrock or nothing at all");
        // Taking it apart.
        look(0.5, Y + 1.5, Z);
        sneaking(() -> context.getInput().pressKey(options -> options.keyUse));
        context.clickScreenButton("mechanism.screen.remove");
        context.waitTicks(10);
        check(count() == before && server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0, Y, Z)).is(Blocks.DARK_OAK_PLANKS)), "taken apart, the blocks stay");
    }

    private void send(BlockPos a, BlockPos b, Kind kind, Direction way) {
        var frame = Frame.of(a, b);
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Save(new Mechanism(0, new UUID(0, 0), Level.OVERWORLD, frame, new Mechanism.Plan("", kind, way, 1, dev.alan.mechanism.Speed.SLOW, true, 0, true), Triggers.PLAIN, Mechanism.State.HOME))));
    }
}
