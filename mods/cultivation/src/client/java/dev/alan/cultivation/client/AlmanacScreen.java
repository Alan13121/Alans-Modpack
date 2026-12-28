package dev.alan.cultivation.client;

import dev.alan.cultivation.garden.Crossing;
import dev.alan.cultivation.garden.GardenContent;
import dev.alan.cultivation.garden.GardenRecord;
import dev.alan.cultivation.garden.Plant;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The almanac of the spirit garden: the five that grow wild, and what comes of every two of them. What has not been tried stays a question mark. */
public final class AlmanacScreen extends Screen {
    private static final int WIDTH = 320, HEIGHT = 222, CELL = 60, WILD_Y = 26, PAIRS_Y = 82, ROW = 26, COLUMN = 154;
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFF8A949A, GREEN = 0xFFA8F0B0, FRAME = 0xFF5E8A62, DARK = 0xFF26332B;

    public AlmanacScreen() { super(Component.translatable("cultivation.almanac")); }

    @Override public boolean isPauseScreen() { return false; }

    private GardenRecord record() { return minecraft.player.getAttachedOrElse(GardenContent.RECORD, GardenRecord.NONE); }
    private static ItemStack seed(Plant plant) { return new ItemStack(GardenContent.SEEDS.get(plant)); }
    private static Component name(Plant plant) { return Component.translatable(plant.translationKey()); }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        var record = record();
        int left = (width - WIDTH) / 2, top = Math.max(2, (height - HEIGHT) / 2);
        g.fill(left, top, left + WIDTH, top + HEIGHT, 0xF0141C18);
        g.outline(left, top, WIDTH, HEIGHT, FRAME);
        g.text(font, title, left + 10, top + 9, GREEN, true);
        var count = Component.translatable("cultivation.almanac.count", record.entries(), GardenRecord.ENTRIES);
        g.text(font, count, left + WIDTH - 10 - font.width(count), top + 9, record.entries() == GardenRecord.ENTRIES ? 0xFFFFD66B : WHITE, false);
        List<Component> tip = null;
        for (int i = 0; i < Plant.WILD.size(); i++) {
            var plant = Plant.WILD.get(i);
            int x = left + 10 + i * CELL, y = top + WILD_Y;
            boolean known = record.knows(plant);
            g.fill(x, y, x + CELL - 4, y + 38, DARK);
            icon(g, plant, known, x + (CELL - 4) / 2 - 8, y + 4);
            words(g, known ? name(plant) : Component.literal("?"), x + (CELL - 4) / 2, y + 29, CELL - 8, true, known ? WHITE : GREY);
            if (mx >= x && mx < x + CELL - 4 && my >= y && my < y + 38) tip = List.of(known ? name(plant) : Component.translatable("cultivation.almanac.unplanted"));
        }
        g.text(font, Component.translatable("cultivation.almanac.pairs"), left + 10, top + PAIRS_Y - 12, GREY, false);
        for (int i = 0; i < Crossing.ALL.size(); i++) {
            var crossing = Crossing.ALL.get(i);
            int x = left + 6 + i % 2 * COLUMN, y = top + PAIRS_Y + i / 2 * ROW;
            boolean known = record.knows(crossing.result());
            g.fill(x, y, x + COLUMN - 4, y + ROW - 3, DARK);
            g.item(seed(crossing.one()), x + 4, y + 3);
            g.text(font, "+", x + 23, y + 8, GREY, false);
            g.item(seed(crossing.other()), x + 31, y + 3);
            g.text(font, "→", x + 50, y + 8, GREY, false);
            icon(g, crossing.result(), known, x + 61, y + 3);
            if (known) {
                words(g, name(crossing.result()), x + 80, y + (ROW - 3) / 2, COLUMN - 86, false, WHITE);
            }
            if (mx >= x && mx < x + COLUMN - 4 && my >= y && my < y + ROW - 3) {
                var parents = Component.translatable("cultivation.almanac.parents", name(crossing.one()), name(crossing.other()));
                tip = known ? List.of(name(crossing.result()), parents, Component.translatable("cultivation.almanac.about." + crossing.result().getSerializedName())) : List.of(parents, Component.translatable("cultivation.almanac.untried"));
            }
        }
        if (tip != null) g.setComponentTooltipForNextFrame(font, tip, mx, my);
    }

    private void icon(GuiGraphicsExtractor g, Plant plant, boolean known, int x, int y) {
        if (known) g.item(seed(plant), x, y);
        else g.text(font, "?", x + 6, y + 5, GREY, false);
    }

    /** Up to two lines around the given height, small enough that no word is broken. */
    private void words(GuiGraphicsExtractor g, Component text, int x, int y, int room, boolean centred, int color) {
        int longest = 1;
        for (String word : text.getString().split(" ")) longest = Math.max(longest, font.width(word) + 4);
        float size = Math.min(1, (float) room / longest);
        var lines = font.split(text, (int) (room / size));
        if (lines.size() > 2) {
            size *= 0.75f;
            lines = font.split(text, (int) (room / size));
        }
        int count = Math.min(2, lines.size());
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size, size);
        for (int i = 0; i < count; i++) g.text(font, lines.get(i), centred ? -font.width(lines.get(i)) / 2 : 0, i * 9 - count * 9 / 2, color, false);
        g.pose().popMatrix();
    }
}
