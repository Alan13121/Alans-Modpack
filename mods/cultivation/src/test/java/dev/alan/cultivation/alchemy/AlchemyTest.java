package dev.alan.cultivation.alchemy;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.Realm;
import dev.alan.cultivation.Stage;
import dev.alan.cultivation.spell.Element;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AlchemyTest {
    private static <T> void survivesSaving(Codec<T> codec, T value) {
        assertEquals(value, codec.parse(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, value).getOrThrow()).getOrThrow());
    }

    @Test void chanceHalvesWithEveryGradeAboveTheCauldron() {
        assertEquals(1, Grade.chance(1, 1));
        assertEquals(1, Grade.chance(5, 2));
        assertEquals(0.5, Grade.chance(1, 2));
        assertEquals(0.25, Grade.chance(1, 3));
        assertEquals(0.11, Grade.doubling(1), 1e-9);
        assertEquals(0.99, Grade.doubling(9), 1e-9);
        assertEquals(0.9f, Grade.shelter(9), 1e-6);
        assertEquals(0, Grade.shelter(0));
    }

    @Test void theNeedleZoneIsAsWideAsTheChance() {
        assertEquals(500, AlchemyMenu.zoneSize(0.5));
        assertEquals(4, AlchemyMenu.zoneSize(Grade.chance(1, 9)));
        assertTrue(AlchemyMenu.inside(300, 300, 250));
        assertTrue(AlchemyMenu.inside(550, 300, 250));
        assertFalse(AlchemyMenu.inside(551, 300, 250));
        assertFalse(AlchemyMenu.inside(-1, 0, 250));
    }

    @Test void elementsAddUpAndArePaidWhole() {
        var store = Elements.of(Element.WOOD, 10, Element.WATER, 4);
        var cost = Elements.of(Element.WOOD, 4, Element.WATER, 2);
        assertEquals(2, store.times(cost));
        assertTrue(store.covers(cost.times(2)));
        assertFalse(store.covers(cost.times(3)));
        assertEquals(Elements.of(Element.WOOD, 2), store.minus(cost.times(2)));
        assertFalse(store.covers(Elements.of(Element.FIRE, 1)));
        assertEquals(Elements.NONE, store.minus(store));
        assertEquals(Long.MAX_VALUE, Elements.of(Element.WOOD, Long.MAX_VALUE).plus(store).get(Element.WOOD));
        survivesSaving(Elements.CODEC, store);
    }

    @Test void recipesAreAsDecided() {
        assertEquals(Elements.each(4), Pill.QI_GATHERING.cost(1));
        assertEquals(Elements.of(Element.WOOD, 8, Element.WATER, 4), Pill.REJUVENATION.cost(1));
        assertEquals(Elements.of(Element.METAL, 128, Element.EARTH, 128), Pill.VAJRA.cost(9));
        assertEquals(List.of(3, 6, 9), List.of(Herb.SPIRIT_GRASS.limit, Herb.BLOOD_GINSENG.limit, Herb.THUNDER_BLOSSOM.limit));
    }

    @Test void ordersFitTheButtonNumbers() {
        assertTrue(BrewOrder.CODES <= AlchemyMenu.STOP);
        for (int code = 0; code < BrewOrder.CODES; code++) assertEquals(code, BrewOrder.decode(code).encode());
        assertNull(BrewOrder.decode(-1));
        assertNull(BrewOrder.decode(BrewOrder.CODES));
        assertEquals(new BrewOrder(Pill.TRIBULATION, Herb.THUNDER_BLOSSOM, 9, 64), BrewOrder.decode(BrewOrder.CODES - 1));
    }

    @Test void nineGradesOneStrikeEach() {
        assertEquals(9, Realm.ALCHEMIST.size());
        for (int i = 1; i < 9; i++) assertEquals(i + 1, Realm.ALCHEMIST.get(i).trial().strikes());
        assertEquals(List.of(Stage.EARLY, Stage.EARLY, Stage.MIDDLE, Stage.MIDDLE, Stage.LATE, Stage.PEAK),
            java.util.stream.IntStream.rangeClosed(0, 5).mapToObj(Stage::ofKinds).toList());
        assertEquals(Stage.PEAK, new PathProgress(3, 5, 0).stage(Realm.ALCHEMIST));
    }

    @Test void gradesCanBeSkipped() {
        var progress = new PathProgress(0, 3, 0);
        assertEquals(new PathProgress(4, 0, 0), progress.breakthrough(Realm.ALCHEMIST, 4));
        assertSame(progress, progress.breakthrough(Realm.ALCHEMIST, 0));
        assertSame(progress, progress.breakthrough(Realm.ALCHEMIST, 9));
    }

    @Test void nextGradeIsTheBestOneBrewed() {
        // PillArts itself needs a player; this is the rule it follows.
        var record = AlchemyRecord.EMPTY.brew(Pill.VAJRA, 1).brew(Pill.VAJRA, 1).brew(Pill.SWIFTNESS, 1).brew(Pill.VAJRA, 4);
        assertEquals(2, record.kinds(1));
        assertEquals(1, record.kinds(4));
        assertEquals(0, record.kinds(9));
        assertEquals(4, record.best());
        assertTrue(record.hasBrewed(Pill.VAJRA, 4));
        assertFalse(record.hasBrewed(Pill.SWIFTNESS, 4));
        survivesSaving(AlchemyRecord.CODEC, record.forge().select(CauldronSkill.WARD).ward(3));
        assertEquals(AlchemyRecord.EMPTY, AlchemyRecord.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
    }

    @Test void devouringKeepsEverySkill() {
        var cauldron = NativeCauldron.NONE;
        assertFalse(cauldron.bound());
        assertEquals(5, CauldronSkill.all(cauldron).size());
        cauldron = cauldron.devour(CauldronType.NINE_DRAGONS).devour(CauldronType.HEAVEN_BURNING);
        assertEquals(9, cauldron.grade());
        assertEquals(Set.of(CauldronType.NINE_DRAGONS, CauldronType.HEAVEN_BURNING), cauldron.kinds());
        assertTrue(CauldronSkill.all(cauldron).containsAll(List.of(CauldronSkill.WARD, CauldronSkill.FLAMES, CauldronSkill.DRAGONS)));
        assertFalse(CauldronSkill.FROST.known(cauldron));
        survivesSaving(NativeCauldron.CODEC, cauldron.with(Elements.each(3)));
        for (CauldronType type : CauldronType.values()) assertEquals(type.bindable(), java.util.Arrays.stream(CauldronSkill.values()).anyMatch(s -> s.source == type), type.name());
    }
}
