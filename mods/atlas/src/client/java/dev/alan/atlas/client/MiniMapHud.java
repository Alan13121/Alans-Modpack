package dev.alan.atlas.client;

import dev.alan.atlas.map.Caves;
import dev.alan.atlas.map.Coords;
import dev.alan.atlas.map.Marker;
import dev.alan.atlas.map.Scale;
import java.util.function.IntSupplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

/** The minimap in a corner of the screen: a small painting on a wooden frame, with an arrow for the player. */
public final class MiniMapHud {
    private static final int MARGIN = 6, NARROWEST = 48, LINE = 10;
    private static final int WOOD = 0xFF5B3B22, WOOD_LIGHT = 0xFF8A6239, SILK_EDGE = 0xFFEFE6CF, SEAL = 0xFFB3352B;
    /** Quads a round map is made of. Each has two sides on the rim. */
    private static final int WEDGES = 32;
    /** The whole mod's switch, for measuring what it costs. Players hide the map in {@link AtlasConfig}. */
    public static boolean enabled = true;
    /** How large icons are here, compared to the large map. */
    private static final float LIVE = 0.75f;
    private static final PlaceLayer PLACES = new PlaceLayer();
    /** How much of the bottom left the map takes up, measured from the bottom edge, for other mods' lines there. */
    private static int taken;
    private MiniMapHud() {}

    static void register() { FabricLoader.getInstance().getObjectShare().put("atlas:minimap", (IntSupplier) () -> taken); }

