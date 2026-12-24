package dev.alan.cultivation;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * One realm of a path.
 * @param key    translation suffix ({@code cultivation.realm.<key>})
 * @param need   cultivation from the start of the realm to its peak; it stops growing there
 * @param health extra max health, in half hearts
 * @param attack extra attack damage
 * @param trial  the tribulation that leads INTO this realm; null for the first
 * @param kinds  whether cultivation counts kinds of pills instead of practice; such realms are named by the grade of alchemist
 */
public record Realm(String key, int need, double health, double attack, @Nullable Trial trial, boolean kinds) {
    public Realm(String key, int need, double health, double attack, @Nullable Trial trial) { this(key, need, health, attack, trial, false); }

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

    /** The nine grades of alchemist. There are more tribulations than on other paths, but gentler ones. */
    public static final List<Realm> ALCHEMIST = alchemist();

    private static List<Realm> alchemist() {
        double[] health = {2, 6, 10, 15, 20, 30, 40, 60, 80}, attack = {1, 2, 3, 4, 6, 9, 12, 18, 24};
        float[] damage = {0, 4, 5, 6, 7, 8, 9, 11, 13};
        var realms = new ArrayList<Realm>();
        for (int i = 0; i < 9; i++) realms.add(new Realm("alchemist_" + (i + 1), 5, health[i], attack[i], i == 0 ? null : new Trial(i + 1, damage[i], 30 - i, 14 - i / 2), true));
        return List.copyOf(realms);
    }

    /** Demonic cultivators: a seed that ripens in three turns, then an infant and the heavenly demon, whose lightning strikes twice as often. The last realm counts in percent. */
    public static final List<Realm> DEMON = List.of(
        new Realm("demon_seed_1", 500, 2, 1, null),
        new Realm("demon_seed_2", 1500, 10, 3, new Trial(3, 8, 30, 14)),
        new Realm("demon_seed_3", 4000, 20, 6, new Trial(6, 10, 26, 12)),
        new Realm("demon_infant", 10000, 40, 12, new Trial(18, 14, 22, 10)),
        new Realm("heavenly_demon", 100, 80, 24, new Trial(36, 20, 18, 8)));

    public Stage stage(int cultivation) { return kinds ? Stage.ofKinds(cultivation) : Stage.of(cultivation, need); }

    public String translationKey() { return "cultivation.realm." + key; }
}
