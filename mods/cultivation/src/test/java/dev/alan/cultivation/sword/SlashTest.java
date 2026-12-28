package dev.alan.cultivation.sword;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SlashTest {
    private static final Vec3 FEET = new Vec3(100, 64, -20);

    /** Someone of ordinary size, so far ahead (towards positive z), to the side and up. */
    private static AABB body(double ahead, double side, double up) { return AABB.ofSize(FEET.add(side, up + 1, ahead), 0.6, 2, 0.6); }

    @Test void itStaysLevelOnEvenGround() {
        for (double far : new double[] {1.5, 5, 20}) assertEquals(0, Slash.aimed(FEET, 0, 30, FEET.add(0, 0, far)).pitch(), 1e-4);
        assertEquals(0, Slash.aimed(FEET, 0, 90, FEET).pitch(), 1e-4);
        // The wall in front of the nose is no reason to cut upwards.
        assertEquals(0, Slash.aimed(FEET, 0, 5, FEET.add(0, 1.4, 2)).pitch(), 1e-4);
    }

    @Test void itLeadsDownFromAHeightAndUpIntoTheSky() {
        assertEquals(45, Slash.aimed(FEET, 0, 50, FEET.add(0, -20, 20)).pitch(), 1e-4);
        assertEquals(90, Slash.aimed(FEET, 0, 90, FEET.add(0, -20, 0)).pitch(), 1e-4);
        assertEquals(-40, Slash.aimed(FEET, 0, -40, FEET.add(0, 9, 9)).pitch(), 1e-4);
        assertEquals(20, Slash.aimed(FEET, 0, 20, null).pitch(), 1e-4);
    }

    @Test void itIsAsLongAndWideAsItSays() {
        var slash = new Slash(FEET, 0, 0);
        assertTrue(slash.cuts(body(1, 0, 0)) && slash.cuts(body(32, 0, 0)) && slash.cuts(body(16, 2.7, 0)) && slash.cuts(body(16, -2.7, 0)));
        assertFalse(slash.cuts(body(33, 0, 0)) || slash.cuts(body(-1, 0, 0)) || slash.cuts(body(16, 3, 0)) || slash.cuts(body(16, -3, 0)));
        assertTrue(slash.cuts(body(16, 0, 5)) && slash.cuts(body(16, 0, -5)));
        assertFalse(slash.cuts(body(16, 0, 9)) || slash.cuts(body(16, 0, -10)));
        assertTrue(slash.box().contains(FEET.add(2.5, 0, 32)));
    }

    @Test void itTurnsWithTheView() {
        // Yaw 90 looks towards negative x.
        var slash = new Slash(FEET, 90, 0);
        assertTrue(slash.cuts(AABB.ofSize(FEET.add(-20, 1, 2), 0.6, 2, 0.6)));
        assertFalse(slash.cuts(AABB.ofSize(FEET.add(20, 1, 0), 0.6, 2, 0.6)) || slash.cuts(AABB.ofSize(FEET.add(0, 1, 20), 0.6, 2, 0.6)));
        assertTrue(new Slash(FEET, 0, 90).cuts(AABB.ofSize(FEET.add(0, -30, 0), 0.6, 2, 0.6)));
        assertFalse(new Slash(FEET, 0, 90).cuts(AABB.ofSize(FEET.add(0, 5, 0), 0.6, 2, 0.6)));
    }

    @Test void theBladeComesDownFasterAndFaster() {
        assertEquals(-90, Slash.falling(0, 10), 1e-4);
        assertEquals(10, Slash.falling(1, 10), 1e-4);
        assertTrue(Slash.falling(0.5, 0) < -45);
    }
}
