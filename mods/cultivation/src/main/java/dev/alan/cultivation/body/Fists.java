package dev.alan.cultivation.body;

import java.util.Collection;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;

/** What a bare hand is worth. */
public final class Fists {
    /** Added to every punch, by realm. */
    private static final double[] IRON = {4, 6, 8, 12, 18};
    private Fists() {}

    public static double iron(int realm) { return IRON[Math.clamp(realm, 0, IRON.length - 1)]; }

    /** An attribute's value with something added to its base sum, worked out the way the game does. */
    static double with(double base, Collection<AttributeModifier> modifiers, double extra) {
        double sum = base + extra;
        for (var m : modifiers) if (m.operation() == Operation.ADD_VALUE) sum += m.amount();
        double value = sum;
        for (var m : modifiers) if (m.operation() == Operation.ADD_MULTIPLIED_BASE) value += sum * m.amount();
        for (var m : modifiers) if (m.operation() == Operation.ADD_MULTIPLIED_TOTAL) value *= 1 + m.amount();
        return Math.max(0, value);
    }
}
