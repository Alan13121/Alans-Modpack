package dev.alan.cultivation.sense;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SensesTest {
    @Test void reachesFurtherWithEveryRealm() {
        int[] usual = {32, 48, 64, 96, 128}, soul = {48, 72, 96, 144, 192};
        for (int realm = 0; realm < 5; realm++) {
            assertEquals(usual[realm], Senses.range(Senses.tier(realm, false), false));
            assertEquals(soul[realm], Senses.range(Senses.tier(realm, false), true));
        }
    }

    @Test void gradesOfAlchemistsCountAsRealms() {
        int[] tiers = {0, 1, 1, 2, 2, 3, 3, 4, 4};
        for (int grade = 1; grade <= 9; grade++) assertEquals(tiers[grade - 1], Senses.tier(grade - 1, true), "grade " + grade);
    }

    @Test void theWaveArrivesInOrder() {
        assertEquals(0, Senses.arrival(0, 32));
        assertEquals(15, Senses.arrival(16, 32));
        for (int range : new int[] {32, 48, 128, 192}) {
            assertEquals(Senses.WAVE, Senses.arrival(range, range));
            int last = 0;
            for (double d = 0; d <= range; d += 0.5) {
                int at = Senses.arrival(d, range);
                assertTrue(at >= last && Senses.front(at, range) >= d - 1e-9, "at " + d + " of " + range);
                last = at;
            }
        }
    }

    @Test void blocksAreFoundBeforeTheWaveIsThere() {
        int range = 128, all = 4000;
        int before = 0;
        for (int tick = 0; tick <= Senses.WAVE; tick++) {
            int due = Senses.due(tick, all);
            // The part of a sphere the wave has gone through by now.
            assertTrue(due >= all * Math.pow((double) tick / Senses.WAVE, 3), "tick " + tick);
            assertTrue(due - before <= all / 25, "no tick has much more to do than the others");
            before = due;
        }
        assertEquals(all, before);
        assertEquals(0, Senses.due(5, 0));
    }

    private static int bits(SenseKind... kinds) {
        int bits = 0;
        for (SenseKind kind : kinds) bits |= 1 << kind.ordinal();
        return bits;
    }

    @Test void everyRealmFindsMore() {
        int qi = bits(SenseKind.ENEMY, SenseKind.CREATURE, SenseKind.ITEM, SenseKind.CHEST), foundation = qi | bits(SenseKind.ORE, SenseKind.PLANT);
        assertEquals(0, SenseKind.found(-1, SenseKind.ALL), "a mortal finds nothing");
        assertEquals(qi, SenseKind.found(Senses.QI, SenseKind.ALL));
        assertEquals(foundation, SenseKind.found(Senses.FOUNDATION, SenseKind.ALL));
        for (int tier : new int[] {Senses.CORE, Senses.NASCENT, Senses.DEITY}) assertEquals(SenseKind.ALL, SenseKind.found(tier, SenseKind.ALL));
    }

    @Test void kindsCanBeSwitchedOff() {
        int wanted = SenseKind.without(java.util.List.of("creature", "ore", "nonsense"));
        assertEquals(SenseKind.ALL & ~bits(SenseKind.CREATURE, SenseKind.ORE), wanted);
        assertEquals(bits(SenseKind.ENEMY, SenseKind.ITEM, SenseKind.CHEST), SenseKind.found(Senses.QI, wanted));
        // Wanting more than the realm allows, or bits that mean nothing, does not help.
        assertEquals(SenseKind.found(Senses.QI, SenseKind.ALL), SenseKind.found(Senses.QI, -1));
    }
}
