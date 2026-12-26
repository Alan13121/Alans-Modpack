package dev.alan.cultivation.array;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * What a treasure does in the eye of an array. Register one per item; only registered items fit into the slot. The array itself
 * never needs to know which treasures exist. Stars and energy are none of an eye's business. Server thread only.
 */
public interface ArrayEye {
    /** Every tick while the array runs. */
    default void tick(ArrayBlockEntity array, ItemStack eye) {}
    /** Before a killing array strikes. @return the damage to deal */
    default float modifyDamage(ArrayBlockEntity array, ItemStack eye, LivingEntity victim, float damage) { return damage; }
    /** Around each strike of a killing array. @param blow deals the damage and tells whether it counted @return the same */
    default boolean strike(ArrayBlockEntity array, ItemStack eye, LivingEntity victim, BooleanSupplier blow) { return blow.getAsBoolean(); }
    /** After a killing array struck, or when another array first takes hold of an enemy this second. */
    default void affect(ArrayBlockEntity array, ItemStack eye, LivingEntity victim) {}

    static void register(Item item, ArrayEye eye) { Registry.EYES.put(item, eye); }

    static void unregister(Item item) { Registry.EYES.remove(item); }

    static @Nullable ArrayEye of(ItemStack stack) { return stack.isEmpty() ? null : Registry.EYES.get(stack.getItem()); }

    final class Registry {
        private static final Map<Item, ArrayEye> EYES = new LinkedHashMap<>();
        private Registry() {}
    }
}
