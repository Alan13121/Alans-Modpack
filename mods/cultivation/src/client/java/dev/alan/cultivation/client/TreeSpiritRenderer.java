package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.resources.Identifier;

/** The golem's body in bark and leaves. */
final class TreeSpiritRenderer extends IronGolemRenderer {
    private static final Identifier TEXTURE = CultivationMod.id("textures/entity/tree_spirit.png");

    TreeSpiritRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public Identifier getTextureLocation(IronGolemRenderState state) { return TEXTURE; }
}
