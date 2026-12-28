package dev.alan.cultivation.sword;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class GrowthTest {
    @Test void intentMultipliesTheDamage() {
        int[] intent = {0, 200, 1000, 4000, 12000, 24000, 36000};
        double[] factor = {1, 1.25, 1.5, 2, 3, 3.5, 4};
        for (int i = 0; i < intent.length; i++) assertEquals(factor[i], Growth.factor(intent[i]), 1e-9);
    }

    @Test void itGrowsEvenlyInBetweenAndWithoutAnEnd() {
        assertEquals(1.125, Growth.factor(100), 1e-9);
        assertEquals(1.375, Growth.factor(600), 1e-9);
        assertEquals(1.75, Growth.factor(2500), 1e-9);
        assertEquals(2.5, Growth.factor(8000), 1e-9);
        assertEquals(3.25, Growth.factor(18000), 1e-9);
        for (int i = 0; i < 40000; i++) assertTrue(Growth.factor(i + 1) > Growth.factor(i));
        assertEquals(1, Growth.factor(-5), 1e-9);
        assertTrue(Growth.factor(Integer.MAX_VALUE) > 80000);
    }

    @Test void enchantmentsAreLearnedRaisedOrLevelledUp() {
        assertEquals(3, Growth.learn(0, 3, 5));
        assertEquals(4, Growth.learn(2, 4, 5));
        assertEquals(4, Growth.learn(4, 2, 5));
        assertEquals(4, Growth.learn(3, 3, 5));
        assertEquals(5, Growth.learn(5, 5, 5));
        // Beyond the usual limit only by commands; nothing is taken away then.
        assertEquals(10, Growth.learn(10, 10, 5));
        assertEquals(10, Growth.learn(3, 10, 5));
    }

    @Test void mergingKeepsWhatTheOtherSwordLacks() {
        var merged = Growth.merge(Map.of("sharpness", 5, "looting", 2), Map.of("smite", 5, "looting", 2, "mending", 1), e -> e.equals("looting") ? 3 : e.equals("mending") ? 1 : 5);
        assertEquals(Map.of("sharpness", 5, "smite", 5, "looting", 3, "mending", 1), merged);
    }

    @Test void onlyAStrongerMaterialReplacesTheOld() {
        assertTrue(Growth.better(4, 7));
        assertFalse(Growth.better(7, 7));
        assertFalse(Growth.better(8, 7));
    }

    @Test void looksChangeWithTheSwordsDevoured() {
        int[] devoured = {0, 2, 3, 9, 10, 24, 25, 49, 50, 1000}, stage = {0, 0, 1, 1, 2, 2, 3, 3, 4, 4}, missing = {3, 1, 7, 1, 15, 1, 25, 1, 0, 0};
        for (int i = 0; i < devoured.length; i++) {
            assertEquals(stage[i], Growth.stage(devoured[i]));
            assertEquals(missing[i], Growth.missing(devoured[i]));
        }
    }
}
