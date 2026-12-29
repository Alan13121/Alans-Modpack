package dev.alan.atlas.client;

import dev.alan.atlas.client.api.MapIcon;
import dev.alan.atlas.map.Clusters;
import dev.alan.atlas.map.Clusters.Cluster;
import dev.alan.atlas.map.Sign;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Draws what is on the map besides the markers: places on paper tags, whoever moves on round ones, and simple monsters as dots. */
final class Icons {
    private static final int PAPER = 0xFFF4EAD2, EDGE = 0xFF2A1A10, LIGHT = 0xFFFFF4E0, CROWD = 0xFF6B5B45;
    private static final float[][] SHAPES = new float[Sign.values().length][];
    static { for (Sign sign : Sign.values()) SHAPES[sign.ordinal()] = Seals.shape(sign.dots); }
    /** Icons closer together than this, in units of the screen, become a number; dots only when there are at least three. */
    static final double CLOSE = 7, CROWD_SMALL = 4.5, CROWD_LARGE = 10;
    private static final int CROWDED = 3;
    /** From side to side, with the edge. */
    static final int SIZE = 11;
    private Icons() {}

    static void place(GuiGraphicsExtractor g, float x, float y, float scale, PlaceLayer layer, Cluster cluster) {
        var kind = layer.place(cluster.first()).kind();
        boolean alike = true;
        for (int i : cluster.members()) alike &= layer.place(i).kind() == kind;
        begin(g, x, y, scale);
        Quads.plain(g, EDGE, square(5.5f));
        Quads.plain(g, cluster.size() == 1 ? PAPER : 0xFF000000 | (alike ? kind.color : CROWD), square(4.5f));
        g.nextStratum();
        if (cluster.size() == 1) Quads.plain(g, 0xFF000000 | kind.color, SHAPES[kind.sign.ordinal()]);
        else number(g, cluster.size());
        g.pose().popMatrix();
    }

    /** Where something in the world is on the screen. */
    interface Spot { float[] of(double x, double z, boolean far); }

    /** @param close how close dots become a number, in blocks @param spot null for what is not to be drawn */
    static void live(GuiGraphicsExtractor g, List<MapIcon> icons, float partial, double close, float scale, Spot spot) {
        int count = icons.size();
        double[] xs = new double[count], zs = new double[count];
        int[] groups = new int[count];
        for (int i = 0; i < count; i++) {
            var icon = icons.get(i);
            xs[i] = icon.x(partial);
            zs[i] = icon.z(partial);
            // Companions stay by themselves, and so do those that fade: they are no longer where they are drawn.
            // Dots of different colours are different things.
            groups[i] = icon.far() || icon.alpha() < 1 ? -1 - i : icon.sign() == Sign.DOT ? Sign.values().length + (icon.color() & 0xFFFFFF) : icon.sign().ordinal();
        }
        for (var cluster : Clusters.of(xs, zs, groups, close, CROWDED)) {
            var icon = icons.get(cluster.first());
            float[] at = spot.of(cluster.x(), cluster.z(), icon.far());
            if (at == null) continue;
            int alpha = Math.round(icon.alpha() * 255) << 24;
            // Too faint to be seen, and the font would draw it as solid.
            if (alpha >>> 24 < 8) continue;
            begin(g, at[0], at[1], at.length > 2 ? scale * at[2] : scale);
            if (cluster.size() > 1) {
                round(g, 5.5f, EDGE);
                round(g, 4.7f, 0xFF000000 | icon.color());
                g.nextStratum();
                number(g, cluster.size());
            } else if (icon.sign() == Sign.DOT) {
                round(g, 2.6f, EDGE & 0xFFFFFF | alpha);
                round(g, 1.9f, icon.color() | alpha);
            } else {
                round(g, 6.2f, EDGE & 0xFFFFFF | alpha);
                round(g, 5.4f, icon.color() | alpha);
                g.nextStratum();
                Quads.plain(g, ink(icon.color()) & 0xFFFFFF | alpha, SHAPES[icon.sign().ordinal()]);
            }
            g.pose().popMatrix();
        }
    }

    /** One sign by itself, for the list of kinds. */
    static void sample(GuiGraphicsExtractor g, float x, float y, Sign sign, int color, boolean paper, boolean on) {
        begin(g, x, y, 1);
        int see = on ? 0xFFFFFFFF : 0x60FFFFFF;
        if (paper) {
            Quads.plain(g, EDGE & see, square(5.5f));
            Quads.plain(g, PAPER & see, square(4.5f));
        } else {
            round(g, 6.2f, EDGE & see);
            round(g, 5.4f, (0xFF000000 | color) & see);
        }
        g.nextStratum();
        Quads.plain(g, (paper ? 0xFF000000 | color : ink(color)) & see, SHAPES[sign.ordinal()]);
        g.pose().popMatrix();
    }

    /** What can be read on this color. */
    private static int ink(int color) { return (color >> 16 & 255) * 3 + (color >> 8 & 255) * 6 + (color & 255) > 1650 ? EDGE : LIGHT; }

    private static void begin(GuiGraphicsExtractor g, float x, float y, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale);
    }

    private static float[] square(float half) { return new float[] {-half, -half, -half, half, half, half, half, -half}; }

    /** Eight corners are round enough at this size. */
    private static void round(GuiGraphicsExtractor g, float half, int color) {
        float cut = half * 0.42f;
        Quads.plain(g, color, -cut, -half, -half, -cut, half, -cut, cut, -half, -half, -cut, -half, cut, half, cut, half, -cut, -half, cut, -cut, half, cut, half, half, cut);
    }

    private static void number(GuiGraphicsExtractor g, int count) {
        var font = Minecraft.getInstance().font;
        var text = Component.literal(count > 99 ? "99+" : Integer.toString(count));
        float width = font.width(text) - 1, scale = Math.min(0.95f, 8.2f / width);
        g.pose().pushMatrix();
        g.pose().scale(scale);
        g.pose().translate(-width / 2, -3.5f);
        g.text(font, text, 0, 0, LIGHT, false);
        g.pose().popMatrix();
    }
}
