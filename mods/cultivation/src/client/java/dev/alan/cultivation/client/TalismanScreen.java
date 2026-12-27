package dev.alan.cultivation.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.talisman.Combo;
import dev.alan.cultivation.talisman.Stroke;
import dev.alan.cultivation.talisman.Stroke.Point;
import dev.alan.cultivation.talisman.Talisman;
import dev.alan.cultivation.talisman.TalismanBook;
import dev.alan.cultivation.talisman.TalismanContent;
import dev.alan.cultivation.talisman.TalismanItem;
import dev.alan.cultivation.talisman.TalismanMenu;
import dev.alan.cultivation.talisman.Tracing;
import dev.alan.cultivation.treasure.TreasureItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** The talisman desk: the kinds on the left, the paper to trace on in the middle, supplies and buttons on the right. Its other page is about combinations. */
public final class TalismanScreen extends AbstractContainerScreen<TalismanMenu> {
    public static final int WIDTH = 312, HEIGHT = 212, PAPER_X = 106, PAPER_Y = 20, ROW = 14, COMBO_ROW = 23;
    private static final int LIST_X = 8, LIST_W = 92, SIDE_X = 222, SIDE_W = 82;
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFF9AA5A8, RED = 0xFFFF7A6A, GOLD = 0xFFF0DC9A, FRAME = 0xFFB0673A;
    private static final int SHEET = 0xFFF2D77C, PRINT = 0xFFD9A94A, INK = 0xFFB4201A, NEXT = 0xFFB98A3C, LATER = 0xFFDDBB62;
    /** Lines are placed this much finer than the paper's units, so that they do not snap to whole ones. */
    private static final int FINE = 16;
    /** Milliseconds the light takes to show the way along a stroke. */
    private static final long SHOW = 1800;

    /** What was open last, for the next time. */
    private static Talisman selected = Talisman.BLADES;

    private final List<Stroke> drawn = new ArrayList<>();
    /** The stroke under the brush; null while it is lifted. */
    private @Nullable List<Point> brush;
    private Tracing.@Nullable Result result;
    private Button again, batch, stack, page;
    /** Whether the page about combinations is open. */
    private boolean combos;
    /** When someone last tried to draw without supplies. */
    private long refused = Long.MIN_VALUE / 2;

