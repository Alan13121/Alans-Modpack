package dev.alan.cultivation.secret;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GalleryTest {
    /** Blocks per tick of somebody who walks. */
    private static final double WALK = 0.215;

    @Test void betweenTheRowsOneIsAlwaysSafe() {
        for (int grade = 1; grade <= 5; grade++) for (int row = 0; row < GalleryRules.ROWS; row++) for (long time = 0; time < 200; time++) for (double across = -3; across <= 3; across += 0.5)
            assertFalse(GalleryRules.hit(GalleryRules.row(row) + 1.5, across, grade, time));
    }

    /** Whoever watches a row finds a moment to walk straight through it, on every grade and without waiting long. */
    @Test void everyRowCanBeWalkedThrough() {
        for (int grade = 1; grade <= 5; grade++) for (int row = 0; row < GalleryRules.ROWS; row++) {
            int gaps = 0;
            for (int start = 0; start < 70; start++) {
                boolean clear = true;
                for (int t = 0; t * WALK < 2 && clear; t++) clear = !GalleryRules.hit(GalleryRules.row(row) - 1 + t * WALK, 0, grade, start + t);
                if (clear) gaps++;
            }
            assertTrue(gaps >= 10, "grade " + grade + " row " + row + ": " + gaps);
        }
    }

    @Test void standingInARowIsPunished() {
        for (int grade = 1; grade <= 5; grade++) for (int row = 0; row < GalleryRules.ROWS; row++) {
            boolean hit = false;
            for (long time = 0; time < 70; time++) hit |= GalleryRules.hit(GalleryRules.row(row), 0, grade, time);
            assertTrue(hit);
        }
    }

    @Test void theSwordsStayInsideTheCorridor() {
        assertTrue(GalleryRules.row(0) - GalleryRules.ALONG > -Isle.GALLERY_HALF + 1);
        assertTrue(GalleryRules.row(GalleryRules.ROWS - 1) + GalleryRules.ALONG < Isle.GALLERY_HALF - 1);
    }
}
