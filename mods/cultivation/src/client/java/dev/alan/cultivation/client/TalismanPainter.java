package dev.alan.cultivation.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.talisman.Sheet;
import dev.alan.cultivation.talisman.StuckTalisman;
import dev.alan.cultivation.talisman.Talisman;
import dev.alan.cultivation.talisman.TalismanContent;
import dev.alan.cultivation.talisman.ThrownTalisman;
import dev.alan.cultivation.talisman.Volley;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.shulker.ShulkerModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Sheets of paper in the world: on the way, on blocks, on creatures and around players. */
public final class TalismanPainter {
    /** The picture of the item without its empty sides. */
    private static final float LEFT = 3 / 16f, RIGHT = 13 / 16f;
    /** Width of a sheet by its height. */
    private static final float SHAPE = 10 / 16f;
    private TalismanPainter() {}

    /** Every kind of creature gets the same layer, whatever its model is. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void register(LivingEntityRenderLayerRegistrationCallback.RegistrationHelper helper, RenderLayerParent<?, ?> renderer) { helper.register((RenderLayer) new Layer(renderer)); }

    /** Hangs from the origin down along y, facing z. @param down which way down is: 1 or -1, as models are drawn upside down */
    private static void hang(PoseStack pose, SubmitNodeCollector collector, Talisman talisman, float height, float down, int light) {
        float half = height * SHAPE / 2, end = height * down;
        // Both sides are drawn, and lit as if they faced up: paper has no shade of its own.
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(CultivationMod.id("textures/item/" + talisman.key + "_talisman.png")), (at, out) -> {
            corner(out, at, -half, 0, LEFT, 0, light);
            corner(out, at, -half, end, LEFT, 1, light);
            corner(out, at, half, end, RIGHT, 1, light);
            corner(out, at, half, 0, RIGHT, 0, light);
        });
    }

    private static void corner(com.mojang.blaze3d.vertex.VertexConsumer out, PoseStack.Pose at, float x, float y, float u, float v, int light) {
        out.addVertex(at, x, y, 0).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }

    // --- on creatures

    private static final RenderStateDataKey<List<Sheet>> WORN = RenderStateDataKey.create(() -> "cultivation:worn_talismans");

    /** Render states are used again, so whoever wears none any more has to be unmarked. */
    public static void mark(EntityRenderState state, Entity entity) {
        var worn = entity.getAttachedOrElse(TalismanContent.WORN, List.of());
        if (!worn.isEmpty() || state.getDataOrDefault(WORN, List.of()) != List.<Sheet>of()) state.setData(WORN, worn);
    }

    /** On the forehead of whatever has one; players wear theirs on the chest, and whoever has no head in the middle of the front. */
    static final class Layer<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {
        /** At most this many are drawn, one beside the other. */
        private static final int MOST = 5;

        Layer(RenderLayerParent<S, M> renderer) { super(renderer); }

        /** Where to put it: a cube, and what it is moved with. */
        private static final class Spot {
            PoseStack.@Nullable Pose pose;
            ModelPart.@Nullable Cube cube;
            boolean head;
            float size, minY, maxY;
        }

        private static Spot spot(EntityModel<?> model, PoseStack stack) {
            var best = new Spot();
            // The head of a shulker is hidden most of the time.
            String wanted = model instanceof PlayerModel ? "body" : model instanceof ShulkerModel ? "" : "head";
            model.root().visit(stack, (pose, path, index, cube) -> {
                boolean head = path.equals(wanted) || path.endsWith("/" + wanted);
                float size = (cube.maxX - cube.minX) * (cube.maxY - cube.minY) * (cube.maxZ - cube.minZ);
                // Without a head it is the largest part.
                if (best.head && !head || best.head == head && best.cube != null && size <= best.size) {
                    // Magma cubes are cut into slices, one on top of the other.
                    if (!best.head && cube.minX == best.cube.minX && cube.maxX == best.cube.maxX && cube.minZ == best.cube.minZ && cube.maxZ == best.cube.maxZ) {
                        best.minY = Math.min(best.minY, cube.minY);
                        best.maxY = Math.max(best.maxY, cube.maxY);
                    }
                    return;
                }
                best.minY = cube.minY;
                best.maxY = cube.maxY;
                best.pose = pose.copy();
                best.cube = cube;
                best.head = head;
                best.size = size;
            });
            return best;
        }

        @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            var worn = state.getDataOrDefault(WORN, List.<Sheet>of());
            if (worn.isEmpty()) return;
            Spot spot = spot(getParentModel(), pose);
            if (spot.cube == null) return;
            var cube = spot.cube;
            float wide = (cube.maxX - cube.minX) / 16, high = (spot.maxY - spot.minY) / 16;
            // As wide as two thirds of the face, unless that would hang far below it.
            float height = Math.clamp(Math.min(wide * 0.66f / SHAPE, high * (spot.head ? 1.25f : 0.8f)), 0.12f, 2.5f);
            float top = spot.head ? cube.minY / 16 - 0.01f : spot.minY / 16 + (high - height) / 2;
            // Slimes have a skin around the cube that counts, helmets and hats lie over the face.
            float front = cube.minZ / 16 - (spot.head ? 0.09f : 0.1f);
            int count = Math.min(MOST, worn.size());
            pose.pushPose();
            pose.last().set(spot.pose);
            if (getParentModel() instanceof ShulkerModel) {
                // They are drawn the wrong way round.
                pose.translate((cube.minX + cube.maxX) / 32, top, cube.maxZ / 16 + 0.1f);
                pose.rotateDegrees(Axis.YP, 180);
            } else pose.translate((cube.minX + cube.maxX) / 32, top, front);
            for (int i = 0; i < count; i++) {
                float aside = i - (count - 1) / 2f;
                pose.pushPose();
                pose.translate(aside * wide * 0.2f, 0, -0.012f * i);
                pose.rotateDegrees(Axis.ZP, aside * -9);
                // The lower end stands off a little and sways.
                pose.rotateDegrees(Axis.XP, 4 + 3 * (float) Math.sin(state.ageInTicks * 0.15f + i));
                hang(pose, collector, worn.get(worn.size() - count + i).talisman(), height, 1, light);
                pose.popPose();
            }
            pose.popPose();
        }
    }

    // --- on the way

    static final class State extends EntityRenderState {
        Talisman talisman = Talisman.BLADES;
        /** The other half of a combination. */
        @Nullable Talisman second;
        Direction face = Direction.UP;
        float yaw, age;
    }

    static final class Thrown extends EntityRenderer<ThrownTalisman, State> {
        Thrown(EntityRendererProvider.Context context) { super(context); }
        @Override public State createRenderState() { return new State(); }

        @Override public void extractRenderState(ThrownTalisman entity, State state, float partial) {
            super.extractRenderState(entity, state, partial);
            state.talisman = entity.talisman();
            state.yaw = entity.getYRot(partial);
            state.age = entity.tickCount + partial;
        }

        @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, pose, collector, camera);
            // It starts in front of the eyes, where it would fill the whole screen.
            if (state.distanceToCameraSq < 4) return;
            pose.pushPose();
            pose.translate(0, 0.15f, 0);
            pose.rotateDegrees(Axis.YP, -state.yaw);
            // Lies on its back and turns as it flies.
            pose.rotateDegrees(Axis.XP, 70);
            pose.rotateDegrees(Axis.ZP, state.age * 50);
            pose.translate(0, 0.3f, 0);
            hang(pose, collector, state.talisman, 0.6f, -1, state.lightCoords);
            pose.popPose();
        }
    }

    // --- on blocks

    static final class Stuck extends EntityRenderer<StuckTalisman, State> {
        private static final float HEIGHT = 0.8f;
        Stuck(EntityRendererProvider.Context context) { super(context); }
        @Override public State createRenderState() { return new State(); }

        @Override public void extractRenderState(StuckTalisman entity, State state, float partial) {
            super.extractRenderState(entity, state, partial);
            state.talisman = entity.talisman();
            state.second = entity.combo() == null ? null : entity.combo().second;
            state.face = entity.face();
            state.yaw = entity.getYRot();
        }

        @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, pose, collector, camera);
            pose.pushPose();
            // Upright on walls; on floors and ceilings the way whoever threw it was looking.
            if (state.face.getAxis().isHorizontal()) pose.rotateDegrees(Axis.YP, -state.face.toYRot());
            else {
                pose.rotateDegrees(Axis.YP, 180 - state.yaw);
                pose.rotateDegrees(Axis.XP, state.face == Direction.UP ? -90 : 90);
            }
            pose.translate(0, HEIGHT / 2, 0.012f);
            if (state.second != null) {
                // One across the other.
                pose.pushPose();
                pose.translate(0.12f, 0, 0);
                pose.rotateDegrees(Axis.ZP, 14);
                hang(pose, collector, state.second, HEIGHT, -1, state.lightCoords);
                pose.popPose();
                pose.translate(-0.12f, 0, 0.012f);
                pose.rotateDegrees(Axis.ZP, -14);
            }
            hang(pose, collector, state.talisman, HEIGHT, -1, state.lightCoords);
            pose.popPose();
        }
    }

    // --- around whoever gathers them

    static final class CirclingState extends EntityRenderState {
        Talisman talisman = Talisman.BLADES;
        int count;
        float time;
        Vec3 offset = Vec3.ZERO;
    }

    static final class Circling extends EntityRenderer<Volley, CirclingState> {
        private static final float HEIGHT = 0.5f;
        Circling(EntityRendererProvider.Context context) { super(context); }
        @Override public CirclingState createRenderState() { return new CirclingState(); }

        @Override public void extractRenderState(Volley entity, CirclingState state, float partial) {
            super.extractRenderState(entity, state, partial);
            state.talisman = entity.talisman();
            state.count = entity.count();
            state.time = entity.tickCount + partial;
            // Exactly where the owner is drawn, or they would lag behind.
            Entity owner = entity.owner();
            state.offset = owner == null ? Vec3.ZERO : owner.getPosition(partial).subtract(entity.getPosition(partial));
        }

        @Override public void submit(CirclingState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
            super.submit(state, pose, collector, camera);
            float out = Math.min(1, 0.3f + state.time * 0.07f);
            for (int i = 0; i < state.count; i++) {
                Vec3 at = Volley.place(i, state.count, state.time);
                pose.pushPose();
                pose.translate(state.offset.x + at.x * out, state.offset.y + at.y + HEIGHT / 2, state.offset.z + at.z * out);
                pose.rotateDegrees(Axis.YP, (float) Math.toDegrees(Math.atan2(at.x, at.z)));
                hang(pose, collector, state.talisman, HEIGHT, -1, state.lightCoords);
                pose.popPose();
            }
        }
    }
}