    public TalismanScreen(TalismanMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, WIDTH, HEIGHT); }

    @Override protected void init() {
        super.init();
        batch = addRenderableWidget(Button.builder(Component.empty(), b -> send(TalismanMenu.make(selected, 1))).bounds(leftPos + SIDE_X, topPos + 104, SIDE_W, 18).build());
        stack = addRenderableWidget(Button.builder(Component.empty(), b -> send(TalismanMenu.make(selected, Math.max(1, affordable())))).bounds(leftPos + SIDE_X, topPos + 125, SIDE_W, 18).build());
        again = addRenderableWidget(Button.builder(Component.empty(), b -> restart()).bounds(leftPos + SIDE_X, topPos + 186, SIDE_W, 18).build());
        page = addRenderableWidget(Button.builder(Component.empty(), b -> {
            combos = !combos;
            restart();
        }).bounds(leftPos + SIDE_X, topPos + 3, SIDE_W, 14).build());
        update();
    }

    private void send(int id) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }
    private int affordable() { return TalismanMenu.affordable(minecraft.player, selected); }
    private TalismanBook book() { return minecraft.player.getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY); }
    private int best(Talisman talisman) { return book().quality(talisman); }

    // For tests as well.
    public static Talisman selected() { return selected; }
    public boolean combos() { return combos; }
    public int strokes() { return drawn.size(); }
    public Tracing.@Nullable Result result() { return result; }

    private void restart() {
        drawn.clear();
        brush = null;
        result = null;
        update();
    }

    @Override protected void containerTick() {
        super.containerTick();
        update();
    }

    private void update() {
        int batches = affordable();
        boolean known = best(selected) > 0;
        batch.active = known && batches >= 1;
        stack.active = known && batches >= 2;
        batch.setMessage(Component.translatable("cultivation.talisman.make", Talisman.SHEETS));
        stack.setMessage(Component.translatable("cultivation.talisman.make", Talisman.SHEETS * Math.max(2, batches)));
        page.setMessage(Component.translatable(combos ? "cultivation.talisman.page.draw" : "cultivation.talisman.page.combos"));
        batch.visible = stack.visible = again.visible = !combos;
        again.active = !drawn.isEmpty() || brush != null;
        again.setMessage(Component.translatable(result == null ? "cultivation.talisman.restart" : "cultivation.talisman.again"));
    }

    // --- the brush

    private Point onPaper(double x, double y) { return new Point(Math.clamp(x - leftPos - PAPER_X, 0, Stroke.WIDTH), Math.clamp(y - topPos - PAPER_Y, 0, Stroke.HEIGHT)); }

    private boolean overPaper(double x, double y) {
        double dx = x - leftPos - PAPER_X, dy = y - topPos - PAPER_Y;
        return !combos && dx >= 0 && dx < Stroke.WIDTH && dy >= 0 && dy < Stroke.HEIGHT;
    }

    private void drag(double x, double y) {
        Point p = onPaper(x, y);
        if (p.to(brush.getLast()) >= 0.25) brush.add(p);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
        int row = row(event.x(), event.y());
        if (row >= 0) {
            if (selected != Talisman.values()[row]) {
                selected = Talisman.values()[row];
                restart();
            }
            return true;
        }
        if (!overPaper(event.x(), event.y())) return super.mouseClicked(event, doubleClick);
        if (result != null) return true;
        if (affordable() < 1) refused = System.currentTimeMillis();
        else {
            brush = new ArrayList<>();
            brush.add(onPaper(event.x(), event.y()));
        }
        return true;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (brush == null) return super.mouseDragged(event, dx, dy);
        drag(event.x(), event.y());
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (brush == null || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseReleased(event);
        drag(event.x(), event.y());
        Stroke stroke = new Stroke(brush);
        brush = null;
        if (!Tracing.slip(stroke)) {
            drawn.add(stroke);
            if (drawn.size() == selected.strokes.size()) {
                result = Tracing.judge(selected.strokes, drawn);
                send(TalismanMenu.drawn(selected, result.quality()));
            }
        }
        update();
        return true;
    }

    private int row(double x, double y) {
        double dx = x - leftPos - LIST_X, dy = y - topPos - PAPER_Y;
        return !combos && dx >= 0 && dx < LIST_W && dy >= 0 && dy < ROW * Talisman.values().length ? (int) dy / ROW : -1;
    }

    // --- picture

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractBackground(g, mx, my, delta);
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1C1614);
        g.outline(x, y, imageWidth, imageHeight, FRAME);
        if (combos) {
            for (Combo combo : Combo.values()) combo(g, combo, x + LIST_X, y + PAPER_Y + combo.ordinal() * COMBO_ROW);
            return;
        }
        int over = row(mx, my);
        for (Talisman talisman : Talisman.values()) {
            int top = y + PAPER_Y + talisman.ordinal() * ROW;
            g.fill(x + LIST_X, top, x + LIST_X + LIST_W, top + ROW - 1, talisman == selected ? 0xFF5A3420 : over == talisman.ordinal() ? 0xFF35251E : 0xFF0F0B0A);
            if (talisman == selected) g.outline(x + LIST_X, top, LIST_W, ROW - 1, FRAME);
            icon(g, TalismanItem.stack(talisman, Math.max(1, best(talisman)), 1), x + LIST_X + 2, top, 13);
        }
        paper(g, x + PAPER_X, y + PAPER_Y);
    }

    private static void icon(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int size) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size / 16f, size / 16f);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
    }

    /** Until it has been set off once, only one of its two halves. */
    private void combo(GuiGraphicsExtractor g, Combo combo, int x, int y) {
        boolean known = book().knows(combo);
        g.fill(x, y, x + WIDTH - 2 * LIST_X, y + COMBO_ROW - 1, known ? 0xFF35251E : 0xFF0F0B0A);
        g.item(TalismanItem.stack(combo.first, Math.max(1, best(combo.first)), 1), x + 3, y + 3);
        g.text(font, "+", x + 20, y + 7, GREY, false);
        if (known) g.item(TalismanItem.stack(combo.second, Math.max(1, best(combo.second)), 1), x + 27, y + 3);
        else g.text(font, "?", x + 32, y + 7, GOLD, false);
        if (!known) {
            g.text(font, Component.translatable("cultivation.combo.unknown"), x + 48, y + 7, GREY, false);
            return;
        }
        g.text(font, Component.translatable(combo.translationKey()), x + 48, y + 7, GOLD, false);
        var parts = font.split(Component.translatable(combo.translationKey() + ".effect"), 178);
        int line = y + (parts.size() == 1 ? 7 : 2);
        for (var part : parts) {
            g.text(font, part, x + 116, line, WHITE, false);
            line += 9;
        }
    }

    private void paper(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + Stroke.WIDTH, y + Stroke.HEIGHT, SHEET);
        g.outline(x + 3, y + 3, Stroke.WIDTH - 6, Stroke.HEIGHT - 6, PRINT);
        g.outline(x + 5, y + 5, Stroke.WIDTH - 10, Stroke.HEIGHT - 10, PRINT);
        for (int i = -1; i <= 1; i++) g.fill(x + Stroke.WIDTH / 2 + i * 10 - 2, y + 9, x + Stroke.WIDTH / 2 + i * 10 + 2, y + 13, PRINT);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1f / FINE, 1f / FINE);
        var guide = selected.strokes;
        for (int i = guide.size() - 1; i >= 0; i--) if (i >= drawn.size()) line(g, guide.get(i).points(), i == drawn.size() ? 3 : 2, i == drawn.size() ? NEXT : LATER);
        // What has been traced stays visible under the ink, to see where the brush strayed.
        if (result != null) for (Stroke stroke : guide) line(g, stroke.points(), 1.5, NEXT);
        for (Stroke stroke : drawn) line(g, stroke.points(), 3, INK);
        if (brush != null) line(g, brush, 3, INK);
        else if (drawn.size() < guide.size()) {
            Point light = guide.get(drawn.size()).at(System.currentTimeMillis() % SHOW / (SHOW * 0.85));
            dot(g, light, 3.5, 0x80FFFFFF);
            dot(g, light, 2, WHITE);
        }
        g.pose().popMatrix();
        for (int i = drawn.size(); i < guide.size(); i++) start(g, x, y, i, i == drawn.size());
        if (result != null) seal(g, x, y);
    }

    /** The number of a stroke where it starts. Strokes that start in the same place put theirs side by side. */
    private void start(GuiGraphicsExtractor g, int x, int y, int index, boolean next) {
        Point at = selected.strokes.get(index).points().getFirst();
        int shift = 0;
        for (int i = drawn.size(); i < index; i++) if (selected.strokes.get(i).points().getFirst().to(at) < 9) shift += 11;
        int cx = x + (int) Math.round(at.x()) + shift, cy = y + (int) Math.round(at.y());
        g.fill(cx - 4, cy - 5, cx + 5, cy + 5, next ? INK : NEXT);
        g.text(font, Integer.toString(index + 1), cx - 2, cy - 4, WHITE, false);
    }

    private void seal(GuiGraphicsExtractor g, int x, int y) {
        Component name = TreasureItem.qualityName(result.quality());
        // At the head of the sheet, where no stroke goes.
        int w = font.width(name) + 8, left = x + (Stroke.WIDTH - w) / 2, top = y + 5;
        g.fill(left, top, left + w, top + 13, 0xFF1C1614);
        g.outline(left, top, w, 13, GOLD);
        g.text(font, name, left + 4, top + 3, WHITE, false);
    }

    /** One turned bar for each piece, a little longer than the piece so that corners close. Runs in the finer units. */
    private static void line(GuiGraphicsExtractor g, List<Point> points, double width, int color) {
        int half = (int) Math.round(width * FINE / 2);
        for (int i = 1; i < points.size(); i++) {
            Point a = points.get(i - 1), b = points.get(i);
            g.pose().pushMatrix();
            g.pose().translate((float) a.x() * FINE, (float) a.y() * FINE);
            g.pose().rotate((float) Math.atan2(b.y() - a.y(), b.x() - a.x()));
            g.fill(-half / 2, -half, (int) Math.round(a.to(b) * FINE) + half / 2, half, color);
            g.pose().popMatrix();
        }
        if (!points.isEmpty()) {
            dot(g, points.getFirst(), width / 2, color);
            dot(g, points.getLast(), width / 2, color);
        }
    }

    private static void dot(GuiGraphicsExtractor g, Point at, double radius, int color) {
        int r = (int) Math.round(radius * FINE), x = (int) Math.round(at.x() * FINE), y = (int) Math.round(at.y() * FINE), step = Math.max(1, FINE / 4);
        for (int row = -r; row < r; row += step) {
            int wide = (int) Math.sqrt(Math.max(0, r * r - (row + step / 2.0) * (row + step / 2.0)));
            g.fill(x - wide, y + row, x + wide, y + row + step, color);
        }
    }

    private record Supply(Item item, int need, int have) {}
    /** Four of them have to move closer together. */
    private int step() { return selected.materials().size() > 1 ? 15 : 18; }

    /** Paper, cinnabar or what stands in for it, and what this kind takes besides. */
    private List<Supply> supplies() {
        var player = minecraft.player;
        int cinnabar = TalismanMenu.count(player, Items.CINNABAR), redstone = TalismanMenu.count(player, Items.REDSTONE);
        boolean stand = cinnabar == 0 && redstone > 0;
        var all = new ArrayList<>(List.of(new Supply(Items.PAPER, Talisman.PAPER, TalismanMenu.count(player, Items.PAPER)),
            stand ? new Supply(Items.REDSTONE, Talisman.REDSTONE, redstone) : new Supply(Items.CINNABAR, 1, cinnabar)));
        for (Item item : selected.materials()) all.add(new Supply(item, 1, TalismanMenu.count(player, item)));
        return all;
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        g.text(font, combos ? Component.translatable("cultivation.combo.title", book().combos().size(), Combo.values().length) : title, 8, 7, GOLD, false);
        if (combos) return;
        for (Talisman talisman : Talisman.values()) {
            int best = best(talisman);
            // In the colour of the best quality so far; grey was never drawn.
            var name = Component.translatable("cultivation.talisman.short." + talisman.key);
            g.text(font, best > 0 ? name.withStyle(TreasureItem.qualityName(best).getStyle()) : name, LIST_X + 20, PAPER_Y + talisman.ordinal() * ROW + 3, best > 0 ? WHITE : GREY, false);
        }
        g.text(font, Component.translatable("cultivation.talisman.supplies"), SIDE_X, PAPER_Y, GOLD, false);
        int y = PAPER_Y + 11;
        boolean free = minecraft.player.hasInfiniteMaterials(), flash = System.currentTimeMillis() - refused < 700;
        for (Supply supply : supplies()) {
            g.item(new ItemStack(supply.item), SIDE_X, y);
            boolean enough = free || supply.have >= supply.need;
            g.text(font, free ? "∞" : supply.have + " / " + supply.need, SIDE_X + 20, y + 5, enough ? WHITE : flash ? 0xFFFF2020 : RED, false);
            y += step();
        }
        int best = best(selected);
        g.text(font, best > 0 ? Component.translatable("cultivation.talisman.best", TreasureItem.qualityName(best)) : Component.translatable("cultivation.talisman.first"), SIDE_X, 92, best > 0 ? WHITE : GREY, false);
        if (result != null) {
            g.text(font, Component.translatable("cultivation.talisman.points", result.points()), SIDE_X, 149, GOLD, false);
            g.text(font, Component.translatable("cultivation.talisman.off", String.format(java.util.Locale.ROOT, "%.1f", result.off())), SIDE_X, 160, GREY, false);
            g.text(font, Component.translatable("cultivation.talisman.missed", Math.round(result.missed() * 100)), SIDE_X, 171, GREY, false);
        } else {
            Component hint = affordable() < 1 ? Component.translatable("cultivation.talisman.lacking").withStyle(ChatFormatting.RED) : Component.translatable("cultivation.talisman.hint");
            g.textWithWordWrap(font, hint, SIDE_X, 149, SIDE_W, affordable() < 1 ? WHITE : GREY, false);
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        int dx = mx - leftPos - SIDE_X, dy = my - topPos - PAPER_Y - 11;
        if (dx < 0 || dx >= SIDE_W || combos || dy < 0 || dy / step() >= supplies().size()) return;
        int index = dy / step();
        Supply supply = supplies().get(index);
        var lines = new ArrayList<Component>();
        lines.add(new ItemStack(supply.item).getHoverName());
        if (supply.item instanceof InnerCoreItem) lines.add(Component.translatable("cultivation.talisman.any_core").withStyle(ChatFormatting.GRAY));
        if (index == 1) lines.add(Component.translatable("cultivation.talisman.stand_in", Talisman.REDSTONE).withStyle(ChatFormatting.GRAY));
        g.setComponentTooltipForNextFrame(font, lines, mx, my);
    }
}
