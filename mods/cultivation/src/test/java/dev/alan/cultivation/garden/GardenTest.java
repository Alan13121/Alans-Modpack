package dev.alan.cultivation.garden;

import static org.junit.jupiter.api.Assertions.*;

import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import org.junit.jupiter.api.Test;

class GardenTest {
    private static final long MINUTE = 1200;

    @Test void threeHoursOnOrdinaryGroundAndOneInTheGrotto() {
        var seed = Growth.of(0, 0, 500);
        assertEquals(PlantStage.GREAT, seed.at(500 + 180 * MINUTE - 1).stage());
        assertEquals(PlantStage.ANCIENT, seed.at(500 + 180 * MINUTE).stage());
        var grotto = seed.paced(500, Growth.speed(3, 1));
        assertEquals(PlantStage.GREAT, grotto.at(500 + 60 * MINUTE - 1).stage());
        assertEquals(PlantStage.ANCIENT, grotto.at(500 + 60 * MINUTE).stage());
    }

    @Test void stagesFollowEachOther() {
        long[] minutes = {0, 10, 40, 100, 180};
        for (int i = 1; i < minutes.length; i++) {
            assertEquals(PlantStage.values()[i - 1], PlantStage.of(minutes[i] * MINUTE - 1));
            assertEquals(PlantStage.values()[i], PlantStage.of(minutes[i] * MINUTE));
        }
    }

    @Test void timeAwayCountsAsMuchAsTimeNearby() {
        var watched = Growth.of(0, 0, 0).paced(0, 2.5);
        for (long now = 20; now <= 50000; now += 20) watched = watched.at(now);
        assertEquals(Growth.of(0, 0, 0).paced(0, 2.5).at(50000), watched);
        // Long enough away to be ancient: the rest is age.
        var back = Growth.of(0, 0, 0).at(180 * MINUTE + 5 * Growth.DAY);
        assertEquals(PlantStage.ANCIENT, back.stage());
        assertEquals(5, back.days());
        assertEquals(back, Growth.of(0, 0, 0).at(70 * MINUTE).at(180 * MINUTE + 5 * Growth.DAY));
    }

    @Test void aNewSpeedCountsFromNowOnOnly() {
        var plant = Growth.of(0, 0, 0).at(10 * MINUTE).paced(10 * MINUTE, 3);
        assertEquals(10 * MINUTE, plant.grown());
        assertEquals(40 * MINUTE, plant.at(20 * MINUTE).grown());
        assertEquals(plant, plant.at(5));
    }

    @Test void arraysAddToTheGrottoAsTheyDoForCrops() {
        assertEquals(1, Growth.speed(1, 1));
        assertEquals(1.5, Growth.speed(1, 1.5));
        assertEquals(5, Growth.speed(1, 5));
        assertEquals(7, Growth.speed(3, 5));
    }

    @Test void giftsStopAtTheTop() {
        var plant = Growth.of(0, 0, 0).add(0, 15 * MINUTE);
        assertEquals(PlantStage.SEEDLING, plant.stage());
        assertEquals(25 * MINUTE, plant.untilNext());
        assertEquals(PlantStage.GREAT, plant.reach(0, PlantStage.GREAT).stage());
        assertEquals(plant, plant.reach(0, PlantStage.SEED));
        assertEquals(new Growth(Growth.FULL, 0, 0, 1), plant.add(0, 1000 * MINUTE));
        assertEquals(0, plant.add(0, 1000 * MINUTE).untilNext());
    }

    @Test void placesSurvivePacking() {
        for (int x = -32; x < 32; x += 7) for (int y = 0; y < 100; y += 9) for (int z = -32; z < 32; z += 5) {
            int place = TreeShape.pack(x, y, z);
            assertArrayEquals(new int[] {x, y, z}, new int[] {TreeShape.x(place), TreeShape.y(place), TreeShape.z(place)});
        }
        assertTrue(TreeShape.pack(31, 3, 31) < TreeShape.pack(-32, 4, -32));
    }

