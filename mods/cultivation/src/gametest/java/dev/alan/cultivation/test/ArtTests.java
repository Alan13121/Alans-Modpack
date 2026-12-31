package dev.alan.cultivation.test;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.CauldronSkill;
import dev.alan.cultivation.alchemy.CauldronType;
import dev.alan.cultivation.alchemy.NativeCauldron;
import dev.alan.cultivation.alchemy.PillArts;
import dev.alan.cultivation.client.ArtBook;
import dev.alan.cultivation.client.ArtPlaque;
import dev.alan.cultivation.client.CultivationClient;
import dev.alan.cultivation.client.CultivationScreen;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonMove;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.shapeshift.ShapeshiftMod;
import java.util.List;
import java.util.function.IntSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;

/** The plaque at the bottom left and the arts page, on every path and in both languages: CULTIVATION_PART=arts. */
final class ArtTests {
    private static final String[] PATHS = {"sword", "spell", "pill", "soul", "body", "demon"};
    private final ClientGameTestContext context;
    private final List<String> failures;
    private TestServerContext server;

    ArtTests(ClientGameTestContext context, List<String> failures) {
        this.context = context;
        this.failures = failures;
    }

    private void check(boolean ok, String what) {
        if (!ok) failures.add(what);
        System.out.println((ok ? "[cultivation] ok: " : "[cultivation] FAILED: ") + what);
    }

