package dev.alan.atlas.test;

import dev.alan.atlas.Explorer;
import dev.alan.atlas.client.AtlasConfig;
import dev.alan.atlas.client.BigMapScreen;
import dev.alan.atlas.client.Enemies;
import dev.alan.atlas.client.FoundPlaces;
import dev.alan.atlas.client.LegendScreen;
import dev.alan.atlas.client.LiveIcons;
import dev.alan.atlas.client.MapCost;
import dev.alan.atlas.client.api.MapIcon;
import dev.alan.atlas.map.Place;
import dev.alan.atlas.map.PlaceKind;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.world.entity.Mob;

/** What the map notices by itself, without other mods: enemies in plain view, and buildings. */
public final class AtlasFindGameTest extends MapTest {
    private static final String STILL = ",NoAI:1b,PersistenceRequired:1b}";
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("sight", false)) sight();
        if (wanted("village", false)) village();
        if (wanted("visit", false)) visit();
    }

    // --- enemies

    private void summon(String type, String name, int x, int y, int z) { commands(server, "summon minecraft:" + type + " " + (x + 0.5) + " " + y + " " + (z + 0.5) + " {CustomName:\"" + name + "\"" + STILL); }

    /** How strongly the enemy of this name is on the map. */
    private float shown(String name) {
        return context.computeOnClient(mc -> {
            for (var entity : mc.level.entitiesForRendering()) if (entity instanceof Mob && entity.hasCustomName() && entity.getCustomName().getString().equals(name)) return Enemies.shown(entity);
            return -1f;
        });
    }

    private MapIcon icon(String name) { return context.computeOnClient(mc -> LiveIcons.all().stream().filter(i -> i.name().getString().equals(name)).findFirst().orElse(null)); }

    private void wall(String block) {
        commands(server, "fill -30 -60 5 30 -40 5 minecraft:" + block);
        context.waitTicks(15);
    }

    private void sight() {
        try (var world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            config(c -> AtlasConfig.DEFAULT);
            commands(server, "gamemode creative", "time set noon", "gamerule spawn_mobs false", "gamerule max_block_modifications 1000000", "difficulty normal", "kill @e[type=!player]");
            commands(server, "tp @s 0.5 -60 0.5 0 0");
            context.waitTicks(20);
            wall("stone");
            summon("husk", "hidden", 0, -60, 10);
            summon("husk", "ahead", 3, -60, 3);
            summon("husk", "behind", 4, -60, -12);
            summon("husk", "far", 0, -60, -70);
            context.waitTicks(20);
            check(shown("hidden") == 0 && icon("hidden") == null, "an enemy behind a wall is not on the map");
            check(shown("ahead") == 1, "one in front of it is");
            check(shown("behind") == 1, "and one behind my back too");
            check(shown("far") <= 0, "but not one 70 blocks away");
            context.takeScreenshot("atlas-enemies");
            // For a whole minute of looking, from different places on this side.
            for (int i = 0; i < 12; i++) {
                commands(server, "tp @s " + (i * 4 - 24) + " -60 " + (i % 3 - 2) + " " + i * 30 + " 0");
                for (int j = 0; j < 10; j++) {
                    context.waitTick();
                    if (shown("hidden") > 0 || icon("hidden") != null) throw new AssertionError("seen through the wall from place " + i);
                }
            }
            check(true, "no place on this side of the wall gives it away");
            commands(server, "tp @s 0.5 -60 0.5 0 0");
            wall("powder_snow");
            check(shown("hidden") == 0, "powder snow hides as well");
            wall("glass");
            check(shown("hidden") == 1, "glass does not");
            wall("stone");
            // Seen until a moment ago, and hidden now.
            wall("air");
            check(shown("hidden") == 1, "without the wall it is seen");
            commands(server, "fill -30 -60 5 30 -40 5 minecraft:stone");
            context.waitTicks(3);
            double z = icon("hidden").z();
            commands(server, "tp @e[name=hidden] 8 -60 20");
            context.waitTicks(25);
            float fading = shown("hidden");
            check(fading > 0 && fading < 1 && Math.abs(icon("hidden").z() - z) < 0.01, "behind the wall it fades, and stays where it was seen last (" + fading + ")");
            context.waitTicks(40);
            check(shown("hidden") == 0 && icon("hidden") == null, "after three seconds it is gone");
            commands(server, "effect give @e[name=ahead] minecraft:invisibility 100 0 true");
            context.waitTicks(4);
            check(shown("ahead") == 0, "an invisible enemy is not shown, not even for a moment longer");
            commands(server, "effect clear @e[name=ahead]");
            context.waitTicks(10);
            check(shown("ahead") == 1, "until the potion wears off");
            commands(server, "kill @e[name=ahead]");
            context.waitTicks(3);
            check(icon("ahead") == null, "a dead one is gone at once");
            summon("enderman", "calm", -3, -60, 3);
            summon("cow", "cow", -5, -60, 3);
            summon("warden", "warden", -8, -60, -6);
            context.waitTicks(10);
            check(shown("calm") == 0 && shown("cow") == 0 && shown("warden") == 1, "calm endermen and cows are no enemies, a warden is");
            check(icon("warden").sign() == dev.alan.atlas.map.Sign.BOSS, "with a sign of its own");
            config(c -> c.withEnemies(false));
            context.waitTicks(3);
            check(context.computeOnClient(mc -> LiveIcons.all().isEmpty()), "enemies can be switched off");
            config(c -> AtlasConfig.DEFAULT);
            commands(server, "kill @e[type=!player]");
            crowd();
        } finally {
            config(c -> AtlasConfig.DEFAULT);
        }
    }

    /** What 150 of them cost, in the open and behind a wall, where every one is looked for three times. */
    private void crowd() {
        for (String where : new String[] {"in the open", "behind a wall"}) {
            boolean open = where.equals("in the open");
            wall(open ? "air" : "stone");
            commands(server, "kill @e[type=!player]");
            for (int i = 0; i < 150; i++) summon("husk", "crowd", i % 25 * 2 - 24, -60, 8 + i / 25 * 6);
            context.waitTicks(60);
            context.runOnClient(mc -> {
                MapCost.looks();
                MapCost.take();
            });
            context.waitTicks(200);
            int seen = context.computeOnClient(mc -> Enemies.count());
            double[] cost = context.computeOnClient(mc -> MapCost.looks());
            var drawing = context.computeOnClient(mc -> MapCost.take());
            System.out.printf("[atlas-bench] 150 enemies %s: %d on the map, looking for them %.3f ms per tick, worst %.3f; drawing in the worst frame %.3f ms%n", where, seen, cost[1], cost[2], drawing.worstDrawing() / 1e6);
            check(open ? seen > 100 : seen == 0, seen + " of 150 " + where + " are seen");
            check(cost[1] < 1, "looking for them takes less than a millisecond in a tick (" + cost[1] + ")");
            if (open) {
                context.takeScreenshot("atlas-crowd");
                openMap();
                context.takeScreenshot("atlas-big-crowd");
                closeScreen();
            }
        }
    }

    // --- buildings

    private List<Place> places() { return context.computeOnClient(mc -> FoundPlaces.in(mc.level.dimension())); }
    private long count(PlaceKind kind) { return places().stream().filter(p -> p.kind() == kind).count(); }

    private void village() {
        TestWorldSave save;
        Place village;
        try (var world = context.worldBuilder().adjustSettings(s -> s.setGenerateStructures(true)).create()) {
            server = world.getServer();
            save = world.getWorldSave();
            world.getConnection().waitForChunksRender();
            config(c -> AtlasConfig.DEFAULT);
            commands(server, "gamemode creative", "time set noon", "gamerule spawn_mobs false", "difficulty peaceful", "tp @s 0 -60 0");
            context.waitTicks(30);
            commands(server, "atlas visit village");
            context.waitTicks(60);
            check(count(PlaceKind.VILLAGE) == 1, "a village is noticed by who comes there");
            context.takeScreenshot("atlas-village");
            village = places().stream().filter(p -> p.kind() == PlaceKind.VILLAGE).findFirst().orElseThrow();
            for (int[] step : new int[][] {{30, 0}, {-30, 10}, {0, 40}, {10, -40}}) {
                commands(server, "tp @s " + (village.x() + step[0]) + " -50 " + (village.z() + step[1]));
                context.waitTicks(25);
            }
            var again = village;
            check(places().stream().filter(p -> Math.abs(p.x() - again.x()) < 100 && Math.abs(p.z() - again.z()) < 100).count() == 1, "it has one icon, wherever one stands in it");

            // From afar.
            commands(server, "tp @s " + (village.x() + 400) + " 100 " + village.z());
            context.waitTicks(40);
            commands(server, "atlas clear");
            context.waitTicks(10);
            check(places().isEmpty(), "the places can be cleared");
            int edge = server.computeOnServer(s -> {
                for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++)
                    for (var start : s.overworld().getChunk((again.x() >> 4) + x, (again.z() >> 4) + z).getAllStarts().values())
                        if (start.isValid() && start.getBoundingBox().getCenter().getX() == again.x() && start.getBoundingBox().getCenter().getZ() == again.z()) return start.getBoundingBox().maxX();
                throw new AssertionError("no such village");
            });
            commands(server, "forceload add " + (village.x() - 72) + " " + (village.z() - 72) + " " + (village.x() + 72) + " " + (village.z() + 72));
            commands(server, "tp @s " + (edge + 56) + " -50 " + village.z());
            context.waitTicks(60);
            check(server.computeOnServer(s -> s.overworld().getChunkSource().getChunkNow(again.x() >> 4, again.z() >> 4) != null), "the village is loaded");
            check(places().stream().noneMatch(again::same), "but further away than 48 blocks it is not on the map");
            commands(server, "forceload remove all");
            commands(server, "tp @s " + village.x() + " -50 " + village.z());
            context.waitTicks(40);
            check(places().stream().anyMatch(again::same), "coming closer brings it back");

            int before = server.computeOnServer(s -> s.overworld().getChunkSource().getLoadedChunksCount());
            double[] cost = server.computeOnServer(s -> {
                Explorer.cost();
                return new double[0];
            });
            context.waitTicks(400);
            cost = server.computeOnServer(s -> Explorer.cost());
            int after = server.computeOnServer(s -> s.overworld().getChunkSource().getLoadedChunksCount());
            System.out.printf("[atlas-bench] looking for places: %d times in 400 ticks, %.4f ms each, worst %.3f; chunks loaded before and after: %d, %d%n", (int) cost[0], cost[1], cost[2], before, after);
            check(cost[0] >= 18 && cost[0] <= 22, "it looks once a second, not in every tick");
            check(after <= before, "and loads no chunks for it");
            commands(server, "atlas places");
            context.waitTicks(5);
            check(places().size() >= PlaceKind.values().length, "a demo icon of every kind");
            commands(server, "effect clear @s");
            screens();
            commands(server, "atlas clear");
            context.waitTicks(30);
            check(places().stream().allMatch(p -> p.kind() == PlaceKind.VILLAGE) && !places().isEmpty(), "the demo goes, and the village comes back");
        }
        try (var world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            commands(server, "tp @s 5000 100 5000");
            context.waitTicks(40);
            check(places().stream().anyMatch(village::same), "the village is there when the save is opened again");
        } finally {
            config(c -> AtlasConfig.DEFAULT);
        }
    }

    /** Every kind of building there is without other mods, in a world as players have it. */
    private void visit() {
        try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
            s.setGenerateStructures(true);
            s.setSeed("atlas");
        }).create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            commands(server, "gamemode creative", "time set noon", "gamerule spawn_mobs false", "difficulty peaceful");
            for (var kind : PlaceKind.values()) if (kind.ordinal() <= PlaceKind.MANSION.ordinal()) {
                long start = System.nanoTime();
                commands(server, "atlas visit " + kind.id());
                boolean found = false;
                for (int i = 0; i < 40 && !found; i++) {
                    context.waitTicks(5);
                    found = context.computeOnClient(mc -> mc.level != null && mc.gui.screen() == null) && count(kind) > 0;
                }
                System.out.printf("[atlas-bench] visiting %s took %.1f s%n", kind.id(), (System.nanoTime() - start) / 1e9);
                check(found, "it is known for what it is: " + kind.id());
            }
        }
    }

    private void screens() {
        for (String language : new String[] {"en_us", "zh_tw"}) {
            language(language);
            context.takeScreenshot("atlas-places-" + language);
            openMap();
            context.takeScreenshot("atlas-big-places-" + language);
            context.runOnClient(mc -> { for (int i = 0; i < 2; i++) mc.gui.screen().mouseScrolled(mc.gui.screen().width / 2.0, mc.gui.screen().height / 2.0, 0, -1); });
            painted();
            var at = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().blockPosition());
            double[] plants = onMap(at.getX() + 11, at.getZ() + 10);
            double scale = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
            context.getInput().setCursorPos(plants[0] * scale, plants[1] * scale);
            context.waitTicks(3);
            context.takeScreenshot("atlas-big-places-far-" + language);
            press(language.equals("en_us") ? "Legend" : "圖例");
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof LegendScreen), "the list of kinds");
            context.waitTicks(3);
            press(language.equals("en_us") ? "Village" : "村莊");
            context.takeScreenshot("atlas-legend-" + language);
            check(context.computeOnClient(mc -> !AtlasConfig.get().shows(PlaceKind.VILLAGE) && AtlasConfig.get().shows(PlaceKind.TEMPLE)), "a click hides villages, and only them");
            press(language.equals("en_us") ? "Village" : "村莊");
            press(language.equals("en_us") ? "Done" : "完成");
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof BigMapScreen && AtlasConfig.get().hidden().isEmpty()), "another one shows them again");
            closeScreen();
        }
        config(c -> c.toggle(PlaceKind.GATE));
        check(context.computeOnClient(mc -> {
            try {
                return java.nio.file.Files.readString(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("atlas.json")).contains("\"gate\"");
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }), "what is hidden is kept in the settings file");
        config(c -> AtlasConfig.DEFAULT);
        language("en_us");
    }
}
