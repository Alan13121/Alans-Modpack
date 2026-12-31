package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.sword.NativeSwords;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** The plaque with realm and arts, the meter of the great move, and the way back for a wandering soul. */
final class CultivationHud {
    private CultivationHud() {}

    static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        ArtPlaque.hide();
        if (mc.player == null || mc.player.isSpectator()) return;
        var path = Cultivations.path(mc.player);
        if (path == null) {
            // A fresh avatar has nothing to show yet but the way on.
            if (Avatar.active(mc.player)) ArtPlaque.extract(g, "none", Component.translatable("cultivation.hud.avatar_choose", CultivationClient.MENU.getTranslatedKeyMessage()), 0, List.of(), true);
            return;
        }
        charge(g, NativeSwords.meter(mc.player), delta.getGameTimeDeltaPartialTick(false));
        var progress = Cultivations.progress(mc.player);
        Component title = Cultivations.title(mc.player);
        if (Avatar.active(mc.player)) title = Component.translatable("cultivation.hud.avatar", title);
        ArtPlaque.extract(g, path.id(), title, progress.cultivation() / (float) progress.realm(path.realms()).need(), ArtBook.squares(mc.player), ShapeshiftLink.transformed(mc.player));
    }

    static void name(GuiGraphicsExtractor g, DeltaTracker delta) { ArtPlaque.name(g); }

    /** Below the crosshair: how far the sky-splitting blow is. Full, it flashes, turns gold, and says what to do. */
    private static void charge(GuiGraphicsExtractor g, int meter, float partial) {
        if (meter <= 0) return;
        // Low enough for the game's own attack indicator to fit in between.
        int width = 82, x = (g.guiWidth() - width) / 2, y = g.guiHeight() / 2 + 20;
        boolean full = meter >= NativeSwords.METER;
        boolean flash = full && meter < NativeSwords.METER + NativeSwords.FLASH;
        int color = flash ? 0xFFFFFFFF : full ? 0xFFFFC83D : 0xFF7FD4FF;
        g.fill(x - 1, y - 1, x + width + 1, y + 6, full ? color : 0xFF000000);
        bar(g, x, y, width, 5, full ? 1 : (meter - 1 + partial) / (NativeSwords.METER - 1), color);
        if (full) g.centeredText(Minecraft.getInstance().font, Component.translatable("cultivation.hud.cleave_ready", CultivationClient.ARTS[NativeSwords.GREAT_KEY].getTranslatedKeyMessage()), g.guiWidth() / 2, y + 10, color);
    }

    /** "Sword · Foundation, middle stage", marked when it is the avatar's. */
    static Component line(Player player, Path path) {
        var line = Component.translatable("cultivation.hud.line", Component.translatable(path.translationKey()), Cultivations.title(player));
        return Avatar.active(player) ? Component.translatable("cultivation.hud.avatar", line) : line;
    }

    /** How to get back into the body. A layer of its own: spectators have no hotbar for the other one to follow. */
    static void soul(GuiGraphicsExtractor g, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        // Other paths have other arts in that place.
        if (mc.player == null || !mc.player.isSpectator() || (mc.player.getAttachedOrElse(CultivationMod.ACTIVE_ARTS, 0) >> SpellArts.SOUL & 1) == 0) return;
        g.centeredText(mc.font, Component.translatable("cultivation.hud.soul", CultivationClient.ARTS[SpellArts.SOUL].getTranslatedKeyMessage()), g.guiWidth() / 2, g.guiHeight() - 40, 0xFFB8E8FF);
    }

    static void bar(GuiGraphicsExtractor g, int x, int y, int width, int height, float share, int color) {
        g.fill(x, y, x + width, y + height, 0x90000000);
        g.fill(x, y, x + Math.round(width * Math.clamp(share, 0f, 1f)), y + height, color);
    }
}
