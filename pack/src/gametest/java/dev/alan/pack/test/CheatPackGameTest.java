package dev.alan.pack.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cheat.CheatRunner;
import dev.alan.cheat.Cheats;
import dev.alan.cheat.Payloads;
import dev.alan.cheat.client.CheatScreen;
import dev.alan.combat.Trinkets;
import dev.alan.combat.boss.FormKingFights;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.tribulation.Tribulations;
import dev.alan.logistics.Network;
import dev.alan.mineworld.city.City;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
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
            cultivation();
            general();
            shapeshift();
            logistics();
            combat();
            mineWorld();
            // Last, because it goes on for a while.
            run("cultivation", "spell", "foundation");
            run("cultivation", "tribulation");
            check(is(Tribulations::active), "the tribulation has begun");
            List<String> missed = server.computeOnServer(s -> Cheats.tabs().entrySet().stream().flatMap(t -> t.getValue().rows().stream()
                .flatMap(r -> r.buttons().stream().map(c -> t.getKey() + "/" + r.id() + "/" + c.id()))).filter(id -> !ran.contains(id)).toList());
            check(missed.isEmpty(), "every entry was run, not " + missed);
        }
        strangers();
    }

    private void menu() {
        check(server.computeOnServer(s -> !s.getCommands().getDispatcher().getRoot().getChild("time").canUse(player(s).createCommandSourceStack())), "commands are off in this world");
        context.getInput().pressKey(InputConstants.KEY_F8);
        context.waitFor(mc -> mc.gui.screen() instanceof CheatScreen);
        int tabs = server.computeOnServer(s -> Cheats.tabs().size());
        check(tabs == 6, "six tabs (" + tabs + ")");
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

    private void click(String row, String choice) {
        double[] at = context.computeOnClient(mc -> {
            var screen = (CheatScreen) mc.gui.screen();
            var entry = screen.entries().stream().filter(e -> e.row().equals(row) && e.choice().equals(choice)).findFirst().orElseThrow();
            double scale = mc.getWindow().getGuiScale();
            return new double[] {(entry.x() + entry.width() / 2.0) * scale, (screen.screenY(entry) + entry.height() / 2.0) * scale};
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
        check(is(p -> BodyArts.tempering(p).thunder() == 36 && BodyArts.tempering(p).full(Element.FIRE) && p.getMaxHealth() == 20 + 80 + 36), "a deity's body is fully tempered");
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
        clear();
        for (String bag : new String[] {"low", "mid", "high", "supreme", "immortal"}) {
            run("cultivation", "bags", bag);
            check(owned("cultivation:" + bag + "_storage_bag") == 1, bag + " bag");
        }
        clear();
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

    private void send(String tab, String row, String choice) {
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Run(tab, row, choice)));
        context.waitTicks(10);
    }

    private void run(String tab, String row) { run(tab, row, Cheats.RUN); }

    private void run(String tab, String row, String choice) {
        ran.add(tab + "/" + row + "/" + choice);
        long start = System.nanoTime();
        var problems = attempt(tab, row, choice);
        System.out.println("[cheat-test] " + tab + "/" + row + "/" + choice + " took " + (System.nanoTime() - start) / 1_000_000 + " ms");
        check(problems.isEmpty(), tab + "/" + row + "/" + choice + " works: " + problems);
        context.waitTicks(2);
    }

    private List<String> attempt(String tab, String row, String choice) {
        return server.computeOnServer(s -> CheatRunner.run(player(s), java.util.Objects.requireNonNull(Cheats.plan(tab, row, choice), tab + "/" + row + "/" + choice)).stream().map(Component::getString).toList());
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
