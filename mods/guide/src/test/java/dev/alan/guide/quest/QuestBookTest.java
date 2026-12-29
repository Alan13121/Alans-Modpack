package dev.alan.guide.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.alan.guide.api.QuestCounterPlugin.Count;
import dev.alan.guide.quest.QuestBook.Page;
import dev.alan.guide.quest.QuestBook.Quest;
import dev.alan.guide.quest.QuestProgress.Entry;
import dev.alan.guide.quest.QuestProgress.State;
import io.netty.buffer.Unpooled;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class QuestBookTest {
    private static final QuestBook BOOK = QuestBook.load(mod -> true);

    /** Progress with these quests done and claimed; a leading "!" means done but not claimed. */
    private static QuestProgress with(String... ids) {
        List<String> list = Arrays.asList(ids);
        List<Entry> entries = new ArrayList<>();
        for (Quest quest : BOOK.quests()) entries.add(new Entry(list.contains(quest.id()) || list.contains("!" + quest.id()), list.contains(quest.id()), 0));
        return new QuestProgress(entries);
    }

    @Test void everyQuestHasItsOwnPlaceAndAMainQuestLeadsEveryStage() {
        var places = new HashSet<String>();
        for (Quest quest : BOOK.quests()) {
            Page page = BOOK.page(quest.page());
            assertTrue(quest.stage() >= 0 && quest.stage() < page.stages(), quest.id());
            assertTrue(places.add(quest.page() + "/" + quest.stage() + "/" + quest.row()), "two quests in one place: " + quest.id());
            assertTrue(quest.parent().isEmpty() || BOOK.quest(quest.parent()) != null, quest.id());
            assertTrue(quest.steps() >= 1, quest.id());
        }
        for (Page page : BOOK.pages()) for (int stage = 0; stage < page.stages(); stage++) {
            int s = stage;
            assertTrue(BOOK.quests(page).stream().anyMatch(q -> q.stage() == s && !q.side()), page.id() + " stage " + stage);
        }
    }

    /** A quest never sits in an earlier stage than the one it follows, or the links would run backwards. */
    @Test void questsFollowTheOneBefore() {
        for (Quest quest : BOOK.quests()) {
            Quest parent = BOOK.quest(quest.parent());
            if (parent != null && parent.page().equals(quest.page())) assertTrue(parent.stage() <= quest.stage(), quest.id());
        }
    }

    @Test void everyTextExistsInBothLanguages() throws Exception {
        for (String lang : new String[] {"en_us", "zh_tw"})
            try (var in = QuestBookTest.class.getResourceAsStream("/assets/guide/lang/" + lang + ".json")) {
                var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                List<String> keys = new ArrayList<>();
                for (Quest quest : BOOK.quests()) {
                    keys.add(quest.titleKey());
                    keys.add(quest.descriptionKey());
                    if (quest.counted()) keys.add(quest.countKey());
                    keys.add("handbook.guide.entry." + (quest.chapter() + 1) + ".title");
                    quest.rewards().stream().map(QuestBook.Reward::label).filter(l -> !l.isEmpty()).forEach(keys::add);
                }
                for (Page page : BOOK.pages()) {
                    keys.add(page.nameKey());
                    for (int i = 0; i < page.stages(); i++) keys.add(page.stageKey(i));
                }
                BOOK.groups().forEach(g -> keys.add(g.nameKey()));
                for (State state : State.values()) keys.add("quest.guide.state." + state.name().toLowerCase(java.util.Locale.ROOT));
                for (String key : keys) assertTrue(json.has(key), lang + " " + key);
            }
    }

    @Test void aPageIsOnlyListedWithItsMod() {
        QuestBook alone = QuestBook.load(mod -> false);
        assertEquals(List.of("start"), alone.pages().stream().map(Page::id).toList());
        assertTrue(alone.groups().isEmpty(), "a heading without pages is not listed");
        assertEquals(BOOK.quests(), alone.quests(), "the order the progress is sent in does not depend on the mods");

        QuestBook two = QuestBook.load(Set.of("combat", "cultivation")::contains);
        assertEquals(BOOK.pages().stream().filter(p -> !Set.of("alchemy", "mineworld", "logistics", "shapeshift", "atlas", "mechanism").contains(p.id())).toList(), two.pages());
        assertEquals(BOOK.groups(), two.groups());
    }

    /** An advancement that names an item of a missing mod keeps every world from loading, so it has to ask for the mod its page is about. */
    @Test void everyAdvancementAsksForTheModOfItsPage() throws Exception {
        for (Quest quest : BOOK.quests())
            try (var in = QuestBookTest.class.getResourceAsStream("/data/guide/advancement/" + quest.id() + ".json")) {
                var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                String mod = BOOK.page(quest.page()).mod();
                assertEquals(!mod.isEmpty(), json.has("fabric:load_conditions"), quest.id());
                if (!mod.isEmpty()) assertEquals("[{\"condition\":\"fabric:all_mods_loaded\",\"values\":[\"" + mod + "\"]}]", json.get("fabric:load_conditions").toString(), quest.id());
            }
    }

    @Test void statesFollowTheOrderButDoneAlwaysCounts() {
        Quest first = BOOK.quest("ch1/start"), second = BOOK.quest("ch1/iron_pickaxe"), third = BOOK.quest("ch1/deep");
        assertEquals(State.OPEN, QuestProgress.EMPTY.state(first));
        assertEquals(State.LOCKED, QuestProgress.EMPTY.state(second));
        QuestProgress progress = with("ch1/start", "!ch1/deep");
        assertEquals(State.DONE, progress.state(first));
        assertEquals(State.OPEN, progress.state(second));
        assertEquals(State.CLAIMABLE, progress.state(third));
        assertTrue(progress.claimable(BOOK.page("start")) && progress.anyClaimable());
        assertFalse(progress.claimable(BOOK.page("alchemy")));
    }

    @Test void theStageIsTheFirstWithAMainQuestLeft() {
        Page realm = BOOK.page("realm");
        assertEquals(0, QuestProgress.EMPTY.stage(realm));
        assertEquals(1, with("ch7/first_path").stage(realm), "the side quest sword qi does not hold the stage back");
        assertEquals(0, with("ch7/foundation").stage(realm), "a later quest does not skip a stage");
        assertEquals(realm.stages(), with("ch7/first_path", "ch7/foundation", "ch7/golden_core", "ch7/nascent_soul", "ch7/deity").stage(realm));
    }

    @Test void whatNextPrefersMainQuestsAndEarlyStages() {
        Page realm = BOOK.page("realm");
        assertEquals("ch7/first_path", QuestProgress.EMPTY.next(realm).id());
        assertEquals("ch7/foundation", with("ch7/first_path").next(realm).id());
        assertEquals("ch7/sword_qi", with("ch7/first_path", "ch7/foundation", "ch7/golden_core", "ch7/nascent_soul", "ch7/deity").next(realm).id());
        assertNull(QuestProgress.EMPTY.next(BOOK.page("spell")), "its first quest waits for a page before it");
    }

    @Test void aTotalStaysWithinItsGoal() {
        assertEquals(new Count(10, 10), new Count(37, 10));
        assertEquals(new Count(0, 1), new Count(-5, 0));
        assertFalse(Entry.NONE.counted());
    }

    @Test void progressSurvivesTheNetworkAndAnotherVersion() {
        List<Entry> entries = new ArrayList<>(with("ch1/start", "!ch1/deep").entries());
        entries.set(5, new Entry(false, false, 7));
        entries.set(6, new Entry(false, true, 3, 11999, 12000));
        QuestProgress sent = new QuestProgress(entries);
        var buffer = Unpooled.buffer();
        QuestProgress.CODEC.encode(buffer, sent);
        assertEquals(sent, QuestProgress.CODEC.decode(buffer));
        assertEquals(Entry.NONE, new QuestProgress(List.of()).of(BOOK.quests().getLast()));
    }
}
