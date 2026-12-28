package dev.alan.cultivation.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.bag.BagMenu;
import dev.alan.cultivation.client.mixin.SlotAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** A storage bag: scrolls through its places, searches them, tidies up and switches the refilling of the hand. */
public final class StorageBagScreen extends AbstractContainerScreen<BagMenu> {
    private static final int GOLD = 0xFFF0DC9A, GREY = 0xFF9AA5A8, FRAME = 0xFF4A7A8C, BAR_X = BagMenu.LEFT + BagMenu.COLUMNS * 18 + 3, BAR_W = 8;
    private final CloseKey closeKey = new CloseKey(CultivationClient.BAG);
    private final int rows;
    private EditBox search;
    private Button refill;
    /** Slot numbers in the order they are shown. */
    private List<Integer> found = new ArrayList<>();
    private int scroll;
    private boolean dragging;
    /** After tidying up the new order arrives a little later. */
    private int searchAgain;

    public StorageBagScreen(BagMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, BagMenu.WIDTH, BagMenu.height(menu.tier));
        rows = BagMenu.rows(menu.tier);
        inventoryLabelY = BagMenu.inventoryTop(menu.tier) - 10;
    }

    @Override protected void init() {
        super.init();
        String text = search == null ? "" : search.getValue();
        search = new EditBox(font, leftPos + 8, topPos + 17, 84, 14, Component.translatable("cultivation.bag.search"));
        search.setHint(Component.translatable("cultivation.bag.search"));
        search.setMaxLength(60);
        search.setValue(text);
        search.setResponder(t -> find());
        addRenderableWidget(search);
        addRenderableWidget(Button.builder(Component.translatable("cultivation.bag.sort"), b -> {
            send(BagMenu.SORT);
            searchAgain = 10;
        }).bounds(leftPos + 95, topPos + 16, 34, 16).build());
        refill = addRenderableWidget(Button.builder(Component.empty(), b -> send(BagMenu.REFILL)).bounds(leftPos + 131, topPos + 16, 51, 16)
            .tooltip(Tooltip.create(Component.translatable("cultivation.bag.refill.hint"))).build());
        containerTick();
        find();
    }

    private void send(int button) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button); }

    @Override protected void containerTick() {
        super.containerTick();
        refill.setMessage(Component.translatable(menu.refills() ? "cultivation.bag.refill.on" : "cultivation.bag.refill.off"));
        if (searchAgain > 0 && --searchAgain % 5 == 0 && !search.getValue().isBlank()) find();
    }

    /** Works out what to show. Not repeated when something is taken, so nothing moves under the mouse. */
    private void find() {
        String query = search.getValue().strip().toLowerCase(Locale.ROOT);
        var result = new ArrayList<Integer>();
        for (int i = 0; i < menu.tier.size; i++) if (query.isEmpty() || matches(menu.slots.get(i).getItem(), query)) result.add(i);
        found = result;
        scrollTo(scroll);
    }

    private static boolean matches(ItemStack stack, String query) {
        return !stack.isEmpty() && (stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(query) || BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains(query));
    }

    private int maxScroll() { return Math.max(0, (found.size() + BagMenu.COLUMNS - 1) / BagMenu.COLUMNS - rows); }

    private void scrollTo(int row) {
        scroll = Math.clamp(row, 0, maxScroll());
        for (int i = 0; i < menu.tier.size; i++) ((BagMenu.BagSlot) menu.slots.get(i)).shown = false;
        for (int at = 0; at < rows * BagMenu.COLUMNS; at++) {
            int index = scroll * BagMenu.COLUMNS + at;
            if (index >= found.size()) break;
            var slot = (BagMenu.BagSlot) menu.slots.get(found.get(index));
            slot.shown = true;
            var place = (SlotAccessor) (Object) slot;
            place.cultivation$setX(BagMenu.LEFT + at % BagMenu.COLUMNS * 18);
            place.cultivation$setY(BagMenu.TOP + at / BagMenu.COLUMNS * 18);
        }
    }

    private int barHeight() { return rows * 18; }
    private int knob() { return Math.max(12, barHeight() * rows / (maxScroll() + rows)); }

    private boolean onBar(double mx, double my) {
        double x = mx - leftPos - BAR_X, y = my - topPos - BagMenu.TOP;
        return maxScroll() > 0 && x >= 0 && x < BAR_W && y >= 0 && y < barHeight();
    }

    private void drag(double my) { scrollTo((int) Math.round((my - topPos - BagMenu.TOP - knob() / 2.0) / (barHeight() - knob()) * maxScroll())); }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && onBar(event.x(), event.y())) {
            dragging = true;
            drag(event.y());
            return true;
        }
        // Clicking anywhere else ends the typing, so the keys work again.
        if (!search.isMouseOver(event.x(), event.y())) {
            search.setFocused(false);
            setFocused(null);
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        drag(event.y());
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (!dragging) return super.mouseReleased(event);
        dragging = false;
        return true;
    }

    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (mx < leftPos || mx >= leftPos + imageWidth || my < topPos + BagMenu.TOP || my >= topPos + BagMenu.TOP + barHeight() || maxScroll() == 0) return super.mouseScrolled(mx, my, dx, dy);
        scrollTo(scroll - (int) Math.signum(dy));
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (search.isFocused() && !event.isEscape()) return search.keyPressed(event) || search.canConsumeInput();
        return closeKey.pressed(event) || super.keyPressed(event);
    }

    @Override public boolean keyReleased(KeyEvent event) {
        if (!closeKey.released(event)) return super.keyReleased(event);
        onClose();
        return true;
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractBackground(g, mx, my, delta);
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF151C24);
        g.outline(x, y, imageWidth, imageHeight, FRAME);
        for (var slot : menu.slots) {
            if (!slot.isActive()) continue;
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF0B1016);
            g.outline(x + slot.x - 1, y + slot.y - 1, 18, 18, 0xFF3A4650);
        }
        if (maxScroll() == 0) return;
        int top = y + BagMenu.TOP, at = top + (barHeight() - knob()) * scroll / maxScroll();
        g.fill(x + BAR_X, top, x + BAR_X + BAR_W, top + barHeight(), 0xFF0B1016);
        g.fill(x + BAR_X + 1, at, x + BAR_X + BAR_W - 1, at + knob(), dragging ? GOLD : FRAME);
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        g.text(font, title, 8, 5, GOLD, false);
        int used = 0;
        for (int i = 0; i < menu.tier.size; i++) if (menu.slots.get(i).hasItem()) used++;
        String room = used + " / " + menu.tier.size;
        g.text(font, room, imageWidth - 8 - font.width(room), 5, GREY, false);
        g.text(font, playerInventoryTitle, 8, inventoryLabelY, GREY, false);
        if (found.isEmpty()) g.text(font, Component.translatable("cultivation.bag.no_match"), 10, BagMenu.TOP + 5, GREY, false);
    }
}