    void run() {
        String before = context.computeOnClient(mc -> mc.options.languageCode);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            for (String command : new String[] {"gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "weather clear", "gamemode survival @p", "execute as @p run shapeshift unlockall"}) server.runCommand(command);
            for (String language : new String[] {"en_us", "zh_tw"}) {
                language(language);
                for (String path : PATHS) path(path, language);
            }
            names();
            corner();
        } finally {
            window(854, 480, 0);
            language(before);
        }
    }

    /** A beginner sees what is missing, a master sees everything; no text may run out of the panel. */
    private void path(String path, String language) {
        walk(path);
        set("realm 0");
        set("mastery 0");
        pages(path, language, "new", false);
        master(path);
        pages(path, language, "master", true);
        context.takeScreenshot("cultivation-plaque-" + path + "-" + language);
        if (language.equals("en_us")) return;
        window(1920, 1080, 4);
        context.takeScreenshot("cultivation-plaque-large-" + path);
        window(640, 480, 2);
        context.takeScreenshot("cultivation-plaque-narrow-" + path);
        window(854, 480, 0);
    }

    private void walk(String path) {
        server.runCommand("give @p cultivation:soul_banner");
        // No way leads from the demon to the other paths but starting over.
        if (path.equals("sword")) set("reset");
        if (path.equals("pill")) server.runOnServer(s -> AlchemyContent.update(player(s), r -> r));
        set("path cultivation:" + path);
    }

    private void master(String path) {
        set("realm " + (path.equals("pill") ? 8 : 4));
        set("mastery 12000");
        if (path.equals("sword")) set("sword 10");
        if (path.equals("spell")) {
            set("energy 120");
            server.runOnServer(s -> SpellArts.select(player(s), Spell.METEOR));
        }
        if (path.equals("pill")) server.runOnServer(s -> {
            var cauldron = NativeCauldron.NONE;
            for (CauldronType type : CauldronType.values()) if (type.bindable()) cauldron = cauldron.devour(type);
            player(s).setAttached(AlchemyContent.NATIVE, cauldron);
            PillArts.select(player(s), CauldronSkill.DRAGONS);
        });
        if (path.equals("soul")) set("souls minecraft:enderman 50");
        if (path.equals("demon")) server.runOnServer(s -> DemonArts.select(player(s), DemonMove.VINES));
        context.waitTicks(4);
    }

    private void pages(String path, String language, String who, boolean master) {
        context.setScreen(CultivationScreen::new);
        context.waitTicks(3);
        String name = path + "-" + who + "-" + language;
        context.takeScreenshot("cultivation-realm-page-" + name);
        context.clickScreenButton("cultivation.screen.tab.arts");
        context.waitTicks(3);
        int arts = context.computeOnClient(mc -> ArtBook.cards(mc.player).size());
        int learned = context.computeOnClient(mc -> (int) ArtBook.cards(mc.player).stream().filter(ArtBook.Card::learned).count());
        check(master ? learned == arts : learned < arts, name + ": " + learned + " of " + arts + " arts are learned");
        int longest = 0, least = Integer.MAX_VALUE;
        for (int i = 0; i < arts; i++) {
            int art = i;
            context.runOnClient(mc -> ((CultivationScreen) mc.gui.screen()).show(art));
            context.waitTicks(2);
            int spare = context.computeOnClient(mc -> ((CultivationScreen) mc.gui.screen()).spare());
            if (spare < least) {
                least = spare;
                longest = i;
            }
        }
        check(least >= 0, name + ": the longest text ends above the edge (" + least + " left, art " + longest + ")");
        check(context.computeOnClient(mc -> ArtBook.cards(mc.player).stream().allMatch(card -> texts(card).allMatch(ArtTests::translated) && mc.getResourceManager()
            .getResource(CultivationMod.id("textures/gui/art/" + card.icon() + ".png")).isPresent())), name + ": every art has its texts and its sign");
        int art = longest;
        context.runOnClient(mc -> ((CultivationScreen) mc.gui.screen()).show(art));
        context.waitTicks(2);
        context.takeScreenshot("cultivation-arts-page-" + name);
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    private static java.util.stream.Stream<Component> texts(ArtBook.Card card) { return java.util.stream.Stream.of(card.name(), card.use(), card.description()); }
    private static boolean translated(Component text) { return text.getContents() instanceof TranslatableContents key && Language.getInstance().has(key.getKey()); }

    /** The name of an art only shows for a moment. */
    private void names() {
        walk("sword");
        master("sword");
        // What is new says its name too.
        context.waitTicks(50);
        check(context.computeOnClient(mc -> ArtPlaque.named()) == null, "no name is shown while nothing happens");
        var flight = context.computeOnClient(mc -> ArtBook.squares(mc.player).getFirst());
        check(flight.key() == CultivationClient.ARTS[0] && flight.state() == ArtBook.State.OFF, "the first art is off");
        server.runCommand("give @p minecraft:diamond_sword");
        server.runCommand("say a line of chat");
        press(CultivationClient.ARTS[1]);
        check(context.computeOnClient(mc -> ArtPlaque.named()) instanceof Component name && name.getString().equals(Language.getInstance().getOrDefault("cultivation.sword.myriad_swords")), "pressing a key shows the name of its art");
        check(context.computeOnClient(mc -> ArtBook.squares(mc.player).get(1)).state() == ArtBook.State.ON, "and the art is on");
        context.takeScreenshot("cultivation-plaque-name");
        context.waitTicks(50);
        check(context.computeOnClient(mc -> ArtPlaque.named()) == null, "the name goes away again");
        press(CultivationClient.ARTS[1]);
        context.waitTicks(4);
        check(context.computeOnClient(mc -> ArtBook.squares(mc.player).get(1)).state() == ArtBook.State.OFF, "the same key switches it off");
    }

    /** Who else is in that corner: the form's lines, the map, and the chat while typing. */
    private void corner() {
        int whole = taken();
        check(whole > 30 && whole <= 40, "the plaque stays below the chat (" + whole + ")");
        server.runOnServer(s -> player(s).setAttached(ShapeshiftMod.FORM, "minecraft:enderman"));
        context.waitTicks(5);
        check(taken() < whole - 15, "in another form only the realm is left (" + taken() + ")");
        context.takeScreenshot("cultivation-plaque-transformed");
        server.runOnServer(s -> player(s).removeAttached(ShapeshiftMod.FORM));
        context.waitTicks(5);
        context.setScreen(() -> new ChatScreen("", false));
        context.waitTicks(3);
        context.takeScreenshot("cultivation-plaque-chat");
        context.setScreen(() -> null);
        context.runOnClient(mc -> FabricLoader.getInstance().getObjectShare().put("atlas:minimap", (IntSupplier) () -> 110));
        context.waitTicks(3);
        check(taken() == whole + 110, "it moves above a map in the same corner (" + taken() + ")");
        context.runOnClient(mc -> FabricLoader.getInstance().getObjectShare().remove("atlas:minimap"));
        server.runCommand("gamemode spectator @p");
        context.waitTicks(3);
        check(taken() == 0, "spectators have none");
        server.runCommand("gamemode survival @p");
    }

    private int taken() { return context.computeOnClient(mc -> ((IntSupplier) FabricLoader.getInstance().getObjectShare().get("cultivation:plaque")).getAsInt()); }

    private void press(KeyMapping key) {
        context.getInput().pressKey(key);
        context.waitTicks(6);
    }

    private void set(String command) {
        server.runCommand("execute as @p run cultivation " + command);
        context.waitTicks(2);
    }

    private void window(int width, int height, int scale) {
        context.getInput().resizeWindow(width, height);
        context.runOnClient(mc -> {
            mc.options.guiScale().set(scale);
            mc.resizeGui();
        });
        context.waitTicks(3);
    }

    private void language(String language) {
        context.runOnClient(mc -> {
            mc.getLanguageManager().setSelected(language);
            mc.options.languageCode = language;
            mc.reloadResourcePacks();
        });
        context.waitTicks(5);
        context.waitFor(mc -> mc.gui.overlay() == null, 1200);
        context.runOnClient(mc -> mc.resizeGui());
        context.waitTicks(2);
    }

    private static ServerPlayer player(net.minecraft.server.MinecraftServer server) { return server.getPlayerList().getPlayers().getFirst(); }
}
