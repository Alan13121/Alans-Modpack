package dev.alan.cultivation.talisman;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TalismanDamageTest {
    @Test void qualityDecidesTheDamage() {
        float[] wanted = {12, 16, 22, 30, 40};
        for (int quality = 1; quality <= 5; quality++) {
            assertEquals(wanted[quality - 1], Talisman.FLAME.damage(quality, 0, 1), 1e-3);
            assertEquals(wanted[quality - 1], Talisman.BLADES.damage(quality, 0, 1), 1e-3);
            for (Talisman weaker : new Talisman[] {Talisman.VINE, Talisman.FROST, Talisman.MOUNTAIN}) assertEquals(wanted[quality - 1] * 0.6f, weaker.damage(quality, 0, 1), 1e-3);
        }
    }

    @Test void theRealmAddsToItBeforeAnythingElse() { assertEquals((22 + 10) * 0.6f * 1.5f, Talisman.VINE.damage(3, 10, 2), 1e-3); }

    @Test void everySheetAddsHalf() {
        for (int sheets = 1; sheets <= 64; sheets++) assertEquals(12 * (1 + 0.5f * (sheets - 1)), Talisman.FLAME.damage(1, 0, sheets), 1e-2);
        assertEquals(12, Talisman.FLAME.damage(1, 0, 0), 1e-3);
    }

    @Test void thunderIsThreeTimesAsStrong() {
        for (int quality = 1; quality <= 5; quality++) assertEquals(Talisman.FLAME.damage(quality, 7, 3) * 3, Talisman.THUNDER.damage(quality, 7, 3), 1e-2);
    }

    @Test void rangeGrowsUpToEightBlocks() {
        assertEquals(4, Talisman.FLAME.reach(1));
        assertEquals(6, Talisman.FLAME.reach(5));
        assertEquals(8, Talisman.FLAME.reach(9));
        assertEquals(8, Talisman.FLAME.reach(64));
        assertEquals(8, Talisman.BLADES.reach(64));
    }

    @Test void onlyElementsHurtAndOnlyTheOthersLast() {
        for (Talisman talisman : Talisman.values()) {
            assertEquals(talisman.element(), talisman.damage(3, 5, 2) > 0, talisman.key);
            assertEquals(!talisman.element() && talisman != Talisman.PASSAGE, talisman.seconds(3) > 0, talisman.key);
        }
        for (int quality = 1; quality <= 5; quality++) assertEquals(15, Talisman.QUELL.seconds(quality));
        assertEquals(10, Talisman.BINDING.seconds(5));
        assertEquals(60, Talisman.CHARM.seconds(5));
        assertEquals(180, Talisman.STEALTH.seconds(5));
        assertEquals(90, Talisman.GIANT.seconds(5));
    }
}
