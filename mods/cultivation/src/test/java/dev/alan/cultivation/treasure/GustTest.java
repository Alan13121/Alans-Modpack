package dev.alan.cultivation.treasure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GustTest {
    @Test void carriesAsFarAsAsked() {
        for (double distance : new double[] {3, 4, 6, 8, 10, 12, 16, 24, 32}) {
            double x = 0, y = 0, vx = Gust.speed(distance), vy = Gust.lift(distance);
            boolean landed = false;
            for (int tick = 0; tick < 200; tick++) {
                x += vx;
                y = Math.max(0, y + vy);
                landed |= tick > 0 && y == 0;
                vy = (vy - 0.08) * 0.98;
                vx *= landed ? 0.546 : 0.91;
            }
            assertEquals(distance, x, distance * 0.1, "asked for " + distance);
        }
    }

    @Test void landingHardlyHurts() {
        double y = 0, top = 0;
        for (double up = Gust.lift(32); up > 0; up = (up - 0.08) * 0.98) top = Math.max(top, y += up);
        assertTrue(top < 5, "rises " + top);
    }
}
