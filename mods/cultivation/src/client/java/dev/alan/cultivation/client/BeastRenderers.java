package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.beast.BeastBody;
import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.pet.PetContent;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.animal.fox.AdultFoxModel;
import net.minecraft.client.model.animal.polarbear.PolarBearModel;
import net.minecraft.client.model.animal.turtle.AdultTurtleModel;
import net.minecraft.client.model.animal.wolf.AdultWolfModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.spider.SpiderModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.FoxRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.PolarBearRenderState;
import net.minecraft.client.renderer.entity.state.TurtleRenderState;
import net.minecraft.client.renderer.entity.state.WolfRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Mob;

/** Wild beasts and spirit pets look the same. They use the vanilla models with textures of their own (scripts/gen_cultivation_beasts.py) and veins that glow brighter with every grade; a pet that has become a king has golden ones as well. */
final class BeastRenderers {
    private static final RenderStateDataKey<Integer> GRADE = RenderStateDataKey.create(() -> "cultivation beast grade");
    private static final RenderStateDataKey<Boolean> REGAL = RenderStateDataKey.create(() -> "cultivation beast regal");
    private static final RenderStateDataKey<Float> POSE = RenderStateDataKey.create(() -> "cultivation beast pose");
    private BeastRenderers() {}

    static void register() {
        for (BeastKind kind : BeastKind.values()) {
            EntityRenderers.register(BeastContent.TYPES.get(kind), context -> create(context, kind));
            EntityRenderers.register(PetContent.TYPES.get(kind), context -> create(context, kind));
        }
    }

    private static <T extends Mob & BeastBody> EntityRenderer<T, ?> create(EntityRendererProvider.Context context, BeastKind kind) {
        return switch (kind) {
            case GOLDREND_WOLF -> new BeastRenderer<T, WolfRenderState, AdultWolfModel>(context, kind, new AdultWolfModel(context.bakeLayer(ModelLayers.WOLF)), WolfRenderState::new, 0.5f) {
                @Override public void extractRenderState(T beast, WolfRenderState state, float partial) {
                    super.extractRenderState(beast, state, partial);
                    state.isAngry = beast.isAggressive() || beast.readying();
                    state.tailAngle = state.isAngry ? 1.54f : (float) Math.PI / 5;
                }
            };
            case VINE_SPIDER -> new BeastRenderer<T, LivingEntityRenderState, SpiderModel>(context, kind, new SpiderModel(context.bakeLayer(ModelLayers.SPIDER)), LivingEntityRenderState::new, 0.8f) {
                @Override protected float getFlipDegrees() { return 180; }
            };
            case DARKWATER_TURTLE -> new BeastRenderer<T, TurtleRenderState, ShellModel>(context, kind, new ShellModel(context.bakeLayer(ModelLayers.TURTLE)), TurtleRenderState::new, 0.7f) {
                @Override public void extractRenderState(T beast, TurtleRenderState state, float partial) {
                    super.extractRenderState(beast, state, partial);
                    state.isOnLand = !beast.isInWater() && beast.onGround();
                }
            };
            case FLAME_FOX -> new BeastRenderer<T, FoxRenderState, AdultFoxModel>(context, kind, new AdultFoxModel(context.bakeLayer(ModelLayers.FOX)), FoxRenderState::new, 0.4f);
            case MOUNTAIN_BEAR -> new BeastRenderer<T, PolarBearRenderState, PolarBearModel>(context, kind, new PolarBearModel(context.bakeLayer(ModelLayers.POLAR_BEAR)), PolarBearRenderState::new, 0.9f) {
                @Override public void extractRenderState(T beast, PolarBearRenderState state, float partial) {
                    super.extractRenderState(beast, state, partial);
                    state.standScale = beast.pose(partial);
                }
            };
        };
    }

    /** A turtle that can pull its head and legs into its shell. */
    private static final class ShellModel extends AdultTurtleModel {
        ShellModel(ModelPart root) { super(root); }

        @Override public void setupAnim(TurtleRenderState state) {
            super.setupAnim(state);
            float in = state.getDataOrDefault(POSE, 0f);
            head.z += 7 * in;
            rightFrontLeg.x += 8 * in;
            leftFrontLeg.x -= 8 * in;
            rightHindLeg.z -= 9 * in;
            leftHindLeg.z -= 9 * in;
        }
    }

    private static class BeastRenderer<T extends Mob & BeastBody, S extends LivingEntityRenderState, M extends EntityModel<S>> extends MobRenderer<T, S, M> {
        private final Identifier texture;
        private final Supplier<S> states;
        private final float build;

        BeastRenderer(EntityRendererProvider.Context context, BeastKind kind, M model, Supplier<S> states, float shadow) {
            super(context, model, shadow * kind.build);
            this.texture = CultivationMod.id("textures/entity/beast/" + kind.key() + ".png");
            this.states = states;
            this.build = kind.build;
            RenderType glow = RenderTypes.eyes(CultivationMod.id("textures/entity/beast/" + kind.key() + "_glow.png")), gold = RenderTypes.eyes(CultivationMod.id("textures/entity/beast/" + kind.key() + "_king_glow.png"));
            addLayer(new RenderLayer<S, M>(this) {
                @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
                    if (state.isInvisible) return;
                    float bright = 0.25f + 0.75f * state.getDataOrDefault(GRADE, 1) / BeastGrade.MAX;
                    collector.order(1).submitModel(getParentModel(), state, pose, state.getDataOrDefault(REGAL, false) ? gold : glow, light, OverlayTexture.NO_OVERLAY, ARGB.colorFromFloat(bright, 1, 1, 1), null, state.outlineColor);
                }
            });
        }

        @Override public Identifier getTextureLocation(S state) { return texture; }
        @Override public S createRenderState() { return states.get(); }

        @Override public void extractRenderState(T beast, S state, float partial) {
            super.extractRenderState(beast, state, partial);
            state.setData(GRADE, beast.grade());
            state.setData(REGAL, beast.regal());
            state.setData(POSE, beast.pose(partial));
        }

        @Override protected void scale(S state, PoseStack pose) { pose.scale(build, build, build); }
    }
}
