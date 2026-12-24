package dev.alan.cultivation.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.array.ArrayMenu;
import dev.alan.cultivation.array.ArrayState;
import dev.alan.cultivation.array.ArrayTravel;
import dev.alan.cultivation.array.ArrayType;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** The array plate: seven kinds to choose from, three slots, the energy and what the array does; for teleport arrays where it leads. */
public final class ArrayScreen extends AbstractContainerScreen<ArrayMenu> {
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFF9AA5A8, RED = 0xFFFF7A6A, GREEN = 0xFF7CFFB2, GOLD = 0xFFF0DC9A, FRAME = 0xFF4A7A8C;
    private static final int LEFT = 12, BAR_W = 206, BAR_Y = 93, TEXT_Y = 118, ROWS = 3, ROW_H = 11;
    private static final String[] SLOTS = {"eye", "stones", "gathering_slot"};
    private final Map<ArrayType, Button> kinds = new EnumMap<>(ArrayType.class);
    private int scroll;

    public ArrayScreen(ArrayMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, ArrayMenu.WIDTH, ArrayMenu.HEIGHT); }

    @Override protected void init() {
        super.init();
        for (ArrayType type : ArrayType.values()) {
            int i = type.ordinal(), row = i / 4;
            kinds.put(type, addRenderableWidget(Button.builder(Component.translatable(type.translationKey()), b -> send(i))
                .bounds(leftPos + LEFT + i % 4 * 52, topPos + 20 + row * 18, 50, 16).build()));
        }
        containerTick();
    }

    @Override protected void containerTick() {
        super.containerTick();
        kinds.forEach((type, button) -> button.active = type != menu.type());
        scroll = Math.clamp(scroll, 0, Math.max(0, menu.places().size() - ROWS));
    }

    private void send(int id) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }

    private boolean choosing() { return menu.type() == ArrayType.TELEPORT && menu.star() > 0 && !menu.places().isEmpty(); }

    /** Index of the destination under the mouse, or -1. */
    private int rowAt(double mx, double my) {
        double dx = mx - leftPos - LEFT, dy = my - topPos - TEXT_Y;
        if (!choosing() || dx < 0 || dx >= BAR_W || dy < 0 || dy >= ROWS * ROW_H) return -1;
        int index = scroll + (int) dy / ROW_H;
        return index < menu.places().size() ? index : -1;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int row = event.button() == InputConstants.MOUSE_BUTTON_LEFT ? rowAt(event.x(), event.y()) : -1;
        if (row < 0) return super.mouseClicked(event, doubleClick);
        send(ArrayMenu.PLACE + row);
        return true;
    }

    @Override public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (!choosing()) return super.mouseScrolled(mx, my, dx, dy);
        scroll = Math.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, menu.places().size() - ROWS));
        return true;
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractBackground(g, mx, my, delta);
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF151C24);
        g.outline(x, y, imageWidth, imageHeight, FRAME);
        for (int i = 0; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF0B1016);
            g.outline(x + slot.x - 1, y + slot.y - 1, 18, 18, i < SLOTS.length ? FRAME : 0xFF3A4650);
        }
        int color = 0xFF000000 | menu.type().color;
        g.fill(x + LEFT, y + BAR_Y, x + LEFT + BAR_W, y + BAR_Y + 8, 0xFF0B1016);
        g.fill(x + LEFT, y + BAR_Y, x + LEFT + BAR_W * menu.qi() / ArrayMenu.SCALE, y + BAR_Y + 8, color);
        // Work on the next star runs along the bottom of the same bar.
        if (menu.riseStar() > 0) g.fill(x + LEFT, y + BAR_Y + 5, x + LEFT + BAR_W * menu.rise() / ArrayMenu.SCALE, y + BAR_Y + 8, GOLD);
        g.outline(x + LEFT - 1, y + BAR_Y - 1, BAR_W + 2, 10, FRAME);
        int hovered = rowAt(mx, my);
        if (hovered >= 0) g.fill(x + LEFT, y + TEXT_Y + (hovered - scroll) * ROW_H, x + LEFT + BAR_W, y + TEXT_Y + (hovered - scroll + 1) * ROW_H, 0xFF26384A);
    }

    private static int percent(int thousandths) { return thousandths == 0 ? 0 : Math.max(1, thousandths / 10); }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        g.text(font, title, 8, 7, GOLD, false);
        int[] at = {ArrayMenu.EYE_X, ArrayMenu.STONE_X, ArrayMenu.GATHERING_X};
        for (int i = 0; i < SLOTS.length; i++) g.text(font, Component.translatable("cultivation.array." + SLOTS[i]), at[i] + 21, ArrayMenu.SLOT_Y + 4, WHITE, false);
        int star = menu.star();
        ArrayType type = menu.type();
        Component name = Component.translatable(type.translationKey());
        g.text(font, star == 0 ? Component.translatable("cultivation.array.unformed", name) : Component.translatable("cultivation.array.name", Component.translatable("cultivation.array.star", star), name, ArrayType.radius(star)),
            LEFT, 81, star == 0 ? GREY : 0xFF000000 | type.color, false);
        g.text(font, status(), LEFT, 105, menu.gatheringTooWeak() || star > 0 && menu.qi() == 0 ? RED : menu.permanent() ? GREEN : WHITE, false);
        if (choosing()) {
            for (int i = 0; i < ROWS && scroll + i < menu.places().size(); i++) {
                var place = menu.places().get(scroll + i);
                boolean joined = scroll + i == menu.joined();
                g.text(font, Component.literal(joined ? "◆ " : "◇ ").append(describe(place)), LEFT + 2, TEXT_Y + 2 + i * ROW_H, joined ? GREEN : WHITE, false);
            }
            return;
        }
        Component text = star == 0 ? Component.translatable("cultivation.array.hint")
            : Component.translatable(type == ArrayType.TELEPORT ? "cultivation.array.no_places" : type.translationKey() + ".effect." + star);
        g.textWithWordWrap(font, text, LEFT, TEXT_Y, BAR_W, star == 0 ? GREY : WHITE, false);
    }

    private Component status() {
        if (menu.riseStar() > 0) return Component.translatable("cultivation.array.rising", Component.translatable("cultivation.array.star", menu.riseStar()), percent(menu.rise()));
        if (menu.star() == 0) return Component.translatable("cultivation.array.no_qi");
        if (menu.permanent()) return Component.translatable("cultivation.array.permanent", percent(menu.qi()));
        if (menu.gatheringTooWeak()) return Component.translatable("cultivation.array.too_weak", percent(menu.qi()));
        if (menu.qi() == 0) return Component.translatable("cultivation.array.resting");
        int minutes = (int) ((long) menu.qi() * ArrayState.FULL / ArrayMenu.SCALE / 1200);
        return Component.translatable("cultivation.array.left", percent(menu.qi()), minutes / 60, minutes % 60);
    }

    private static Component describe(ArrayTravel.Place place) {
        var pos = place.pos().pos();
        return Component.translatable("cultivation.array.place", Component.translatable("cultivation.array.star", place.star()),
            Component.translatableWithFallback("dimension." + place.pos().dimension().identifier().toLanguageKey(), place.pos().dimension().identifier().getPath()), pos.getX(), pos.getY(), pos.getZ());
    }
}
