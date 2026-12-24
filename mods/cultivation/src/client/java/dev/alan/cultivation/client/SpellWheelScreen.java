package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.spell.SpellArts;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The five elements in a circle, open while the wheel key is held. Moving over one element picks its spell, moving on to a
 * second one picks their combination, going back to the first drops the second. Letting go confirms.
 */
public final class SpellWheelScreen extends Screen {
    private static final int RADIUS = 64, DEAD_ZONE = 24, BOX_W = 80, BOX_H = 30;
    private static final int GREY = 0xFF8A8A8A, WHITE = 0xFFFFFFFF;
    /** Elements passed over, oldest first; at most two. */
    private final List<Element> picks = new ArrayList<>();

    public SpellWheelScreen() { super(Component.translatable("cultivation.wheel.title")); }

    @Override public void mouseMoved(double x, double y) { pass(x, y); }

    /** Frames can be further apart than a quick flick over an element, so every tick looks too. */
    @Override public void tick() { pass(minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()), minecraft.mouseHandler.getScaledYPos(minecraft.getWindow())); }

    private void pass(double x, double y) {
        Element over = at(x - width / 2.0, y - height / 2.0);
        if (over != null) pick(picks, over, combos());
    }

    private boolean combos() { return Cultivations.progress(minecraft.player).realm() >= Spell.COMBO_REALM; }

    /** The element in a direction from the middle; null close to it. The first one is at the top, the rest follow clockwise. */
    static @Nullable Element at(double dx, double dy) {
        if (dx * dx + dy * dy < DEAD_ZONE * DEAD_ZONE) return null;
        double turn = Math.atan2(dx, -dy) / (Math.PI * 2);
        return Element.values()[Math.floorMod(Math.round(turn * 5), 5)];
    }

    static void pick(List<Element> picks, Element over, boolean combos) {
        if (!picks.isEmpty() && picks.getLast() == over) return;
        if (!combos || picks.size() == 2 && picks.getFirst() == over) picks.clear();
        else if (picks.size() == 2) picks.removeFirst();
        picks.add(over);
    }

    private @Nullable Spell choice() { return picks.isEmpty() ? null : Spell.of(picks.getFirst(), picks.size() == 2 ? picks.get(1) : null); }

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
        Spell spell = choice();
        if (spell != null && SpellArts.learned(minecraft.player, spell)) ClientPlayNetworking.send(new CultivationPayloads.SelectSpell(spell));
        onClose();
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) { g.fill(0, 0, width, height, 0x70000000); }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        // The game swallows the first movement after a screen opens, so the resting place counts as well.
        pass(mouseX, mouseY);
        var book = SpellArts.book(minecraft.player);
        int cx = width / 2, cy = height / 2;
        for (Element element : Element.values()) {
            double angle = element.ordinal() * Math.PI * 2 / 5;
            int x = cx + (int) Math.round(Math.sin(angle) * RADIUS * 1.5) - BOX_W / 2, y = cy - (int) Math.round(Math.cos(angle) * RADIUS) - BOX_H / 2;
            Spell spell = Spell.of(element, null);
            boolean learned = SpellArts.learned(minecraft.player, spell), picked = picks.contains(element);
            int color = 0xFF000000 | element.color;
            g.fill(x, y, x + BOX_W, y + BOX_H, picked ? 0xE0203040 : 0xC0101820);
            if (picked) g.fill(x, y, x + BOX_W, y + BOX_H, 0x50000000 | element.color);
            g.outline(x, y, BOX_W, BOX_H, learned ? color : 0xFF505050);
            if (picked) g.outline(x - 1, y - 1, BOX_W + 2, BOX_H + 2, WHITE);
            g.centeredText(font, Component.translatable(element.translationKey()), x + BOX_W / 2, y + 5, learned ? color : GREY);
            g.centeredText(font, learned || book.gathered(element) ? Component.translatable(spell.translationKey())
                : Component.literal(book.energy(element) + "/" + Element.LEARN), x + BOX_W / 2, y + 17, learned ? WHITE : GREY);
        }
        Spell choice = choice();
        int line = Math.max(2, cy - RADIUS - BOX_H / 2 - 16);
        if (choice == null) {
            var current = book.selected().filter(s -> SpellArts.learned(minecraft.player, s));
            current.ifPresent(s -> g.centeredText(font, Component.translatable(s.translationKey()), cx, cy - 4, GREY));
            g.centeredText(font, Component.translatable(combos() ? "cultivation.wheel.hint_combo" : "cultivation.wheel.hint"), cx, line, GREY);
            return;
        }
        boolean learned = SpellArts.learned(minecraft.player, choice);
        g.centeredText(font, Component.translatable(choice.translationKey()), cx, cy - 4, learned ? 0xFF7CFFB2 : GREY);
        g.centeredText(font, Component.translatable(learned ? choice.translationKey() + ".desc" : "cultivation.wheel.locked"), cx, line, learned ? WHITE : GREY);
    }

    @Override public boolean isPauseScreen() { return false; }
}
