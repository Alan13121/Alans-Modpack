package dev.alan.cultivation.tribulation;

import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.Grade;
import dev.alan.cultivation.alchemy.PillEffects;
import net.minecraft.network.chat.Component;

/** A tribulation pill swallowed beforehand weakens every strike of the next tribulation, and is used up by it. */
public final class PillShelter implements TribulationDefense {
    @Override public void onStart(Tribulation tribulation) {
        var player = tribulation.player();
        int grade = AlchemyContent.record(player).warded();
        if (grade == 0) return;
        tribulation.damageFactor *= 1 - PillEffects.calming(grade);
        AlchemyContent.update(player, r -> r.ward(0));
        player.sendSystemMessage(Component.translatable("cultivation.message.pill_shelter", Grade.name(grade), Math.round(PillEffects.calming(grade) * 100)));
    }
}
