package dev.alan.atlas.map;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** A game that is killed while it saves the map. */
class KilledTest {
    private static final int CHUNKS = 400;
    @TempDir Path folder;

    /** The other process: saves again and again, every time with another height everywhere. */
    public static void main(String[] args) {
        var store = new MapStore(Path.of(args[0]));
        for (int height = 1; ; height++) {
            fill(store, height % 1000);
            store.save();
            if (height == 2) System.out.println("saving");
        }
    }

    private static void fill(MapStore store, int height) {
        for (int i = 0; i < CHUNKS; i++) {
            var heights = new short[256];
            for (int j = 0; j < 256; j++) heights[j] = (short) (height + (i * 31 + j * 17) % 97);
            var columns = new byte[256];
            Arrays.fill(columns, (byte) 7);
            var biomes = new String[16];
            Arrays.fill(biomes, "a");
            store.apply(new ChunkSample(i % 32, i / 32, columns, heights, biomes));
        }
    }

    @Test void theMapIsWholeWheneverTheGameIsKilled() throws Exception {
        for (int round = 0; round < 12; round++) {
            var game = new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(), "-cp", System.getProperty("java.class.path"), KilledTest.class.getName(), folder.toString())
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            try (var out = game.inputReader()) {
                assertEquals("saving", out.readLine());
                Thread.sleep(3 + round * 7);
            } finally {
                game.destroyForcibly();
                assertTrue(game.waitFor(20, TimeUnit.SECONDS));
            }
            var region = RegionFile.read(folder.resolve("r.0.0.atlas"), 0, 0);
            int height = region.height(0, 0);
            for (int i = 0; i < CHUNKS; i++) for (int j = 0; j < 256; j += 51)
                assertEquals(height + (i * 31 + j * 17) % 97, region.height(i % 32 * 16 + (j & 15), i / 32 * 16 + (j >> 4)), "all of it from the same save");
            assertFalse(Files.exists(folder.resolve("r.0.0.atlas.bad")));
        }
    }
}
