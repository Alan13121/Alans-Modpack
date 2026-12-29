package dev.alan.atlas.client;

import dev.alan.atlas.map.Marker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The markers' pictures: a carved sign on a square seal in the marker's colour. */
final class Seals {
    /** Seven by seven dots each, in the order the markers are saved with. The last one is for deaths. */
    private static final String[] SIGNS = {
        "..#....|..###..|..####.|..###..|..#....|..#....|.###...", // flag
        "...#...|..###..|.#####.|#######|.##.##.|.##.##.|.##.##.", // house
        ".####..|...###.|...#.##|..#...#|.#.....|#......|.......", // pickaxe
        "...#...|...#...|#######|.#####.|..###..|.##.##.|.#...#.", // star
        "......#|.....##|#...##.|##.##..|.###...|.###...|#..#...", // sword
        ".##.##.|#######|#######|#######|.#####.|..###..|...#...", // heart
        "..###..|.#...#.|.....#.|...##..|...#...|.......|...#...", // question mark
        ".#####.|#######|#..#..#|#######|.##.##.|.#####.|.#.#.#."};  // skull
    static { assert SIGNS.length == Marker.ICONS; }
    private static final int CARVED = 0xFFFFF4E0, EDGE = 0xFF2A1A10;
    /** From side to side, with the edge. */
    static final int SIZE = 11;
    private static final float[][] SHAPES = new float[SIGNS.length][];
    static {
        for (int i = 0; i < SIGNS.length; i++) SHAPES[i] = shape(SIGNS[i]);
    }
    private Seals() {}

    /** One rectangle for every run of dots, around the middle. */
    static float[] shape(String dots) {
        var corners = new it.unimi.dsi.fastutil.floats.FloatArrayList();
        String[] rows = dots.split("\\|");
        for (int y = 0; y < rows.length; y++) for (int x = 0; x < 7; x++) {
            int from = x;
            while (x < 7 && rows[y].charAt(x) == '#') x++;
            if (x > from) for (float corner : new float[] {from, y, from, y + 1, x, y + 1, x, y}) corners.add(corner - 3.5f);
        }
        return corners.toFloatArray();
    }

    static void draw(GuiGraphicsExtractor g, float x, float y, float scale, Marker marker) { draw(g, x, y, scale, marker.icon(), marker.argb(), marker.hidden() ? 0x70 : 0xFF); }

    static void draw(GuiGraphicsExtractor g, float x, float y, float scale, int icon, int color, int alpha) {
        int see = alpha << 24 | 0xFFFFFF;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale);
        square(g, 5.5f, EDGE & see);
        square(g, 4.5f, color & see);
        g.nextStratum();
        Quads.plain(g, CARVED & see, SHAPES[icon]);
        g.pose().popMatrix();
    }

    private static void square(GuiGraphicsExtractor g, float half, int color) { Quads.plain(g, color, -half, -half, -half, half, half, half, half, -half); }

    static Component name(Marker marker) {
        if (marker.death()) return Component.translatable("atlas.marker.death");
        return marker.name().isBlank() ? Component.translatable("atlas.marker.nameless") : Component.literal(marker.name());
    }
}
