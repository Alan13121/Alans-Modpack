package dev.alan.cultivation.demon;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.alan.cultivation.Cultivation;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.Realm;
import dev.alan.cultivation.alchemy.AlchemyRecord;
import dev.alan.cultivation.body.Tempering;
import dev.alan.cultivation.soul.SoulStore;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.SpellBook;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DemonTest {
    private static final Path A = path("a", Realm.COMMON, 3), B = path("b", Realm.COMMON, 3), C = path("c", Realm.ALCHEMIST, 5), D = path("d", Realm.COMMON, 3), E = path("e", Realm.COMMON, 3), DEMON = path("demon", Realm.DEMON, 3);

    private static final ResourceKey<net.minecraft.world.level.Level> NETHER = ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("the_nether"));

    private static Path path(String name, List<Realm> ladder, int nascent) {
        return Path.register(new Path(Identifier.fromNamespaceAndPath("test", name), ladder, true, new Path.Arts() {
            @Override public int nascentRealm() { return nascent; }
        }));
    }

    /** Pairs of a path and its realm. */
    private static Cultivation at(Object... pairs) {
        Map<Identifier, PathProgress> progress = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) progress.put(((Path) pairs[i]).id(), new PathProgress((int) pairs[i + 1], 0, 0));
        return new Cultivation(Optional.empty(), progress);
    }

    @Test void lightningStrikesTwiceAsOften() {
        assertNull(Realm.DEMON.getFirst().trial());
        assertEquals(List.of(3, 6, 18, 36), Realm.DEMON.stream().skip(1).map(r -> r.trial().strikes()).toList());
        assertEquals(Realm.COMMON.stream().map(Realm::health).toList(), Realm.DEMON.stream().map(Realm::health).toList());
    }

    @Test void theFallTurnsOldCultivationIntoFood() {
        assertEquals(0, DemonState.nourishment(Cultivation.MORTAL));
        assertEquals(500 + 1500 + 7, DemonState.nourishment(new Cultivation(Optional.empty(), Map.of(A.id(), new PathProgress(2, 7, 99)))));
        assertEquals(500 + 1500, DemonState.nourishment(at(A, 1, B, 1, D, 1)) + 500);
        // Alchemists count kinds of pills, so a share of the ladder is taken: 3 of 9 grades of 41000.
        assertEquals(13667, DemonState.nourishment(at(C, 3)));
    }

    @Test void theHeavenlyDemonFollowsTheAvatarsPaths() {
        assertEquals(0, DemonState.nascent(at(A, 2, C, 4, DEMON, 4), DEMON));
        assertEquals(2, DemonState.nascent(at(A, 3, C, 5), DEMON));
        assertEquals(0, DemonState.heavenly(at(A, 3, C, 5), DEMON));
        assertEquals(30, DemonState.heavenly(at(A, 3, B, 3, C, 5), DEMON));
        assertEquals(60, DemonState.heavenly(at(A, 3, B, 3, C, 5, D, 3), DEMON));
        assertEquals(60, DemonState.heavenly(at(A, 3, B, 4, C, 5, D, 3), DEMON), "a deity no longer stands in for the fifth path");
        assertEquals(100, DemonState.heavenly(at(A, 3, B, 3, C, 5, D, 3, E, 3), DEMON), "all five complete it");
        assertEquals(30, DemonState.heavenly(at(A, 4, B, 4, C, 5), DEMON));
    }

    @Test void killsSoulsAndSacrifices() {
        assertEquals(20, DemonState.worth(0, 20, false, true, false, false), "killed from afar");
        assertEquals(20, DemonState.worth(0, 20, false, false, true, false), "died nearby");
        assertEquals(40, DemonState.worth(2, 20, false, true, true, false));
        assertEquals(80, DemonState.worth(2, 20, false, true, true, true));
        assertEquals(20, DemonState.worth(2, 20, false, false, true, true), "somebody else's sacrifice is only a soul");
        assertEquals(0, DemonState.worth(DemonState.INFANT, 20, false, true, true, true));
        assertEquals(400, DemonState.worth(DemonState.INFANT, 200, true, true, true, false));
        assertEquals(0, DemonState.worth(DemonState.HEAVENLY, 1000, true, true, true, true));
    }

    @Test void movesAreLearnedByRealmAndIntent() {
        assertFalse(DemonMove.FIREBALL.learned(new PathProgress(1, 0, 5000)));
        assertTrue(DemonMove.FIREBALL.learned(new PathProgress(2, 0, 0)));
        assertFalse(DemonMove.SWORD_FLIGHT.learned(new PathProgress(4, 0, 0)));
        assertTrue(DemonMove.SWORD_FLIGHT.learned(new PathProgress(0, 0, 5000)));
    }

    @Test void stateSurvivesSavingAndSwaps() {
        var body = new Body(at(A, 2), SpellBook.EMPTY, SoulStore.EMPTY, AlchemyRecord.EMPTY, new Tempering(Map.of(Element.FIRE, 40), 3, true), NETHER, new Vec3(1.5, 64, -3), 90, 12, 3);
        var state = new DemonState(false, 321, Optional.of(DemonMove.WAVE), Optional.of(body));
        assertEquals(state, DemonState.CODEC.parse(JsonOps.INSTANCE, DemonState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow()).getOrThrow());
        assertEquals(DemonState.NONE, DemonState.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
        assertTrue(state.swap(body).avatar());
        assertEquals(state, state.swap(body).swap(body));
        assertEquals(0, state.digest(500).nourishment());
    }
}
