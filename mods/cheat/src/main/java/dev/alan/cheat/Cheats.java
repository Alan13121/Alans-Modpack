package dev.alan.cheat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jspecify.annotations.Nullable;

/** The entries of the cheat menu, read from {@code data/<namespace>/cheats/<tab>.json}. Only commands listed there can ever be run. */
public final class Cheats {
    /** The only choice of a row that has nothing to choose. */
    public static final String RUN = "run";
    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{(\\w+)}");

    /**
     * One button.
     * @param name     lang key; {@code cheat.choice.<id>} when left out
     * @param values   what replaces <code>${key}</code> in the items and commands of the row
     * @param commands run after the row's
     */
    public record Choice(String id, Optional<String> name, Map<String, String> values, List<String> items, List<String> commands) {
        static final Codec<Choice> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Choice::id),
            Codec.STRING.optionalFieldOf("name").forGetter(Choice::name),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("values", Map.of()).forGetter(Choice::values),
            Codec.STRING.listOf().optionalFieldOf("items", List.of()).forGetter(Choice::items),
            Codec.STRING.listOf().optionalFieldOf("commands", List.of()).forGetter(Choice::commands)).apply(i, Choice::new));

        public String nameKey() { return name.orElse("cheat.choice." + id); }
    }

    /**
     * One line of the menu.
     * @param items    what the player should have, in /give notation with an optional count; only what is missing is given, before the commands run
     * @param commands run in order until one fails; one that starts with "?" may fail
     */
    public record Row(String id, String icon, List<String> items, List<String> commands, List<Choice> choices) {
        static final Codec<Row> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Row::id),
            Codec.STRING.fieldOf("icon").forGetter(Row::icon),
            Codec.STRING.listOf().optionalFieldOf("items", List.of()).forGetter(Row::items),
            Codec.STRING.listOf().optionalFieldOf("commands", List.of()).forGetter(Row::commands),
            Choice.CODEC.listOf().optionalFieldOf("choices", List.of()).forGetter(Row::choices)).apply(i, Row::new));

        public List<Choice> buttons() { return choices.isEmpty() ? List.of(new Choice(RUN, Optional.empty(), Map.of(), List.of(), List.of())) : choices; }
    }

    /** @param requires the mod this tab is about; without it the tab does not exist */
    public record Tab(int order, String icon, Optional<String> requires, List<Row> rows) {
        public static final Codec<Tab> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("order", 1000).forGetter(Tab::order),
            Codec.STRING.fieldOf("icon").forGetter(Tab::icon),
            Codec.STRING.optionalFieldOf("requires").forGetter(Tab::requires),
            Row.CODEC.listOf().fieldOf("rows").forGetter(Tab::rows)).apply(i, Tab::new));

        /** Everything wrong with the entries that the codec cannot see; empty when all is well. */
        public List<String> problems() {
            var out = new ArrayList<String>();
            var rowIds = new HashSet<String>();
            for (Row row : rows) {
                if (!rowIds.add(row.id)) out.add("duplicate row " + row.id);
                var choiceIds = new HashSet<String>();
                for (Choice choice : row.buttons()) {
                    if (!choiceIds.add(choice.id)) out.add("duplicate choice " + row.id + "/" + choice.id);
                    var plan = Plan.of(row, choice);
                    if (plan.items.isEmpty() && plan.commands.isEmpty()) out.add("nothing to do in " + row.id + "/" + choice.id);
                    for (String line : plan.items) if (PLACEHOLDER.matcher(line).find()) out.add("unknown value in " + row.id + "/" + choice.id + ": " + line);
                    for (String line : plan.commands) if (PLACEHOLDER.matcher(line).find()) out.add("unknown value in " + row.id + "/" + choice.id + ": " + line);
                }
            }
            return out;
        }
    }

    /** What one button does, with every value filled in. */
    public record Plan(List<String> items, List<String> commands) {
        public static Plan of(Row row, Choice choice) {
            return new Plan(fill(row.items, choice.items, choice.values), fill(row.commands, choice.commands, choice.values));
        }

        private static List<String> fill(List<String> first, List<String> second, Map<String, String> values) {
            var out = new ArrayList<String>();
            for (var lines : List.of(first, second)) for (String line : lines)
                out.add(PLACEHOLDER.matcher(line).replaceAll(m -> Matcher.quoteReplacement(values.getOrDefault(m.group(1), m.group()))));
            return List.copyOf(out);
        }
    }

    private static volatile Map<String, Tab> tabs = Map.of();

    private Cheats() {}

    /** Every tab by id, in menu order. */
    public static Map<String, Tab> tabs() { return tabs; }

    public static @Nullable Plan plan(String tab, String row, String choice) {
        Tab found = tabs.get(tab);
        if (found == null) return null;
        for (Row r : found.rows) if (r.id.equals(row)) for (Choice c : r.buttons()) if (c.id.equals(choice)) return Plan.of(r, c);
        return null;
    }

    static final class Loader extends SimpleJsonResourceReloadListener<Tab> {
        Loader() { super(Tab.CODEC, FileToIdConverter.json("cheats")); }

        @Override protected void apply(Map<Identifier, Tab> loaded, ResourceManager manager, ProfilerFiller profiler) {
            var next = new LinkedHashMap<String, Tab>();
            loaded.entrySet().stream()
                .filter(e -> e.getValue().requires.map(FabricLoader.getInstance()::isModLoaded).orElse(true))
                .sorted(Comparator.comparingInt((Map.Entry<Identifier, Tab> e) -> e.getValue().order).thenComparing(e -> e.getKey().toString()))
                .forEach(e -> {
                    for (String problem : e.getValue().problems()) CheatMod.LOG.error("Cheat tab {}: {}", e.getKey(), problem);
                    if (next.putIfAbsent(e.getKey().getPath(), e.getValue()) != null) CheatMod.LOG.error("Cheat tab {} ignored: the name is taken", e.getKey());
                });
            tabs = java.util.Collections.unmodifiableMap(next);
        }
    }
}
