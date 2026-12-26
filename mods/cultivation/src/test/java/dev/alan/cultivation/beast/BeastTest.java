package dev.alan.cultivation.beast;

import static org.junit.jupiter.api.Assertions.*;

import dev.alan.cultivation.Realm;
import dev.alan.cultivation.body.Tempering;
import dev.alan.cultivation.spell.Element;
import java.util.EnumSet;
import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class BeastTest {
    private static List<Integer> grades(IntUnaryOperator value) { return IntStream.rangeClosed(1, BeastGrade.MAX).map(value).boxed().toList(); }

    @Test void gradesAreAsDecided() {
        assertEquals(List.of(30, 70, 150, 300, 500), grades(BeastGrade::health));
        assertEquals(List.of(4, 8, 13, 20, 30), grades(BeastGrade::attack));
        // Souls go by the type: this is what a main soul of a beast has, and enough to condense one from a single soul.
        assertEquals(150, BeastGrade.health(BeastGrade.USUAL));
        for (int grade = 2; grade <= BeastGrade.MAX; grade++) assertTrue(BeastGrade.scale(grade) > BeastGrade.scale(grade - 1));
        assertEquals(1, BeastGrade.clamp(0));
        assertEquals(5, BeastGrade.clamp(9));
    }

    @Test void oneBeastPerElement() {
        var elements = EnumSet.noneOf(Element.class);
        for (BeastKind kind : BeastKind.values()) {
            assertTrue(elements.add(kind.element));
            assertEquals(kind, BeastKind.of(kind.element));
        }
        assertEquals(EnumSet.allOf(Element.class), elements);
    }

    private static List<Integer> chances(BeastGrade.Land land) {
        int[] count = new int[BeastGrade.MAX];
        for (int roll = 0; roll < 100; roll++) count[BeastGrade.wild(land, roll, false) - 1]++;
        return IntStream.of(count).boxed().toList();
    }

    @Test void wildGradesDependOnTheLand() {
        assertEquals(List.of(70, 25, 5, 0, 0), chances(BeastGrade.Land.OVERWORLD));
        assertEquals(List.of(0, 50, 40, 10, 0), chances(BeastGrade.Land.NETHER));
        assertEquals(List.of(0, 0, 40, 45, 15), chances(BeastGrade.Land.END));
    }

    @Test void mortalsOnlyMeetTheWeakest() {
        for (var land : BeastGrade.Land.values()) for (int roll = 0; roll < 100; roll++) assertEquals(1, BeastGrade.wild(land, roll, true));
    }

    @Test void coresAreAsDecided() {
        assertEquals(List.of(50, 150, 400, 1000, 2500), grades(CoreEffects::cultivation));
        // Ten of them fill the realm of the same grade.
        for (int grade = 1; grade <= BeastGrade.MAX; grade++) assertEquals(Realm.COMMON.get(grade - 1).need(), CoreEffects.cultivation(grade) * 10);
        assertEquals(List.of(20, 40, 60, 90, 120), grades(CoreEffects::energy));
        assertEquals(Element.LEARN, CoreEffects.energy(5));
        assertEquals(List.of(50, 150, 400, 1000, 2500), grades(CoreEffects::intent));
        assertEquals(List.of(20, 50, 100, 200, 400), grades(CoreEffects::tempering));
        assertTrue(CoreEffects.tempering(5) < Tempering.FULL);
        assertEquals(List.of(1, 2, 3, 4, 5), grades(CoreEffects::souls));
        assertEquals(List.of(16, 48, 128, 320, 768), grades(CoreEffects::elements));
    }
}
