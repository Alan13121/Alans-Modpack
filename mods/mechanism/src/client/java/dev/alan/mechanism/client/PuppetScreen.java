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
    private static final int SIDE = 108, SIDE_ROW = 17;
    private Payloads.@Nullable Report report;
    private Payloads.@Nullable Lacks lacks;

    public PuppetScreen(PuppetMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, PuppetMenu.WIDTH, PuppetMenu.HEIGHT); }

    void report(Payloads.Report report) {
        if (report.menu() != menu.containerId) return;
        boolean same = this.report != null && this.report.order().equals(report.order()) && this.report.doing().equals(report.doing());
        this.report = report;
        if (!same) rebuildWidgets();
    }

    void lacks(Payloads.Lacks lacks) { if (lacks.menu() == menu.containerId) this.lacks = lacks; }
    /** What a builder lacks, once the server has told. */
    public Payloads.@Nullable Lacks lacks() { return lacks; }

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
            order.site().ifPresent(Drawing::show);
            onClose();
        }).active = order.area().isPresent() || order.site().isPresent() || order.depot().isPresent() || order.from().isPresent();
        if (order.depot().isPresent()) button(172, 41, 10, 11, Component.literal("×"), "mechanism.puppet.no_depot.hint", () -> send(PuppetMenu.NO_DEPOT));
    }

    /** Where it works and where things go. */
    private Component place(Order order) {
        var depot = Component.translatable(order.depot().isPresent() ? "mechanism.place.depot" : look().craft() == Craft.CARRY ? "mechanism.place.no_depot" : "mechanism.place.pile");
        if (look().craft() == Craft.CARRY) return order.follow() ? depot : Component.translatable("mechanism.place.two", Component.translatable(order.from().isPresent() ? "mechanism.place.from" : "mechanism.place.no_from"), depot);
        if (look().craft() == Craft.GUARD) return order.area().map(area -> (Component) Component.literal(size(area))).orElse(Component.translatable("mechanism.place.no_area"));
        if (look().craft() == Craft.BUILD) return Component.translatable("mechanism.place.two", order.site().map(site -> (Component) Component.literal(size(site.frame()))).orElse(Component.translatable("mechanism.place.no_site")),
            Component.translatable(order.depot().isPresent() ? "mechanism.place.material" : "mechanism.place.no_material"));
        if (order.area().isEmpty()) return Component.translatable("mechanism.place.two", Component.translatable("mechanism.place.no_area"), depot);
        return Component.translatable("mechanism.place.two", size(order.area().get()), depot);
    }

    private static String size(Frame area) { return area.size(Direction.Axis.X) + "×" + area.size(Direction.Axis.Y) + "×" + area.size(Direction.Axis.Z); }
    /** Whether there is something to choose from: what trees, what plants, what things. */
    private boolean listed() { return look().craft() == Craft.FELL || look().craft() == Craft.GATHER || look().craft() == Craft.CARRY; }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        ScrollScreen.paper(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) hole(g, slot.x, slot.y);
        side(g, mouseX, mouseY);
        if (!listed()) return;
        for (int i = 0; i < Order.MOST_ITEMS; i++) hole(g, LIST_X + i * 18, PuppetMenu.LIST_Y);
    }

    /** On a sheet of its own what is still missing for the house, and what cannot be done at all. */
    private void side(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (lacks == null || look().craft() != Craft.BUILD || lacks.lacks().isEmpty() && lacks.never().isEmpty() && lacks.blocked() == 0) return;
        int more = lacks.kinds() - lacks.lacks().size(), left = Math.min(leftPos + imageWidth + 10, width - SIDE - 8), x = left + 8;
        int rows = (lacks.lacks().size() + 1) / 2 + (lacks.never().size() + 1) / 2, lines = (lacks.lacks().isEmpty() ? 0 : 1) + (more > 0 ? 1 : 0) + (lacks.never().isEmpty() ? 0 : 1) + (lacks.blocked() > 0 ? 1 : 0);
        ScrollScreen.paper(g, left, topPos, SIDE, rows * SIDE_ROW + lines * 12 + 22);
        int y = topPos + 11;
        if (!lacks.lacks().isEmpty()) {
            g.text(font, Component.translatable("mechanism.lacks"), x, y, ScrollScreen.INK, false);
            y += 12;
            for (int i = 0; i < lacks.lacks().size(); i++) thing(g, x + i % 2 * 46, y + i / 2 * SIDE_ROW, new ItemStack(lacks.lacks().get(i).item()), null, lacks.lacks().get(i).count(), mouseX, mouseY);
            y += (lacks.lacks().size() + 1) / 2 * SIDE_ROW;
        }
        if (more > 0) {
            g.text(font, Component.translatable("mechanism.lacks.more", more), x, y, ScrollScreen.FAINT, false);
            y += 12;
        }
        if (lacks.blocked() > 0) {
            g.text(font, Component.translatable("mechanism.lacks.blocked", lacks.blocked()), x, y, RED, false);
            y += 12;
        }
        if (lacks.never().isEmpty()) return;
        g.text(font, Component.translatable("mechanism.lacks.never"), x, y, RED, false);
        y += 12;
        for (int i = 0; i < lacks.never().size(); i++) {
            var never = lacks.never().get(i);
            var stack = new ItemStack(never.block());
            // Some of them are no item at all.
            thing(g, x + i % 2 * 46, y + i / 2 * SIDE_ROW, stack.isEmpty() ? new ItemStack(net.minecraft.world.item.Items.BARRIER) : stack, never.block().getName(), never.count(), mouseX, mouseY);
        }
    }

    private void thing(GuiGraphicsExtractor g, int x, int y, ItemStack stack, @Nullable Component name, int count, int mouseX, int mouseY) {
        g.fakeItem(stack, x, y);
        g.text(font, "×" + count, x + 17, y + 4, ScrollScreen.INK, false);
        if (mouseX >= x && mouseX < x + 44 && mouseY >= y && mouseY < y + 16) g.setTooltipForNextFrame(font, Component.translatable("mechanism.lacks.of", name == null ? stack.getHoverName() : name, count), mouseX, mouseY);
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
        if (!listed()) {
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
        return !listed() || y < 0 || y >= 18 || x < 0 || x >= 18 * Order.MOST_ITEMS ? -1 : (int) (x / 18);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int place = place(event.x(), event.y());
        if (place < 0) return super.mouseClicked(event, doubleClick);
        send(PuppetMenu.LIST + place);
        return true;
    }
}
