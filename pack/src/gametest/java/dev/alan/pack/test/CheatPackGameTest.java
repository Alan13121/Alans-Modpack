package dev.alan.pack.test;

import dev.alan.cultivation.garden.PlantStage;
import dev.alan.cultivation.garden.Plant;
import dev.alan.cultivation.garden.Garden;
import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cheat.CheatRunner;
import dev.alan.cheat.Cheats;
import dev.alan.cheat.Payloads;
import dev.alan.cheat.client.CheatScreen;
import dev.alan.combat.Trinkets;
import dev.alan.combat.boss.FormKingFights;
import net.minecraft.world.entity.EntitySpawnReason;
import dev.alan.cultivation.sword.NativeSwords;
import dev.alan.shapeshift.Shapeshifter;
import dev.alan.cultivation.pet.PetOrder;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.secret.SecretRealm;
import dev.alan.cultivation.secret.SecretRealms;
import dev.alan.cultivation.secret.Trial;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.treasure.TreasureContent;
import dev.alan.cultivation.tribulation.Tribulations;
import dev.alan.logistics.Network;
import dev.alan.mineworld.city.City;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Every entry of the cheat menu does what it says, in a world without commands, and only for those who may cheat. */
public final class CheatPackGameTest implements FabricClientGameTest {
    private final Set<String> ran = new HashSet<>();
    private ClientGameTestContext context;
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        // Structures on, for the ancient city.
        try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
            s.setGenerateStructures(true);
            s.setSeed("cheat");
        }).create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            for (String command : new String[] {"gamerule spawn_mobs false", "difficulty normal", "gamemode survival @p", "tp @p 0 200 0 0 0"}) server.runCommand(command);
            context.waitTicks(5);
            for (String command : new String[] {"fill -40 199 -40 40 199 40 minecraft:grass_block", "tp @p 0 200 0 0 0"}) server.runCommand(command);
            context.waitTicks(20);
            menu();
            options();
            pictures();
            cultivation();
            secrets();
            general();
            shapeshift();
            logistics();
            mechanism();
            atlas();
            combat();
            mineWorld();
            // Last, because it goes on for a while.
            run("cultivation", "spell", "foundation");
            run("cultivation", "tribulation");
            check(is(Tribulations::active), "the tribulation has begun");
            List<String> missed = server.computeOnServer(s -> Cheats.tabs().entrySet().stream().flatMap(t -> t.getValue().rows().stream()
                .flatMap(r -> Stream.concat(r.buttons().stream().map(c -> t.getKey() + "/" + r.id() + "/" + c.id()),
                    r.options().stream().flatMap(g -> g.choices().stream().map(o -> t.getKey() + "/" + r.id() + "/" + g.id() + "=" + o.id()))))).filter(id -> !ran.contains(id)).toList());
            check(missed.isEmpty(), "every button and every option was run, not " + missed);
        }
        strangers();
    }

    private void menu() {
        check(server.computeOnServer(s -> !s.getCommands().getDispatcher().getRoot().getChild("time").canUse(player(s).createCommandSourceStack())), "commands are off in this world");
        context.getInput().pressKey(InputConstants.KEY_F8);
        context.waitFor(mc -> mc.gui.screen() instanceof CheatScreen);
        int tabs = server.computeOnServer(s -> Cheats.tabs().size());
        check(tabs == 8, "eight tabs (" + tabs + ")");
        for (int i = 0; i < tabs; i++) {
            int tab = i;
            context.runOnClient(mc -> ((CheatScreen) mc.gui.screen()).select(tab));
            context.waitTicks(3);
            context.takeScreenshot("cheat-menu-" + i);
        }
        // A real click on the last tab: creative mode.
        click("game_mode", "creative");
        context.waitFor(mc -> mc.gui.screen() == null);
        context.waitTicks(5);
        check(is(ServerPlayer::isCreative), "a click runs the entry");
        context.takeScreenshot("cheat-done");
        // Opens where it was left, and the key closes it again.
        context.getInput().pressKey(InputConstants.KEY_F8);
        context.waitFor(mc -> mc.gui.screen() instanceof CheatScreen);
        click("game_mode", "survival");
        context.waitFor(mc -> mc.gui.screen() == null);
        context.getInput().pressKey(InputConstants.KEY_F8);
        context.waitFor(mc -> mc.gui.screen() instanceof CheatScreen);
        context.getInput().pressKey(InputConstants.KEY_F8);
        context.waitFor(mc -> mc.gui.screen() == null);
        // Names that are not on the list do nothing.
        send("general", "nothing", Cheats.RUN);
        send("nothing", "game_mode", "creative");
        check(!is(ServerPlayer::isCreative), "unknown entries do nothing");
    }

    /** With the mouse: what is picked lights up, stays when the menu is left, and goes along with the button. */
    private void options() {
        openMenu();
        tab("cultivation");
        check(picked("beast").equals(Map.of("grade", "grade_1")) && picked("secret").equals(Map.of("grade", "grade_1", "trial", "gallery")), "the first option of every group is picked");
        pick("beast", "grade", "grade_3");
        pick("secret", "trial", "stele");
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof CheatScreen), "picking an option leaves the menu open");
        check(beasts().isEmpty(), "picking an option runs nothing");
        var beast = Map.of("grade", "grade_3");
        var secret = Map.of("grade", "grade_1", "trial", "stele");
        check(picked("beast").equals(beast) && picked("secret").equals(secret) && picked("king").equals(Map.of("grade", "grade_1")), "only the clicked options changed");
        tab("general");
        tab("cultivation");
        check(picked("beast").equals(beast) && picked("secret").equals(secret), "picked options survive another tab");
        context.getInput().pressKey(InputConstants.KEY_F8);
        context.waitFor(mc -> mc.gui.screen() == null);
        openMenu();
        check(picked("beast").equals(beast) && picked("secret").equals(secret), "picked options survive closing the menu");
        click("beast", "vine_spider");
        context.waitFor(mc -> mc.gui.screen() == null);
        context.waitTicks(5);
        check(beasts().equals(List.of("vine_spider 3 false")), "the click took the picked grade along: " + beasts());
        removeBeasts();
        for (var wrong : List.of(Map.<String, String>of(), Map.of("grade", "grade_6"), Map.of("grade", "5"), Map.of("rank", "grade_1"), Map.of("grade", "grade_1", "trial", "stele")))
            send("cultivation", "beast", "vine_spider", wrong);
        check(beasts().isEmpty(), "the server refuses options that are not on the list");
        send("general", "game_mode", "creative", Map.of("grade", "grade_1"));
        check(!is(ServerPlayer::isCreative), "nor does a row without options take any");
    }

    /** The whole cultivation tab in both languages; nothing may stick out or overlap. */
    private void pictures() {
        String before = context.computeOnClient(mc -> mc.options.languageCode);
        for (String language : new String[] {"en_us", "zh_tw"}) {
            language(language);
            openMenu();
            tab("cultivation");
            String wrong = context.computeOnClient(mc -> {
                var screen = (CheatScreen) mc.gui.screen();
                var spots = new ArrayList<CheatScreen.Spot>(screen.entries());
                spots.addAll(screen.picks());
                for (var e : screen.entries()) if (mc.font.width(e.text()) + (e.icon().isEmpty() ? 10 : 27) > e.width()) return "too long: " + e;
                for (var p : screen.picks()) if (mc.font.width(p.text()) + 10 > p.width()) return "too long: " + p;
                for (var a : spots) {
                    if (a.x() < 0 || a.x() + a.width() > mc.getWindow().getGuiScaledWidth()) return "sticks out: " + a;
                    for (var b : spots) if (a != b && a.x() < b.x() + b.width() && b.x() < a.x() + a.width() && a.y() < b.y() + b.height() && b.y() < a.y() + a.height()) return a + " overlaps " + b;
                }
                return "";
            });
            check(wrong.isEmpty(), "the layout fits in " + language + ": " + wrong);
            for (String row : new String[] {"beast", "secret", "inlay", "native_sword"}) {
                scrollTo(s -> s.entries().stream().filter(e -> e.row().equals(row)).reduce((a, b) -> b).orElseThrow());
                context.getInput().setCursorPos(0, 0);
                context.waitTicks(3);
                context.takeScreenshot("cheat-options-" + language + "-" + row);
            }
            context.getInput().pressKey(InputConstants.KEY_F8);
            context.waitFor(mc -> mc.gui.screen() == null);
        }
        language(before);
    }

    private void language(String code) {
        var reload = context.computeOnClient(mc -> {
            mc.getLanguageManager().setSelected(code);
            mc.options.languageCode = code;
            return mc.reloadResourcePacks();
        });
        context.waitFor(mc -> reload.isDone() && mc.gui.overlay() == null, 2400);
        context.waitTicks(5);
    }

    private void openMenu() {
        context.getInput().pressKey(InputConstants.KEY_F8);
        context.waitFor(mc -> mc.gui.screen() instanceof CheatScreen);
    }

    private void tab(String id) {
        int index = server.computeOnServer(s -> List.copyOf(Cheats.tabs().keySet()).indexOf(id));
        context.runOnClient(mc -> ((CheatScreen) mc.gui.screen()).select(index));
        context.waitTicks(2);
    }

    private Map<String, String> picked(String row) { return context.computeOnClient(mc -> ((CheatScreen) mc.gui.screen()).picked(row)); }

    private void click(String row, String choice) {
        click(screen -> screen.entries().stream().filter(e -> e.row().equals(row) && e.choice().equals(choice)).findFirst().orElseThrow());
    }

    private void pick(String row, String group, String option) {
        click(screen -> screen.picks().stream().filter(p -> p.row().equals(row) && p.group().equals(group) && p.option().equals(option)).findFirst().orElseThrow());
    }

    private void scrollTo(Function<CheatScreen, CheatScreen.Spot> which) {
        context.runOnClient(mc -> {
            var screen = (CheatScreen) mc.gui.screen();
            for (int i = 0; i < 200; i++) screen.mouseScrolled(0, 0, 0, 1);
            for (int i = 0; i < 200 && !screen.shows(which.apply(screen)); i++) screen.mouseScrolled(0, 0, 0, -1);
            if (!screen.shows(which.apply(screen))) throw new AssertionError("cannot scroll to " + which.apply(screen));
        });
    }

    private void click(Function<CheatScreen, CheatScreen.Spot> which) {
        scrollTo(which);
        double[] at = context.computeOnClient(mc -> {
            var screen = (CheatScreen) mc.gui.screen();
            var spot = which.apply(screen);
            double scale = mc.getWindow().getGuiScale();
            return new double[] {(spot.x() + spot.width() / 2.0) * scale, (screen.screenY(spot) + spot.height() / 2.0) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private void cultivation() {
        String[] realms = {"qi_condensation", "foundation", "golden_core", "nascent_soul", "deity"};
        for (String path : new String[] {"spell", "sword", "soul", "body"}) for (int i = 0; i < realms.length; i++) {
            run("cultivation", path, realms[i]);
            walks(path, i);
        }
        for (int i = 0; i < realms.length; i++) {
            run("cultivation", "sense", realms[i]);
            walks("spell", i);
        }
        run("cultivation", "body", "deity");
        check(is(p -> BodyArts.tempering(p).thunder() == 36 && BodyArts.tempering(p).full(Element.FIRE) && p.getMaxHealth() == 20 + 80 + 36), "a deity's body is fully tempered");
        int[] devoured = {0, 3, 10, 25, 50};
        String[] cores = {"none", "metal", "wood", "water", "fire", "earth"};
        for (int i = 0; i < cores.length; i++) {
            int grade = Math.max(1, i);
            String core = cores[i];
            run("cultivation", "native_sword", "qi_condensation", Map.of("core", core, "grade", "grade_" + grade));
            check(is(p -> {
                var inlay = dev.alan.cultivation.treasure.Inlay.of(NativeSwords.sword(p));
                return inlay == null ? core.equals("none") : inlay.element().getSerializedName().equals(core) && inlay.grade() == grade;
            }), "the native sword holds the picked core: " + core + " " + grade);
        }
        for (int i = 0; i < realms.length; i++) {
            run("cultivation", "native_sword", realms[i], Map.of("core", "none", "grade", "grade_1"));
            walks("sword", i);
            int expected = devoured[i];
            check(is(p -> NativeSwords.usable(p) && NativeSwords.devoured(NativeSwords.sword(p)) == expected), "a native sword that has devoured " + expected);
        }
        check(owned("cultivation:soul_banner") == 1, "one banner, however often it is asked for");
        for (int grade = 1; grade <= 9; grade++) {
            run("cultivation", "pill", "grade_" + grade);
            walks("pill", grade - 1);
            // What the next grade asks for is there too.
            int next = server.computeOnServer(s -> Cultivations.nextRealm(player(s)));
            check(grade == 9 || next == grade, "an alchemist of grade " + grade + " can go on (" + next + ")");
        }
        run("cultivation", "grotto");
        check(is(p -> Grottos.in(p.level())), "in the grotto");
        context.waitTicks(20);
        run("cultivation", "grotto");
        check(!is(p -> Grottos.in(p.level())), "out of the grotto");
        context.waitTicks(20);
        String[] demon = {"demon_seed_1", "demon_seed_2", "demon_seed_3", "demon_infant", "heavenly_demon"};
        for (int i = 0; i < demon.length; i++) {
            run("cultivation", "demon", demon[i]);
            walks("demon", i);
        }
        check(is(Avatar::made), "the demon has an avatar");
        run("cultivation", "reset");
        check(is(p -> Cultivations.path(p) == null && !Avatar.made(p) && p.getMaxHealth() == 20 && BodyArts.tempering(p).thunder() == 0), "a mortal again");

        clear();
        run("cultivation", "arrays");
        check(owned("cultivation:immortal_spirit_stone") == 64 && owned("cultivation:array_plate") == 4, "array supplies");
        clear();
        run("cultivation", "alchemy");
        check(owned("cultivation:thunder_blossom") == 64, "alchemy supplies");
        for (int grade = 1; grade <= 9; grade++) {
            clear();
            run("cultivation", "pills", "grade_" + grade);
            run("cultivation", "pills", "grade_" + grade);
            check(owned("cultivation:vajra_pill") == 16, "sixteen pills, also the second time");
        }
        for (String treasure : new String[] {"soul_bell", "heaven_seal", "flying_boat", "jade_vase", "plantain_fan", "treasure_basin", "wind_fire_wheels", "god_whip", "cosmos_ring"}) {
            clear();
            run("cultivation", "forging", treasure);
        }
        check(owned("minecraft:gold_block") == 1 && owned("minecraft:ender_pearl") == 4, "refining supplies");
        for (int quality = 1; quality <= 5; quality++) {
            clear();
            run("cultivation", "treasures", "quality_" + quality);
            check(owned("cultivation:cosmos_ring") == 1 && owned("cultivation:flying_boat") == 1, "every treasure of quality " + quality);
        }
        for (int quality = 1; quality <= 5; quality++) {
            clear();
            run("cultivation", "talismans", "quality_" + quality);
            for (var talisman : dev.alan.cultivation.talisman.Talisman.values()) check(owned("cultivation:" + talisman.key + "_talisman") == 64, "a stack of " + talisman.key + " of quality " + quality);
        }
        clear();
        for (String bag : new String[] {"low", "mid", "high", "supreme", "immortal"}) {
            run("cultivation", "bags", bag);
            check(owned("cultivation:" + bag + "_storage_bag") == 1, bag + " bag");
        }
        clear();
        for (Plant plant : Plant.WILD) {
            run("cultivation", "garden", plant.getSerializedName());
            context.waitTicks(10);
            check(server.computeOnServer(s -> {
                var level = player(s).level();
                var roots = List.copyOf(Garden.roots(level));
                boolean right = roots.size() == 1 && roots.getFirst().plant() == plant && roots.getFirst().growth().stage() == PlantStage.ANCIENT;
                for (var root : roots) level.removeBlock(root.getBlockPos(), false);
                return right;
            }), "a towering " + plant.getSerializedName());
            context.waitTicks(60);
        }

        clear();
        run("cultivation", "hybrids");
        context.waitTicks(10);
        check(server.computeOnServer(s -> {
            var level = player(s).level();
            var roots = List.copyOf(Garden.roots(level));
            boolean right = roots.stream().map(r -> r.plant()).collect(java.util.stream.Collectors.toSet()).equals(java.util.Set.of(Plant.JIANMU, Plant.GOURD_VINE)) && roots.stream().allMatch(r -> r.growth().stage() == PlantStage.ANCIENT);
            for (var root : roots) level.removeBlock(root.getBlockPos(), false);
            return right;
        }), "a towering jianmu and a towering gourd vine");
        for (String gourd : new String[] {"fire", "water", "catching"}) check(owned("cultivation:" + gourd + "_gourd") == 1, "a " + gourd + " gourd");
        context.waitTicks(200);

        for (BeastKind kind : BeastKind.values()) {
            run("cultivation", "pet", kind.key(), Map.of("grade", "king"));
            check(is(p -> Pets.roster(p).favourite().filter(pet -> pet.kind() == kind && pet.king() && pet.health() == pet.maxHealth()).isPresent()), "a king to ride: " + kind.key());
        }
        for (int grade = 1; grade <= 5; grade++) {
            var picked = Map.of("grade", "grade_" + grade);
            for (BeastKind kind : BeastKind.values()) {
                run("cultivation", "pet", kind.key(), picked);
                int wanted = grade;
                check(is(p -> Pets.roster(p).favourite().filter(pet -> pet.kind() == kind && pet.grade() == wanted && pet.health() == pet.maxHealth()).isPresent()), "a pet " + kind.key() + " of grade " + grade);
                run("cultivation", "beast", kind.key(), picked);
                check(beasts().equals(List.of(kind.key() + " " + grade + " false")), "a " + kind.key() + " of grade " + grade + ": " + beasts());
                removeBeasts();
                run("cultivation", "king", kind.key(), picked);
                check(beasts().equals(List.of(kind.key() + " " + grade + " true")), "a king " + kind.key() + " of grade " + grade + ": " + beasts());
                removeBeasts();
            }
            for (Element element : Element.values()) {
                clear();
                run("cultivation", "core", element.getSerializedName(), picked);
                check(cores().equals(Map.of(element.getSerializedName() + " " + grade, 16)), "sixteen " + element + " cores of grade " + grade + ": " + cores());
            }
            clear();
            // The second time there is nothing left to give.
            for (int twice = 0; twice < 2; twice++) {
                run("cultivation", "inlay", "grade_" + grade);
                kit(grade);
            }
            server.runCommand("clear @p cultivation:god_whip");
            run("cultivation", "inlay", "grade_" + grade);
            kit(grade);
        }
        clear();
        // What a pet kills unlocks its form, as if its master had done it.
        run("cultivation", "pet", "goldrend_wolf", Map.of("grade", "grade_5"));
        check(!is(p -> Shapeshifter.unlocks(p).contains(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.HUSK).toString())), "no husk so far");
        server.runOnServer(s -> {
            Pets.order(player(s), PetOrder.CALL, null, "");
            var husk = EntityTypes.HUSK.create(player(s).level(), EntitySpawnReason.COMMAND);
            husk.setPos(player(s).position());
            player(s).level().addFreshEntity(husk);
            Pets.body(player(s)).doHurtTarget(player(s).level(), husk);
            check(husk.isDeadOrDying(), "a pet of the highest grade kills a husk at once");
        });
        check(is(p -> Shapeshifter.unlocks(p).contains(BuiltInRegistries.ENTITY_TYPE.getKey(EntityTypes.HUSK).toString())), "its form is unlocked");
        server.runOnServer(s -> Pets.stow(player(s)));
        server.runCommand("difficulty peaceful");
        for (String row : new String[] {"beast", "king"}) check(!attempt("cultivation", row, "flame_fox", Map.of("grade", "grade_1")).isEmpty(), "a peaceful world has no " + row + ", and it says so");
        check(beasts().isEmpty(), "none came");
        server.runCommand("difficulty normal");
    }

    private void kit(int grade) {
        String wrong = server.computeOnServer(s -> {
            var inventory = player(s).getInventory();
            var found = new TreeMap<String, Integer>();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                var stack = inventory.getItem(i);
                if (stack.isEmpty()) continue;
                String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
                if (stack.is(BeastContent.CORE)) name += " " + InnerCoreItem.element(stack).getSerializedName() + " " + InnerCoreItem.grade(stack);
                else if (!name.equals("refining_forge")) name += " " + stack.get(TreasureContent.QUALITY);
                found.merge(name, stack.getCount(), Integer::sum);
            }
            var wanted = new TreeMap<String, Integer>(Map.of("refining_forge", 1, "heaven_seal 5", 1, "god_whip 5", 1, "cosmos_ring 5", 1));
            for (Element element : Element.values()) wanted.put("inner_core " + element.getSerializedName() + " " + grade, 1);
            return found.equals(wanted) ? "" : found.toString();
        });
        check(wrong.isEmpty(), "the inlay kit of grade " + grade + " is complete, with nothing twice " + wrong);
    }

    /** Every beast near the player: kind, grade and whether it is a king. */
    private List<String> beasts() {
        return server.computeOnServer(s -> player(s).level().getEntitiesOfClass(Beast.class, player(s).getBoundingBox().inflate(60), Entity::isAlive).stream()
            .map(b -> b.kind().key() + " " + b.grade() + " " + b.isKing()).toList());
    }

    private void removeBeasts() {
        server.runOnServer(s -> player(s).level().getEntitiesOfClass(Beast.class, player(s).getBoundingBox().inflate(60)).forEach(Entity::discard));
    }

    private Map<String, Integer> cores() {
        return server.computeOnServer(s -> {
            var out = new TreeMap<String, Integer>();
            var inventory = player(s).getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                var stack = inventory.getItem(i);
                if (stack.is(BeastContent.CORE)) out.merge(InnerCoreItem.element(stack).getSerializedName() + " " + InnerCoreItem.grade(stack), stack.getCount(), Integer::sum);
            }
            return out;
        });
    }

    /** Opening secret realms: exactly the one that was picked, and a reason whenever it cannot be done. */
    private void secrets() {
        server.runCommand("tp @p 0 200 0 0 0");
        context.waitTicks(5);
        var first = Map.of("grade", "grade_1", "trial", "gallery");
        server.runCommand("fill 0 200 6 0 218 6 minecraft:stone");
        check(!attempt("cultivation", "secret", "metal", first).isEmpty() && gate() == null, "no room for a gate, and it says so");
        server.runCommand("fill 0 200 6 0 218 6 minecraft:air");
        Trial[] trials = Trial.values();
        int number = -1;
        for (int i = 0; i < Element.values().length; i++) {
            Element element = Element.values()[i];
            Trial trial = trials[i % trials.length];
            int grade = i + 1;
            run("cultivation", "secret", element.getSerializedName(), Map.of("grade", "grade_" + grade, "trial", trial.getSerializedName()));
            var realm = gate();
            check(realm != null && realm.element() == element && realm.grade() == grade && realm.trial() == trial, "the gate leads to " + element + " " + grade + " " + trial + ": " + realm);
            check(number < 0 || realm.index() == number, "it is still the same gate");
            number = realm.index();
            for (int wait = 0; wait < 100 && !gate().built(); wait++) context.waitTicks(5);
            check(gate().built(), "and the realm is there");
        }
        context.takeScreenshot("cheat-secret-gate");
        server.runOnServer(s -> SecretRealms.enter(player(s), SecretRealms.realm(s, realmAhead(s).index())));
        context.waitTicks(40);
        check(is(p -> SecretRealms.in(p.level())), "in the secret realm");
        check(is(p -> {
            var realm = SecretRealms.at(p.level(), p.getX(), p.getZ());
            return realm != null && realm.element() == Element.values()[Element.values().length - 1] && realm.grade() == 5;
        }), "in the one that was opened last");
        check(!attempt("cultivation", "secret", "metal", first).isEmpty(), "inside a realm it says why not");
        // The same as the player sees it.
        context.runOnClient(mc -> mc.gui.toastManager().clear());
        send("cultivation", "secret", "metal", first);
        context.takeScreenshot("cheat-secret-refused");
        server.runOnServer(s -> SecretRealms.exit(player(s), SecretRealms.at(player(s).level(), player(s).getX(), player(s).getZ())));
        context.waitTicks(20);
        check(!is(p -> SecretRealms.in(p.level())), "out of the secret realm");
        // Make room for the warehouse.
        server.runCommand("fill -20 200 -20 20 215 20 minecraft:air");
        server.runCommand("kill @e[type=item]");
        server.runCommand("tp @p 0 200 0 0 0");
        context.waitTicks(20);
        clear();
    }

    private SecretRealm gate() { return server.computeOnServer(CheatPackGameTest::realmAhead); }

    /** What lies behind the gate near the player; null when there is no gate. */
    private static SecretRealm realmAhead(MinecraftServer server) {
        var core = SecretRealms.nearestCore(player(server).level(), player(server).blockPosition(), 16);
        return core == null ? null : SecretRealms.realm(server, core.realm());
    }

    private void walks(String path, int realm) {
        String now = server.computeOnServer(s -> Cultivations.path(player(s)).id().getPath() + " " + Cultivations.progress(player(s)).realm());
        check(now.equals(path + " " + realm), "on " + path + " " + realm + " (" + now + ")");
        // Nothing but the last realm may be left without a way up; the heavenly demon's avatar has its own conditions.
        if (realm < 4 && !path.equals("pill") && !path.equals("demon")) check(server.computeOnServer(s -> Cultivations.nextRealm(player(s))) == realm + 1, path + " " + realm + " can go on");
    }

    private void general() {
        run("general", "game_mode", "spectator");
        run("general", "game_mode", "creative");
        run("general", "game_mode", "survival");
        run("general", "invulnerable", "off");
        run("general", "invulnerable", "on");
        server.runOnServer(s -> player(s).hurtServer(player(s).level(), player(s).damageSources().lava(), 1000));
        check(is(p -> p.isAlive() && p.getHealth() == p.getMaxHealth()), "nothing hurts");
        run("general", "invulnerable", "off");
        check(!is(p -> p.hasEffect(MobEffects.RESISTANCE)), "vulnerable again");
        server.runOnServer(s -> {
            player(s).setHealth(1);
            player(s).getFoodData().setFoodLevel(1);
        });
        run("general", "refill");
        context.waitTicks(5);
        check(is(p -> p.getHealth() == p.getMaxHealth() && p.getFoodData().getFoodLevel() == 20), "health and hunger are full");
        for (int twice = 0; twice < 2; twice++) for (String time : new String[] {"night", "midnight", "day", "noon"}) run("general", "time", time);
        for (String weather : new String[] {"rain", "thunder", "clear"}) run("general", "weather", weather);
        server.runCommand("execute at @p run summon minecraft:husk ~6 ~ ~ {Tags:[\"cheat_test\"]}");
        server.runCommand("execute at @p run summon minecraft:cow ~6 ~ ~2 {Tags:[\"cheat_test\"]}");
        context.waitTicks(2);
        // Only our own two: this world has wild animals too.
        check(tagged(EntityTypes.HUSK) == 1 && tagged(EntityTypes.COW) == 1, "a husk and a cow are here");
        run("general", "clear_monsters");
        int husks = tagged(EntityTypes.HUSK), cows = tagged(EntityTypes.COW);
        check(husks == 0 && cows == 1, "the husk is gone, the cow stays (" + husks + ", " + cows + "; cows in the world: "
            + server.computeOnServer(s -> player(s).level().getEntities(EntityTypes.COW, Entity::isAlive).size()) + ")");
    }

    private void shapeshift() {
        run("shapeshift", "unlock_all");
        server.runCommand("execute as @p run shapeshift into minecraft:pig");
        context.waitTicks(5);
        run("shapeshift", "human");
        run("shapeshift", "human");
        run("shapeshift", "reset");
        context.waitTicks(5);
    }

    private void combat() {
        run("combat", "trinkets");
        check(is(p -> Trinkets.all().stream().allMatch(t -> Trinkets.worn(p, t))), "every trinket is worn");
        clear();
        run("combat", "gear");
        check(is(p -> p.getArmorValue() >= 20) && owned("minecraft:bow") == 1, "armor and bow");
        run("general", "invulnerable", "on");
        for (String kind : new String[] {"summon", "summon_true"}) {
            run("combat", "form_king", kind);
            context.waitTicks(20);
            check(server.computeOnServer(s -> FormKingFights.running().size()) == 1, "the Form King is here: " + kind);
            // Its body goes with the other monsters; the fight has to cope.
            if (kind.equals("summon")) run("combat", "form_king", "abort");
        }
        run("general", "clear_monsters");
        context.waitTicks(20);
        check(server.computeOnServer(s -> FormKingFights.running().size()) == 0, "without its body the fight is over");
        run("general", "invulnerable", "off");
        server.runCommand("fill -30 200 -30 30 210 30 minecraft:air");
    }

    private void logistics() {
        run("logistics", "demo");
        context.waitTicks(60);
        String state = server.computeOnServer(s -> {
            var network = Network.scan(player(s).level(), new BlockPos(0, 200, 3));
            return network.usable() + " " + network.count(new ItemStack(net.minecraft.world.item.Items.DIAMOND)) + " " + network.count(new ItemStack(net.minecraft.world.item.Items.TORCH));
        });
        context.takeScreenshot("cheat-warehouse");
        check(state.startsWith("true 256 ") && !state.endsWith(" 0"), "the warehouse works, holds the goods and crafts torches (" + state + ")");
        // There is no room for a second one in the same place.
        check(!attempt("logistics", "demo", Cheats.RUN).isEmpty(), "a blocked warehouse says so");
    }

    private void mechanism() {
        // Beside the warehouse, which holds goods and so is not built over.
        server.runCommand("tp @p 30 200 -30 180 0");
        server.runCommand("fill 10 199 -64 40 199 -30 minecraft:grass_block");
        context.waitTicks(10);
        run("mechanism", "demo");
        context.waitTicks(20);
        context.takeScreenshot("cheat-mechanism");
        check(server.computeOnServer(s -> dev.alan.mechanism.MechanismStore.get(s).all().size()) == 6, "a house with six mechanisms");
        // On the other side, for each job a place of its own to work.
        String[] jobs = {"dig", "fell", "gather", "carry", "build", "guard"};
        server.runCommand("fill -10 199 -110 134 199 -70 minecraft:grass_block");
        for (int i = 0; i < jobs.length; i++) {
            server.runCommand("tp @p " + i * 22 + " 200 -76 180 0");
            context.waitTicks(10);
            run("mechanism", "puppets", jobs[i]);
            context.waitTicks(5);
            int count = i + 1;
            check(server.computeOnServer(s -> player(s).level().getEntities(dev.alan.mechanism.MechanismsMod.PUPPET, e -> true).size()) == count, "a puppet at work: " + jobs[i]);
        }
        context.takeScreenshot("cheat-puppets");
        server.runCommand("execute as @p at @s run mechanism puppet remove");
        clear();
        run("mechanism", "scroll");
        check(is(p -> p.getInventory().hasAnyMatching(stack -> stack.has(dev.alan.mechanism.MechanismsMod.SCROLL) && stack.get(dev.alan.mechanism.MechanismsMod.SCROLL).blocks() > 0)), "a building scroll with a house on it");
        server.runCommand("tp @p 0 200 0 0 0");
        context.waitTicks(10);
    }

    private void atlas() {
        run("atlas", "markers");
        context.waitTicks(5);
        check(context.computeOnClient(mc -> dev.alan.atlas.client.MapSession.current().world.markers().all().size()) >= 8, "demo markers");
        run("atlas", "places");
        context.waitTicks(5);
        check(context.computeOnClient(mc -> java.util.Arrays.stream(dev.alan.atlas.map.PlaceKind.values()).allMatch(kind -> dev.alan.atlas.client.FoundPlaces.in(mc.level.dimension()).stream().anyMatch(p -> p.kind() == kind))), "a demo icon of every kind of place");
        for (String mob : new String[] {"husk", "enderman", "warden"}) {
            var type = BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(mob));
            int before = server.computeOnServer(s -> player(s).level().getEntities(type, e -> true).size());
            run("atlas", "enemies", mob);
            check(server.computeOnServer(s -> player(s).level().getEntities(type, e -> true).size()) > before, "an enemy: " + mob);
            server.runCommand("kill @e[type=minecraft:" + mob + "]");
        }
        run("atlas", "clear");
        context.waitTicks(5);
        check(context.computeOnClient(mc -> dev.alan.atlas.client.MapSession.current().world.markers().all().isEmpty()), "the markers are cleared");
        run("atlas", "reveal");
        int x = server.computeOnServer(s -> player(s).getBlockX()), z = server.computeOnServer(s -> player(s).getBlockZ());
        for (int i = 0; i < 120 && !mapped(x + 250, z + 250); i++) context.waitTicks(10);
        check(mapped(x + 250, z + 250) && mapped(x - 250, z - 250), "the land around is on the map");
        // The ten that need no other mod, in the nether and the end too, and back to where the rest of the test goes on.
        server.runCommand("difficulty peaceful");
        for (var kind : dev.alan.atlas.map.PlaceKind.values()) if (kind.ordinal() <= dev.alan.atlas.map.PlaceKind.MANSION.ordinal()) {
            run("atlas", "visit", kind.id());
            boolean found = false;
            for (int i = 0; i < 40 && !found; i++) {
                context.waitTicks(5);
                found = is(p -> dev.alan.atlas.Explorer.known(p).all().stream().anyMatch(place -> place.kind() == kind));
            }
            check(found, "a real one, and it is on the map: " + kind.id());
        }
        server.runCommand("execute in minecraft:overworld run tp @p 0 200 0 0 0");
        server.runCommand("difficulty normal");
        context.waitTicks(40);
        check(dimension().equals("minecraft:overworld"), "back on the platform");
    }

    private boolean mapped(int x, int z) {
        return context.computeOnClient(mc -> dev.alan.atlas.client.MapSession.known(dev.alan.atlas.client.MapSession.current().look(x, z).orTimeout(10, java.util.concurrent.TimeUnit.SECONDS).join()));
    }

    private void mineWorld() {
        run("mineworld", "new");
        String first = dimension();
        check(first.startsWith("mineworld:"), "in a mine world (" + first + ")");
        context.waitTicks(20);
        run("mineworld", "leave");
        check(dimension().equals("minecraft:overworld"), "back in the overworld");
        check(!attempt("mineworld", "leave", Cheats.RUN).isEmpty(), "leaving twice says why not");
        context.waitTicks(20);
        run("mineworld", "enter");
        check(dimension().equals(first), "the newest world is the one just made");
        run("mineworld", "city");
        check(is(p -> City.contains(p.level(), p.blockPosition())), "in the city");
        context.waitTicks(100);
        context.takeScreenshot("cheat-city");
        for (String biome : new String[] {"crystal_cave", "lush_cave", "dripstone_cave", "ore_nest", "sulfur_cave", "deep_dark"}) {
            run("mineworld", "biome", biome);
            check(is(p -> p.level().getBiome(p.blockPosition()).unwrapKey().orElseThrow().identifier().getPath().equals(biome)), "in the " + biome);
            check(is(p -> p.level().noCollision(p)), "not inside a wall in the " + biome);
            context.waitTicks(10);
        }
        run("mineworld", "ancient_city");
        context.waitTicks(100);
        context.takeScreenshot("cheat-ancient-city");
        String where = server.computeOnServer(s -> player(s).blockPosition().toShortString() + " " + player(s).level().getBlockState(player(s).blockPosition().below()));
        check(is(p -> p.level().structureManager().getStructureAt(p.blockPosition(), p.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
            .getOrThrow(net.minecraft.world.level.levelgen.structure.BuiltinStructures.ANCIENT_CITY).value()).isValid() && p.level().noCollision(p)), "standing in the ancient city: " + where);
        // Not where the warden listens.
        run("mineworld", "biome", "lush_cave");
        for (String tier : new String[] {"tier_c", "tier_b", "tier_a"}) {
            int before = monsters();
            run("mineworld", "wanted", tier);
            check(monsters() > before, "a wanted mob came: " + tier);
        }
        run("general", "clear_monsters");
        check(monsters() == 0, "and went");
        run("mineworld", "leave");
        context.waitTicks(20);
    }

    /** On a server, somebody without rights gets neither the menu nor anything on it. */
    private void strangers() {
        try (var dedicated = context.worldBuilder().createServer(); var connection = dedicated.connect()) {
            server = dedicated;
            connection.waitForChunksRender();
            server.runCommand("gamemode survival @a");
            context.waitTicks(10);
            context.getInput().pressKey(InputConstants.KEY_F8);
            context.waitTicks(20);
            check(context.computeOnClient(mc -> mc.gui.screen() == null), "no menu without rights");
            send("general", "game_mode", "creative");
            check(!is(ServerPlayer::isCreative), "no entry without rights");
            server.runOnServer(s -> s.getPlayerList().op(player(s).nameAndId()));
            context.waitTicks(10);
            context.getInput().pressKey(InputConstants.KEY_F8);
            context.waitFor(mc -> mc.gui.screen() instanceof CheatScreen);
            context.getInput().pressKey(InputConstants.KEY_F8);
            send("general", "game_mode", "creative");
            check(is(ServerPlayer::isCreative), "operators may");
        }
    }

    private void send(String tab, String row, String choice) { send(tab, row, choice, Map.of()); }

    private void send(String tab, String row, String choice, Map<String, String> options) {
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Run(tab, row, choice, options)));
        context.waitTicks(10);
    }

    private void run(String tab, String row) { run(tab, row, Cheats.RUN); }

    private void run(String tab, String row, String choice) { run(tab, row, choice, Map.of()); }

    private void run(String tab, String row, String choice, Map<String, String> options) {
        ran.add(tab + "/" + row + "/" + choice);
        options.forEach((group, option) -> ran.add(tab + "/" + row + "/" + group + "=" + option));
        long start = System.nanoTime();
        var problems = attempt(tab, row, choice, options);
        System.out.println("[cheat-test] " + tab + "/" + row + "/" + choice + " " + options + " took " + (System.nanoTime() - start) / 1_000_000 + " ms");
        check(problems.isEmpty(), tab + "/" + row + "/" + choice + " works: " + problems);
        context.waitTicks(2);
    }

    private List<String> attempt(String tab, String row, String choice) { return attempt(tab, row, choice, Map.of()); }

    private List<String> attempt(String tab, String row, String choice, Map<String, String> options) {
        return server.computeOnServer(s -> CheatRunner.run(player(s), java.util.Objects.requireNonNull(Cheats.plan(tab, row, choice, options), tab + "/" + row + "/" + choice)).stream().map(Component::getString).toList());
    }

    private void clear() { server.runCommand("clear @p"); }

    private int owned(String id) {
        return server.computeOnServer(s -> {
            Item item = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(id));
            return player(s).getInventory().countItem(item);
        });
    }

    private int tagged(net.minecraft.world.entity.EntityType<?> type) {
        return server.computeOnServer(s -> player(s).level().getEntities(type, e -> e.isAlive() && e.entityTags().contains("cheat_test")).size());
    }

    private int monsters() {
        return server.computeOnServer(s -> player(s).level().getEntitiesOfClass(Entity.class, player(s).getBoundingBox().inflate(60),
            e -> e instanceof net.minecraft.world.entity.monster.Enemy && e.isAlive() && !e.isPermanentlyInvulnerable()).size());
    }

    private String dimension() { return server.computeOnServer(s -> player(s).level().dimension().identifier().toString()); }

    private boolean is(Predicate<ServerPlayer> test) { return server.computeOnServer(s -> test.test(player(s))); }

    private static ServerPlayer player(MinecraftServer server) { return server.getPlayerList().getPlayers().getFirst(); }

    private static void check(boolean ok, String what) {
        System.out.println("[cheat-test] " + (ok ? "ok: " : "FAILED: ") + what);
        if (!ok) throw new AssertionError("FAILED: " + what);
    }
}
