package dev.alan.cultivation.tribulation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * A way to get through a tribulation, honest or not. Every registered defence is asked at four moments and may change the
 * outcome; the tribulation itself never needs to know which defences exist. Defences run in registration order, each seeing
 * the result of the one before. Server thread only.
 */
public interface TribulationDefense {
    /** Before the clouds gather: may change {@link Tribulation#strikes}, {@link Tribulation#damageFactor} or cancel it. */
    default void onStart(Tribulation tribulation) {}
    /** When a ring is about to be placed. @return where the strike should land */
    default Vec3 chooseTarget(Tribulation tribulation, Vec3 target) { return target; }
    /** When lightning hits the player. @return the damage to deal; 0 or less stops the strike */
    default float modifyDamage(Tribulation tribulation, float damage) { return damage; }
    /** At the end, whether all strikes were survived or the player died. @return whether it counts as success */
    default boolean judge(Tribulation tribulation, boolean success) { return success; }

    static void register(Identifier id, TribulationDefense defense) { Registry.DEFENSES.put(id, defense); }

    static void unregister(Identifier id) { Registry.DEFENSES.remove(id); }

    static List<TribulationDefense> all() { return List.copyOf(Registry.DEFENSES.values()); }

    final class Registry {
        private static final Map<Identifier, TribulationDefense> DEFENSES = new LinkedHashMap<>();
        private Registry() {}
    }
}
