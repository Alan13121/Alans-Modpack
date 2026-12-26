package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.treasure.Inlay;
import dev.alan.cultivation.treasure.TreasureContent;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Draws an entity as one of our item models, standing on its feet and turned the way it goes. */
final class ModelRenderer<T extends Entity> extends EntityRenderer<T, ModelRenderer.State> {
    static final class State extends EntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        float yaw, size;
    }

    private final ItemModelResolver items;
    private final String model;
    /** Made when it is first needed: renderers exist before items know their components. */
    private @Nullable ItemStack look;
    private final ToDoubleFunction<T> size;
    /** The element of the core set into it, or null. */
    private final Function<T, @Nullable Element> core;

    ModelRenderer(EntityRendererProvider.Context context, String model, ToDoubleFunction<T> size) { this(context, model, size, entity -> null); }

    /** @param size how many blocks one block of the model is wide */
    ModelRenderer(EntityRendererProvider.Context context, String model, ToDoubleFunction<T> size, Function<T, @Nullable Element> core) {
        super(context);
        items = context.getItemModelResolver();
        this.model = model;
        this.size = size;
        this.core = core;
    }

    @Override public State createRenderState() { return new State(); }
    /** The picture may be much larger than the entity. */
    @Override protected boolean affectedByCulling(T entity) { return false; }

    @Override public void extractRenderState(T entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        if (look == null) {
            look = new ItemStack(Items.STICK);
            look.set(DataComponents.ITEM_MODEL, CultivationMod.id(model));
        }
        Element element = core.apply(entity);
        // The grade does not show.
        look.set(TreasureContent.INLAY, element == null ? null : new Inlay(element, 1));
        items.updateForNonLiving(state.item, look, ItemDisplayContext.NONE, entity);
        state.yaw = entity.getYRot(partialTicks);
        state.size = (float) size.applyAsDouble(entity);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.item.isEmpty()) {
            pose.pushPose();
            pose.rotateDegrees(Axis.YP, -state.yaw);
            pose.scale(state.size, state.size, state.size);
            // Item models are centred; this one stands on the ground.
            pose.translate(0, 0.5f, 0);
            state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            pose.popPose();
        }
        super.submit(state, pose, collector, camera);
    }
}
