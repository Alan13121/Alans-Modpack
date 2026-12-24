package dev.alan.cultivation.client.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the storage bag screen move its slots when it scrolls. */
@Mixin(Slot.class)
public interface SlotAccessor {
    @Mutable @Final @Accessor("x") void cultivation$setX(int x);
    @Mutable @Final @Accessor("y") void cultivation$setY(int y);
}