    @Test void teaTreesKeepTheirSizeAndHangTogether() {
        int[] low = {0, 0, 5, 12, 23}, high = {0, 0, 7, 15, 26};
        int most = 0;
        for (long seed = 0; seed < 300; seed++) for (PlantStage stage : PlantStage.values()) {
            var shape = TeaTree.shape(stage, seed * 7919);
            String what = stage + " of " + seed;
            assertEquals(shape.parts, TeaTree.shape(stage, seed * 7919).parts, what);
            assertFalse(shape.parts.containsKey(TreeShape.pack(0, 0, 0)), what);
            int height = 0;
            for (int place : shape.parts.keySet()) {
                int x = TreeShape.x(place), y = TreeShape.y(place), z = TreeShape.z(place);
                assertTrue(Math.abs(x) <= TreeShape.REACH && Math.abs(z) <= TreeShape.REACH && y >= 0 && y < TreeShape.TOP, what + " at " + x + " " + y + " " + z);
                height = Math.max(height, y + 1);
            }
            assertTrue(height >= low[stage.ordinal()] && height <= high[stage.ordinal()], what + " is " + height + " high");
            for (int place : shape.trunk) if (stage != PlantStage.SEEDLING) assertTrue(shape.parts.get(place).wood(), what);
            if (stage.ordinal() >= 2) {
                assertEquals(shape.parts.size(), connected(shape), what + " is in one piece");
                assertTrue(reachable(shape), what + " leaves a side of the root free");
            }
            most = Math.max(most, shape.parts.size());
        }
        System.out.println("[garden] largest tea tree: " + most + " blocks");
        assertTrue(most < 4000, "blocks: " + most);
    }

    @Test void theOtherPlantsKeepTheirSizeAndHangTogether() {
        // Heights of a sapling, a great and an ancient one, in the order of the plants.
        int[][] low = {{5, 12, 23}, {5, 12, 21}, {5, 10, 17}, {5, 11, 19}, {5, 10, 17}, {9, 36, 76}, {5, 7, 10}}, high = {{7, 15, 26}, {8, 16, 27}, {10, 16, 27}, {8, 15, 27}, {8, 14, 24}, {12, 42, 84}, {8, 11, 15}};
        for (Plant plant : Plant.values()) {
            if (plant == Plant.TEA_TREE) continue;
            var most = new int[PlantStage.values().length];
            for (long seed = 0; seed < 200; seed++) for (PlantStage stage : PlantStage.values()) for (boolean open : new boolean[] {true, false}) {
                if (!open && !plant.floats()) continue;
                var shape = plant.shape(stage, seed * 7919, open);
                String what = plant + " " + stage + " of " + seed + (open ? "" : ", closed");
                assertEquals(shape.parts, plant.shape(stage, seed * 7919, open).parts, what);
                assertFalse(shape.parts.containsKey(TreeShape.pack(0, 0, 0)), what);
                int height = 0;
                for (int place : shape.parts.keySet()) {
                    int x = TreeShape.x(place), y = TreeShape.y(place), z = TreeShape.z(place);
                    assertTrue(Math.abs(x) <= plant.reach() && Math.abs(z) <= plant.reach() && y >= 0 && y < plant.top(), what + " at " + x + " " + y + " " + z);
                    height = Math.max(height, y + 1);
                }
                int i = stage.ordinal() - 2;
                if (i >= 0) {
                    assertTrue(height >= low[plant.family().ordinal()][i] && height <= high[plant.family().ordinal()][i], what + " is " + height + " high");
                    assertEquals(shape.parts.size(), connected(shape), what + " hangs together");
                    assertTrue(reachable(shape), what + " leaves a side of the root free");
                } else assertEquals(0, shape.parts.size(), what);
                most[stage.ordinal()] = Math.max(most[stage.ordinal()], shape.parts.size());
                for (int place : shape.fruit) assertTrue(!shape.parts.containsKey(place) && shape.parts.get(TreeShape.pack(TreeShape.x(place), TreeShape.y(place) + 1, TreeShape.z(place))) == TreeShape.Part.LEAVES, what);
                if (plant.fruits() && i >= 0) assertTrue(shape.fruit.size() >= Harvest.share(plant.most, stage), what + " has " + shape.fruit.size() + " places for fruit");
                if (plant == Plant.GINSENG_TREE && i >= 0) {
                    assertTrue(shape.fruit.size() >= Harvest.share(plant.most, stage), what + " has " + shape.fruit.size() + " places for fruit");
                    // A hand reaches five blocks up from the ground, more or less.
                    assertTrue(TreeShape.y(shape.fruit.getInt(0)) <= 5, what + " hangs its lowest fruit at " + TreeShape.y(shape.fruit.getInt(0)));
                }
            }
            System.out.println("[garden] largest " + plant + ": " + java.util.Arrays.toString(most));
            assertTrue(most[4] < (plant == Plant.JIANMU ? 13000 : 4000), plant + " " + most[4]);
        }
    }

