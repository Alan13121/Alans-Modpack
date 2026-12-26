package dev.alan.cheat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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
     * One of the settings of a group, only one of which is picked at a time.
     * @param name   lang key; {@code cheat.choice.<id>} when left out
     * @param values what replaces <code>${key}</code> in the items and commands of the row while this is picked
     */
    public record Option(String id, Optional<String> name, Map<String, String> values) {
        static final Codec<Option> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Option::id),
            Codec.STRING.optionalFieldOf("name").forGetter(Option::name),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("values", Map.of()).forGetter(Option::values)).apply(i, Option::new));

        public String nameKey() { return name.orElse("cheat.choice." + id); }
    }

    /** Settings that a row's buttons take along; the first is picked until the player picks another. */
    public record Group(String id, List<Option> choices) {
        static final Codec<Group> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Group::id),
            Option.CODEC.listOf(1, Integer.MAX_VALUE).fieldOf("choices").forGetter(Group::choices)).apply(i, Group::new));

        @Nullable Option option(@Nullable String id) {
            for (Option option : choices) if (option.id.equals(id)) return option;
            return null;
        }
    }

    /**
     * One line of the menu.
     * @param items    what the player should have, in /give notation with an optional count; only what is missing is given, before the commands run
     * @param commands run in order until one fails; one that starts with "?" may fail
     * @param options  groups of settings; the buttons run with whatever is picked in each of them
     */
    public record Row(String id, String icon, List<String> items, List<String> commands, List<Group> options, List<Choice> choices) {
        static final Codec<Row> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Row::id),
            Codec.STRING.fieldOf("icon").forGetter(Row::icon),
            Codec.STRING.listOf().optionalFieldOf("items", List.of()).forGetter(Row::items),
            Codec.STRING.listOf().optionalFieldOf("commands", List.of()).forGetter(Row::commands),
            Group.CODEC.listOf().optionalFieldOf("options", List.of()).forGetter(Row::options),
            Choice.CODEC.listOf().optionalFieldOf("choices", List.of()).forGetter(Row::choices)).apply(i, Row::new));

        public List<Choice> buttons() { return choices.isEmpty() ? List.of(new Choice(RUN, Optional.empty(), Map.of(), List.of(), List.of())) : choices; }

        /** The picked settings, in the order of the groups; null unless there is exactly one known setting for every group and nothing else. */
        @Nullable List<Option> picked(Map<String, String> ids) {
            if (ids.size() != options.size()) return null;
            var out = new ArrayList<Option>();
            for (Group group : options) {
                Option option = group.option(ids.get(group.id));
                if (option == null) return null;
                out.add(option);
            }
            return out;
        }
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
                if (row.options.size() > Payloads.MAX_GROUPS) out.add("too many options in " + row.id);
                if (!rowIds.add(row.id)) out.add("duplicate row " + row.id);
                var groupIds = new HashSet<String>();
                var optionKeys = new HashSet<String>();
                for (Group group : row.options) {
                    if (!groupIds.add(group.id)) out.add("duplicate options " + row.id + "/" + group.id);
                    var keys = group.choices.getFirst().values.keySet();
                    for (String key : keys) if (!optionKeys.add(key)) out.add("value set twice in " + row.id + "/" + group.id + ": " + key);
                    var optionIds = new HashSet<String>();
                    for (Option option : group.choices) {
                        if (!optionIds.add(option.id)) out.add("duplicate option " + row.id + "/" + group.id + "/" + option.id);
                        // So that looking at the first of each group, as below, is enough to know that nothing is left unfilled.
                        if (!option.values.keySet().equals(keys)) out.add("different values in " + row.id + "/" + group.id + "/" + option.id);
                    }
                }
                var firsts = row.options.stream().map(g -> g.choices.getFirst()).toList();
                var choiceIds = new HashSet<String>();
                for (Choice choice : row.buttons()) {
                    for (String key : choice.values.keySet()) if (optionKeys.contains(key)) out.add("value set twice in " + row.id + "/" + choice.id + ": " + key);
                    if (!choiceIds.add(choice.id)) out.add("duplicate choice " + row.id + "/" + choice.id);
                    var plan = Plan.of(row, choice, firsts);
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
        static Plan of(Row row, Choice choice, List<Option> picked) {
            var values = new HashMap<>(choice.values);
            for (Option option : picked) values.putAll(option.values);
            return new Plan(fill(row.items, choice.items, values), fill(row.commands, choice.commands, values));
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

    /** @param options the picked setting of every group of the row, by group; null comes back when anything here is not on the list */
    public static @Nullable Plan plan(String tab, String row, String choice, Map<String, String> options) {
        Tab found = tabs.get(tab);
        return found == null ? null : plan(found, row, choice, options);
    }

    static @Nullable Plan plan(Tab tab, String row, String choice, Map<String, String> options) {
        for (Row r : tab.rows) if (r.id.equals(row)) for (Choice c : r.buttons()) if (c.id.equals(choice)) {
            var picked = r.picked(options);
            return picked == null ? null : Plan.of(r, c, picked);
        }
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
