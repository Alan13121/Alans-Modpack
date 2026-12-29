package dev.alan.atlas.map;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlacesTest {
    private static Place at(PlaceKind kind, int x, int y, int z) { return new Place(kind, x, y, z); }

    @Test void nothingIsNotedTwice() {
        var one = Places.NONE.with(at(PlaceKind.PLANT, 1, 64, 1));
        assertSame(one, one.with(at(PlaceKind.PLANT, 1, 64, 1)));
        assertEquals(2, one.with(at(PlaceKind.PLANT, 1, 65, 1)).all().size(), "two blocks on top of each other are two places");
        assertEquals(2, one.with(at(PlaceKind.JIANMU, 1, 64, 1)).all().size());
        var city = Places.NONE.with(at(PlaceKind.MONSTER_CITY, 0, 20, 144));
        assertSame(city, city.with(at(PlaceKind.MONSTER_CITY, 0, 31, 144)), "a building may settle after it was found");
        assertEquals(2, city.with(at(PlaceKind.MONSTER_CITY, 0, 20, 900)).all().size());
    }

    @Test void onlyWhatIsGoneIsForgotten() {
        var places = Places.NONE.with(at(PlaceKind.ARRAY, 1, 1, 1)).with(at(PlaceKind.GATE, 2, 2, 2));
        assertSame(places, places.without(p -> false));
        assertEquals(List.of(at(PlaceKind.GATE, 2, 2, 2)), places.without(p -> p.kind() == PlaceKind.ARRAY).all());
    }

    @Test void worldsAreKeptApartAndComeBackTheSame() {
        var village = at(PlaceKind.VILLAGE, -300, 70, 12);
        var explored = Explored.NOTHING.learn(List.of(village, at(PlaceKind.ARRAY, 0, 0, 0)))
            .with("mineworld:w1", Places.NONE.with(at(PlaceKind.MONSTER_CITY, 0, 20, 144))).with("mineworld:w2", Places.NONE.with(village));
        assertEquals(Places.NONE, explored.in("minecraft:overworld"));
        assertEquals(1, explored.in("mineworld:w1").all().size());
        assertNotEquals(explored.in("mineworld:w1"), explored.in("mineworld:w2"));
        String json = Explored.CODEC.encodeStart(JsonOps.INSTANCE, explored).getOrThrow().toString();
        assertEquals(explored, Explored.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow());
        var emptied = explored.with("mineworld:w1", Places.NONE);
        assertEquals(Set.of("mineworld:w2"), emptied.worlds().keySet());
        assertEquals(Set.of(PlaceKind.VILLAGE, PlaceKind.ARRAY), emptied.kinds(), "what was found once stays found");
        assertSame(explored, explored.learn(List.of(village)));
        assertEquals(Map.of(), Explored.NOTHING.worlds());
    }

    private static List<Clusters.Cluster> cluster(double radius, int least, int[] groups, double... xs) { return Clusters.of(xs, new double[xs.length], groups, radius, least); }

    @Test void closeIconsBecomeOne() {
        var all = cluster(5, 2, new int[4], 0, 3, 100, 4);
        assertEquals(2, all.size());
        assertArrayEquals(new int[] {0, 1, 3}, all.getFirst().members());
        assertEquals(7 / 3.0, all.getFirst().x(), 1e-9);
        assertArrayEquals(new int[] {2}, all.get(1).members());
        assertEquals(4, cluster(1, 2, new int[4], 0, 3, 100, 4).size(), "closer up they come apart");
        assertEquals(0, cluster(5, 2, new int[0]).size());
    }

    @Test void clustersNeedEnoughOfTheSameGroup() {
        assertEquals(3, cluster(5, 2, new int[] {0, 1, 2}, 0, 0, 0).size());
        var two = cluster(5, 3, new int[2], 0, 1);
        assertEquals(2, two.size(), "two of them stay apart when it takes three");
        assertEquals(1, two.get(1).x(), "and stay where they are");
        assertEquals(1, cluster(5, 3, new int[3], 0, 1, 2).size());
    }

    @Test void movingTheMapChangesNoCluster() {
        double[] xs = {3, 9, 14, 40, 44, 91}, moved = Arrays.stream(xs).map(x -> x - 1234.5).toArray();
        var here = cluster(8, 2, new int[6], xs);
        var there = cluster(8, 2, new int[6], moved);
        assertEquals(here.size(), there.size());
        for (int i = 0; i < here.size(); i++) assertArrayEquals(here.get(i).members(), there.get(i).members());
    }

    @Test void enemiesFadeForThreeSeconds() {
        assertEquals(1, Fade.alpha(0));
        assertEquals(1, Fade.alpha(Fade.STAYS));
        for (int i = Fade.STAYS; i < Fade.GONE; i++) assertTrue(Fade.alpha(i + 1) < Fade.alpha(i));
        assertEquals(0, Fade.alpha(60));
        assertEquals(0, Fade.alpha(1000));
    }

    @Test void kindsAreSwitchedOneByOne() {
        List<String> none = List.of(), one = PlaceKind.VILLAGE.toggled(none), two = PlaceKind.GATE.toggled(one);
        assertTrue(PlaceKind.VILLAGE.shown(none) && !PlaceKind.VILLAGE.shown(one) && PlaceKind.GATE.shown(one));
        assertEquals(List.of("village", "gate"), two);
        assertEquals(List.of("gate"), PlaceKind.VILLAGE.toggled(two));
        assertEquals(none, PlaceKind.GATE.toggled(PlaceKind.VILLAGE.toggled(two)));
    }

    @Test void everySignIsSevenBySeven() {
        for (Sign sign : Sign.values()) if (sign != Sign.DOT) {
            String[] rows = sign.dots.split("\\|");
            assertEquals(7, rows.length, sign.name());
            for (String row : rows) assertTrue(row.matches("[.#]{7}"), sign.name());
        }
        assertEquals(PlaceKind.values().length, Arrays.stream(PlaceKind.values()).map(k -> k.sign).distinct().count());
    }

    @Test void oneIconForEachCreature() {
        // Seen a while ago, sensed now, and somebody else; two chests that stand for nobody.
        assertArrayEquals(new int[] {1, 2, 3, 4}, Clusters.unique(new int[] {7, 7, 8, -1, -1}, new float[] {0.5f, 1, 1, 1, 1}));
        assertArrayEquals(new int[] {0}, Clusters.unique(new int[] {7, 7, 7}, new float[] {1, 1, 1}));
        assertArrayEquals(new int[] {1}, Clusters.unique(new int[] {7, 7}, new float[] {1, 2}));
        assertEquals(0, Clusters.unique(new int[0], new float[0]).length);
    }
}
