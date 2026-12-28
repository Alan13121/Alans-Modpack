package dev.alan.cultivation.client;

import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.sword.Growth;
import dev.alan.cultivation.sword.NativeSwordMenu;
import dev.alan.cultivation.sword.NativeSwords;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** The native sword: put one in or take it out, feed it others, and see how hard it hits. */
public final class NativeSwordScreen extends AbstractContainerScreen<NativeSwordMenu> {
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFF9AA5A8, GREEN = 0xFF7CFFB2, GOLD = 0xFFF0DC9A, RED = 0xFFFF7A6A, BLUE = 0xFF7FD4FF, FRAME = 0xFF4A7AA0;
    private static final int TEXT_X = 36, MOVES_Y = 86;
    private Button devour, sure, never, guard;
    /** The sword it would be a pity about, while the player is being asked. */
    private ItemStack asked = ItemStack.EMPTY;

    public NativeSwordScreen(NativeSwordMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, NativeSwordMenu.WIDTH, NativeSwordMenu.HEIGHT); }

    @Override protected void init() {
        super.init();
        devour = addRenderableWidget(Button.builder(Component.translatable("cultivation.native.devour"), b -> {
            if (NativeSwords.precious(menu.food())) asked = menu.food().copy();
            else send(NativeSwordMenu.DEVOUR);
            containerTick();
        }).bounds(leftPos + TEXT_X, topPos + NativeSwordMenu.FOOD_Y, 56, 16).build());
        sure = addRenderableWidget(Button.builder(Component.translatable("cultivation.native.sure"), b -> {
            asked = ItemStack.EMPTY;
            send(NativeSwordMenu.SURE);
            containerTick();
        }).bounds(leftPos + 34, topPos + 124, 78, 18).build());
        never = addRenderableWidget(Button.builder(Component.translatable("cultivation.native.never"), b -> {
            asked = ItemStack.EMPTY;
            containerTick();
        }).bounds(leftPos + 118, topPos + 124, 78, 18).build());
        guard = addRenderableWidget(Button.builder(Component.empty(), b -> send(NativeSwordMenu.GUARD)).bounds(leftPos + 12, topPos + MOVES_Y + 44, 76, 16).build());
        containerTick();
    }

    private void send(int id) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }

    @Override protected void containerTick() {
        super.containerTick();
        if (!asked.isEmpty() && (!menu.hungry() || !ItemStack.matches(asked, menu.food()))) asked = ItemStack.EMPTY;
        boolean asking = asking();
        devour.active = menu.hungry() && !asking;
        sure.visible = never.visible = asking;
        guard.visible = !asking && menu.usable() && Cultivations.progress(minecraft.player).realm() >= NativeSwords.GUARD_REALM;
        guard.setMessage(Component.translatable(minecraft.player.getAttachedOrElse(NativeSwords.UNGUARDED, false) ? "cultivation.native.guard.off" : "cultivation.native.guard.on"));
    }

    public boolean asking() { return !asked.isEmpty(); }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractBackground(g, mx, my, delta);
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF121A24);
        g.outline(x, y, imageWidth, imageHeight, FRAME);
        for (int i = 0; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF0A0F16);
            g.outline(x + slot.x - 1, y + slot.y - 1, 18, 18, i == NativeSwordMenu.NATIVE ? GOLD : i < NativeSwordMenu.SLOTS ? FRAME : 0xFF35424E);
        }
        g.fill(x + 8, y + 66, x + imageWidth - 8, y + 67, 0xFF35424E);
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        g.text(font, title, 8, 7, GOLD, false);
        ItemStack sword = menu.sword();
        int intent = Cultivations.progress(minecraft.player).mastery();
        if (!menu.usable()) {
            g.textWithWordWrap(font, Component.translatable("cultivation.native.unusable"), TEXT_X, 22, imageWidth - TEXT_X - 8, RED, false);
        } else if (sword.isEmpty()) g.text(font, Component.translatable("cultivation.native.empty"), TEXT_X, 26, GREY, false);
        else {
            g.text(font, sword.getHoverName(), TEXT_X, 21, WHITE, false);
            g.text(font, Component.translatable("cultivation.native.damage", number("%.1f", NativeSwords.damage(minecraft.player, sword))), TEXT_X, 32, GREEN, false);
        }
        if (!sword.isEmpty()) {
            int devoured = NativeSwords.devoured(sword), missing = Growth.missing(devoured);
            g.text(font, Component.translatable("cultivation.native.devoured", devoured), 98, NativeSwordMenu.FOOD_Y, WHITE, false);
            g.text(font, missing > 0 ? Component.translatable("cultivation.native.next_look", missing) : Component.translatable("cultivation.native.last_look"), 98, NativeSwordMenu.FOOD_Y + 10, GREY, false);
        }
        if (asking()) {
            g.textWithWordWrap(font, Component.translatable("cultivation.native.ask", asked.getHoverName()), 12, 76, imageWidth - 24, GOLD, false);
            return;
        }
        if (!menu.usable()) return;
        g.text(font, Component.translatable("cultivation.native.factor", intent, number("%.2f", NativeSwords.factor(minecraft.player))), 12, 72, BLUE, false);
        move(g, 0, 0, Component.translatable("cultivation.native.steering", CultivationClient.ARTS[NativeSwords.KEY].getTranslatedKeyMessage()));
        move(g, 1, NativeSwords.PIERCING_REALM, Component.translatable("cultivation.native.piercing"));
        move(g, 2, NativeSwords.GUARD_REALM, Component.translatable("cultivation.native.guarding"));
    }

    private void move(GuiGraphicsExtractor g, int row, int realm, Component text) {
        boolean learned = Cultivations.progress(minecraft.player).realm() >= realm;
        var line = learned ? text : Component.translatable("cultivation.native.locked", text, Component.translatable(Cultivations.path(minecraft.player).realms().get(realm).translationKey()));
        g.text(font, line, 12, MOVES_Y + row * 16, learned ? GREEN : GREY, false);
    }

    private static String number(String format, double value) { return String.format(Locale.ROOT, format, value); }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        // What it would be like afterwards.
        if (menu.hungry() && (devour.isHovered() || sure.visible && sure.isHovered()))
            g.setComponentTooltipForNextFrame(font, getTooltipFromItem(minecraft, NativeSwords.devour(menu.sword(), menu.food())), mx, my);
    }
}
