package dev.alan.cultivation.mixin;

import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The setters that make a mannequin look like a given player. */
@Mixin(Mannequin.class)
public interface MannequinAccessor {
    @Invoker("setProfile") void cultivation$setProfile(ResolvableProfile profile);
    @Invoker("setImmovable") void cultivation$setImmovable(boolean immovable);
    @Invoker("setHideDescription") void cultivation$setHideDescription(boolean hide);
}
