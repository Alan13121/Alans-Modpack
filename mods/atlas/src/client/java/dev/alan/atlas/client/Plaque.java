package dev.alan.atlas.client;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/** A wooden button whose words may change with what it does. */
class Plaque extends AbstractButton {
    static final int WOOD = 0xFF5B3B22, LIGHT = 0xFF8A6239, LIT = 0xFFA87B4C, INK = 0xFFFFF4E0, DARK = 0xFF2A1A10;
    private final Supplier<Component> words;
    private final Runnable action;

    Plaque(int x, int y, int width, int height, Supplier<Component> words, Runnable action) {
        super(x, y, width, height, words.get());
        this.words = words;
        this.action = action;
    }

    Plaque(int x, int y, int width, int height, String key, Runnable action) { this(x, y, width, height, () -> Component.translatable(key), action); }

    /** Room at the left for a picture. */
    protected int inset() { return 0; }
    protected int ink() { return INK; }

    @Override public void onPress(InputWithModifiers input) { action.run(); }

    @Override protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        setMessage(words.get());
        g.fill(getX(), getY(), getX() + width, getY() + height, DARK);
        g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, active && isHoveredOrFocused() ? LIT : LIGHT);
        g.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + height - 2, WOOD);
        var font = Minecraft.getInstance().font;
        var line = font.split(getMessage(), Math.max(1, width - 6 - inset()));
        if (!line.isEmpty()) g.text(font, line.getFirst(), getX() + inset() + (width - inset() - font.width(line.getFirst())) / 2, getY() + (height - 8) / 2, ink(), false);
    }

    @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
}
