package dev.alan.mechanism.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alan.mechanism.Body;
import dev.alan.mechanism.Bolt;
import dev.alan.mechanism.Craft;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Puppet;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

final class PuppetRenderer extends MobRenderer<Puppet, PuppetModel.State, PuppetModel> {
    private static final ModelLayerLocation LAYER = new ModelLayerLocation(MechanismsMod.id("puppet"), "main");
    private static final Map<Body, Identifier> SKINS = Arrays.stream(Body.values()).collect(Collectors.toMap(Function.identity(), body -> MechanismsMod.id("textures/entity/puppet/" + body.id() + ".png")));
    private static final ModelLayerLocation GEAR_LAYER = new ModelLayerLocation(MechanismsMod.id("puppet"), "gear");
    private static final Identifier GEAR = MechanismsMod.id("textures/entity/puppet/gear.png");
    private static final RenderType GLOW = RenderTypes.eyes(MechanismsMod.id("textures/entity/puppet/glow.png"));

    private static final Identifier BOLT = MechanismsMod.id("textures/entity/puppet/bolt.png");

    static void register() {
        EntityRenderers.register(MechanismsMod.BOLT, context -> new ArrowRenderer<Bolt, ArrowRenderState>(context) {
            @Override protected Identifier getTextureLocation(ArrowRenderState state) { return BOLT; }
            @Override public ArrowRenderState createRenderState() { return new ArrowRenderState(); }
        });
        ModelLayerRegistry.registerModelLayer(LAYER, PuppetModel::create);
        ModelLayerRegistry.registerModelLayer(GEAR_LAYER, PuppetModel::createGear);
        EntityRenderers.register(MechanismsMod.PUPPET, PuppetRenderer::new);
    }

    private PuppetRenderer(EntityRendererProvider.Context context) {
        super(context, new PuppetModel(context.bakeLayer(LAYER)), 0.3f);
        var gear = new PuppetModel(context.bakeLayer(GEAR_LAYER));
        addLayer(new RenderLayer<>(this) {
            @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light, PuppetModel.State state, float yRot, float xRot) {
                if (!state.isInvisible && (state.craft == Craft.BUILD || state.craft == Craft.GUARD)) collector.order(0).submitModel(gear, state, pose, gear.renderType(GEAR), light, OverlayTexture.NO_OVERLAY, -1, null, state.outlineColor);
            }
        });
        addLayer(new RenderLayer<>(this) {
            @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light, PuppetModel.State state, float yRot, float xRot) {
                if (state.isInvisible) return;
                float bright = 0.82f + 0.18f * Mth.sin(state.ageInTicks * 0.09f);
                collector.order(1).submitModel(getParentModel(), state, pose, GLOW, light, OverlayTexture.NO_OVERLAY, ARGB.color((int) (bright * 255), state.jade), null, state.outlineColor);
            }
        });
    }

    @Override public Identifier getTextureLocation(PuppetModel.State state) { return SKINS.get(state.body); }
    @Override public PuppetModel.State createRenderState() { return new PuppetModel.State(); }

    @Override public void extractRenderState(Puppet puppet, PuppetModel.State state, float partial) {
        super.extractRenderState(puppet, state, partial);
        var look = puppet.look();
        // With a better jade every movement is as much shorter.
        state.swing = puppet.sinceSwing(partial) * (look.craft() == Craft.GUARD ? 1 : look.jade().speed());
        state.jade = look.jade().colour;
        state.craft = look.craft();
        state.body = look.body();
        state.stuck = puppet.stuck();
        var camera = entityRenderDispatcher.camera;
        state.towards = camera == null ? 0 : (float) Math.toRadians(camera.yRot() + 180 - state.bodyRot);
    }
}
