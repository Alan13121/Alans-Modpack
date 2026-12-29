package dev.alan.mechanism;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MotionTest {
    @Test void startsAndEndsExactly() {
        for (Speed speed : Speed.values()) for (int distance : new int[] {1, 3, 12, 100}) {
            var motion = Motion.of(0, distance, speed);
            assertEquals(0, motion.at(-2));
            assertEquals(0, motion.at(0));
            assertEquals(distance, motion.at(motion.ticks()));
            assertEquals(distance, motion.at(motion.ticks() + 50));
        }
    }

    @Test void neverFasterThanAllowedAndNeverBackwards() {
        for (Speed speed : Speed.values()) for (int distance = 1; distance <= 64; distance++) {
            var motion = Motion.of(0, distance, speed);
            for (int t = 0; t < motion.ticks(); t++) {
                double step = motion.at(t + 1) - motion.at(t);
                assertTrue(step > 0 && step <= speed.perTick + 1e-9, speed + " over " + distance + ": " + step);
            }
        }
    }

    @Test void startsAndStopsGently() {
        var motion = Motion.of(0, 32, Speed.FAST);
        assertTrue(motion.at(1) < 0.03);
        assertTrue(32 - motion.at(motion.ticks() - 1) < 0.03);
    }

    @Test void goesBackFromAnywhere() {
        var motion = Motion.of(7.3, 0, Speed.MEDIUM);
        assertEquals(7.3, motion.at(0));
        assertTrue(motion.at(10) < 7.3);
        assertEquals(0, motion.at(motion.ticks()));
    }
}
