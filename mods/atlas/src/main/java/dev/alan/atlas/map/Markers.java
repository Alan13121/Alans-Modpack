package dev.alan.atlas.map;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import org.slf4j.LoggerFactory;

/** The markers of one world, oldest first. Never changes: every change makes another list. */
public record Markers(List<Marker> all) {
    public static final Markers NONE = new Markers(List.of());
    public static final Codec<Markers> CODEC = Marker.CODEC.listOf().xmap(Markers::new, Markers::all);
    /** Deaths that are remembered, and how close one has to come for one to be done with. */
    public static final int DEATHS = 5, REACHED = 5;

    public Markers { all = List.copyOf(all); }

    /** Adds a marker, or puts it in the place of the one with the same id. */
    public Markers with(Marker marker) {
        var next = new ArrayList<>(all);
        next.replaceAll(m -> m.id().equals(marker.id()) ? marker : m);
        if (!next.contains(marker)) next.add(marker);
        return new Markers(next);
    }

    public Markers without(UUID id) { return without(m -> m.id().equals(id)); }
    private Markers without(Predicate<Marker> which) { return new Markers(all.stream().filter(which.negate()).toList()); }

    /** Remembers where the player died, and forgets the oldest such place if there are too many. Joining a world while dead is no second death. */
    public Markers withDeath(int x, int y, int z) {
        var deaths = all.stream().filter(Marker::death).toList();
        if (!deaths.isEmpty() && deaths.getLast().x() == x && deaths.getLast().y() == y && deaths.getLast().z() == z) return this;
        var next = deaths.size() < DEATHS ? this : without(deaths.getFirst().id());
        return next.with(Marker.death(x, y, z));
    }

    /** What is left when the player has come this close. */
    public Markers visited(double x, double y, double z) {
        boolean any = false;
        for (Marker marker : all) any |= marker.death() && marker.distance(x, y, z) <= REACHED;
        return any ? without(m -> m.death() && m.distance(x, y, z) <= REACHED) : this;
    }

    public static Markers read(Path file) {
        if (!Files.isRegularFile(file)) return NONE;
        try {
            return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file))).getOrThrow(IOException::new);
        } catch (IOException | RuntimeException e) {
            LoggerFactory.getLogger("atlas").warn("Cannot read the markers in {}; the file is kept as .bad", file, e);
            try {
                Files.move(file, file.resolveSibling(file.getFileName() + ".bad"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException again) {
                LoggerFactory.getLogger("atlas").warn("Cannot put {} aside", file, again);
            }
            return NONE;
        }
    }

    public void write(Path file) {
        try {
            var json = CODEC.encodeStart(JsonOps.INSTANCE, this).getOrThrow();
            RegionFile.replace(file, new GsonBuilder().setPrettyPrinting().create().toJson(json).getBytes(StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            LoggerFactory.getLogger("atlas").error("Cannot write the markers to {}", file, e);
        }
    }
}
