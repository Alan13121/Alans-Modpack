package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.sword.SwordIntent;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Bottom-right: realm with its progress bar, and which arts are switched on. Shapeshift's form line owns the bottom-left. */
final class CultivationHud {
    private static final int BAR = 90;
    private CultivationHud() {}

    static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return;
        var path = Cultivations.path(mc.player);
        if (path == null) return;
        var progress = Cultivations.progress(mc.player);
        var line = Component.translatable("cultivation.hud.line", Component.translatable(path.translationKey()), Cultivations.title(mc.player));
        int right = g.guiWidth() - 4, y = g.guiHeight() - 6;
        // In a narrow window the line would run into the hotbar and the food bar: sit above them.
        if (right - Math.max(BAR, mc.font.width(line)) < g.guiWidth() / 2 + 96) y -= 52;
        int need = progress.realm(path.realms()).need();
        bar(g, right - BAR, y, BAR, 2, progress.cultivation() / (float) need, 0xFF7FD4FF);
        y -= 11;
        right(g, line, right, y, 0xFFFFFFFF);
        if (path != CultivationMod.SWORD) return;
        int active = mc.player.getAttachedOrElse(CultivationMod.ACTIVE_ARTS, 0);
        for (SwordIntent layer : SwordIntent.values()) {
            if (layer.slot < 0 || !layer.learned(progress.mastery())) continue;
            boolean on = (active >> layer.slot & 1) != 0;
            y -= 10;
            right(g, Component.literal("[").append(CultivationClient.ARTS[layer.slot].getTranslatedKeyMessage()).append("] ")
                .append(Component.translatable(layer.translationKey())), right, y, on ? 0xFF7CFFB2 : 0xFF9A9A9A);
        }
    }

    static void bar(GuiGraphicsExtractor g, int x, int y, int width, int height, float share, int color) {
        g.fill(x, y, x + width, y + height, 0x90000000);
        g.fill(x, y, x + Math.round(width * Math.clamp(share, 0f, 1f)), y + height, color);
    }

    private static void right(GuiGraphicsExtractor g, Component text, int right, int y, int color) {
        var font = Minecraft.getInstance().font;
        g.text(font, text, right - font.width(text), y, color, true);
    }
}
