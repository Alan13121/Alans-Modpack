package dev.alan.cultivation;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.spell.SpellBook;
import dev.alan.cultivation.sword.Formation;
import dev.alan.cultivation.sword.SwordIntent;
import dev.alan.cultivation.tribulation.Tribulation;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class CultivationTest {
    private static final List<Realm> LADDER = Realm.COMMON;
    private static final Identifier SWORD = Identifier.fromNamespaceAndPath("cultivation", "sword"), SPELL = Identifier.fromNamespaceAndPath("cultivation", "spell");

    @Test void stagesFollowTheShareOfTheRealm() {
        assertEquals(Stage.EARLY, Stage.of(0, 500));
        assertEquals(Stage.EARLY, Stage.of(149, 500));
        assertEquals(Stage.MIDDLE, Stage.of(150, 500));
        assertEquals(Stage.LATE, Stage.of(300, 500));
        assertEquals(Stage.LATE, Stage.of(499, 500));
        assertEquals(Stage.PEAK, Stage.of(500, 500));
    }

    @Test void lightningGetsWeakerWithEveryStage() {
        assertArrayEquals(new float[] {2f, 1.5f, 1f, 0.6f},
            new float[] {Stage.EARLY.lightning, Stage.MIDDLE.lightning, Stage.LATE.lightning, Stage.PEAK.lightning});
    }

    @Test void strikesPerRealm() {
        assertNull(LADDER.get(0).trial());
        assertEquals(List.of(3, 6, 9, 18), LADDER.stream().skip(1).map(r -> r.trial().strikes()).toList());
    }

    @Test void cultivationStopsAtThePeakButMasteryGoesOn() {
        var progress = new PathProgress(0, 490, 0).practise(LADDER, 100, 100);
        assertEquals(new PathProgress(0, 500, 100), progress);
        assertEquals(new PathProgress(0, 500, 200), progress.practise(LADDER, 100, 100));
    }

    @Test void breakthroughKeepsMasteryAndStopsAtTheTop() {
        assertEquals(new PathProgress(1, 0, 77), new PathProgress(0, 200, 77).breakthrough(LADDER, 1));
        var top = new PathProgress(4, 10, 5);
        assertSame(top, top.breakthrough(LADDER, 5));
        assertTrue(top.atLastRealm(LADDER));
    }

    @Test void savedRealmBeyondTheLadderIsTheLastOne() {
        assertEquals("deity", new PathProgress(99, 0, 0).realm(LADDER).key());
    }

    @Test void changingPathsKeepsBothSaved() {
        var sword = new PathProgress(2, 30, 400);
        var state = Cultivation.MORTAL.walk(SWORD).with(SWORD, sword).walk(SPELL);
        assertEquals(SPELL, state.path().orElseThrow());
        assertEquals(PathProgress.START, state.on(SPELL));
        assertEquals(sword, state.on(SWORD));
        assertEquals(sword, state.walk(SWORD).on(SWORD));
    }

    @Test void stateSurvivesSaving() {
        var state = Cultivation.MORTAL.with(SWORD, new PathProgress(3, 12, 3456));
        var json = Cultivation.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
        assertEquals(state, Cultivation.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        assertEquals(Cultivation.MORTAL, Cultivation.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
    }

    @Test void intentLayersAndGains() {
        assertEquals(0, SwordIntent.layers(199));
        assertEquals(1, SwordIntent.layers(200));
        assertEquals(4, SwordIntent.layers(12000));
        assertEquals(7, SwordIntent.gain(20, 1));
        assertTrue(SwordIntent.gain(500, 1) > SwordIntent.gain(40, 1));
        assertEquals(1, SwordIntent.gain(1, 0.01));
    }

    @Test void lightningOnlyHitsInsideTheRing() {
        assertTrue(Tribulation.hits(new Vec3(2.4, 90, 0), new Vec3(0, 64, 0)));
        assertFalse(Tribulation.hits(new Vec3(2, 64, 2), new Vec3(0, 64, 0)));
    }

    @Test void waitingSwordsStayBehindTheOwner() {
        // Yaw 0 looks towards +Z.
        for (int i = 0; i < 6; i++) assertTrue(Formation.waiting(Vec3.ZERO, 0, i, 6, 0).z < 0);
        for (int i = 0; i < 12; i++)
            assertEquals(Formation.DOMAIN_RADIUS, Formation.circling(Vec3.ZERO, i, 12, 5).horizontalDistance(), 1e-6);
    }

    @Test void everyPairOfElementsHasOneSpell() {
        var seen = new java.util.HashSet<Spell>();
        for (Element a : Element.values()) for (Element b : Element.values()) {
            assertEquals(Spell.of(a, b), Spell.of(b, a));
            assertEquals(a != b, Spell.of(a, b).combo());
            seen.add(Spell.of(a, b));
        }
        assertEquals(java.util.Set.of(Spell.values()), seen);
        assertEquals(Spell.METEOR, Spell.of(Element.EARTH, Element.FIRE));
        assertEquals(Spell.FIREBALL, Spell.of(Element.FIRE, null));
    }

    @Test void spellsNeedBothEnergyAndRealm() {
        var book = SpellBook.EMPTY.gather(Element.FIRE, Element.LEARN - 1);
        assertFalse(Spell.FIREBALL.learned(book, 4));
        book = book.gather(Element.FIRE, 1);
        assertFalse(Spell.FIREBALL.learned(book, 1));
        assertTrue(Spell.FIREBALL.learned(book, 2));
        assertFalse(Spell.METEOR.learned(book, 4));
        book = book.gather(Element.EARTH, Element.LEARN);
        assertFalse(Spell.METEOR.learned(book, 2));
        assertTrue(Spell.METEOR.learned(book, 3));
    }

    @Test void spellBookSurvivesSaving() {
        var book = SpellBook.EMPTY.gather(Element.WATER, 77).select(Spell.HEALING_RAIN);
        assertEquals(book, SpellBook.CODEC.parse(JsonOps.INSTANCE, SpellBook.CODEC.encodeStart(JsonOps.INSTANCE, book).getOrThrow()).getOrThrow());
        assertEquals(SpellBook.EMPTY, SpellBook.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
    }

    @Test void bothLanguagesHaveTheSameKeys() {
        assertEquals(lang("en_us"), lang("zh_tw"));
        for (Element element : Element.values()) assertTrue(lang("en_us").contains("cultivation.tempering." + element.getSerializedName()));
        for (int realm = 0; realm < LADDER.size(); realm++) assertTrue(lang("en_us").contains("cultivation.body_title." + realm));
        for (var move : dev.alan.cultivation.demon.DemonMove.values()) assertTrue(lang("en_us").containsAll(List.of(move.translationKey(), move.descriptionKey())));
        for (Realm realm : Realm.ALCHEMIST) assertTrue(lang("en_us").contains(realm.translationKey()));
        for (var skill : dev.alan.cultivation.alchemy.CauldronSkill.values()) assertTrue(lang("en_us").containsAll(List.of(skill.translationKey(), skill.translationKey() + ".desc")));
        for (var type : dev.alan.cultivation.alchemy.CauldronType.values()) assertTrue(lang("en_us").contains("block.cultivation." + type.key()));
        for (var skill : dev.alan.cultivation.soul.SoulSkill.values()) assertTrue(lang("en_us").contains(skill.translationKey()));
        for (var kind : dev.alan.cultivation.beast.BeastKind.values()) assertTrue(lang("en_us").containsAll(List.of("entity.cultivation." + kind.key(), "item.cultivation." + kind.key() + "_spawn_egg")));
        for (int grade = 1; grade <= dev.alan.cultivation.beast.BeastGrade.MAX; grade++) assertTrue(lang("en_us").contains("cultivation.beast.grade." + grade));
        for (Element element : Element.values()) assertTrue(lang("en_us").containsAll(List.of("cultivation.inlay." + element.getSerializedName(), "cultivation.lookup.inlay." + element.getSerializedName())));
        for (int rank = 0; rank < 5; rank++) assertTrue(lang("en_us").contains("item.cultivation.soul_banner." + rank));
        for (Realm realm : LADDER) assertTrue(lang("en_us").contains(realm.translationKey()));
        for (Stage stage : Stage.values()) assertTrue(lang("en_us").contains(stage.translationKey()));
        for (SwordIntent layer : SwordIntent.values()) assertTrue(lang("en_us").contains(layer.translationKey()));
        for (Element element : Element.values()) assertTrue(lang("en_us").contains(element.translationKey()));
        for (Spell spell : Spell.values()) assertTrue(lang("en_us").containsAll(List.of(spell.translationKey(), spell.translationKey() + ".desc")));
    }

    private static java.util.Set<String> lang(String name) {
        var stream = CultivationTest.class.getResourceAsStream("/assets/cultivation/lang/" + name + ".json");
        return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject().keySet();
    }
}
