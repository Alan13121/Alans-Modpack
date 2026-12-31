package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.client.ArtBook.Square;
import dev.alan.cultivation.client.ArtBook.State;
import java.util.List;
import java.util.function.IntSupplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Bottom-left, below the chat: a wooden plaque with the realm and one square per art. An art's name only shows for a moment,
 * after its key was pressed or when it is new there.
 */
public final class ArtPlaque {
    private static final int DARK = 0xFF2A1A10, LIGHT = 0xFF8A6239, WOOD = 0xF05B3B22, HOLE = 0xFF20130B, JADE = 0xFF5CF2E0, GOLD = 0xFFFFD24A, CREAM = 0xFFF4EAD2;
    private static final int ICON = 16, STEP = 19, PAD = 3, MARGIN = 2, NARROWEST = 100, HEADER = 17, ROW = 20;
    /** From the middle of the screen: half the hotbar, and what may be beside it, the off hand or the attack indicator. */
    private static final int HOTBAR = 91, BESIDE = 29;
    private static final long SHOWN = 2000;

    /** Height above the bottom edge that is taken, for other mods' lines in the same corner. */
    private static int taken;
    private static List<Square> before = List.of();
    private static @Nullable Object path;
    private static @Nullable String named;
    private static long until;
    private static @Nullable Component tag;
    private static int tagX, tagY;
    private ArtPlaque() {}

    /** Spectators have no hotbar, and what follows it is not even asked to draw nothing. */
    static void register() {
        FabricLoader.getInstance().getObjectShare().put("cultivation:plaque", (IntSupplier) () -> Minecraft.getInstance().player == null || Minecraft.getInstance().player.isSpectator() ? 0 : taken);
    }

    /** The name above the plaque, or null. */
    public static @Nullable Component named() { return tag; }

    static void hide() {
        taken = 0;
        tag = null;
    }

    /** Someone presses a key: the art it belongs to says its name. */
    static void pressed(KeyMapping key) {
        for (Square square : before) if (square.key() == key) name(square);
    }

    private static void name(Square square) {
        named = square.icon();
        until = Util.getMillis() + SHOWN;
    }

    /** @param folded only the realm: in another form there are no arts */
    static void extract(GuiGraphicsExtractor g, Object owner, Component title, float share, List<Square> squares, boolean folded) {
        var mc = Minecraft.getInstance();
        if (owner.equals(path)) {
            for (Square square : squares) if (before.stream().noneMatch(old -> old.icon().equals(square.icon()))) name(square);
        } else named = null;
        path = owner;
        before = squares;
        var shown = folded ? List.<Square>of() : squares;

        int width = Math.max(NARROWEST, shown.size() * STEP - (STEP - ICON - 2) + 2 * PAD), height = HEADER + (shown.isEmpty() ? 0 : ROW);
        int room = g.guiWidth() / 2 - HOTBAR - 2 * MARGIN;
        // Where it would get too small to read, it uses the empty place of the off hand.
        if (room - BESIDE >= width || !mc.player.getOffhandItem().isEmpty()) room -= BESIDE;
        float scale = Math.min(1, room / (float) width);
        int below = FabricLoader.getInstance().getObjectShare().get("atlas:minimap") instanceof IntSupplier map ? map.getAsInt() : 0;
        int top = g.guiHeight() - below - MARGIN - Math.round(height * scale);
        taken = g.guiHeight() - top;
        tag = null;
        // The chat's own line and what is being typed are in this place.
        if (mc.gui.screen() instanceof ChatScreen) return;
        g.pose().pushMatrix();
        g.pose().translate(MARGIN, top);
        g.pose().scale(scale, scale);
        board(g, 0, 0, width, height);
        fitted(g, title, PAD + 1, PAD, width - 2 * PAD - 2, CREAM);
        g.fill(PAD, PAD + 9, width - PAD, PAD + 12, DARK);
        g.fill(PAD, PAD + 9, PAD + Math.round((width - 2 * PAD) * Math.clamp(share, 0f, 1f)), PAD + 12, 0xFF7FD4FF);
        int x = PAD + 1, y = HEADER;
        for (Square square : shown) {
            square(g, x, y, square.icon(), square.state() == State.ON, square.chosen(), square.state() == State.OFF ? 0xFFA8A8A8 : 0xFFFFFFFF);
            if (square.key() != null) letter(g, square.key().getTranslatedKeyMessage(), x + ICON, y + ICON, scale);
            if (square.icon().equals(named) && Util.getMillis() < until) {
                tag = square.name();
                tagX = MARGIN;
                tagY = top - 15;
            }
            x += STEP;
        }
        g.pose().popMatrix();
    }

    /** Over the chat, whose newest line is where the name goes. */
    static void name(GuiGraphicsExtractor g) {
        if (tag == null) return;
        var font = Minecraft.getInstance().font;
        g.nextStratum();
        board(g, tagX, tagY, font.width(tag) + 9, 14);
        g.text(font, tag, tagX + 5, tagY + 3, CREAM, true);
    }

    private static void board(GuiGraphicsExtractor g, int x, int y, int width, int height) {
        g.fill(x, y, x + width, y + height, DARK);
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, LIGHT);
        g.fill(x + 2, y + 2, x + width - 2, y + height - 2, DARK);
        g.fill(x + 2, y + 2, x + width - 2, y + height - 2, WOOD);
    }

    /** One art: glowing while it is on, in a golden frame when the wheel points at it. */
    static void square(GuiGraphicsExtractor g, int x, int y, String icon, boolean on, boolean chosen, int tint) {
        g.fill(x - 1, y - 1, x + ICON + 1, y + ICON + 1, on ? JADE : chosen ? GOLD : DARK);
        g.fill(x, y, x + ICON, y + ICON, HOLE);
        if (on) g.fill(x, y, x + ICON, y + ICON, 0x7030C8B8);
        picture(g, x, y, ICON, icon, tint);
        if (on && chosen) g.outline(x, y, ICON, ICON, GOLD);
    }

    static void picture(GuiGraphicsExtractor g, int x, int y, int size, String icon, int tint) {
        g.blit(RenderPipelines.GUI_TEXTURED, CultivationMod.id("textures/gui/art/" + icon + ".png"), x, y, 0, 0, size, size, 64, 64, 64, 64, tint);
    }

    /** The key in the lower right corner. Its pixels are whole screen pixels, or small letters get crooked. */
    private static void letter(GuiGraphicsExtractor g, Component key, int right, int bottom, float outer) {
        var mc = Minecraft.getInstance();
        int width = mc.font.width(key);
        double gui = mc.getWindow().getGuiScale() * outer;
        float scale = (float) (Math.max(1, Math.round(gui * 0.6)) / gui);
        // Keys with long names, such as a mouse button's.
        if (width * scale > ICON - 1) scale = (ICON - 1) / (float) width;
        g.pose().pushMatrix();
        g.pose().translate(right - (width + 1) * scale, bottom - 9 * scale);
        g.pose().scale(scale, scale);
        g.fill(0, 0, width + 1, 9, 0xB0000000);
        g.text(mc.font, key, 1, 1, 0xFFFFFFFF, false);
        g.pose().popMatrix();
    }

    private static void fitted(GuiGraphicsExtractor g, Component text, int x, int y, int room, int color) {
        var font = Minecraft.getInstance().font;
        float scale = Math.min(1, room / (float) Math.max(1, font.width(text)));
        g.pose().pushMatrix();
        g.pose().translate(x, y + (1 - scale) * 4);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color, true);
        g.pose().popMatrix();
    }
}
