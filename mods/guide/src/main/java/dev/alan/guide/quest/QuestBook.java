package dev.alan.guide.quest;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/**
 * What the quest book contains and where each quest sits: read from assets/guide/quests.json, which scripts/gen_guide_data.py
 * writes. It ships in the jar and is the same on both sides, so only the progress travels over the network. Immutable.
 * A page about a mod that is not installed is left out of the lists; its advancements do not load either.
 */
public final class QuestBook {
    /**
     * @param group the heading this page is folded under, or ""
     * @param mod   the mod this page is about, or "" when it needs none
     */
    public record Page(String id, String icon, String group, int stages, String mod) {
        public String nameKey() { return "quest.guide.page." + id; }
        public String stageKey(int stage) { return "quest.guide.stage." + id + "." + (stage + 1); }
    }
    public record Group(String id, String icon) {
        public String nameKey() { return "quest.guide.group." + id; }
    }
    /** @param label the lang key that names the reward, or "" when the item's own name will do */
    public record Reward(String item, int count, String label) {}

    /**
     * @param id      the path of the advancement {@code guide:<id>} that decides when the quest is done
     * @param parent  the quest before this one, or ""
     * @param side    does not count towards finishing its stage
     * @param steps   how many separate things the quest asks for
     * @param counted whether a mod may provide a running total for it
     * @param chapter the handbook chapter that explains it
     */
    public record Quest(String id, String page, int stage, int row, boolean side, String parent, String frame, String icon, int steps, boolean counted, int chapter,
                        int exp, List<Reward> rewards) {
        public String titleKey() { return "advancement.guide." + id.replace('/', '.') + ".title"; }
        public String descriptionKey() { return "advancement.guide." + id.replace('/', '.') + ".desc"; }
        /** Takes the total and the goal. */
        public String countKey() { return "quest.guide.count." + id.replace('/', '.'); }
    }

    private record Data(List<Group> groups, List<Page> pages, List<Quest> quests) {}

    private static final QuestBook BOOK = load(FabricLoader.getInstance()::isModLoaded);

    private final Data data;
    private final List<Page> pages;
    private final List<Group> groups;
    private final Map<String, Integer> index = new HashMap<>();
    private final Map<String, List<Quest>> byPage = new HashMap<>();

    private QuestBook(Data data, Predicate<String> installed) {
        this.data = data;
        pages = data.pages.stream().filter(p -> p.mod().isEmpty() || installed.test(p.mod())).toList();
        groups = data.groups.stream().filter(g -> pages.stream().anyMatch(p -> p.group().equals(g.id()))).toList();
        for (int i = 0; i < data.quests.size(); i++) index.put(data.quests.get(i).id(), i);
        for (Page page : data.pages) byPage.put(page.id(), data.quests.stream().filter(q -> q.page().equals(page.id())).toList());
    }

    public static QuestBook get() { return BOOK; }

    static QuestBook load(Predicate<String> installed) {
        try (var in = QuestBook.class.getResourceAsStream("/assets/guide/quests.json")) {
            return new QuestBook(new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Data.class), installed);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The groups with a page to show. */
    public List<Group> groups() { return groups; }
    /** The pages to show: those whose mod is installed. */
    public List<Page> pages() { return pages; }
    /** Every quest, shown or not, in the order {@link QuestProgress} uses. */
    public List<Quest> quests() { return data.quests; }
    public List<Quest> quests(Page page) { return byPage.get(page.id()); }

    /** The position of a quest in {@link #quests()}, or -1. */
    public int indexOf(String id) { return index.getOrDefault(id, -1); }

    public @Nullable Quest quest(String id) {
        int i = indexOf(id);
        return i < 0 ? null : data.quests.get(i);
    }

    public Page page(String id) {
        for (Page page : data.pages) if (page.id().equals(id)) return page;
        throw new IllegalArgumentException("No quest page " + id);
    }
}
