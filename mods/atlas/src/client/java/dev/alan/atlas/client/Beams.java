package dev.alan.atlas.client;

import dev.alan.atlas.map.Marker;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A beam of light at each marker, and its name when one looks that way. */
final class Beams {
    private static final int HEIGHT = 2048;
    /** Closer than this it would only be in the way. */
    private static final double NEAR = 3;
    /** Degrees to each side that still count as looking at it. */
    private static final float LOOKING = 3;
    private Beams() {}

    private static boolean shown(Minecraft mc, MapSession session) {
        return MiniMapHud.enabled && AtlasConfig.get().markers() && session != null && session.level == mc.level && !mc.gui.hud.isHidden();
    }

    static void submit(LevelRenderContext context) {
        var mc = Minecraft.getInstance();
        var session = MapSession.current();
        if (!shown(mc, session)) return;
        Vec3 eye = context.levelState().cameraRenderState.pos;
        double far = mc.options.getEffectiveRenderDistance() * 16 * 0.9;
        float time = Math.floorMod(context.levelState().gameTime, 40) + context.levelState().worldPartialTicks;
        var pose = context.poseStack();
        for (Marker marker : session.world.markers().all()) {
            if (marker.hidden()) continue;
            double dx = marker.x() + 0.5 - eye.x, dz = marker.z() + 0.5 - eye.z, away = Math.hypot(dx, dz);
            if (away < NEAR) continue;
            // Beyond what is drawn it stands at the horizon, in the right direction.
            double closer = Math.min(1, far / away);
            float wide = (float) Math.max(1, away * closer / 64);
            pose.pushPose();
            pose.translate(dx * closer - 0.5, marker.y() - eye.y, dz * closer - 0.5);
            BeaconRenderer.submitBeaconBeam(pose, context.submitNodeCollector(), BeaconRenderer.BEAM_LOCATION, 1, time, 0, HEIGHT, marker.argb(), 0.12f * wide, 0.2f * wide);
            pose.popPose();
        }
    }

    /** Above the crosshair: what stands there, and how far it is. */
    static void label(GuiGraphicsExtractor g, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        var session = MapSession.current();
        var viewer = mc.getCameraEntity();
        if (viewer == null || mc.gui.screen() != null || !shown(mc, session)) return;
        Vec3 at = viewer.getPosition(delta.getGameTimeDeltaPartialTick(false));
        Marker nearest = null;
        float best = LOOKING;
        for (Marker marker : session.world.markers().all()) {
            double dx = marker.x() + 0.5 - at.x, dz = marker.z() + 0.5 - at.z;
            if (marker.hidden() || Math.hypot(dx, dz) < NEAR) continue;
            float off = Math.abs(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - viewer.getViewYRot(1)));
            if (off >= best) continue;
            best = off;
            nearest = marker;
        }
        if (nearest == null) return;
        var text = Component.translatable("atlas.hud.marker", Seals.name(nearest), Math.round(nearest.distance(at.x, at.y, at.z)));
        int half = mc.font.width(text) / 2 + 3, y = g.guiHeight() / 2 - 24;
        g.fill(g.guiWidth() / 2 - half, y - 2, g.guiWidth() / 2 + half, y + 10, 0x60000000);
        g.centeredText(mc.font, text, g.guiWidth() / 2, y, 0xFF000000 | Mth.lerpInt(0.8f, nearest.argb() >> 16 & 255, 255) << 16
                | Mth.lerpInt(0.8f, nearest.argb() >> 8 & 255, 255) << 8 | Mth.lerpInt(0.8f, nearest.argb() & 255, 255));
    }
}
