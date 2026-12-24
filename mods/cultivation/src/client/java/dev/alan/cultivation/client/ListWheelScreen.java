package dev.alan.cultivation.client;

import dev.alan.cultivation.spell.SpellArts;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Moves in a circle, open while the wheel key is held. Letting go picks the one pointed at. */
abstract class ListWheelScreen<T> extends Screen {
    private static final int DEAD_ZONE = 24, BOX_W = 66, BOX_H = 17;
    private static final int GREY = 0xFF8A8A8A, WHITE = 0xFFFFFFFF;
    private final List<T> skills;
    private @Nullable T pick;

    ListWheelScreen(List<T> skills) {
        super(Component.translatable("cultivation.wheel.title"));
        this.skills = skills;
    }

    abstract Component name(T skill);
    abstract Component description(T skill);
    abstract int color(T skill);
    abstract boolean usable(T skill);
    /** What the cast key does now; null when nothing was chosen yet. */
    abstract @Nullable T current();
    abstract void choose(T skill);

    private int radiusX() { return Math.min(170, width / 2 - BOX_W / 2 - 4); }
    private int radiusY() { return Math.min(skills.size() > 5 ? 92 : 60, height / 2 - BOX_H - 14); }

    @Override public void mouseMoved(double x, double y) { pass(x, y); }
    @Override public void tick() { pass(minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()), minecraft.mouseHandler.getScaledYPos(minecraft.getWindow())); }

    /** The circle is wider than high, so directions are squeezed back before they are compared. */
    private void pass(double x, double y) {
        double dx = x - width / 2.0, dy = y - height / 2.0;
        if (dx * dx + dy * dy < DEAD_ZONE * DEAD_ZONE) return;
        pick = skills.get(at(dx / radiusX(), dy / radiusY(), skills.size()));
    }

    /** Which of several entries lies in a direction; the first is at the top, the rest follow clockwise. */
    static int at(double dx, double dy, int entries) { return Math.floorMod(Math.round(Math.atan2(dx, -dy) / (Math.PI * 2) * entries), entries); }

    /** Pushes the circle outwards on its diagonals, which leaves more room between the entries at the top and the bottom. */
    private static double bulge(double part) { return Math.signum(part) * Math.pow(Math.abs(part), 0.85); }

    @Override public boolean keyReleased(KeyEvent event) {
        if (!CultivationClient.ARTS[SpellArts.WHEEL].matches(event)) return super.keyReleased(event);
        confirm();
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (!CultivationClient.ARTS[SpellArts.WHEEL].matchesMouse(event)) return super.mouseReleased(event);
        confirm();
        return true;
    }

    private void confirm() {
        if (pick != null && usable(pick)) choose(pick);
        onClose();
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) { g.fill(0, 0, width, height, 0x70000000); }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        pass(mouseX, mouseY);
        int cx = width / 2, cy = height / 2;
        for (int i = 0; i < skills.size(); i++) {
            T skill = skills.get(i);
            double angle = i * Math.PI * 2 / skills.size();
            int x = cx + (int) Math.round(bulge(Math.sin(angle)) * radiusX()) - BOX_W / 2, y = cy - (int) Math.round(bulge(Math.cos(angle)) * radiusY()) - BOX_H / 2;
            int color = usable(skill) ? 0xFF000000 | color(skill) : GREY;
            g.fill(x, y, x + BOX_W, y + BOX_H, 0xC0101820);
            if (skill == pick) g.fill(x, y, x + BOX_W, y + BOX_H, 0x50000000 | color(skill));
            g.outline(x, y, BOX_W, BOX_H, skill == pick ? WHITE : color);
            var name = name(skill);
            float scale = Math.min(1, (BOX_W - 6) / (float) font.width(name));
            g.pose().pushMatrix();
            g.pose().translate(x + BOX_W / 2f, y + BOX_H / 2f);
            g.pose().scale(scale, scale);
            g.centeredText(font, name, 0, -4, skill == pick ? WHITE : color);
            g.pose().popMatrix();
        }
        T shown = pick == null ? current() : pick;
        if (shown == null) {
            g.centeredText(font, Component.translatable("cultivation.wheel.hint"), cx, cy - 4, GREY);
            return;
        }
        var lines = font.split(description(shown), 190);
        g.fill(cx - 100, cy - 15, cx + 100, cy + 5 + lines.size() * 10, 0xC0101820);
        g.centeredText(font, name(shown), cx, cy - 10, pick == null || !usable(pick) ? GREY : 0xFF7CFFB2);
        int y = cy + 3;
        for (var line : lines) {
            g.centeredText(font, line, cx, y, pick == null ? GREY : WHITE);
            y += 10;
        }
    }

    @Override public boolean isPauseScreen() { return false; }
}
