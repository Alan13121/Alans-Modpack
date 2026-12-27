package dev.alan.cultivation.pet;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.BeastKind;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PetTest {
    private static final UUID A = new UUID(1, 1), B = new UUID(2, 2), C = new UUID(3, 3);

    private static Pet pet(UUID id, int grade, float health) { return Pet.tamed(id, BeastKind.VINE_SPIDER, grade, health); }

    @Test void tenLevelsMakeAGrade() {
        assertEquals(List.of(1, 1, 2, 2, 3, 5, 5), List.of(1, 10, 11, 20, 21, 41, 50).stream().map(PetLevel::grade).toList());
        assertEquals(1, PetLevel.grade(-3));
        assertEquals(5, PetLevel.grade(999));
        for (int grade = 1; grade <= BeastGrade.MAX; grade++) {
            assertEquals(grade, PetLevel.grade(PetLevel.first(grade)));
            if (grade > 1) assertEquals(grade - 1, PetLevel.grade(PetLevel.first(grade) - 1));
        }
    }

    @Test void speedsAreAsDecided() {
        assertEquals(14, PetLevel.speed(BeastKind.GOLDREND_WOLF, 1, false));
        assertEquals(12, PetLevel.speed(BeastKind.FLAME_FOX, 1, false));
        assertEquals(10, PetLevel.speed(BeastKind.VINE_SPIDER, 1, false));
        assertEquals(9, PetLevel.speed(BeastKind.MOUNTAIN_BEAR, 1, false));
        assertEquals(6, PetLevel.speed(BeastKind.DARKWATER_TURTLE, 1, false));
        assertEquals(16, PetLevel.speed(BeastKind.DARKWATER_TURTLE, 1, true));
        double[] factors = {1, 1.1, 1.2, 1.3, 1.5};
        for (int grade = 1; grade <= 5; grade++) assertEquals(14 * factors[grade - 1], PetLevel.speed(BeastKind.GOLDREND_WOLF, grade, false), 1.0e-9);
    }

    @Test void aLeapReachesItsHeight() {
        for (double height : new double[] {1.4, 4.1}) {
            double top = 0;
            for (double speed = PetLevel.leap(height); speed > 0; speed = (speed - 0.08) * 0.98) top += speed;
            assertEquals(height, top, 1.0e-3);
        }
    }

    @Test void aTamedBeastKeepsGradeAndHealth() {
        var pet = pet(A, 3, 20);
        assertEquals(21, pet.level());
        assertEquals(0, pet.experience());
        assertEquals(20, pet.health());
        assertEquals(BeastGrade.health(3), pet.maxHealth());
        assertEquals(BeastGrade.attack(3), pet.attack());
        assertEquals(BeastGrade.health(3), pet(A, 3, 9999).health());
        assertEquals(1, pet(A, 3, 0).health());
    }

    @Test void smallSizeIsLeftBehindInTheSaddle() {
        var pet = pet(A, 5, 20).withCompact(true);
        assertEquals(BeastGrade.scale(1), pet.size(false));
        assertEquals(BeastGrade.scale(5), pet.size(true));
        assertEquals(BeastGrade.scale(5), pet.withCompact(false).size(false));
    }

    @Test void recoveryTakesTenSeconds() {
        var pet = pet(A, 2, 5).fall();
        assertTrue(pet.fallen());
        assertEquals(0, pet.health());
        for (int second = 0; second < 9; second++) pet = pet.rest();
        assertTrue(pet.fallen());
        pet = pet.rest();
        assertFalse(pet.fallen());
        assertEquals(pet.maxHealth(), pet.health());
        assertSame(pet, pet.rest());
    }

    @Test void restingHealsATwentiethEachSecond() {
        assertEquals(20 + 70 * 0.05f, pet(A, 2, 20).rest().health(), 1.0e-4);
        assertEquals(70, pet(A, 2, 69).rest().health());
    }

    @Test void namesAreCleanedAndCut() {
        assertEquals(Optional.of("Shadow"), pet(A, 1, 5).rename("  Shadow\n ").name());
        assertEquals(Optional.empty(), pet(A, 1, 5).rename("Shadow").rename("   ").name());
        assertEquals(Pet.NAME_LENGTH, pet(A, 1, 5).rename("x".repeat(80)).name().orElseThrow().length());
        assertEquals(Optional.of("a§b".replace("§", "")), pet(A, 1, 5).rename("a§b").name());
    }

    @Test void theListKeepsOneChosen() {
        var list = PetRoster.EMPTY.add(pet(A, 1, 5)).add(pet(B, 2, 5)).add(pet(C, 3, 5));
        assertEquals(Optional.of(A), list.chosen());
        assertEquals(Optional.of(B), list.choose(B).chosen());
        assertSame(list, list.choose(new UUID(9, 9)));
        assertEquals(Optional.of(A), list.choose(B).remove(B).chosen());
        assertEquals(Optional.of(B), list.choose(B).remove(A).chosen());
        assertEquals(Optional.empty(), list.remove(A).remove(B).remove(C).chosen());
        assertSame(list, list.update(B, p -> p));
        assertEquals(4, list.update(B, p -> p.withHealth(4)).get(B).orElseThrow().health());
    }

    @Test void savesComeBackTheSame() {
        var full = new Pet(A, BeastKind.FLAME_FOX, Optional.of("小狐"), 37, 123, 88.5f, true, true, 0, Optional.of(BeastKind.GOLDREND_WOLF));
        var list = PetRoster.EMPTY.add(full).add(pet(B, 2, 5).fall()).choose(B);
        assertEquals(list, PetRoster.CODEC.parse(JsonOps.INSTANCE, PetRoster.CODEC.encodeStart(JsonOps.INSTANCE, list).getOrThrow()).getOrThrow());
        // Room for the second stage: levels between the grades and experience are kept already.
        assertEquals(37, list.pets().getFirst().level());
        assertEquals(123, list.pets().getFirst().experience());
    }

    @Test void badNumbersInASaveAreCorrected() {
        var pet = new Pet(A, BeastKind.FLAME_FOX, Optional.empty(), 700, -5, Float.NaN, false, false, 99, Optional.of(BeastKind.FLAME_FOX));
        assertEquals(PetLevel.MAX, pet.level());
        assertEquals(0, pet.experience());
        assertEquals(Pet.RECOVERY, pet.recover());
        assertTrue(pet.health() >= 0);
        assertEquals(Optional.empty(), pet.borrowed());
    }

    @Test void healthAndAttackGrowEvenly() {
        int[] health = {30, 70, 150, 300, 500}, attack = {4, 8, 13, 20, 30};
        for (int grade = 1; grade <= 5; grade++) {
            assertEquals(health[grade - 1], PetLevel.health(PetLevel.first(grade)));
            assertEquals(attack[grade - 1], PetLevel.attack(PetLevel.first(grade)));
        }
        assertEquals(1000, PetLevel.health(50));
        assertEquals(45, PetLevel.attack(50));
        assertEquals(34, PetLevel.health(2));
        assertEquals(4.4, PetLevel.attack(2), 1.0e-9);
        assertEquals(66, PetLevel.health(10));
        assertEquals(500 + Math.round(500 / 9.0), PetLevel.health(42));
        for (int level = 2; level <= 50; level++) {
            assertTrue(PetLevel.health(level) > PetLevel.health(level - 1));
            assertTrue(PetLevel.attack(level) > PetLevel.attack(level - 1));
        }
    }

    @Test void theWayToTheTopIsAsLongAsDecided() {
        int sum = 0;
        for (int level = 1; level < 50; level++) sum += PetLevel.need(level);
        assertEquals(38500, sum);
        assertEquals(List.of(50, 50, 150, 400, 1000, 2500, 0), List.of(1, 10, 11, 21, 31, 49, 50).stream().map(PetLevel::need).toList());
        assertEquals(400, PetLevel.core(3, false));
        assertEquals(800, PetLevel.core(3, true));
        assertEquals(10, PetLevel.prey(20));
        assertEquals(1, PetLevel.prey(1));
    }

    @Test void experienceAddsLevelsAndTheirHealth() {
        var pet = pet(A, 1, 10);
        assertEquals(49, pet.gain(49).experience());
        assertEquals(1, pet.gain(49).level());
        assertEquals(10, pet.gain(49).health());
        var later = pet.gain(120);
        assertEquals(3, later.level());
        assertEquals(20, later.experience());
        assertEquals(18, later.health());
        assertEquals(later, pet.gain(60).gain(60));
        var evolved = pet.gain(500);
        assertEquals(11, evolved.level());
        assertEquals(0, evolved.experience());
        assertEquals(70, evolved.health());
        assertSame(pet, pet.gain(0));
        var fallen = pet.fall();
        assertSame(fallen, fallen.gain(500));
    }

    @Test void theLastLevelLosesWhatIsTooMuch() {
        var king = pet(A, 1, 10).gain(38499);
        assertEquals(49, king.level());
        assertEquals(2499, king.experience());
        king = king.gain(1000);
        assertEquals(50, king.level());
        assertEquals(0, king.experience());
        assertEquals(1000, king.health());
        assertTrue(king.king());
        assertSame(king, king.gain(5000));
        assertEquals(2.5, king.size(false));
        assertEquals(1, king.withCompact(true).size(false));
        assertTrue(Pet.evolves(49, 50));
        assertTrue(Pet.evolves(10, 11));
        assertFalse(Pet.evolves(42, 49));
    }

    @Test void skillsComeWithTheGrades() {
        assertEquals(List.of(1, 1, 11, 21, 31, 41, 50), java.util.Arrays.stream(PetSkill.values()).map(s -> s.level).toList());
        for (int grade = 1; grade <= 5; grade++) {
            int level = PetLevel.first(grade);
            assertEquals(grade + 1, java.util.Arrays.stream(PetSkill.values()).filter(s -> s.known(level)).count());
        }
    }

    @Test void theBorrowedMoveIsNeverItsOwn() {
        var pet = Pet.of(A, BeastKind.VINE_SPIDER, 50, 10);
        assertEquals(BeastKind.DARKWATER_TURTLE, pet.borrowing());
        var seen = new java.util.ArrayList<BeastKind>();
        for (int i = 0; i < 4; i++) {
            pet = pet.borrowNext();
            seen.add(pet.borrowing());
        }
        assertEquals(List.of(BeastKind.FLAME_FOX, BeastKind.MOUNTAIN_BEAR, BeastKind.GOLDREND_WOLF, BeastKind.DARKWATER_TURTLE), seen);
    }

    @Test void theKindsEverTamedStay() {
        var list = PetRoster.EMPTY.add(pet(A, 1, 5)).remember(BeastKind.VINE_SPIDER);
        assertSame(list, list.remember(BeastKind.VINE_SPIDER));
        assertEquals(List.of(BeastKind.VINE_SPIDER, BeastKind.FLAME_FOX), list.remember(BeastKind.FLAME_FOX).remove(A).tamed());
    }

    @Test void everyKindHasItsTexts() throws IOException {
        for (String language : new String[] {"en_us", "zh_tw"}) try (var in = new InputStreamReader(getClass().getResourceAsStream("/assets/cultivation/lang/" + language + ".json"), StandardCharsets.UTF_8)) {
            var keys = JsonParser.parseReader(in).getAsJsonObject().keySet();
            for (var kind : BeastKind.values()) for (String key : new String[] {"cultivation.pet.move.", "cultivation.pet.ride.", "entity.cultivation.pet_"}) assertTrue(keys.contains(key + kind.key()), language + " " + key + kind.key());
            for (var skill : PetSkill.values()) for (var kind : BeastKind.values()) assertTrue(keys.contains(skill.textKey(kind)) && keys.contains("cultivation.pet.skill." + skill.name().toLowerCase(java.util.Locale.ROOT)), language + " " + skill);
            assertTrue(keys.containsAll(List.of("key.cultivation.pet", "item.cultivation.spirit_pet_ring", "cultivation.message.pet_given", "cultivation.lookup.taming")));
        }
    }
}
