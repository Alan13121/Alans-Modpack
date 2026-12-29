package dev.alan.mechanism.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A button carved from wood. What is chosen already has an edge of jade. */
final class Slat extends Button {
    private static final int DARK = 0xFF2A1A10, WOOD = 0xFF5B3B22, WORN = 0xFF9A8463, LIGHT = 0xFF8A6239, LIT = 0xFFC89A58, JADE = 0xFF78D8C8;
    boolean chosen;

    Slat(int x, int y, int width, int height, Component text, Runnable press) { super(x, y, width, height, text, button -> press.run(), DEFAULT_NARRATION); }

    Slat chosen(boolean chosen) {
        this.chosen = chosen;
        active = !chosen;
        return this;
    }

    @Override protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int right = getX() + width, bottom = getY() + height;
        g.fill(getX(), getY(), right, bottom, DARK);
        g.fill(getX() + 1, getY() + 1, right - 1, bottom - 1, chosen ? JADE : !active ? WORN : isHoveredOrFocused() ? LIT : LIGHT);
        g.fill(getX() + 2, getY() + 2, right - 2, bottom - 2, active || chosen ? WOOD : WORN);
        extractDefaultLabel(g.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE));
    }
}
