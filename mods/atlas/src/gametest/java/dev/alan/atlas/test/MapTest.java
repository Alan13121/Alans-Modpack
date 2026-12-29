package dev.alan.atlas.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.atlas.client.AtlasConfig;
import dev.alan.atlas.client.BigMapScreen;
import dev.alan.atlas.client.MapKey;
import dev.alan.atlas.client.MapSession;
import dev.alan.atlas.map.Markers;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.KeyEvent;

/** What the tests of the map have in common. */
abstract class MapTest implements FabricClientGameTest {
    protected ClientGameTestContext context;

    /** ATLAS_PART=map, =play, =server, =caves, =widest, =sight, =village or =visit, and with the other mods =overlays, =worlds, =places, =city, =company, =sense, =perceived, =farsight, =senseload, =senseplants or =bench, runs only that part. They can run at the same time. */
    static boolean wanted(String part, boolean withMods) {
        String only = System.getenv("ATLAS_PART");
        return FabricLoader.getInstance().isModLoaded("cultivation") == withMods && (only == null ? !part.equals("bench") : only.equals(part));
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        System.out.println("[atlas-test] ok: " + what);
    }

    protected void commands(TestServerContext server, String... commands) { for (String command : commands) server.runCommand("execute as @p at @s run " + command); }

    /** Waits until the map has seen everything there is to see. */
    protected void settle() {
        context.waitTicks(12);
        context.waitFor(mc -> MapSession.current() != null && MapSession.current().settled(), 600);
        context.waitTicks(3);
    }

    protected void go(TestServerContext server, String dimension, double x, double y, double z) {
        server.runCommand("execute in " + dimension + " run tp @p " + x + " " + y + " " + z);
        inWorld(dimension);
    }

    protected void inWorld(String dimension) {
        context.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().toString().equals(dimension) && mc.gui.screen() == null, 600);
        context.waitTicks(40);
    }

    protected byte look(int x, int z) { return context.computeOnClient(mc -> MapSession.current().look(x, z).orTimeout(10, TimeUnit.SECONDS).join()); }
    protected boolean known(int x, int z) { return MapSession.known(look(x, z)); }
    protected int[] floors(int x, int z) { return context.computeOnClient(mc -> MapSession.current().floors(x, z).orTimeout(10, TimeUnit.SECONDS).join()); }
    protected int view() { return context.computeOnClient(mc -> MapSession.current().view()); }
    protected Markers markers() { return context.computeOnClient(mc -> MapSession.current().world.markers()); }
    protected void config(UnaryOperator<AtlasConfig> change) { context.runOnClient(mc -> AtlasConfig.change(change)); }

    /** Holds a key for as long as asked, with the repeats the system sends: the test's own input only sends the first press. */
    protected void hold(int ticks) {
        context.getInput().holdKey(MapKey.KEY);
        for (int i = 0; i < ticks; i++) {
            context.waitTick();
            if (i > 5) context.runOnClient(mc -> mc.keyboardHandler.keyPress(mc.getWindow().handle(), -1, new KeyEvent(MapKey.KEY.getDefaultKey().getValue(), 0, 0)));
        }
    }

    protected void openMap() {
        context.getInput().pressKey(MapKey.KEY);
        context.waitFor(mc -> mc.gui.screen() instanceof BigMapScreen);
        painted();
    }

    protected void painted() {
        context.waitTicks(3);
        context.waitFor(mc -> ((BigMapScreen) mc.gui.screen()).settled(), 600);
        context.waitTicks(3);
    }

    protected void closeScreen() {
        context.runOnClient(mc -> mc.gui.setScreen(null));
        context.waitTicks(3);
    }

    /** A real click, in the units of the screen. */
    protected void click(double x, double y, int button) {
        double scale = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
        context.getInput().setCursorPos(x * scale, y * scale);
        context.waitTicks(4);
        context.getInput().pressMouse(button);
        context.waitTicks(3);
    }

    /** Clicks the button that says this, in the language of the test. */
    protected void press(String words) {
        double[] at = context.computeOnClient(mc -> mc.gui.screen().children().stream().filter(c -> c instanceof AbstractWidget w && w.getMessage().getString().startsWith(words))
            .map(c -> (AbstractWidget) c).map(w -> new double[] {w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0}).findFirst().orElseThrow(() -> new AssertionError("no button says " + words + ", only "
                + mc.gui.screen().children().stream().filter(c -> c instanceof AbstractWidget).map(c -> ((AbstractWidget) c).getMessage().getString()).toList())));
        click(at[0], at[1], InputConstants.MOUSE_BUTTON_LEFT);
    }

    protected double[] onMap(int x, int z) { return context.computeOnClient(mc -> ((BigMapScreen) mc.gui.screen()).at(x, z)); }

    protected void language(String language) {
        context.runOnClient(mc -> {
            mc.getLanguageManager().setSelected(language);
            mc.options.languageCode = language;
            mc.reloadResourcePacks();
        });
        context.waitTicks(5);
        context.waitFor(mc -> mc.gui.overlay() == null, 1200);
    }

    protected void window(int width, int height, int scale) {
        context.getInput().resizeWindow(width, height);
        context.runOnClient(mc -> {
            mc.options.guiScale().set(scale);
            mc.resizeGui();
        });
        context.waitTicks(3);
    }

    static boolean has(int[] floors, int y) { return Arrays.stream(floors).anyMatch(f -> f == y); }
}
