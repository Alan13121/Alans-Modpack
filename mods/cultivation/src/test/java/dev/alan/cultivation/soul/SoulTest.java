package dev.alan.cultivation.soul;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class SoulTest {
    private static final Identifier ZOMBIE = Identifier.withDefaultNamespace("zombie"), WARDEN = Identifier.withDefaultNamespace("warden");

    @Test void soulsAreKeptWhileTheirPowerIsRefined() {
        var store = SoulStore.EMPTY.gather(ZOMBIE, 1, 20).gather(ZOMBIE, 1, 20).gather(WARDEN, 1, 2500);
        assertEquals(2, store.count(ZOMBIE));
        assertEquals(3, store.total());
        assertEquals(2540, store.pending());
        var refined = store.refine(2000);
        assertEquals(540, refined.pending());
        assertEquals(0, refined.refine(9999).pending());
        assertEquals(store.souls(), refined.souls());
    }

    @Test void strengthGrowsWithoutEnd() {
        assertEquals(1, SoulStore.EMPTY.strength());
        assertEquals(1.4, SoulStore.strength(100), 1e-9);
        assertEquals(5, SoulStore.strength(10000), 1e-9);
        assertTrue(SoulStore.strength(Integer.MAX_VALUE) > SoulStore.strength(1_000_000));
        var store = SoulStore.EMPTY.gather(ZOMBIE, Integer.MAX_VALUE, Integer.MAX_VALUE).gather(ZOMBIE, 5, 5).gather(WARDEN, 5, 5);
        assertEquals(Integer.MAX_VALUE, store.count(ZOMBIE));
        assertEquals(Integer.MAX_VALUE, store.total());
        assertEquals(Integer.MAX_VALUE, store.pending());
    }

    @Test void mainSoulsTakeTenOfAKindOrOneGreatOne() {
        var store = SoulStore.EMPTY.gather(ZOMBIE, 9, 0).gather(WARDEN, 1, 0);
        assertFalse(store.canCondense(ZOMBIE, false));
        assertTrue(store.gather(ZOMBIE, 1, 0).canCondense(ZOMBIE, false));
        assertTrue(store.canCondense(WARDEN, true));
        var with = store.toggleMain(WARDEN);
        assertTrue(with.mains().contains(WARDEN));
        assertEquals(1, with.count(WARDEN));
        assertEquals(store, with.toggleMain(WARDEN));
        assertEquals(0, SoulStore.maxMains(1));
        assertEquals(9, SoulStore.maxMains(4));
        assertEquals(0, SoulStore.host(0));
    }

    @Test void worthFollowsTheCreature() {
        assertEquals(20, SoulStore.worth(20, false, false, false));
        assertEquals(5, SoulStore.worth(10, true, false, false));
        assertEquals(200, SoulStore.worth(100, false, true, false));
        assertEquals(1000, SoulStore.worth(200, false, true, true));
        assertEquals(1, SoulStore.worth(1, true, false, false));
    }

    @Test void storeSurvivesSaving() {
        var store = SoulStore.EMPTY.gather(ZOMBIE, 12, 34).toggleMain(ZOMBIE).withVessel(ZOMBIE).toggleSight();
        assertEquals(store, SoulStore.CODEC.parse(JsonOps.INSTANCE, SoulStore.CODEC.encodeStart(JsonOps.INSTANCE, store).getOrThrow()).getOrThrow());
        assertEquals(SoulStore.EMPTY, SoulStore.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
    }
}
