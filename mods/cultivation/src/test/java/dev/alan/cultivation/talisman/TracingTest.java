package dev.alan.cultivation.talisman;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import dev.alan.cultivation.talisman.Stroke.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;

class TracingTest {
    /** Every stroke of the guide as a hand would draw it: a place each few units, moved by this. */
    private static List<Stroke> draw(Talisman talisman, double gap, BiFunction<Point, Integer, Point> hand) {
        return talisman.strokes.stream().map(stroke -> {
            var even = stroke.even(gap);
            var points = new ArrayList<Point>();
            for (int i = 0; i < even.size(); i++) points.add(hand.apply(even.get(i), i));
            return new Stroke(points);
        }).toList();
    }

    private static Tracing.Result judge(Talisman talisman, List<Stroke> drawn) { return Tracing.judge(talisman.strokes, drawn); }

    /** Swings to both sides by up to this much. */
    private static Tracing.Result shaky(Talisman talisman, double by) {
        return judge(talisman, draw(talisman, 3, (p, i) -> new Point(p.x() + by * Math.sin(i * 0.9), p.y() + by * Math.cos(i * 0.7))));
    }

    @Test void guidesFitOnThePaper() {
        for (Talisman talisman : Talisman.values()) {
            assertTrue(talisman.strokes.size() >= 3 && talisman.strokes.size() <= 5, talisman.key);
            for (Stroke stroke : talisman.strokes) for (Point p : stroke.points())
                assertTrue(p.x() >= 10 && p.x() <= Stroke.WIDTH - 10 && p.y() >= 18 && p.y() <= Stroke.HEIGHT - 8, talisman.key + " " + p);
        }
    }

    @Test void followingTheLineExactlyIsPerfect() {
        for (Talisman talisman : Talisman.values()) {
            var result = judge(talisman, talisman.strokes);
            assertEquals(100, result.points());
            assertEquals(5, result.quality());
        }
    }

    @Test void theShakierTheWorse() {
        for (Talisman talisman : Talisman.values()) {
            int last = 100;
            for (double by = 0; by <= 16; by += 1) {
                int points = shaky(talisman, by).points();
                assertTrue(points <= last + 1, talisman.key + " at " + by);
                last = points;
            }
            assertEquals(5, shaky(talisman, 0.75).quality(), talisman.key);
            assertTrue(shaky(talisman, 2.5).quality() < 5, talisman.key);
            assertEquals(1, shaky(talisman, 16).quality(), talisman.key);
        }
    }

    @Test void everyQualityCanComeOut() {
        for (Talisman talisman : Talisman.values()) {
            var seen = new java.util.TreeSet<Integer>();
            for (double by = 0; by <= 16; by += 0.25) seen.add(shaky(talisman, by).quality());
            assertEquals(new java.util.TreeSet<>(List.of(1, 2, 3, 4, 5)), seen, talisman.key);
        }
    }

    /** The best takes a hand that strays less than a unit on average; three and a half are left with the lowest. */
    @Test void howFarOffEachQualityMayBe() {
        double[] off = {0.75, 1.3, 2.1, 3.2, 3.5};
        for (int i = 0; i < off.length; i++) assertEquals(5 - i, new Tracing.Result(off[i], 0).quality(), "off by " + off[i]);
        assertEquals(4, new Tracing.Result(0.9, 0).quality());
    }

    @Test void neitherSpeedNorDirectionMatters() {
        for (Talisman talisman : Talisman.values()) {
            // Slow at first and hurried at the end: many more places on the first half.
            var uneven = talisman.strokes.stream().map(stroke -> {
                var points = new ArrayList<Point>();
                for (double t = 0; t < 0.5; t += 0.002) points.add(stroke.at(t));
                for (double t = 0.5; t <= 1; t += 0.01) points.add(stroke.at(t));
                points.add(stroke.at(1));
                return new Stroke(points);
            }).toList();
            assertTrue(judge(talisman, uneven).points() >= 98, talisman.key);
            assertEquals(100, judge(talisman, talisman.strokes.stream().map(s -> new Stroke(s.points().reversed())).toList()).points());
        }
    }

    @Test void leavingPartsOutCosts() {
        for (Talisman talisman : Talisman.values()) {
            var half = talisman.strokes.stream().map(s -> new Stroke(s.even(1).subList(0, s.even(1).size() / 2))).toList();
            var result = judge(talisman, half);
            assertEquals(0, result.off(), 1e-3);
            assertTrue(result.missed() > 0.3 && result.missed() < 0.52, talisman.key + " " + result);
            assertTrue(result.quality() <= 3, talisman.key + " " + result);
            assertEquals(1, judge(talisman, List.of()).quality());
            // Not even the shortest stroke can be dashed off.
            for (int skipped = 0; skipped < talisman.strokes.size(); skipped++) {
                var lazy = new ArrayList<>(talisman.strokes);
                lazy.set(skipped, new Stroke(lazy.get(skipped).even(1).subList(0, 7)));
                assertTrue(judge(talisman, lazy).quality() < 5, talisman.key + " without stroke " + (skipped + 1));
            }
        }
    }

    @Test void aSingleSpotIsNoTalisman() {
        var dot = new Stroke(List.of(new Point(55, 60)));
        assertTrue(Tracing.slip(dot));
        assertEquals(0, dot.length());
        for (Talisman talisman : Talisman.values()) {
            assertEquals(1, judge(talisman, talisman.strokes.stream().map(s -> new Stroke(List.of(s.points().getFirst()))).toList()).quality());
            for (Stroke stroke : talisman.strokes) assertFalse(Tracing.slip(stroke));
        }
    }

    @Test void blackeningThePaperDoesNotHelp() {
        var points = new ArrayList<Point>();
        for (int y = 20; y < 180; y += 4) {
            points.add(new Point(10, y));
            points.add(new Point(100, y + 2));
        }
        var scrawl = new Stroke(points);
        for (Talisman talisman : Talisman.values()) {
            var result = judge(talisman, talisman.strokes.stream().map(s -> scrawl).toList());
            assertTrue(result.missed() < 0.01);
            assertEquals(1, result.quality(), talisman.key + " " + result);
        }
    }

    @Test void theBookKeepsTheBest() {
        var book = TalismanBook.EMPTY.drawn(Talisman.FLAME, 3);
        assertEquals(3, book.quality(Talisman.FLAME));
        assertEquals(0, book.quality(Talisman.SWIFT));
        assertSame(book, book.drawn(Talisman.FLAME, 2));
        assertEquals(5, book.drawn(Talisman.FLAME, 5).quality(Talisman.FLAME));
        var json = TalismanBook.CODEC.encodeStart(JsonOps.INSTANCE, book).getOrThrow();
        assertEquals(book, TalismanBook.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    @Test void suppliesDecideHowManyBatches() {
        assertEquals(0, Talisman.batches(7, 1, 0, 1));
        assertEquals(1, Talisman.batches(8, 1, 0, 1));
        assertEquals(0, Talisman.batches(8, 0, 3, 1));
        assertEquals(1, Talisman.batches(8, 0, 4, 1));
        assertEquals(3, Talisman.batches(64, 1, 8, 5));
        assertEquals(8, Talisman.batches(999, 99, 0, 99));
    }
}
