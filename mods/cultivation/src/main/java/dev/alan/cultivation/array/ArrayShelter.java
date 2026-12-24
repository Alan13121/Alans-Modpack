package dev.alan.cultivation.array;

import dev.alan.cultivation.tribulation.Tribulation;
import dev.alan.cultivation.tribulation.TribulationDefense;

/** A defensive array of four stars or more takes half of every strike. Any path. */
public final class ArrayShelter implements TribulationDefense {
    @Override public float modifyDamage(Tribulation tribulation, float damage) {
        var player = tribulation.player();
        return Arrays.star(player.level(), ArrayType.DEFENSE, player.position()) >= ArrayType.WEAKENS_LIGHTNING ? damage / 2 : damage;
    }
}
