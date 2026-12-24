package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.soul.SoulEntity;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Draws a ghost as the creature it was, see-through and tinted. A stand-in of that creature lends its model and never joins the level. */
public final class SoulRenderer extends EntityRenderer<SoulEntity, SoulRenderer.State> {
    /** Colour and opacity of a ghost; read by the mixin that draws invisible creatures. */
    public static final RenderStateDataKey<Integer> GHOST = RenderStateDataKey.create(() -> "cultivation:ghost");
    private static final Map<SoulEntity, Entity> BODIES = new WeakHashMap<>();
    /** Creatures whose renderer cannot cope with a stand-in; their ghosts are only particles. */
    private static final Set<EntityType<?>> BROKEN = new HashSet<>();
    private static int nextId = -2_000_000;

    static final class State extends EntityRenderState {
        @Nullable EntityRenderState body;
        float scale;
    }

    SoulRenderer(EntityRendererProvider.Context context) { super(context); }

    /** A creature renderers can draw although it is in no level. */
    static @Nullable Entity detached(EntityType<?> type, Level level) {
        Entity entity = type.create(level, EntitySpawnReason.LOAD);
        if (entity != null) entity.setId(nextId--);
        if (entity instanceof Bat bat) bat.setResting(false);
        return entity;
    }

    @Override public State createRenderState() { return new State(); }
    @Override protected int getBlockLightLevel(SoulEntity soul, BlockPos pos) { return 15; }

    @Override public void extractRenderState(SoulEntity soul, State state, float partialTicks) {
        super.extractRenderState(soul, state, partialTicks);
        state.body = null;
        state.scale = soul.getScale();
        EntityType<?> type = soul.kind().orElse(null);
        if (type == null || BROKEN.contains(type)) return;
        try {
            Entity body = BODIES.get(soul);
            if (body == null || body.getType() != type || body.level() != soul.level()) {
                body = detached(type, soul.level());
                if (body == null) {
                    BROKEN.add(type);
                    return;
                }
                BODIES.put(soul, body);
            }
            mirror(soul, body);
            state.body = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(body, partialTicks);
            state.body.lightCoords = state.lightCoords;
            state.body.shadowPieces.clear();
            state.body.nameTag = null;
            // Main souls and the war soul stand out among the rest.
            state.body.outlineColor = switch (soul.role()) {
                case MAIN -> 0xFFFFD35A;
                case WAR -> 0xFFB67CFF;
                default -> 0;
            };
            if (state.body instanceof LivingEntityRenderState living) {
                living.isInvisible = true;
                living.isInvisibleToPlayer = false;
                living.walkAnimationPos = soul.walkAnimation.position(partialTicks);
                living.walkAnimationSpeed = soul.walkAnimation.speed(partialTicks);
                if (living instanceof ArmedEntityRenderState armed) armed.swingAnimation = soul.getSwingAnimation(partialTicks);
                living.setData(GHOST, switch (soul.role()) {
                    case SOUL, PARADE -> 0x9C8FF0FF;
                    case MAIN -> 0xCCFFE28A;
                    case WAR -> 0xD0C49CFF;
                });
            }
        } catch (RuntimeException e) {
            CultivationMod.LOG.warn("Cannot draw the ghost of {}", EntityType.getKey(type), e);
            BROKEN.add(type);
            state.body = null;
        }
    }

    private static void mirror(SoulEntity soul, Entity body) {
        body.setPos(soul.getX(), soul.getY(), soul.getZ());
        body.xo = soul.xo; body.yo = soul.yo; body.zo = soul.zo;
        body.xOld = soul.xOld; body.yOld = soul.yOld; body.zOld = soul.zOld;
        body.setYRot(soul.getYRot()); body.yRotO = soul.yRotO;
        body.tickCount = soul.tickCount;
        if (!(body instanceof LivingEntity living)) return;
        living.yBodyRot = soul.yBodyRot; living.yBodyRotO = soul.yBodyRotO;
        living.yHeadRot = soul.yHeadRot; living.yHeadRotO = soul.yHeadRotO;
        living.hurtTime = soul.hurtTime;
        var scale = living.getAttribute(Attributes.SCALE);
        if (scale != null) scale.setBaseValue(soul.getScale());
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.body == null) return;
        pose.pushPose();
        // Only the usual kind of creature applies its scale by itself; the dragon does not.
        if (!(state.body instanceof LivingEntityRenderState)) pose.scale(state.scale, state.scale, state.scale);
        draw(state.body, pose, collector, camera);
        pose.popPose();
    }

    @SuppressWarnings("unchecked")
    private static <S extends EntityRenderState> void draw(S body, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        ((EntityRenderer<?, S>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body)).submit(body, pose, collector, camera);
    }
}