    @Test void everyTwoOfTheWildOnesHaveOneResult() {
        var results = new java.util.HashSet<Plant>();
        for (Plant one : Plant.WILD) for (Plant other : Plant.WILD) {
            var result = Crossing.of(one, other);
            assertEquals(result, Crossing.of(other, one));
            if (one == other) assertNull(result);
            else {
                assertNotNull(result, one + " and " + other);
                assertFalse(result.wild());
                results.add(result);
            }
        }
        assertEquals(10, results.size());
        assertEquals(10, Crossing.ALL.size());
        assertEquals(Plant.values().length, Plant.WILD.size() + results.size(), "every other plant can be bred");
        assertNull(Crossing.of(Plant.JIANMU, Plant.TEA_TREE));
        assertEquals(Plant.JIANMU, Crossing.of(Plant.GINSENG_TREE, Plant.TEA_TREE));
        assertEquals(Plant.GOURD_VINE, Crossing.of(Plant.EMBER_MAPLE, Plant.MOON_LOTUS));
    }

    @Test void theAlmanacFillsUp() {
        var record = GardenRecord.NONE;
        assertEquals(0, record.entries());
        // Planting the seed of a hybrid is not breeding it.
        record = record.with(Plant.JIANMU);
        assertEquals(0, record.entries());
        assertFalse(record.knows(Plant.JIANMU));
        for (Plant plant : Plant.WILD) record = record.with(plant).with(plant);
        assertEquals(5, record.entries());
        for (Crossing crossing : Crossing.ALL) {
            assertFalse(record.knows(crossing.result()));
            record = record.withBred(crossing.result()).withBred(crossing.result());
            assertTrue(record.knows(crossing.result()));
        }
        assertEquals(15, GardenRecord.ENTRIES);
        assertEquals(GardenRecord.ENTRIES, record.entries());
    }

    @Test void pairsTakeFiveMinutesAndOnlyOnce() {
        var pair = new Pairing(net.minecraft.core.BlockPos.ZERO, Plant.TEA_TREE, 100, false);
        assertFalse(pair.due(100 + Breeding.TIME - 1));
        assertTrue(pair.due(100 + Breeding.TIME));
        assertFalse(pair.finished().due(1000000));
        assertFalse(pair.finished().again(50000).due(50000 + Breeding.TIME - 1));
        assertTrue(pair.finished().again(50000).due(50000 + Breeding.TIME));
    }

    @Test void gourdsAreWeakerWhenTheyRunLowButNeverUseless() {
        assertEquals(1, Gourd.power(Gourd.FULL), 1e-6);
        assertEquals(Gourd.WEAK, Gourd.power(0), 1e-6);
        assertTrue(Gourd.power(50) > Gourd.power(20));
    }

