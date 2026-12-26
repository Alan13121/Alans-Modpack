package dev.alan.cultivation.treasure;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.spell.Element;
import org.junit.jupiter.api.Test;

class InlayTest {
    private static String amounts(Element element) {
        var out = new StringBuilder();
        for (int grade = 1; grade <= BeastGrade.MAX; grade++) out.append(new Inlay(element, grade).amount()).append(' ');
        return out.toString().trim();
    }

    @Test void theGradeOfTheCoreDecides() {
        assertEquals("10 15 20 30 40", amounts(Element.METAL));
        assertEquals("5 8 12 16 20", amounts(Element.WOOD));
        assertEquals("2 2.5 3 3.5 4", amounts(Element.WATER));
        assertEquals("3 4 5 6 8", amounts(Element.FIRE));
        assertEquals("0.5 0.75 1 1.25 1.5", amounts(Element.EARTH));
    }

    @Test void onlyMetalHitsHarder() {
        assertEquals(1, Inlay.factor(null));
        for (Element element : Element.values()) assertEquals(element == Element.METAL ? 1.4f : 1, Inlay.factor(new Inlay(element, 5)), 1e-6);
        assertEquals(1.1f, Inlay.factor(new Inlay(Element.METAL, 1)), 1e-6);
    }

    @Test void onlyWoodHealsAndOnlyFromWhatWasLost() {
        for (Element element : Element.values()) assertEquals(element == Element.WOOD ? 6 : 0, new Inlay(element, 5).healing(30), 1e-6);
        assertEquals(0.5f, new Inlay(Element.WOOD, 1).healing(10), 1e-6);
        assertEquals(0, new Inlay(Element.WOOD, 5).healing(0));
    }

    @Test void survivesSaving() {
        for (Element element : Element.values()) for (int grade = 1; grade <= BeastGrade.MAX; grade++) {
            var inlay = new Inlay(element, grade);
            var saved = Inlay.CODEC.encodeStart(JsonOps.INSTANCE, inlay).getOrThrow();
            assertEquals(inlay, Inlay.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        }
        assertTrue(Inlay.CODEC.parse(JsonOps.INSTANCE, com.google.gson.JsonParser.parseString("{\"element\":\"fire\",\"grade\":6}")).isError());
    }
}
