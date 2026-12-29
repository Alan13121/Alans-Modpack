package dev.alan.atlas.test;

import com.mojang.authlib.GameProfile;
import dev.alan.atlas.client.AtlasConfig;
import dev.alan.atlas.client.FoundPlaces;
import dev.alan.atlas.client.LiveIcons;
import dev.alan.atlas.client.api.MapIcon;
import dev.alan.atlas.map.PlaceKind;
import dev.alan.atlas.map.Sign;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

/** What the other mods have to say to the map: their places, companions and enemies with signs of their own. Only with {@code ATLAS_WITH_MODS=1}. */
public final class AtlasPlacesGameTest extends MapTest {
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("places", true)) places();
        if (wanted("city", true)) city();
        if (wanted("company", true)) company();
    }

    private void run(String... commands) { commands(server, commands); }

    private long count(String dimension, PlaceKind kind) {
        return context.computeOnClient(mc -> FoundPlaces.in(ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimension))).stream().filter(p -> p.kind() == kind).count());
    }
    private long count(PlaceKind kind) { return count(context.computeOnClient(mc -> mc.level.dimension().identifier().toString()), kind); }

    private boolean quest(String id) {
        return server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAdvancements().getOrStartProgress(s.getAdvancements().get(Identifier.fromNamespaceAndPath("guide", id))).isDone());
    }

    private void places() {
        TestWorldSave save;
        try (var world = context.worldBuilder().create()) {
            server = world.getServer();
            save = world.getWorldSave();
            world.getConnection().waitForChunksRender();
            config(c -> AtlasConfig.DEFAULT);
            run("gamemode creative", "time set noon", "gamerule spawn_mobs false", "difficulty peaceful", "cultivation path cultivation:sword", "cultivation realm 4", "tp @s 0.5 -60 0.5 0 0");
            String owner = context.computeOnClient(mc -> {
                int[] parts = net.minecraft.core.UUIDUtil.uuidToIntArray(mc.player.getUUID());
                return "[I;" + parts[0] + "," + parts[1] + "," + parts[2] + "," + parts[3] + "]";
            });
            run("setblock 0 -60 60 combat:form_altar");
            context.waitTicks(45);
            check(count(PlaceKind.ALTAR) == 0, "60 blocks away is too far");
            run("tp @s 0.5 -60 20.5 0 0");
            context.waitTicks(25);
            check(count(PlaceKind.ALTAR) == 1, "40 blocks away is not");
            run("setblock 0 -60 60 air");
            context.waitTicks(25);
            check(count(PlaceKind.ALTAR) == 0, "when it is taken away, so is its icon");

            run("tp @s 0.5 -60 0.5 0 0", "logistics demo");
            run("setblock 5 -60 5 logistics:teleporter{owner:" + owner + "}", "setblock 8 -60 5 logistics:teleporter");
            run("setblock -5 -60 5 cultivation:array_plate{type:\"teleport\"}", "setblock -8 -60 5 cultivation:array_plate");
            run("setblock 5 -60 -5 combat:form_altar");
            run("tp @s 0.5 -60 0.5 180 0", "cultivation plant tea_tree 4", "tp @s 20.5 -60 -20.5 180 0", "cultivation plant jianmu 5", "tp @s -20.5 -60 -10.5 0 0", "cultivation secret fire 1 gallery", "tp @s 0.5 -60 0.5 0 0");
            context.waitTicks(120);
            for (var kind : new PlaceKind[] {PlaceKind.CONTROLLER, PlaceKind.TELEPORTER, PlaceKind.ARRAY, PlaceKind.ALTAR, PlaceKind.PLANT, PlaceKind.JIANMU, PlaceKind.GATE}) check(count(kind) == 1, kind.id() + ": one icon, and none for those that are not mine (" + count(kind) + ")");
            check(quest("ch8/five_places") && !quest("ch8/monster_city"), "five kinds are enough for the quest");
            context.takeScreenshot("atlas-mod-places");
            context.waitTicks(60);
            check(count(PlaceKind.PLANT) == 1 && count(PlaceKind.GATE) == 1, "looking again adds nothing");

            // Built by somebody else.
            run("data merge block 5 -60 5 {owner:[I;1,2,3,4]}");
            context.waitTicks(25);
            check(count(PlaceKind.TELEPORTER) == 0, "the teleporter of somebody else is their business");

            // Unloaded, and removed while away.
            run("tp @s 300.5 -60 20.5 0 0");
            context.waitTicks(60);
            run("setblock 300 -60 0 combat:form_altar");
            for (int i = 0; i < 60 && loaded(0, 0); i++) context.waitTicks(10);
            check(!loaded(0, 0), "the chunk is unloaded");
            context.waitTicks(30);
            check(count(PlaceKind.CONTROLLER) == 1 && count(PlaceKind.ARRAY) == 1 && count(PlaceKind.ALTAR) == 2, "what is unloaded stays on the map (" + count(PlaceKind.CONTROLLER) + count(PlaceKind.ARRAY) + count(PlaceKind.ALTAR) + ")");
            run("forceload add 0 0 15 15");
            context.waitTicks(20);
            run("fill -5 -60 5 5 -60 5 air", "setblock 5 -60 -5 air", "fill -20 -60 2 20 -58 9 air", "forceload remove all");
            context.waitTicks(20);
            run("tp @s 0.5 -60 0.5 0 0");
            context.waitTicks(60);
            check(count(PlaceKind.CONTROLLER) == 0 && count(PlaceKind.ARRAY) == 0 && count(PlaceKind.ALTAR) == 1, "what was removed while nobody was there is noticed when somebody comes back");
            check(count(PlaceKind.JIANMU) == 1 && count(PlaceKind.GATE) == 1, "the others stay");

            // A secret realm.
            run("tp @s -20.5 -60 -10.5 0 0");
            context.waitTicks(20);
            run("tp @s ^ ^1 ^6");
            inWorld("cultivation:secret_realm");
            run("setblock ~2 ~ ~ combat:form_altar");
            context.waitTicks(30);
            check(count(PlaceKind.ALTAR) == 1, "places in a secret realm are on the map");
            run("execute in minecraft:overworld run tp @s 0.5 -60 0.5 0 0");
            inWorld("minecraft:overworld");
            check(context.computeOnClient(mc -> FoundPlaces.in(ResourceKey.create(Registries.DIMENSION, Identifier.parse("cultivation:secret_realm"))).isEmpty()), "and gone with it");
            check(count(PlaceKind.ALTAR) == 1 && count(PlaceKind.GATE) == 1, "those outside are still there");
        }
        try (var world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(60);
            check(count(PlaceKind.JIANMU) == 1 && count(PlaceKind.GATE) == 1, "all of it is there when the save is opened again");
        }
    }

    /** Two mine worlds. */
    private void city() {
        TestWorldSave save;
        try (var world = context.worldBuilder().adjustSettings(s -> s.setGenerateStructures(true)).create()) {
            server = world.getServer();
            save = world.getWorldSave();
            world.getConnection().waitForChunksRender();
            config(c -> AtlasConfig.DEFAULT);
            run("gamemode creative", "gamerule spawn_mobs false", "difficulty peaceful");
            run("mineworld new");
            arrive();
            String first = context.computeOnClient(mc -> mc.level.dimension().identifier().toString());
            run("mineworld city");
            context.waitTicks(100);
            check(count(PlaceKind.MONSTER_CITY) == 1, "the monster city is one place");
            check(quest("ch8/monster_city"), "and the quest is done");
            context.takeScreenshot("atlas-monster-city");
            run("tp @s ~40 ~10 ~40");
            context.waitTicks(40);
            check(count(PlaceKind.MONSTER_CITY) == 1, "from another corner too");
            run("mineworld leave");
            inWorld("minecraft:overworld");
            run("mineworld new");
            arrive();
            String second = context.computeOnClient(mc -> mc.level.dimension().identifier().toString());
            check(!first.equals(second) && count(second, PlaceKind.MONSTER_CITY) == 0 && count(first, PlaceKind.MONSTER_CITY) == 1, "the second mine world has places of its own: " + first + ", " + second);
            run("mineworld leave");
            inWorld("minecraft:overworld");
        }
        try (var world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(60);
            check(count("mineworld:w1", PlaceKind.MONSTER_CITY) == 1 && count("mineworld:w2", PlaceKind.MONSTER_CITY) == 0, "it is there when the save is opened again");
        }
    }

    private boolean loaded(int x, int z) { return server.computeOnServer(s -> s.overworld().getChunkSource().getChunkNow(x, z) != null); }

    private void arrive() {
        context.waitFor(mc -> mc.level != null && mc.level.dimension().identifier().getNamespace().equals("mineworld") && mc.gui.screen() == null, 1200);
        context.waitTicks(60);
    }

    private void key(String name) {
        KeyMapping key = context.computeOnClient(mc -> Arrays.stream(mc.options.keyMappings).filter(k -> k.getName().equals("key.cultivation." + name)).findFirst().orElseThrow());
        context.getInput().pressKey(key);
    }

    // --- companions and enemies

    private List<MapIcon> icons(Predicate<MapIcon> which) { return context.computeOnClient(mc -> LiveIcons.all().stream().filter(which).toList()); }
    private List<MapIcon> icons(Sign sign) { return icons(i -> i.sign() == sign); }

    private void friend(String command) {
        server.runOnServer(s -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withEntity(s.overworld().players().stream().filter(FakePlayer.class::isInstance).findFirst().orElseThrow()), command));
    }

    private void company() {
        try (var world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            config(c -> AtlasConfig.DEFAULT);
            run("gamemode creative", "time set noon", "gamerule spawn_mobs false", "difficulty normal", "cultivation path cultivation:sword", "cultivation realm 4", "tp @s 0.5 -60 0.5 0 0");
            run("cultivation pet goldrend_wolf 3");
            context.waitTicks(10);
            key("pet");
            context.waitTicks(40);
            check(icons(Sign.PAW).size() == 1, "the pet is on the map");
            check(icons(i -> i.sign() == Sign.BEAST).isEmpty(), "and is no enemy");
            context.takeScreenshot("atlas-pet");
            // Watching from afar is the one way to get away from it.
            run("forceload add 0 0", "gamemode spectator", "tp @s 260.5 -40 0.5 -90 0");
            context.waitTicks(40);
            var paw = icons(Sign.PAW);
            boolean seen = context.computeOnClient(mc -> {
                for (var entity : mc.level.entitiesForRendering()) if (entity.getClass().getSimpleName().equals("SpiritPet")) return true;
                return false;
            });
            check(!seen && paw.size() == 1 && Math.abs(paw.getFirst().x()) < 30, "250 blocks away it still is, though the client does not know the animal any more");
            context.takeScreenshot("atlas-pet-far");
            config(c -> c.withCompanions(false));
            context.waitTicks(12);
            check(icons(Sign.PAW).isEmpty(), "companions can be switched off");
            config(c -> AtlasConfig.DEFAULT);
            run("tp @s 0.5 -60 0.5 0 0", "gamemode creative", "forceload remove all");
            context.waitTicks(30);

            // Enemies of other mods, in the open and behind a wall.
            key("pet");
            context.waitTicks(20);
            check(icons(Sign.PAW).isEmpty(), "without a pet there is no icon of one");
            String[][] cases = {{"cultivation beast goldrend_wolf 1", "BEAST"}, {"cultivation king goldrend_wolf 1", "CROWN"}, {"mineworld wanted b", "WANTED"}, {"formking summon", "BOSS"}};
            for (String[] each : cases) {
                var sign = Sign.valueOf(each[1]);
                run("tp @s 0.5 -60 0.5 0 0", "gamemode creative", each[0]);
                boolean found = false;
                for (int i = 0; i < 60 && !found; i++) {
                    context.waitTicks(5);
                    found = !icons(sign).isEmpty();
                }
                check(found, "an icon of its own: " + each[0]);
                context.takeScreenshot("atlas-" + each[1].toLowerCase());
                if (each[0].startsWith("formking")) run("formking abort");
                run("kill @e[type=!player]");
                context.waitTicks(10);
                check(icons(sign).isEmpty(), "gone when it is dead");
            }

            // Another player, whom the test makes up on the server, too far away for the client to know them.
            server.runOnServer(s -> {
                var other = FakePlayer.get(s.overworld(), new GameProfile(new UUID(1, 2), "Friend"));
                other.setPos(300, -60, 0);
                s.overworld().addNewPlayer(other);
            });
            context.waitTicks(20);
            var friend = icons(Sign.PERSON);
            check(friend.size() == 1 && friend.getFirst().x() == 300 && friend.getFirst().name().getString().equals("Friend"), "other players are on the map, 300 blocks away");
            context.takeScreenshot("atlas-friend");
            friend("shapeshift into minecraft:cow");
            context.waitTicks(20);
            check(icons(Sign.PERSON).isEmpty(), "but not in the shape of a cow");
            friend("shapeshift human");
            context.waitTicks(20);
            check(icons(Sign.PERSON).size() == 1, "until they are themselves again");
            server.runOnServer(s -> s.overworld().players().stream().filter(FakePlayer.class::isInstance).findFirst().orElseThrow().setInvisible(true));
            context.waitTicks(20);
            check(icons(Sign.PERSON).isEmpty(), "and not when they are invisible");
            server.runOnServer(s -> s.overworld().removePlayerImmediately((net.minecraft.server.level.ServerPlayer) s.overworld().players().stream().filter(FakePlayer.class::isInstance).findFirst().orElseThrow(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED));

            // The two bodies of a demonic cultivator.
            run("cultivation path cultivation:demon", "cultivation realm 3", "cultivation avatar", "tp @s 0.5 -60 0.5 0 0");
            context.waitTicks(40);
            run("gamemode survival");
            context.waitTicks(10);
            check(icons(Sign.BODY).size() == 1, "the avatar at rest is on the map");
            key("swap_body");
            context.waitTicks(60);
            run("tp @s 120.5 -60 0.5 0 0");
            context.waitTicks(40);
            var bodies = icons(Sign.BODY);
            check(bodies.size() == 1, "the body that was left behind is on the map (" + bodies.size() + ")");
            check(Math.abs(bodies.getFirst().x() - 120) > 60, "where it sits: " + bodies.getFirst().x());
            context.takeScreenshot("atlas-body");
        } finally {
            config(c -> AtlasConfig.DEFAULT);
        }
    }
}