    @Test void oneCanStandOnTopOfAJianmu() {
        for (long seed = 0; seed < 100; seed++) for (PlantStage stage : new PlantStage[] {PlantStage.GREAT, PlantStage.ANCIENT}) {
            var shape = Plant.JIANMU.shape(stage, seed * 7919, true);
            int feet = Jianmu.landing(stage);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                assertTrue(shape.parts.get(TreeShape.pack(x, feet - 1, z)).wood(), "the deck of " + seed);
                for (int up = feet; up < Plant.JIANMU.top(); up++) assertFalse(shape.parts.containsKey(TreeShape.pack(x, up, z)), "nothing above it, " + seed + " at " + up);
            }
        }
    }

    /** A pergola of four by four posts under a lattice. */
    private static it.unimi.dsi.fastutil.ints.IntArrayList pergola() {
        var out = new it.unimi.dsi.fastutil.ints.IntArrayList();
        for (int y = 0; y < 4; y++) for (int x = 1; x <= 10; x += 3) for (int z = 0; z <= 9; z += 3) out.add(TreeShape.pack(x, y, z));
        for (int x = 1; x <= 10; x++) for (int z = 0; z <= 9; z++) if (x % 3 == 1 || z % 3 == 0) out.add(TreeShape.pack(x, 4, z));
        // The nearest first, as they are found in a world.
        out.sort((int a, int b) -> Integer.compare(TreeShape.x(a) + TreeShape.y(a) + TreeShape.z(a), TreeShape.x(b) + TreeShape.y(b) + TreeShape.z(b)));
        return out;
    }

    @Test void vinesKeepToTheirTrellis() {
        var trellis = pergola();
        for (long seed = 0; seed < 100; seed++) {
            int before = 0;
            for (PlantStage stage : new PlantStage[] {PlantStage.SAPLING, PlantStage.GREAT, PlantStage.ANCIENT}) {
                var shape = Plant.GOURD_VINE.shape(stage, seed, true, trellis);
                assertEquals(shape.parts, Plant.GOURD_VINE.shape(stage, seed, true, trellis).parts);
                for (int place : trellis) assertFalse(shape.parts.containsKey(place) || shape.trunk.contains(place) || shape.fruit.contains(place), "a piece of the trellis is never the vine's");
                for (int place : shape.fruit) assertTrue(trellis.contains(TreeShape.pack(TreeShape.x(place), TreeShape.y(place) + 1, TreeShape.z(place))) || shape.parts.containsKey(TreeShape.pack(TreeShape.x(place), TreeShape.y(place) + 1, TreeShape.z(place))));
                assertTrue(shape.fruit.size() >= Harvest.share(Plant.GOURD_VINE.most, stage), stage + " " + shape.fruit.size());
                assertTrue(shape.parts.size() > before, "it spreads: " + shape.parts.size());
                before = shape.parts.size();
            }
        }
    }

    private static java.util.function.DoubleSupplier always(double value) { return () -> value; }

    @Test void harvestsWaitUntilTheyArePicked() {
        var tea = Harvest.NONE.after(12000, Plant.TEA_TREE, PlantStage.ANCIENT, true, always(1));
        assertEquals(4, tea.stock());
        assertEquals(1, Harvest.NONE.after(12000, Plant.TEA_TREE, PlantStage.SAPLING, true, always(1)).stock());
        assertEquals(0, Harvest.NONE.after(120000, Plant.TEA_TREE, PlantStage.SEEDLING, true, always(1)).stock());
        // A month away is worth a full tree, not more.
        var full = tea.after(30 * Growth.DAY, Plant.TEA_TREE, PlantStage.ANCIENT, true, always(1));
        assertEquals(32, full.stock());
        assertEquals(0, full.picked().after(11999, Plant.TEA_TREE, PlantStage.ANCIENT, true, always(1)).stock());
        assertEquals(4, full.picked().after(12000, Plant.TEA_TREE, PlantStage.ANCIENT, true, always(1)).stock());
        for (Plant plant : new Plant[] {Plant.SWORD_BAMBOO, Plant.EMBER_MAPLE}) assertEquals(0, Harvest.NONE.after(30 * Growth.DAY, plant, PlantStage.ANCIENT, true, always(1)).stock());
    }

    @Test void timeAwayRipensAsMuch() {
        var watched = Harvest.NONE;
        for (int i = 0; i < 4000; i++) watched = watched.after(20, Plant.GINSENG_TREE, PlantStage.GREAT, true, always(1));
        assertEquals(Harvest.NONE.after(80000, Plant.GINSENG_TREE, PlantStage.GREAT, true, always(1)), watched);
        assertEquals(3, watched.stock());
    }

    @Test void dewWaitsForTheNight() {
        var day = Harvest.NONE.after(3 * 24000, Plant.MOON_LOTUS, PlantStage.ANCIENT, false, always(1));
        assertEquals(0, day.stock());
        assertEquals(12, day.after(20, Plant.MOON_LOTUS, PlantStage.ANCIENT, true, always(1)).stock());
    }

    @Test void seedsComeWithAge() {
        assertEquals(0, Harvest.NONE.after(10 * Growth.DAY, Plant.EMBER_MAPLE, PlantStage.GREAT, true, always(0)).seeds());
        assertEquals(2, Harvest.NONE.after(2 * Growth.DAY, Plant.EMBER_MAPLE, PlantStage.ANCIENT, true, always(0)).seeds());
        assertEquals(Harvest.MOST_SEEDS, Harvest.NONE.after(50 * Growth.DAY, Plant.EMBER_MAPLE, PlantStage.ANCIENT, true, always(0)).seeds());
        var random = new java.util.Random(5);
        int found = 0;
        for (int i = 0; i < 20000; i++) found += Harvest.NONE.after(Growth.DAY, Plant.TEA_TREE, PlantStage.ANCIENT, true, random::nextDouble).seeds();
        assertEquals(Harvest.SEED_CHANCE, found / 20000.0, 0.01);
    }

    @Test void beastsCarryTheSeedsOfTheirElement() {
        int[] chances = {5, 8, 12, 20, 35};
        for (int grade = 1; grade <= 5; grade++) assertEquals(chances[grade - 1], SeedSources.beastChance(grade));
        assertEquals(Plant.SWORD_BAMBOO, SeedSources.carried(dev.alan.cultivation.beast.BeastKind.GOLDREND_WOLF));
        assertEquals(Plant.MOON_LOTUS, SeedSources.carried(dev.alan.cultivation.beast.BeastKind.DARKWATER_TURTLE));
        assertEquals(Plant.EMBER_MAPLE, SeedSources.carried(dev.alan.cultivation.beast.BeastKind.FLAME_FOX));
        assertEquals(Plant.GINSENG_TREE, SeedSources.carried(dev.alan.cultivation.beast.BeastKind.MOUNTAIN_BEAR));
        assertNull(SeedSources.carried(dev.alan.cultivation.beast.BeastKind.VINE_SPIDER));
    }

    @Test void stonesAndCores() {
        long[] minutes = {5, 15, 45, 120, 0};
        for (var stone : dev.alan.cultivation.array.SpiritStone.values()) assertEquals(minutes[stone.ordinal()] * MINUTE, Feeding.worth(stone));
        assertEquals(1, Feeding.stages(false));
        assertEquals(2, Feeding.stages(true));
    }

    private static boolean reachable(TreeShape shape) {
        for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (!shape.parts.containsKey(TreeShape.pack(d[0], 0, d[1])) && !shape.parts.containsKey(TreeShape.pack(d[0], 1, d[1]))) return true;
        return false;
    }

    /** How many blocks can be reached from the root, corners included. */
    private static int connected(TreeShape shape) {
        var seen = new IntOpenHashSet();
        var queue = new IntArrayFIFOQueue();
        queue.enqueue(TreeShape.pack(0, 0, 0));
        // Whatever stands on the ground, or floats on the water, needs nothing else to hold it.
        for (int place : shape.parts.keySet()) if (TreeShape.y(place) == 0 && seen.add(place)) queue.enqueue(place);
        while (!queue.isEmpty()) {
            int at = queue.dequeueInt();
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int c = -1; c <= 1; c++) {
                int y = TreeShape.y(at) + b;
                if (y < 0) continue;
                int next = TreeShape.pack(TreeShape.x(at) + a, y, TreeShape.z(at) + c);
                if (shape.parts.containsKey(next) && seen.add(next)) queue.enqueue(next);
            }
        }
        return seen.size();
    }
}
