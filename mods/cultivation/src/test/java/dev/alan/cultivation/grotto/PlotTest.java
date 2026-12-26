package dev.alan.cultivation.grotto;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.Realm;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class PlotTest {
    private static List<Integer> tiers(List<Realm> ladder) {
        return IntStream.range(0, ladder.size()).mapToObj(i -> Plot.tier(ladder, new PathProgress(i, 0, 0))).toList();
    }

    @Test void everyLadderLeadsToTheSameSizes() {
        assertEquals(List.of(0, 1, 2, 3, 4), tiers(Realm.COMMON));
        assertEquals(List.of(0, 1, 2, 3, 4), tiers(Realm.DEMON));
        assertEquals(List.of(0, 0, 1, 1, 2, 2, 3, 3, 4), tiers(Realm.ALCHEMIST));
        assertEquals(List.of(0, 16, 32, 64, 128), IntStream.range(0, 5).mapToObj(Plot::half).toList());
    }

    @Test void plotsNeverTouch() {
        var centres = new HashSet<>();
        for (int i = 0; i < 2500; i++) {
            Plot plot = new Plot(i, 128);
            assertTrue(centres.add(plot.centre()));
            int edge = 128 + Plot.MARGIN;
            for (int dx : new int[] {-edge, 0, edge}) for (int dz : new int[] {-edge, 0, edge}) assertEquals(i, Plot.indexAt(plot.x() + dx, plot.z() + dz));
        }
        assertEquals(-1, Plot.indexAt(-Plot.SPACING, 0));
        assertFalse(new Plot(0, 16).owns(Plot.SPACING, 0));
    }

    @Test void ringsCoverTheIslandExactlyOnce() {
        int columns = 0;
        for (int dx = -20; dx < 20; dx++) for (int dz = -20; dz < 20; dz++) if (Plot.ring(dx, dz) <= 16) {
            columns++;
            assertTrue(dx >= -16 && dx < 16 && dz >= -16 && dz < 16);
        }
        assertEquals(32 * 32, columns);
    }

    @Test void theBorderIsALittleBeyondTheEdge() {
        assertEquals(10, Plot.inside(10, 0, 16));
        assertEquals(24, Plot.inside(400, 0, 16));
        assertEquals(4096 - 24, Plot.inside(4000, 4096, 16));
    }

    @Test void savedFormsSurvive() {
        Plot plot = new Plot(7, 64);
        assertEquals(plot, Plot.CODEC.parse(JsonOps.INSTANCE, Plot.CODEC.encodeStart(JsonOps.INSTANCE, plot).getOrThrow()).getOrThrow());
        var back = WayBack.NONE.with(true, new WayBack.Spot(ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("the_nether")), new Vec3(1, 2, 3), 4, 5, 2));
        assertEquals(Optional.empty(), back.of(false));
        assertEquals(back, WayBack.CODEC.parse(JsonOps.INSTANCE, WayBack.CODEC.encodeStart(JsonOps.INSTANCE, back).getOrThrow()).getOrThrow());
    }
}
