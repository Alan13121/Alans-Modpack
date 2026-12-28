package dev.alan.cultivation.garden;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** What two plants bring forth together. Every pair of the five that grow wild has one result, always the same. */
public record Crossing(Plant one, Plant other, Plant result) {
    public static final List<Crossing> ALL = List.of(
        new Crossing(Plant.TEA_TREE, Plant.GINSENG_TREE, Plant.JIANMU),
        new Crossing(Plant.MOON_LOTUS, Plant.EMBER_MAPLE, Plant.GOURD_VINE),
        new Crossing(Plant.SWORD_BAMBOO, Plant.TEA_TREE, Plant.LISTENING_BAMBOO),
        new Crossing(Plant.MOON_LOTUS, Plant.GINSENG_TREE, Plant.SOUL_LOTUS),
        new Crossing(Plant.TEA_TREE, Plant.MOON_LOTUS, Plant.FALLING_PEAR),
        new Crossing(Plant.TEA_TREE, Plant.EMBER_MAPLE, Plant.DUSK_OSMANTHUS),
        new Crossing(Plant.SWORD_BAMBOO, Plant.MOON_LOTUS, Plant.JADE_FLUTE_BAMBOO),
        new Crossing(Plant.SWORD_BAMBOO, Plant.EMBER_MAPLE, Plant.FIRECRACKER_BAMBOO),
        new Crossing(Plant.SWORD_BAMBOO, Plant.GINSENG_TREE, Plant.RAINBOW_BAMBOO),
        new Crossing(Plant.EMBER_MAPLE, Plant.GINSENG_TREE, Plant.FIREFLY_LOCUST));

    /** What comes of these two, whichever is named first; null when nothing does. */
    public static @Nullable Plant of(Plant one, Plant other) {
        for (Crossing crossing : ALL) if (crossing.one == one && crossing.other == other || crossing.one == other && crossing.other == one) return crossing.result;
        return null;
    }
}
