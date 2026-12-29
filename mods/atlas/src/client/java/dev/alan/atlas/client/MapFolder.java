package dev.alan.atlas.client;

import dev.alan.atlas.AtlasMod;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Where a world's map is kept. In the save itself when playing alone: the map is copied, renamed and deleted along with it, and a new
 * save of the same name starts with an empty one. For servers in the game's folder, by address.
 */
final class MapFolder {
    private MapFolder() {}

    static Path of(Minecraft client, Identifier id) {
        return root(client).resolve(id.getNamespace()).resolve(id.getPath().replace('/', '+'));
    }

    /** The dimensions something is known about. */
    static List<Identifier> known(Minecraft client) {
        var known = new ArrayList<Identifier>();
        for (Path namespace : folders(root(client))) for (Path path : folders(namespace)) {
            var id = Identifier.tryBuild(namespace.getFileName().toString(), path.getFileName().toString().replace('+', '/'));
            if (id != null && MapWorld.mapped(path)) known.add(id);
        }
        return known;
    }

    private static List<Path> folders(Path in) {
        if (!Files.isDirectory(in)) return List.of();
        try (var all = Files.list(in)) {
            return all.filter(Files::isDirectory).toList();
        } catch (IOException e) {
            AtlasMod.LOG.warn("Cannot look into {}", in, e);
            return List.of();
        }
    }

    private static Path root(Minecraft client) {
        var local = client.getSingleplayerServer();
        if (local != null) return local.getWorldPath(LevelResource.ROOT).normalize().resolve("atlas");
        var server = client.getCurrentServer();
        // A world opened to the local network has another port each time, but keeps its name.
        String name = server == null ? "unknown" : server.isLan() ? "lan " + server.name : server.ip.toLowerCase(Locale.ROOT);
        return FabricLoader.getInstance().getGameDir().resolve("atlas").resolve("servers").resolve(fileName(name));
    }

    /** Readable, and still different for names that differ only in what a file name cannot hold. */
    private static String fileName(String name) {
        String readable = name.replaceAll("[^A-Za-z0-9-]+", "_");
        return readable.substring(0, Math.min(40, readable.length())) + "-" + UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)).toString().substring(0, 8);
    }
}
