package dev.alan.mechanism.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A sheet of paper between two wooden rods. The world stays visible around it. */
abstract class ScrollScreen extends Screen {
    static final int ROW = 20, HIGH = 18, EDGE = 8, INK = 0xFF4A3320, FAINT = 0xFF8A7250;
    private static final int PAPER = 0xF2EFE2C0, SHADE = 0x30A07840, WOOD = 0xFF6B4527, LIGHT = 0xFF8E6038, DARK = 0xFF3E2614, BRONZE = 0xFFB98A4A;
    protected int left, top, wide, high;

    ScrollScreen(Component title) { super(title); }

    /** Sets where the sheet is. */
    protected void sheet(int left, int wide, int rows) {
        this.left = left;
        this.wide = wide;
        high = rows * ROW + 26;
        top = Math.max(0, (height - high) / 2);
    }

    protected int row(int row) { return top + 20 + row * ROW; }

    protected Slat button(int x, int row, int wide, Component text, Runnable press) {
        return addRenderableWidget(new Slat(left + EDGE + x, row(row), wide, HIGH, text, press));
    }

    protected Slat button(int x, int row, int wide, Component text, String hint, Runnable press) {
        var button = button(x, row, wide, text, press);
        button.setTooltip(Tooltip.create(Component.translatable(hint)));
        return button;
    }

    protected int inner() { return wide - 2 * EDGE; }

    /** Runs the change and draws all buttons anew. */
    protected void change(Runnable what) {
        what.run();
        rebuildWidgets();
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        paper(g, left, top, wide, high);
        g.text(font, title, left + (wide - font.width(title)) / 2, top + 9, INK, false);
    }

    static void paper(GuiGraphicsExtractor g, int left, int top, int wide, int high) {
        int right = left + wide, bottom = top + high;
        g.fill(left, top + 4, right, bottom - 4, PAPER);
        g.fill(left, top + 4, left + 3, bottom - 4, SHADE);
        g.fill(right - 3, top + 4, right, bottom - 4, SHADE);
        for (int y : new int[] {top, bottom - 6}) {
            g.fill(left - 5, y, right + 5, y + 6, WOOD);
            g.fill(left - 5, y + 1, right + 5, y + 2, LIGHT);
            g.fill(left - 5, y + 5, right + 5, y + 6, DARK);
            for (int x : new int[] {left - 8, right + 4}) g.fill(x, y - 1, x + 4, y + 7, BRONZE);
        }
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }
}
