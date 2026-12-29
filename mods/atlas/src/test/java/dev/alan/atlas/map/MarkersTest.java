package dev.alan.atlas.map;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MarkersTest {
    @TempDir Path folder;

    @Test void aMarkerIsAddedChangedAndRemoved() {
        var home = Marker.of("Home", 1, 2, 3, 4, 5);
        var markers = Markers.NONE.with(home).with(Marker.of("Mine", 0, 0, 0, 0, 0));
        assertEquals(2, markers.all().size());
        markers = markers.with(home.hidden(true));
        assertEquals(2, markers.all().size());
        assertTrue(markers.all().getFirst().hidden(), "in the same place");
        assertEquals("Mine", markers.without(home.id()).all().getFirst().name());
    }

    @Test void theLastFiveDeathsAreRemembered() {
        var markers = Markers.NONE.with(Marker.of("Home", 0, 0, 0, 0, 0));
        for (int i = 0; i < 8; i++) markers = markers.withDeath(i * 100, 64, 0);
        assertEquals(1 + Markers.DEATHS, markers.all().size());
        assertEquals(300, markers.all().stream().filter(Marker::death).findFirst().orElseThrow().x(), "the oldest ones are gone");
        assertSame(markers, markers.withDeath(700, 64, 0), "the same death again");
    }

    @Test void comingBackIsTheEndOfADeathButNotOfAMarker() {
        var markers = Markers.NONE.with(Marker.of("Home", 0, 64, 0, 0, 0)).withDeath(0, 64, 0).withDeath(50, 64, 0);
        assertSame(markers, markers.visited(20, 64, 0));
        assertSame(markers, markers.visited(0, 70, 0), "it has to be the right height");
        var left = markers.visited(4, 64, 0);
        assertEquals(2, left.all().size());
        assertEquals("Home", left.all().getFirst().name());
        assertEquals(50, left.all().getLast().x());
    }

    @Test void markersComeBackFromTheirFile() throws IOException {
        Path file = folder.resolve("a/markers.json");
        assertEquals(Markers.NONE, Markers.read(file));
        var markers = Markers.NONE.with(Marker.of("家 \"1\"", -5, 70, 9, 7, 6).hidden(true)).withDeath(1, 2, 3);
        markers.write(file);
        assertEquals(markers, Markers.read(file));
        Files.writeString(file, "[{\"id\":");
        assertEquals(Markers.NONE, Markers.read(file));
        assertTrue(Files.exists(folder.resolve("a/markers.json.bad")));
    }
}
