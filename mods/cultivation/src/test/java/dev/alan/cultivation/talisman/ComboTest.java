package dev.alan.cultivation.talisman;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ComboTest {
    @Test void theOrderMakesNoDifference() {
        for (Talisman one : Talisman.values()) for (Talisman other : Talisman.values()) for (boolean block : new boolean[] {false, true})
            assertSame(Combo.of(one, other, block), Combo.of(other, one, block), one + " " + other);
    }

    @Test void eachPairIsOnlyOneThing() {
        for (Combo combo : Combo.values()) {
            assertEquals(1, java.util.Arrays.stream(Combo.values()).filter(c -> c.uses(combo.first) && c.uses(combo.second)).count(), combo.key);
            assertSame(combo.place == Combo.Place.BLOCK ? null : combo, Combo.of(combo.second, combo.first, false));
            assertSame(combo.place == Combo.Place.ENEMY ? null : combo, Combo.of(combo.second, combo.first, true));
        }
    }

    @Test void whereTheyWork() {
        assertSame(Combo.IMPLOSION, Combo.of(Talisman.FLAME, Talisman.BINDING, false));
        assertSame(Combo.IMPLOSION, Combo.of(Talisman.BINDING, Talisman.FLAME, true));
        assertSame(Combo.INTO_THE_JAR, Combo.of(Talisman.BINDING, Talisman.PASSAGE, true));
        assertNull(Combo.of(Talisman.BINDING, Talisman.PASSAGE, false));
        assertSame(Combo.THRALL_KING, Combo.of(Talisman.GIANT, Talisman.CHARM, false));
        assertNull(Combo.of(Talisman.GIANT, Talisman.CHARM, true));
        assertSame(Combo.STRAW_MAN, Combo.of(Talisman.CHARM, Talisman.STEALTH, false));
        assertNull(Combo.of(Talisman.CHARM, Talisman.STEALTH, true));
    }

    @Test void theHighOnesCombineWithNothing() {
        for (Talisman high : List.of(Talisman.THUNDER, Talisman.QUELL)) for (Talisman other : Talisman.values()) for (boolean block : new boolean[] {false, true}) assertNull(Combo.of(high, other, block));
        for (Talisman talisman : Talisman.values()) assertNull(Combo.of(talisman, talisman, false));
        assertFalse(Talisman.THUNDER.five());
        assertEquals(5, java.util.Arrays.stream(Talisman.values()).filter(Talisman::five).count());
    }

    @Test void theLatestThatFitsCounts() {
        assertSame(Combo.ICE_TOMB, Combo.find(List.of(Talisman.FLAME, Talisman.FROST, Talisman.MOUNTAIN), Talisman.BINDING, false));
        assertSame(Combo.IMPLOSION, Combo.find(List.of(Talisman.FROST, Talisman.FLAME), Talisman.BINDING, false));
        assertNull(Combo.find(List.of(Talisman.VINE), Talisman.BINDING, false));
        assertNull(Combo.find(List.of(), Talisman.BINDING, false));
    }

    // --- supplies

    @Test void theLeastPreciousGoFirst() {
        assertArrayEquals(new int[] {0, 2, 1}, Talisman.take(new int[] {5, 2, 3}, new int[] {5, 1, 2}, 3));
        assertArrayEquals(new int[] {4, 1}, Talisman.take(new int[] {4, 4}, new int[] {0, 0}, 5));
        assertArrayEquals(new int[] {2, 1}, Talisman.take(new int[] {2, 1}, new int[] {1, 1}, 9));
        assertArrayEquals(new int[0], Talisman.take(new int[0], new int[0], 1));
        assertArrayEquals(new int[] {0}, Talisman.take(new int[] {3}, new int[] {1}, 0));
    }

    @Test void theScarcestMaterialDecides() {
        assertEquals(2, Talisman.batches(64, 8, 0, 5, 2));
        assertEquals(0, Talisman.batches(64, 8, 0, 5, 0));
        assertEquals(5, Talisman.batches(64, 8, 0, 5));
        assertEquals(1, Talisman.batches(8, 0, 4, 5, 5));
        assertEquals(Talisman.MAX_BATCHES, Talisman.batches(999, 99, 0, 99, 99));
    }

    // --- volleys

    @Test void aVolleySpreadsEvenly() {
        assertArrayEquals(new int[] {0, 1, 2, 0, 1}, Talisman.share(5, 3));
        assertArrayEquals(new int[] {0, 0, 0}, Talisman.share(3, 1));
        assertArrayEquals(new int[] {0, 1}, Talisman.share(2, 7));
    }

    // --- the record

    @Test void whatWasTriedIsKept() {
        var book = new TalismanBook(Map.of(Talisman.FLAME, 3)).tried(Combo.STRAW_MAN);
        assertTrue(book.knows(Combo.STRAW_MAN));
        assertSame(book, book.tried(Combo.STRAW_MAN));
        assertTrue(book.drawn(Talisman.FLAME, 5).knows(Combo.STRAW_MAN));
        assertEquals(3, book.tried(Combo.IMPLOSION).quality(Talisman.FLAME));
        var json = TalismanBook.CODEC.encodeStart(JsonOps.INSTANCE, book).getOrThrow();
        assertEquals(book, TalismanBook.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    @Test void olderRecordsAreStillRead() {
        assertEquals(new TalismanBook(Map.of(Talisman.FLAME, 5, Talisman.CHARM, 2)), TalismanBook.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"flame\": 5, \"charm\": 2}")).getOrThrow());
        assertEquals(TalismanBook.EMPTY, TalismanBook.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
    }
}
