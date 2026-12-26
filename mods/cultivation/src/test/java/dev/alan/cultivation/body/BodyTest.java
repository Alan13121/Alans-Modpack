package dev.alan.cultivation.body;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.alan.cultivation.spell.Element;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import org.junit.jupiter.api.Test;

class BodyTest {
    @Test void harmTeachesByElement() {
        assertEquals(8, Tempering.lesson(Element.FIRE, 8));
        assertEquals(8, Tempering.lesson(Element.WOOD, 2));
        assertEquals(8, Tempering.lesson(Element.WATER, 2));
        assertEquals(1, Tempering.lesson(Element.EARTH, 0.2f), "the smallest scratch still teaches");
        assertEquals(0, Tempering.lesson(Element.METAL, 0));
    }

    @Test void damageIsCultivationByRealm() {
        int[] expected = {8, 12, 16, 24, 40};
        for (int realm = 0; realm < 5; realm++) assertEquals(expected[realm], Tempering.cultivation(realm, 8));
        assertEquals(0, Tempering.cultivation(4, 0));
    }

    @Test void onlyWhatAHitAddsToTheLastOneCounts() {
        assertEquals(10, Tempering.counted(10, 4, 0), "armour does not slow practice down");
        assertEquals(5, Tempering.counted(10, 4, 2));
        assertEquals(0, Tempering.counted(10, 4, 4));
        assertEquals(0, Tempering.counted(10, 0, 0));
    }

    @Test void pointsStopAtMastery() {
        var half = Tempering.NONE.temper(Element.FIRE, 500);
        assertEquals(0.5f, half.resistance(Element.FIRE, false));
        var full = half.temper(Element.FIRE, Integer.MAX_VALUE);
        assertTrue(full.full(Element.FIRE));
        assertEquals(Tempering.FULL, full.points(Element.FIRE));
        assertEquals(1, full.resistance(Element.FIRE, false));
        assertEquals(0, full.resistance(Element.WATER, false));
        assertEquals(0.3f, Tempering.NONE.set(Element.METAL, 1000).resistance(Element.METAL, false), 1e-6f);
        assertEquals(0.5f, Tempering.NONE.set(Element.WOOD, 1000).resistance(Element.WOOD, true), "magic");
        assertEquals(0.5f, Tempering.NONE.set(Element.EARTH, 1000).resistance(Element.EARTH, true), "blasts");
    }

    @Test void thunderStopsAtThirtySix() {
        assertEquals(36, Tempering.NONE.withThunder(99).thunder());
        assertEquals(0, Tempering.NONE.withThunder(-1).thunder());
    }

    @Test void temperingSurvivesSaving() {
        var saved = new Tempering(Map.of(Element.METAL, 12, Element.WOOD, 1000), 7, true);
        assertEquals(saved, Tempering.CODEC.parse(JsonOps.INSTANCE, Tempering.CODEC.encodeStart(JsonOps.INSTANCE, saved).getOrThrow()).getOrThrow());
        assertEquals(Tempering.NONE, Tempering.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
        assertTrue(saved.temper(Element.FIRE, 1).withThunder(8).restrained(), "nothing else forgets how the fists are held");
    }

    @Test void punchesAddUpLikeTheGameDoes() {
        double[] punch = {6, 10, 15, 25, 43}, realmAttack = {1, 3, 6, 12, 24};
        for (int realm = 0; realm < 5; realm++)
            assertEquals(punch[realm], Fists.with(1, List.of(modifier("realm", realmAttack[realm], Operation.ADD_VALUE)), Fists.iron(realm)));
        assertEquals((1 + 5 + 4) * 1.5 * 2, Fists.with(1, List.of(modifier("a", 5, Operation.ADD_VALUE), modifier("b", 0.5, Operation.ADD_MULTIPLIED_BASE), modifier("c", 1, Operation.ADD_MULTIPLIED_TOTAL)), 4));
        assertEquals(0, Fists.with(1, List.of(), -5));
    }

    private static AttributeModifier modifier(String name, double amount, Operation operation) {
        return new AttributeModifier(Identifier.fromNamespaceAndPath("test", name), amount, operation);
    }
}
