package dev.alan.cultivation.spell;

import dev.alan.cultivation.CultivationMod;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Creatures that vines, ice or mud hold in place. The modifiers are transient, so nothing stays stuck after a restart. */
public final class Binding {
    private static final Identifier ID = CultivationMod.id("bound");
    private static final Map<LivingEntity, Long> HELD = new HashMap<>();
    private Binding() {}

    public static void hold(LivingEntity target, int ticks) {
        long until = target.level().getGameTime() + ticks;
        HELD.merge(target, until, Math::max);
        var stop = new AttributeModifier(ID, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        for (var attribute : java.util.List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED, Attributes.JUMP_STRENGTH)) {
            var instance = target.getAttribute(attribute);
            if (instance != null) instance.addOrUpdateTransientModifier(stop);
        }
    }

    static boolean held(LivingEntity target) { return HELD.containsKey(target); }

    static void tick() {
        HELD.entrySet().removeIf(entry -> {
            var target = entry.getKey();
            if (target.isRemoved() || target.isDeadOrDying()) return true;
            if (target.level().getGameTime() < entry.getValue()) {
                // Flyers and swimmers do not all care about the speed attribute; they still fall.
                var motion = target.getDeltaMovement();
                target.setDeltaMovement(0, Math.min(motion.y, 0), 0);
                return false;
            }
            for (var attribute : java.util.List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED, Attributes.JUMP_STRENGTH)) {
                var instance = target.getAttribute(attribute);
                if (instance != null) instance.removeModifier(ID);
            }
            return true;
        });
    }

    static void clear() { HELD.clear(); }
}