    static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        var session = MapSession.current();
        taken = 0;
        if (!enabled || !AtlasConfig.get().map() || session == null || session.level != mc.level || mc.debugEntries.isOverlayVisible()) return;
        long start = System.nanoTime();
        draw(mc, g, session, delta);
        MapCost.drawing(System.nanoTime() - start);
    }

    /** How the world lies on the screen. @param angle the direction that is up, as the game counts: 180 is north */
    private record Turn(float cos, float sin) {
        static Turn of(float angle) { return new Turn((float) Math.cos(Math.toRadians(angle)), (float) Math.sin(Math.toRadians(angle))); }
        float worldX(float x, float y) { return -x * cos + y * sin; }
        float worldZ(float x, float y) { return -x * sin - y * cos; }
        float screenX(double x, double z) { return (float) (-x * cos - z * sin); }
        float screenY(double x, double z) { return (float) (x * sin - z * cos); }
    }

    private static void draw(Minecraft mc, GuiGraphicsExtractor g, MapSession session, DeltaTracker delta) {
        // Wherever the player is looking out from: the soul, not the body left behind.
        var viewer = mc.getCameraEntity();
        if (viewer == null) return;
        var config = AtlasConfig.get();
        float partial = delta.getGameTimeDeltaPartialTick(false), yaw = viewer.getViewYRot(partial);
        var at = viewer.getPosition(partial);
        MiniMap.update(session, Coords.chunk((int) Math.floor(at.x)), Coords.chunk((int) Math.floor(at.z)));

        // The boss bars are 182 wide and in the middle: in a small window the map makes room for them.
        int size = Math.clamp(g.guiWidth() / 2 - 91 - 2 * MARGIN - 4, NARROWEST, config.size());
        int lines = config.text() ? 3 * LINE + 2 : 0;
        int left = config.corner().left() ? MARGIN : g.guiWidth() - size - MARGIN;
        int top = config.corner().top() ? MARGIN + (config.corner().left() ? 0 : effects(mc)) : g.guiHeight() - size - MARGIN;
        if (config.corner() == AtlasConfig.Corner.BOTTOM_LEFT) taken = g.guiHeight() - top + 3 + (lines > 0 ? lines + 3 : 0);
        double perPixel = Scale.blocksPerPixel(size * mc.getWindow().getGuiScale(), config.blocks(), 2 * MiniMap.VISIBLE / Math.sqrt(2));
        float perUnit = (float) (perPixel * mc.getWindow().getGuiScale()), half = size / 2f, x = left + half, y = top + half;
        var turn = Turn.of(config.turning() ? yaw : 180);
        // Moving by whole pixels keeps the picture still; when it turns there are no whole pixels.
        double middleX = config.turning() ? at.x : Scale.snap(at.x - half * perUnit, perPixel) + half * perUnit;
        double middleZ = config.turning() ? at.z : Scale.snap(at.z - half * perUnit, perPixel) + half * perUnit;

        if (config.round()) {
            ring(g, x, y, half + 3, WOOD);
            ring(g, x, y, half + 2, WOOD_LIGHT);
            ring(g, x, y, half + 1, SILK_EDGE);
        } else frame(g, left, top, size);
        g.nextStratum();
        painting(g, MiniMap.texture(config.turning() || perPixel > 1), turn, x, y, half, config.round(), Coords.wrap(middleX), Coords.wrap(middleZ), perUnit);
        g.nextStratum();
        places(g, session, turn, at, x, y, half, config.round(), perUnit);
        g.nextStratum();
        if (config.markers()) markers(g, session, turn, at, x, y, half, config.round(), perUnit);
        g.nextStratum();
        Icons.live(g, LiveIcons.all(), partial, Icons.CROWD_SMALL * perUnit, LIVE, (wx, wz, far) -> {
            float sx = turn.screenX(wx - at.x, wz - at.z) / perUnit, sy = turn.screenY(wx - at.x, wz - at.z) / perUnit, out = distance(sx, sy, config.round()) / half;
            return out <= 1 ? new float[] {x + sx, y + sy} : far ? new float[] {x + sx / out, y + sy / out, 0.8f} : null;
        });
        g.nextStratum();
        north(mc, g, turn, x, y, half, config.round());
        g.nextStratum();
        arrow(g, x, y, config.turning() ? 0 : yaw + 180, 1);
        if (config.text()) text(mc, g, session, Vec3.atLowerCornerOf(viewer.blockPosition()), Math.round(x), config.corner().top() ? top + size + 6 : top - lines - 5);
    }

    /** The potion effects' icons are at the top right as well. */
    private static int effects(Minecraft mc) {
        int rows = 0;
        for (var effect : mc.player.getActiveEffects()) if (effect.showIcon()) rows = Math.max(rows, effect.getEffect().value().isBeneficial() ? 1 : 2);
        return rows * 26;
    }

    private static void frame(GuiGraphicsExtractor g, int left, int top, int size) {
        g.fill(left - 3, top - 3, left + size + 3, top + size + 3, WOOD);
        g.fill(left - 2, top - 2, left + size + 2, top + size + 2, WOOD_LIGHT);
        g.fill(left - 1, top - 1, left + size + 1, top + size + 1, SILK_EDGE);
        // The rollers the painting is wound on.
        for (int y : new int[] {top - 4, top + size + 1}) {
            g.fill(left - 5, y, left + size + 5, y + 3, WOOD);
            g.fill(left - 4, y + 1, left + size + 4, y + 2, WOOD_LIGHT);
        }
    }

    private static float[] disc(float x, float y, float radius) {
        var corners = new float[WEDGES * 8];
        for (int i = 0; i < WEDGES; i++) {
            corners[i * 8] = x;
            corners[i * 8 + 1] = y;
            // Against the clock, as every corner.
            for (int j = 0; j < 3; j++) {
                double angle = -Math.PI * (2 * i + j) / WEDGES;
                corners[i * 8 + 2 + j * 2] = x + radius * (float) Math.cos(angle);
                corners[i * 8 + 3 + j * 2] = y + radius * (float) Math.sin(angle);
            }
        }
        return corners;
    }

    private static void ring(GuiGraphicsExtractor g, float x, float y, float radius, int color) { Quads.plain(g, color, disc(x, y, radius)); }

    private static void painting(GuiGraphicsExtractor g, TextureSetup texture, Turn turn, float x, float y, float half, boolean round, float u, float v, float perUnit) {
        float[] shape = round ? disc(0, 0, half) : new float[] {-half, -half, -half, half, half, half, half, -half};
        var corners = new float[shape.length * 2];
        for (int i = 0; i < shape.length; i += 2) {
            corners[i * 2] = x + shape[i];
            corners[i * 2 + 1] = y + shape[i + 1];
            corners[i * 2 + 2] = u + turn.worldX(shape[i], shape[i + 1]) * perUnit / Coords.REGION;
            corners[i * 2 + 3] = v + turn.worldZ(shape[i], shape[i + 1]) * perUnit / Coords.REGION;
        }
        Quads.textured(g, texture, corners);
    }

    /** Places are where they are: those too far away for the map are not on it. */
    private static void places(GuiGraphicsExtractor g, MapSession session, Turn turn, Vec3 at, float x, float y, float half, boolean round, float perUnit) {
        for (var cluster : PLACES.clusters(session.world.dimension, Icons.CLOSE * perUnit)) {
            float sx = turn.screenX(cluster.x() - at.x, cluster.z() - at.z) / perUnit, sy = turn.screenY(cluster.x() - at.x, cluster.z() - at.z) / perUnit;
            if (distance(sx, sy, round) <= half) Icons.place(g, x + sx, y + sy, LIVE, PLACES, cluster);
        }
    }

    /** What is too far away for the map sticks to its edge, on the side to go to. */
    private static void markers(GuiGraphicsExtractor g, MapSession session, Turn turn, Vec3 at, float x, float y, float half, boolean round, float perUnit) {
        for (Marker marker : session.world.markers().all()) {
            if (marker.hidden()) continue;
            double dx = marker.x() + 0.5 - at.x, dz = marker.z() + 0.5 - at.z;
            float sx = turn.screenX(dx, dz) / perUnit, sy = turn.screenY(dx, dz) / perUnit;
            float out = distance(sx, sy, round) / half;
            if (out > 1) Seals.draw(g, x + sx / out, y + sy / out, 0.65f, marker);
            else Seals.draw(g, x + sx, y + sy, 0.8f, marker);
        }
    }

    private static float distance(float x, float y, boolean round) { return round ? (float) Math.hypot(x, y) : Math.max(Math.abs(x), Math.abs(y)); }

    private static void north(Minecraft mc, GuiGraphicsExtractor g, Turn turn, float x, float y, float half, boolean round) {
        float dx = turn.screenX(0, -1), dy = turn.screenY(0, -1), out = distance(dx, dy, round) / half;
        var text = Component.translatable("atlas.hud.north");
        int wide = Math.max(5, mc.font.width(text) / 2 + 2), sx = Math.round(x + dx / out), sy = Math.round(y + dy / out);
        g.fill(sx - wide, sy - 4, sx + wide, sy + 7, SEAL);
        g.text(mc.font, text, sx - mc.font.width(text) / 2, sy - 2, 0xFFFFF4E0, false);
    }

    /** @param turn degrees clockwise from up */
    static void arrow(GuiGraphicsExtractor g, float x, float y, float turn, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate((float) Math.toRadians(turn));
        g.pose().scale(scale);
        Quads.plain(g, 0xFF2A1A10, 0, -6.5f, -5, 5.5f, 0, 3, 5, 5.5f);
        g.nextStratum();
        Quads.plain(g, 0xFFE23B2E, 0, -4.5f, -3.4f, 3.7f, 0, 1.9f, 3.4f, 3.7f);
        g.pose().popMatrix();
    }

    private static void text(Minecraft mc, GuiGraphicsExtractor g, MapSession session, Vec3 at, int middle, int y) {
        var pos = net.minecraft.core.BlockPos.containing(at);
        var biome = session.level.getBiome(pos).unwrapKey().map(key -> biome(key.identifier().toString())).orElse(Component.empty());
        Component name = session.view() == Caves.SURFACE || session.world.kind == dev.alan.atlas.map.WorldKind.CAVES ? session.world.name()
            : Component.translatable("atlas.hud.underground", session.world.name());
        Component[] lines = {Component.literal(pos.getX() + " " + pos.getY() + " " + pos.getZ()), biome, name};
        for (Component line : lines) {
            int width = mc.font.width(line);
            if (width == 0) continue;
            g.text(mc.font, line, Math.clamp(middle - width / 2, 2, Math.max(2, g.guiWidth() - width - 2)), y, 0xFFF4EAD2);
            y += LINE;
        }
    }

    /** Nothing for biomes without a name, like those of the secret realms, and for the one that only says that there is none. */
    static Component biome(String id) {
        var key = net.minecraft.resources.Identifier.tryParse(id);
        String name = key == null || id.isEmpty() || id.equals("minecraft:the_void") ? "" : Util.makeDescriptionId("biome", key);
        return net.minecraft.locale.Language.getInstance().has(name) ? Component.translatable(name) : Component.empty();
    }
}
