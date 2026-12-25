package dev.alan.cultivation.treasure;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ForgingTest {
    @Test void theRingFitsExactlyWhenItIsDue() {
        for (int star = 1; star <= 5; star++) {
            int due = Forging.closing(star);
            assertEquals(Forging.SPOT, Forging.ring(star, due), 1e-3);
            assertEquals(Forging.PERFECT, Forging.judge(star, due));
            // One tick to either side is still perfect, even at the fastest.
            assertEquals(Forging.PERFECT, Forging.judge(star, due - 1));
            assertEquals(Forging.PERFECT, Forging.judge(star, due + 1));
        }
    }

    @Test void theFurtherOffTheFewerPoints() {
        for (int star = 1; star <= 5; star++) {
            int last = Forging.PERFECT;
            for (float age = Forging.closing(star); age >= 0; age -= 0.25f) {
                int points = Forging.judge(star, age);
                assertTrue(points <= last);
                last = points;
            }
            assertEquals(Forging.MISSED, last);
            assertFalse(Forging.gone(star, Forging.closing(star) + 1));
            assertTrue(Forging.gone(star, Forging.closing(star) * 2));
        }
    }

    @Test void betterStonesHurry() {
        for (int star = 2; star <= 5; star++) assertTrue(Forging.closing(star) < Forging.closing(star - 1));
    }

    @Test void pointsDecideHowMuchOfTheStoneIsKept() {
        assertEquals(5, Forging.quality(5, 24));
        assertEquals(5, Forging.quality(5, 21));
        assertEquals(4, Forging.quality(5, 20));
        assertEquals(4, Forging.quality(5, 14));
        assertEquals(3, Forging.quality(5, 13));
        assertEquals(3, Forging.quality(5, 0));
        assertEquals(1, Forging.quality(2, 0));
        assertEquals(1, Forging.quality(1, 0));
    }
}
