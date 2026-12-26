package dev.alan.cultivation.secret;

import static org.junit.jupiter.api.Assertions.*;

import dev.alan.cultivation.spell.Element;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class RealmTest {
    private static int count(RealmLayout layout, Isle.Kind kind) { return (int) layout.isles().stream().filter(i -> i.kind() == kind).count(); }

    @Test void everyLayoutHasTheRightIslands() {
        for (Trial trial : Trial.values()) for (long seed = 0; seed < 400; seed++) {
            var layout = RealmLayout.of(seed, trial);
            int size = layout.isles().size(), beasts = count(layout, Isle.Kind.BEAST), gardens = count(layout, Isle.Kind.GARDEN);
            assertTrue(size >= 8 && size <= 12, "size " + size);
            assertTrue(beasts >= 4 && beasts <= 6 && gardens >= 1 && gardens <= 2 && count(layout, Isle.Kind.CAVE) <= 1);
            assertEquals(1, count(layout, Isle.Kind.ENTRANCE));
            assertEquals(1, count(layout, Isle.Kind.PALACE));
            assertEquals(1, count(layout, Isle.Kind.of(trial)));
            assertEquals(Isle.Kind.ENTRANCE, layout.entrance().kind());
            assertEquals(layout, RealmLayout.of(seed, trial), "the same seed gives the same realm");
            for (int a = 0; a < size; a++) {
                Isle isle = layout.isles().get(a);
                assertTrue(Math.abs(isle.x()) + isle.radius() < RealmLayout.HALF - 16 && Math.abs(isle.z()) + isle.radius() < RealmLayout.HALF - 16, "inside the plot");
                assertTrue(isle.y() > 60 && isle.y() < 140, "height " + isle.y());
                assertTrue(a == 0 ? isle.parent() < 0 : isle.parent() >= 0 && isle.parent() < a, "every island hangs on an earlier one");
                for (int b = 0; b < a; b++) {
                    Isle other = layout.isles().get(b);
                    assertTrue(Math.hypot(isle.x() - other.x(), isle.z() - other.z()) > isle.radius() + other.radius() + 5, "islands keep apart");
                }
            }
        }
    }

    @Test void halfOfThemHaveACave() {
        int caves = 0;
        for (long seed = 0; seed < 1000; seed++) caves += count(RealmLayout.of(seed * 7919, Trial.STELE), Isle.Kind.CAVE);
        assertTrue(caves > 380 && caves < 560, "caves " + caves);
    }

    /** How high the feet of someone standing in this block are, in halves of a block, or -1 when nobody can stand here. */
    private static int stand(RealmTerrain terrain, int x, int y, int z) {
        Matter in = terrain.at(x, y, z), below = terrain.at(x, y - 1, z);
        for (int up = 1; up <= 1; up++) if (!clear(terrain.at(x, y + up, z))) return -1;
        if (in == Matter.BRIDGE_SLAB) return clear(terrain.at(x, y + 2, z)) ? 2 * y + 1 : -1;
        return clear(in) && below != null && below.floor() && !below.half() ? 2 * y : -1;
    }

    private static boolean clear(Matter matter) { return matter == null || matter.open(); }

    /** Everywhere one can walk to from the arrival without jumping higher than one block, digging, building or flying. */
    private static Map<Long, Integer> walk(RealmTerrain terrain) {
        var seen = new HashMap<Long, Integer>();
        var next = new ArrayDeque<BlockPos>();
        next.add(terrain.arrival);
        seen.put(terrain.arrival.asLong(), 0);
        while (!next.isEmpty()) {
            var at = next.poll();
            int from = stand(terrain, at.getX(), at.getY(), at.getZ());
            for (int[] side : new int[][] {{1, 0}, {0, 1}, {-1, 0}, {0, -1}}) for (int dy = 1; dy >= -2; dy--) {
                int x = at.getX() + side[0], y = at.getY() + dy, z = at.getZ() + side[1];
                int to = stand(terrain, x, y, z);
                if (to < 0 || to - from > 2 || dy > 0 && !clear(terrain.at(at.getX(), at.getY() + 2, at.getZ()))) continue;
                if (seen.putIfAbsent(BlockPos.asLong(x, y, z), to) == null) next.add(new BlockPos(x, y, z));
                break;
            }
        }
        return seen;
    }

    private static boolean near(Map<Long, Integer> walked, BlockPos at, int distance) {
        for (var pos : BlockPos.betweenClosed(at.offset(-distance, -1, -distance), at.offset(distance, 1, distance))) if (walked.containsKey(pos.asLong())) return true;
        return false;
    }

    @Test void everyIslandCanBeWalkedTo() {
        int most = 0;
        for (Element element : Element.values()) for (Trial trial : Trial.values()) for (long seed = 0; seed < 12; seed++) {
            String what = element + " " + trial + " " + seed;
            var layout = RealmLayout.of(seed * 31 + 5, trial);
            var terrain = RealmTerrain.of(layout, element, seed * 31 + 5);
            most = Math.max(most, terrain.grid().size());
            assertTrue(stand(terrain, terrain.arrival.getX(), terrain.arrival.getY(), terrain.arrival.getZ()) > 0, "one arrives on the ground: " + what);
            var walked = walk(terrain);
            for (Isle isle : layout.isles()) assertTrue(near(walked, new BlockPos(isle.hubX(), isle.y() + 1, isle.hubZ()), 1), isle.kind() + " is out of reach: " + what);
            for (var lair : terrain.lairs) assertTrue(walked.containsKey(lair.at().asLong()), "a beast is out of reach: " + what);
            for (var chest : terrain.chests) assertTrue(near(walked, chest, 1), "a chest is out of reach: " + what);
            for (var herb : terrain.herbs) assertTrue(terrain.at(herb.getX(), herb.getY() - 1, herb.getZ()) == Matter.HERB_SOIL && walked.containsKey(herb.asLong()), "a herb is out of reach: " + what);
            assertTrue(walked.containsKey(terrain.throne.asLong()) && near(walked, terrain.stele, 1) && walked.containsKey(terrain.reward.asLong()), "the king, the stele or the reward is out of reach: " + what);
            if (terrain.slip != null) assertTrue(near(walked, terrain.slip, 1), "the slip is out of reach: " + what);
            assertEquals(count(layout, Isle.Kind.CAVE) == 1, terrain.slip != null);
            int beasts = count(layout, Isle.Kind.BEAST), gardens = count(layout, Isle.Kind.GARDEN);
            assertTrue(terrain.lairs.size() >= 2 * beasts + gardens && terrain.lairs.size() <= 4 * beasts + gardens, "beasts " + terrain.lairs.size() + ": " + what);
            assertFalse(terrain.herbs.isEmpty(), what);
        }
        System.out.println("[cultivation] the largest realm has " + most + " blocks");
    }
}
