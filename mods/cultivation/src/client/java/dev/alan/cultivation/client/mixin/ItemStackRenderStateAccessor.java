package dev.alan.cultivation.client.mixin;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets the core of a flying sword colour its blade. */
@Mixin(ItemStackRenderState.class)
public interface ItemStackRenderStateAccessor {
    @Accessor("layers") ItemStackRenderState.LayerRenderState[] cultivation$layers();
    @Accessor("activeLayerCount") int cultivation$count();
}
