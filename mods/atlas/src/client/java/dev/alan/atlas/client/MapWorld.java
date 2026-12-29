package dev.alan.atlas.client;

import dev.alan.atlas.map.MapStore;
import dev.alan.atlas.map.Marker;
import dev.alan.atlas.map.Markers;
import dev.alan.atlas.map.WorldKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** One dimension's map and markers. */
public final class MapWorld {
    private static final String MARKERS = "markers.json";

    public final ResourceKey<Level> dimension;
    public final WorldKind kind;
    private final @Nullable Path folder;
    /** Only for the background thread. */
    final MapStore store;
    /** How often each region has changed, so that the large map knows what to draw anew. */
    final ConcurrentHashMap<Long, Integer> changes = new ConcurrentHashMap<>();
    private Markers markers;

    private MapWorld(ResourceKey<Level> dimension, WorldKind kind, @Nullable Path folder) {
        this.dimension = dimension;
        this.kind = kind;
        this.folder = folder;
        store = new MapStore(folder);
        // They are few and change rarely, so all of this happens at once on the main thread.
        markers = folder == null ? Markers.NONE : Markers.read(folder.resolve(MARKERS));
    }

    static MapWorld of(Minecraft client, ClientLevel level) {
        var id = level.dimension().identifier();
        var kind = WorldKind.of(id.getNamespace(), id.getPath(), level.dimensionType().hasCeiling());
        return new MapWorld(level.dimension(), kind, kind == WorldKind.PASSING ? null : MapFolder.of(client, id));
    }

    /** Every world with a map, the current one first. The others are read anew each time. */
    static List<MapWorld> all(Minecraft client, MapWorld current) {
        var others = new ArrayList<MapWorld>();
        for (Identifier id : MapFolder.known(client)) if (!id.equals(current.dimension.identifier())) {
            // Whether there is a ceiling is only known of the dimension one is in, but the game itself has just one like that.
            var kind = WorldKind.of(id.getNamespace(), id.getPath(), id.equals(Level.NETHER.identifier()));
            if (kind != WorldKind.PASSING) others.add(new MapWorld(ResourceKey.create(Registries.DIMENSION, id), kind, MapFolder.of(client, id)));
        }
        others.sort(Comparator.comparingInt((MapWorld w) -> rank(w.dimension.identifier())).thenComparingInt(w -> number(w.dimension.identifier())).thenComparing(w -> w.dimension.identifier().toString()));
        others.addFirst(current);
        return others;
    }

    private static int rank(Identifier id) {
        if (id.equals(Level.OVERWORLD.identifier())) return 0;
        return switch (id.getNamespace()) {
            case "minecraft" -> 1;
            case "cultivation" -> 2;
            case "mineworld" -> 3;
            default -> 4;
        };
    }

    /** Mine worlds are called w1, w2 and so on. */
    private static int number(Identifier id) {
        return id.getNamespace().equals("mineworld") && id.getPath().matches("w\\d{1,8}") ? Integer.parseInt(id.getPath().substring(1)) : 0;
    }

    public Component name() { return name(dimension.identifier()); }

    static Component name(Identifier id) {
        int number = number(id);
        if (number > 0) return Component.translatable("atlas.world.mineworld", number);
        return Component.translatableWithFallback("atlas.world." + id.getNamespace() + "." + id.getPath().replace('/', '.'), id.getPath());
    }

    public Markers markers() { return markers; }

    void markers(Markers next) {
        if (next.equals(markers)) return;
        markers = next;
        if (folder != null) next.write(folder.resolve(MARKERS));
    }

    void put(Marker marker) { markers(markers.with(marker)); }
    void remove(UUID id) { markers(markers.without(id)); }

    static boolean mapped(Path folder) {
        if (Files.isRegularFile(folder.resolve(MARKERS))) return true;
        try (var files = Files.newDirectoryStream(folder, "r.*.atlas")) {
            return files.iterator().hasNext();
        } catch (IOException e) {
            return false;
        }
    }
}
