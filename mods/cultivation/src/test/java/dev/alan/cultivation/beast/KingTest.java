package dev.alan.cultivation.beast;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KingTest {
    @Test void everyFurtherPlayerAddsHalfUpToTheMost() {
        int[] alone = {60, 140, 300, 600, 1000};
        for (int grade = 1; grade <= 5; grade++) assertEquals(alone[grade - 1], KingRules.health(grade, 1));
        assertEquals(90, KingRules.health(1, 2));
        assertEquals(120, KingRules.health(1, 3));
        assertEquals(900, KingRules.health(4, 2));
        assertEquals(1000, KingRules.health(4, 3));
        assertEquals(1000, KingRules.health(5, 4));
        assertEquals(60, KingRules.health(1, 0));
    }

    @Test void theFifthGradeTakesLessFromACrowdInstead() {
        for (int grade = 1; grade <= 4; grade++) for (int players = 1; players <= 6; players++) assertEquals(0.05f, KingRules.cap(grade, players));
        assertEquals(0.05f, KingRules.cap(5, 1));
        assertEquals(0.04f, KingRules.cap(5, 2));
        assertEquals(0.03f, KingRules.cap(5, 3));
        assertEquals(0.025f, KingRules.cap(5, 4));
        assertEquals(0.025f, KingRules.cap(5, 9));
    }
}
