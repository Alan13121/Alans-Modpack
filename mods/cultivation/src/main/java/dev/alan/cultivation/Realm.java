package dev.alan.cultivation;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * One realm of a path.
 * @param key    translation suffix ({@code cultivation.realm.<key>})
 * @param need   cultivation from the start of the realm to its peak; it stops growing there
 * @param health extra max health, in half hearts
 * @param attack extra attack damage
 * @param trial  the tribulation that leads INTO this realm; null for the first
 */
public record Realm(String key, int need, double health, double attack, @Nullable Trial trial) {
    /**
     * @param strikes  number of lightning strikes
     * @param damage   damage of one strike at 100%
     * @param warning  ticks the ring shows before the strike
     * @param interval ticks between a strike and the next ring
     */
    public record Trial(int strikes, float damage, int warning, int interval) {}

    /** Shared by spell, sword and soul cultivators. */
    public static final List<Realm> COMMON = List.of(
        new Realm("qi_condensation", 500, 2, 1, null),
        new Realm("foundation", 1500, 10, 3, new Trial(3, 8, 30, 14)),
        new Realm("golden_core", 4000, 20, 6, new Trial(6, 10, 26, 12)),
        new Realm("nascent_soul", 10000, 40, 12, new Trial(9, 14, 22, 10)),
        new Realm("deity", 25000, 80, 24, new Trial(18, 20, 18, 8)));

    public String translationKey() { return "cultivation.realm." + key; }
}
