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
        assertEquals(8, tabs.size());
        tabs.forEach((id, tab) -> assertEquals(List.of(), tab.problems(), id));
    }

    @Test void everythingHasANameInBothLanguages() throws IOException {
        for (String language : List.of("en_us", "zh_tw")) {
            var known = new JsonObject();
            for (String mod : List.of("cheat", "cultivation", "mineworld", "atlas", "mechanism"))
                json(MODS.resolve(mod + "/src/main/resources/assets/" + mod + "/lang/" + language + ".json")).entrySet().forEach(e -> known.add(e.getKey(), e.getValue()));
            tabs().forEach((id, tab) -> {
                assertTrue(known.has("cheat.tab." + id), id);
                for (var row : tab.rows()) {
                    assertTrue(known.has("cheat.row." + id + "." + row.id()), id + "/" + row.id());
                    for (var group : row.options()) for (var option : group.choices()) assertTrue(known.has(option.nameKey()), option.nameKey());
                    // Vanilla names the game modes and its creatures.
                    for (var choice : row.choices())
                        if (!choice.nameKey().startsWith("gameMode.") && !choice.nameKey().startsWith("entity.minecraft.")) assertTrue(known.has(choice.nameKey()), choice.nameKey());
                }
            });
        }
    }

    @Test void valuesAreFilledIn() {
        var choice = new Cheats.Choice("a", Optional.empty(), Map.of("n", "3$"), List.of("x ${n}"), List.of("last"));
        var row = new Cheats.Row("r", "minecraft:stone", List.of("y"), List.of("say ${n} ${other}"), List.of(), List.of(choice));
        assertEquals(new Cheats.Plan(List.of("y", "x 3$"), List.of("say 3$ ${other}", "last")), Cheats.Plan.of(row, choice, List.of()));
        assertEquals(1, new Cheats.Tab(0, "", Optional.empty(), List.of(row)).problems().size());
    }

    private static Cheats.Option option(String id, String... values) {
        var map = new TreeMap<String, String>();
        for (int i = 0; i < values.length; i += 2) map.put(values[i], values[i + 1]);
        return new Cheats.Option(id, Optional.empty(), map);
    }

    private static Cheats.Choice button(String id, Map<String, String> values) { return new Cheats.Choice(id, Optional.empty(), values, List.of(), List.of()); }

    private static Cheats.Tab tab(String command, List<Cheats.Group> options, Cheats.Choice... choices) {
        return new Cheats.Tab(0, "", Optional.empty(), List.of(new Cheats.Row("r", "minecraft:stone", List.of(), List.of(command), options, List.of(choices))));
    }

    private static final Cheats.Group SIZE = new Cheats.Group("size", List.of(option("small", "n", "1"), option("big", "n", "2")));
    private static final Cheats.Group COLOR = new Cheats.Group("color", List.of(option("red", "c", "r"), option("blue", "c", "b")));

    @Test void optionsFillInTheirValues() {
        var tab = tab("say ${what} ${n} ${c}", List.of(SIZE, COLOR), button("a", Map.of("what", "x")), button("b", Map.of("what", "y")));
        assertEquals(List.of(), tab.problems());
        assertEquals(new Cheats.Plan(List.of(), List.of("say y 2 r")), Cheats.plan(tab, "r", "b", Map.of("size", "big", "color", "red")));
        assertEquals(new Cheats.Plan(List.of(), List.of("say x 1 b")), Cheats.plan(tab, "r", "a", Map.of("size", "small", "color", "blue")));
        // A row that is a single button can have options too.
        assertEquals(new Cheats.Plan(List.of(), List.of("say 2")), Cheats.plan(tab("say ${n}", List.of(SIZE)), "r", Cheats.RUN, Map.of("size", "big")));
    }

    @Test void onlyListedOptionsAreAccepted() {
        var tab = tab("say ${n} ${c}", List.of(SIZE, COLOR), button("a", Map.of()));
        assertNull(Cheats.plan(tab, "r", "a", Map.of("size", "huge", "color", "red")), "unknown option");
        assertNull(Cheats.plan(tab, "r", "a", Map.of("size", "red", "color", "red")), "option of another group");
        assertNull(Cheats.plan(tab, "r", "a", Map.of("size", "big")), "a group is missing");
        assertNull(Cheats.plan(tab, "r", "a", Map.of()), "every group is missing");
        assertNull(Cheats.plan(tab, "r", "a", Map.of("size", "big", "shape", "red")), "unknown group");
        assertNull(Cheats.plan(tab, "r", "a", Map.of("size", "big", "color", "red", "shape", "round")), "one group too many");
        assertNull(Cheats.plan(tab, "r", "b", Map.of("size", "big", "color", "red")), "unknown button");
        var plain = tab("say", List.of(), button("a", Map.of()));
        assertNotNull(Cheats.plan(plain, "r", "a", Map.of()));
        assertNull(Cheats.plan(plain, "r", "a", Map.of("size", "big")), "options for a row that has none");
    }

    @Test void brokenOptionsAreFound() {
        var a = button("a", Map.of());
        assertEquals(List.of("duplicate option r/size/small"), tab("say ${n}", List.of(new Cheats.Group("size", List.of(option("small", "n", "1"), option("small", "n", "2")))), a).problems());
        assertEquals(List.of("duplicate options r/size"), tab("say ${n} ${m}", List.of(SIZE, new Cheats.Group("size", List.of(option("x", "m", "1")))), a).problems());
        assertEquals(List.of("value set twice in r/other: n"), tab("say ${n}", List.of(SIZE, new Cheats.Group("other", List.of(option("x", "n", "1")))), a).problems());
        assertEquals(List.of("value set twice in r/a: n"), tab("say ${n}", List.of(SIZE), button("a", Map.of("n", "9"))).problems());
        assertEquals(List.of("different values in r/size/big"), tab("say ${n}", List.of(new Cheats.Group("size", List.of(option("small", "n", "1"), option("big", "m", "2")))), a).problems());
        assertEquals(List.of("unknown value in r/a: say 1 ${x}"), tab("say ${n} ${x}", List.of(SIZE), a).problems());
        // A group with nothing to pick from cannot even be read.
        assertTrue(Cheats.Group.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"id\": \"size\", \"choices\": []}")).isError());
    }
}
