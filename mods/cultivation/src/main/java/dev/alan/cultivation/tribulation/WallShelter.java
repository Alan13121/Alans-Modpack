package dev.alan.cultivation.tribulation;

import dev.alan.cultivation.spell.ConjuredStone;
import net.minecraft.network.chat.Component;

/** A stone wall raised by a spell next to the player takes one strike and shatters. Anyone may shelter behind one. */
public final class WallShelter implements TribulationDefense {
    private static final int RANGE = 4;

    @Override public float modifyDamage(Tribulation tribulation, float damage) {
        var player = tribulation.player();
        if (damage <= 0 || !ConjuredStone.shatter(player.level(), player.blockPosition(), RANGE)) return damage;
        player.sendOverlayMessage(Component.translatable("cultivation.message.wall_shelter"));
        return 0;
    }
}
