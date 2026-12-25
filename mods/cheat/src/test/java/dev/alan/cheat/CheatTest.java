package dev.alan.cheat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheatTest {
    private static final Path MODS = Path.of("..").toAbsolutePath().normalize();

    private static JsonObject json(Path file) throws IOException { return JsonParser.parseString(Files.readString(file)).getAsJsonObject(); }

    private static Map<String, Cheats.Tab> tabs() throws IOException {
        var out = new TreeMap<String, Cheats.Tab>();
        try (var files = Files.list(MODS.resolve("cheat/src/main/resources/data/cheat/cheats"))) {
            for (Path file : files.toList())
                out.put(file.getFileName().toString().replace(".json", ""), Cheats.Tab.CODEC.parse(JsonOps.INSTANCE, json(file)).getOrThrow());
        }
        return out;
    }

    @Test void everyTabIsSound() throws IOException {
        var tabs = tabs();
        assertEquals(6, tabs.size());
        tabs.forEach((id, tab) -> assertEquals(List.of(), tab.problems(), id));
    }

    @Test void everythingHasANameInBothLanguages() throws IOException {
        for (String language : List.of("en_us", "zh_tw")) {
            var known = new JsonObject();
            for (String mod : List.of("cheat", "cultivation", "mineworld"))
                json(MODS.resolve(mod + "/src/main/resources/assets/" + mod + "/lang/" + language + ".json")).entrySet().forEach(e -> known.add(e.getKey(), e.getValue()));
            tabs().forEach((id, tab) -> {
                assertTrue(known.has("cheat.tab." + id), id);
                for (var row : tab.rows()) {
                    assertTrue(known.has("cheat.row." + id + "." + row.id()), id + "/" + row.id());
                    // Vanilla names the game modes.
                    for (var choice : row.choices())
                        if (!choice.nameKey().startsWith("gameMode.")) assertTrue(known.has(choice.nameKey()), choice.nameKey());
                }
            });
        }
    }

    @Test void valuesAreFilledIn() {
        var choice = new Cheats.Choice("a", Optional.empty(), Map.of("n", "3$"), List.of("x ${n}"), List.of("last"));
        var row = new Cheats.Row("r", "minecraft:stone", List.of("y"), List.of("say ${n} ${other}"), List.of(choice));
        assertEquals(new Cheats.Plan(List.of("y", "x 3$"), List.of("say 3$ ${other}", "last")), Cheats.Plan.of(row, choice));
        assertEquals(1, new Cheats.Tab(0, "", Optional.empty(), List.of(row)).problems().size());
    }
}
