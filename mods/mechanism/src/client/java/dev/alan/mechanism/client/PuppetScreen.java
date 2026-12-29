package dev.alan.mechanism.client;

import dev.alan.mechanism.Craft;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Look;
import dev.alan.mechanism.Order;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.PuppetMenu;
import dev.alan.mechanism.Puppets;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** What a puppet does, what keeps it from it, what it carries, and what it should do. */
public final class PuppetScreen extends AbstractContainerScreen<PuppetMenu> {
    private static final int RED = 0xFFB03A28, HOLE = 0x38806030, EDGE = 0x60806030, LIST_X = PuppetMenu.PACK_X;
    private Payloads.@Nullable Report report;

    public PuppetScreen(PuppetMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, PuppetMenu.WIDTH, PuppetMenu.HEIGHT); }

    void report(Payloads.Report report) {
        if (report.menu() != menu.containerId) return;
        boolean same = this.report != null && this.report.order().equals(report.order()) && this.report.doing().equals(report.doing());
        this.report = report;
        if (!same) rebuildWidgets();
    }

    /** What it says, once the server has told. */
    public Payloads.@Nullable Report report() { return report; }

    private Look look() { return menu.puppet() == null ? Look.PLAIN : menu.puppet().look(); }
    private void send(int button) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button); }

    private Slat button(int x, int y, int wide, int high, Component text, String hint, Runnable press) {
        var button = addRenderableWidget(new Slat(leftPos + x, topPos + y, wide, high, text, press));
        button.setTooltip(Tooltip.create(Component.translatable(hint)));
        return button;
    }

    @Override protected void init() {
        super.init();
        if (report == null) return;
        Order order = report.order();
        Craft craft = look().craft();
        boolean idle = order.rest() || report.doing().equals(Component.translatable("mechanism.doing.done"));
        button(8, 54, 36, 18, Component.translatable(idle ? "mechanism.puppet.start" : "mechanism.puppet.stop"), "mechanism.puppet.rest.hint", () -> send(PuppetMenu.REST));
        if (craft == Craft.DIG) button(46, 54, 62, 18, Component.translatable(order.ores() ? "mechanism.puppet.ores" : "mechanism.puppet.everything"), "mechanism.puppet.ores.hint", () -> send(PuppetMenu.ORES));
        if (craft == Craft.CARRY) button(46, 54, 62, 18, Component.translatable(order.follow() ? "mechanism.puppet.follow" : "mechanism.puppet.between"), "mechanism.puppet.follow.hint", () -> send(PuppetMenu.FOLLOW));
        button(110, 54, 36, 18, Component.translatable("mechanism.puppet.change"), "mechanism.puppet.change.hint", () -> {
            var puppet = menu.puppet();
            onClose();
            if (puppet != null) minecraft.gui.setScreen(new BenchScreen(puppet));
        });
        button(148, 54, 34, 18, Component.translatable("mechanism.puppet.show"), "mechanism.puppet.show.hint", () -> {
            Warrant.show(order);
            onClose();
        }).active = order.area().isPresent() || order.depot().isPresent() || order.from().isPresent();
        if (order.depot().isPresent()) button(172, 41, 10, 11, Component.literal("×"), "mechanism.puppet.no_depot.hint", () -> send(PuppetMenu.NO_DEPOT));
    }

    /** Where it works and where things go. */
    private Component place(Order order) {
        var depot = Component.translatable(order.depot().isPresent() ? "mechanism.place.depot" : look().craft() == Craft.CARRY ? "mechanism.place.no_depot" : "mechanism.place.pile");
        if (look().craft() == Craft.CARRY) return order.follow() ? depot : Component.translatable("mechanism.place.two", Component.translatable(order.from().isPresent() ? "mechanism.place.from" : "mechanism.place.no_from"), depot);
        if (order.area().isEmpty()) return Component.translatable("mechanism.place.two", Component.translatable("mechanism.place.no_area"), depot);
        Frame area = order.area().get();
        return Component.translatable("mechanism.place.two", area.size(Direction.Axis.X) + "×" + area.size(Direction.Axis.Y) + "×" + area.size(Direction.Axis.Z), depot);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        ScrollScreen.paper(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) hole(g, slot.x, slot.y);
        if (look().craft() == Craft.DIG) return;
        for (int i = 0; i < Order.MOST_ITEMS; i++) hole(g, LIST_X + i * 18, PuppetMenu.LIST_Y);
    }

    private void hole(GuiGraphicsExtractor g, int x, int y) {
        g.fill(leftPos + x - 1, topPos + y - 1, leftPos + x + 17, topPos + y + 17, EDGE);
        g.fill(leftPos + x, topPos + y, leftPos + x + 16, topPos + y + 16, HOLE);
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, (imageWidth - font.width(title)) / 2, 9, ScrollScreen.INK, false);
        if (report == null) return;
        g.text(font, report.doing(), 9, 21, ScrollScreen.INK, false);
        g.text(font, report.trouble(), 9, 31, RED, false);
        g.text(font, place(report.order()), 9, 42, ScrollScreen.FAINT, false);
        if (look().craft() == Craft.DIG) {
            g.text(font, Component.translatable("mechanism.puppet.parts_short", Puppets.name(look().body()), Puppets.name(look().jade())), 9, PuppetMenu.LIST_Y + 4, ScrollScreen.FAINT, false);
            return;
        }
        var only = report.order().only();
        for (int i = 0; i < only.size(); i++) g.fakeItem(new ItemStack(only.get(i)), LIST_X + i * 18, PuppetMenu.LIST_Y);
        int over = place(mouseX, mouseY);
        if (over < 0 || !menu.getCarried().isEmpty()) return;
        Component hint = Component.translatable("mechanism.puppet.list." + look().craft().id());
        g.setTooltipForNextFrame(font, over < only.size() ? List.of(only.get(over).getName(new ItemStack(only.get(over))), hint) : List.of(hint), Optional.empty(), mouseX, mouseY);
    }

    /** Which place of the list the mouse is over, or -1. */
    private int place(double mouseX, double mouseY) {
        double x = mouseX - leftPos - LIST_X + 1, y = mouseY - topPos - PuppetMenu.LIST_Y + 1;
        return look().craft() == Craft.DIG || y < 0 || y >= 18 || x < 0 || x >= 18 * Order.MOST_ITEMS ? -1 : (int) (x / 18);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int place = place(event.x(), event.y());
        if (place < 0) return super.mouseClicked(event, doubleClick);
        send(PuppetMenu.LIST + place);
        return true;
    }
}
