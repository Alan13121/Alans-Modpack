package dev.alan.cultivation.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.sense.SenseKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/** Which kinds the spirit sense leaves out, in {@code config/cultivation_sense.json}. */
public final class SenseConfig {
    private static int wanted = read();
    private SenseConfig() {}

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("cultivation_sense.json"); }

    /** As bits, see {@link SenseKind#in}. */
    public static int wanted() { return wanted; }

    public static void toggle(SenseKind kind) {
        wanted ^= 1 << kind.ordinal();
        var hidden = new JsonArray();
        for (SenseKind one : SenseKind.values()) if (!one.in(wanted)) hidden.add(one.id());
        var all = new JsonObject();
        all.add("hidden", hidden);
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(all));
        } catch (IOException e) {
            CultivationMod.LOG.error("Cannot write {}", file(), e);
        }
    }

    /** What the file says, or everything when there is none. */
    public static int read() {
        if (!Files.isRegularFile(file())) return SenseKind.ALL;
        try {
            List<String> hidden = new ArrayList<>();
            for (var id : JsonParser.parseString(Files.readString(file())).getAsJsonObject().getAsJsonArray("hidden")) hidden.add(id.getAsString());
            return SenseKind.without(hidden);
        } catch (IOException | RuntimeException e) {
            CultivationMod.LOG.warn("Cannot read {}, the spirit sense finds everything", file(), e);
            return SenseKind.ALL;
        }
    }
}
