package dev.alan.cultivation;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.alan.cultivation.array.ArrayState;
import dev.alan.cultivation.array.ArrayType;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ArrayTest {
    private static final int FULL = ArrayState.FULL;

    private static ArrayState full(int star) { return new ArrayState(star, FULL, 0, 0); }

    /** Ticks until the state has the stars, with a gathering array and a caster at work. */
    private static int ticks(ArrayState state, int star, int gathering, int caster) {
        for (int i = 0; i < 100000; i++) {
            if (state.star() >= star) return i;
            state = state.tick(gathering, caster);
        }
        return -1;
    }

    @Test void aFullArrayLastsThreeHoursThenRests() {
        var state = full(3);
        for (int i = 0; i < 3 * 60 * 60 * 20; i++) {
            assertTrue(state.running());
            state = state.tick(0, 0);
        }
        assertFalse(state.running());
        assertTrue(state.formed());
        assertEquals(3, state.star());
        assertEquals(full(3), state.absorb(3));
    }

    @Test void fourStonesAreWorthOneOfTheNextGrade() {
        int[] worth = {50, 200, 800, 3200, 0};
        for (var stone : dev.alan.cultivation.array.SpiritStone.values()) assertEquals(worth[stone.ordinal()], stone.cultivation());
    }

    @Test void stonesFormLiftAndRefill() {
        assertEquals(full(2), ArrayState.EMPTY.absorb(2));
        assertEquals(full(4), full(2).absorb(4));
        assertTrue(full(2).wants(3));
        assertFalse(full(2).wants(2));
        // A quarter for every star less, and only once nothing of it is wasted.
        assertFalse(new ArrayState(2, FULL * 3 / 4 + 1, 0, 0).wants(1));
        assertTrue(new ArrayState(2, FULL * 3 / 4, 0, 0).wants(1));
        assertEquals(FULL / 4, new ArrayState(2, 0, 0, 0).absorb(1).qi());
        assertEquals(FULL / 16, new ArrayState(3, 0, 0, 0).absorb(1).qi());
    }

    @Test void gatheringArraysTakeTheirTime() {
        int[] minutes = {1, 3, 5, 10, 20};
        for (int star = 1; star <= 5; star++) assertEquals(minutes[star - 1] * 1200, ticks(ArrayState.EMPTY, star, star, 0), 1200 * 0.02 * minutes[star - 1] + 5);
    }

    @Test void gatheringKeepsAnArrayFullForever() {
        var state = full(5);
        for (int i = 0; i < 1000; i++) state = state.tick(5, 0);
        assertEquals(full(5), state);
        // One that is too weak does nothing at all.
        assertEquals(new ArrayState(5, FULL - 1, 0, 0), full(5).tick(4, 0));
    }

    @Test void aBetterGatheringArrayLiftsOnlyWhenItHasFilled() {
        var state = full(1).tick(3, 0);
        assertEquals(1, state.star());
        assertEquals(3, state.riseStar());
        assertTrue(ticks(full(1), 3, 3, 0) > 5 * 1100);
    }

    @Test void anUnfinishedArrayWaitsForMore() {
        var half = ArrayState.EMPTY;
        for (int i = 0; i < 100; i++) half = half.tick(0, 3);
        assertEquals(half, half.tick(0, 0));
        assertTrue(half.rise() > FULL / 3);
    }

    @Test void castersFeedInTenSeconds() {
        assertEquals(200, ticks(ArrayState.EMPTY, 3, 0, 3), 2);
        var weak = new ArrayState(4, 1000, 0, 0).tick(0, 3);
        assertEquals(999 + FULL / 200 / 4, weak.qi());
        assertEquals(4, weak.star());
    }

    @Test void theWeakerEndDecidesHowFarATeleportReaches() {
        assertTrue(ArrayType.reaches(1, 5, true, 500));
        assertFalse(ArrayType.reaches(1, 5, true, 501));
        assertFalse(ArrayType.reaches(5, 2, true, 2001));
        assertTrue(ArrayType.reaches(3, 3, true, 1e6));
        assertFalse(ArrayType.reaches(3, 5, false, 1));
        assertTrue(ArrayType.reaches(4, 4, false, 1e6));
    }

    @Test void statesSurviveSaving() {
        var state = new ArrayState(2, 1234, 4, 77);
        var json = ArrayState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
        assertEquals(state, ArrayState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
    }

    @Test void everythingHasAName() {
        var keys = JsonParser.parseReader(new InputStreamReader(ArrayTest.class.getResourceAsStream("/assets/cultivation/lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject().keySet();
        for (ArrayType type : ArrayType.values()) {
            assertTrue(keys.contains(type.translationKey()));
            if (type != ArrayType.TELEPORT) for (int star = 1; star <= 5; star++) assertTrue(keys.contains(type.translationKey() + ".effect." + star), type + " " + star);
        }
    }
}
