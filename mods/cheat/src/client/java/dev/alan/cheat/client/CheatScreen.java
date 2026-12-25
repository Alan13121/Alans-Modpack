package dev.alan.cheat.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cheat.Cheats;
import dev.alan.cheat.Payloads;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** The cheat menu: tabs on the left, what they offer on the right. A click runs an entry and closes the menu; with shift it stays open. */
public final class CheatScreen extends Screen {
    private static final int SIDE_W = 100, TAB_H = 22, PAD = 8, BUTTON_H = 16, GAP = 3, LABEL_H = 18;
    private static final int PAPER = 0xFFEBDDB8, SIDE = 0xFFD6C198, HOVER = 0xFFE0CDA2, EDGE = 0xFF5A3E1B, INK = 0xFF3B2A14, HEADING = 0xFF8B2E16;
    /** Reopens where it was left. */
    private static String lastTab = "";

    /** Something to click; y counts from the top of the scrolled area. A row without choices is one button with an icon. */
    public record Entry(String row, String choice, Component text, ItemStack icon, int x, int y, int width, int height) {}
    private record Label(Component text, ItemStack icon, int y) {}

    private final List<Payloads.TabView> tabs;
    private final List<Entry> entries = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();
    private int selected, left, top, panelW, panelH, areaX, areaW, viewTop, viewH, contentH, scroll;

    public CheatScreen(List<Payloads.TabView> tabs) {
        super(Component.translatable("cheat.title"));
        this.tabs = tabs;
        for (int i = 0; i < tabs.size(); i++) if (tabs.get(i).id().equals(lastTab)) selected = i;
    }

    @Override protected void init() {
        panelW = Math.min(width - 16, 400);
        panelH = Math.min(height - 32, 250);
        left = (width - panelW) / 2;
        top = Math.max(4, (height - panelH - 14) / 2);
        areaX = left + SIDE_W + PAD;
        areaW = panelW - SIDE_W - PAD * 2 - 6;
        viewTop = top + PAD;
        viewH = panelH - PAD * 2;
        layout();
    }

    private static ItemStack icon(String id) {
        Identifier parsed = Identifier.tryParse(id);
        return parsed == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(parsed).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    private void layout() {
        entries.clear();
        labels.clear();
        int y = 0;
        if (!tabs.isEmpty()) {
            var tab = tabs.get(selected);
            for (var row : tab.rows()) {
                var name = Component.translatable("cheat.row." + tab.id() + "." + row.id());
                if (row.choices().size() == 1 && row.choices().getFirst().id().equals(Cheats.RUN)) {
                    entries.add(new Entry(row.id(), Cheats.RUN, name, icon(row.icon()), areaX, y, areaW, LABEL_H + 2));
                    y += LABEL_H + 2 + GAP;
                    continue;
                }
                labels.add(new Label(name, icon(row.icon()), y));
                y += LABEL_H;
                int x = areaX;
                for (var choice : row.choices()) {
                    var text = Component.translatable(choice.name());
                    int w = Math.min(areaW, font.width(text) + 10);
                    if (x > areaX && x + w > areaX + areaW) {
                        x = areaX;
                        y += BUTTON_H + GAP;
                    }
                    entries.add(new Entry(row.id(), choice.id(), text, ItemStack.EMPTY, x, y, w, BUTTON_H));
                    x += w + GAP;
                }
                y += BUTTON_H + GAP * 2;
            }
        }
        contentH = y;
        scroll = Math.clamp(scroll, 0, maxScroll());
    }

    /** What the open tab offers, as laid out. */
    public List<Entry> entries() { return List.copyOf(entries); }

    /** Where an entry is on the screen now. */
    public int screenY(Entry entry) { return viewTop + entry.y - scroll; }

    public void select(int tab) {
        if (tab < 0 || tab >= tabs.size() || tab == selected) return;
        selected = tab;
        lastTab = tabs.get(tab).id();
        scroll = 0;
        layout();
    }

    private int maxScroll() { return Math.max(0, contentH - viewH); }

    private boolean over(Entry e, double x, double y) {
        return y >= viewTop && y < viewTop + viewH && x >= e.x && x < e.x + e.width && y >= screenY(e) && y < screenY(e) + e.height;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.fill(left - 2, top - 2, left + panelW + 2, top + panelH + 2, EDGE);
        g.fill(left, top, left + panelW, top + panelH, PAPER);
        g.fill(left, top, left + SIDE_W, top + panelH, SIDE);
        g.fill(left + SIDE_W - 1, top, left + SIDE_W, top + panelH, EDGE);
        for (int i = 0; i < tabs.size(); i++) {
            int y = viewTop + i * TAB_H;
            boolean hover = mouseX >= left && mouseX < left + SIDE_W && mouseY >= y && mouseY < y + TAB_H;
            if (i == selected) g.fill(left + 2, y, left + SIDE_W, y + TAB_H - 2, PAPER);
            else if (hover) g.fill(left + 2, y, left + SIDE_W - 2, y + TAB_H - 2, HOVER);
            g.item(icon(tabs.get(i).icon()), left + 5, y + 2);
            g.text(font, Component.translatable("cheat.tab." + tabs.get(i).id()), left + 25, y + 6, i == selected ? HEADING : INK, false);
        }

        g.enableScissor(areaX - 2, viewTop, areaX + areaW + 2, viewTop + viewH);
        for (Label label : labels) {
            int y = viewTop + label.y - scroll;
            g.item(label.icon, areaX, y);
            g.text(font, label.text, areaX + 20, y + 4, HEADING, false);
        }
        for (Entry entry : entries) {
            int y = screenY(entry);
            if (y + entry.height < viewTop || y > viewTop + viewH) continue;
            g.fill(entry.x, y, entry.x + entry.width, y + entry.height, EDGE);
            g.fill(entry.x + 1, y + 1, entry.x + entry.width - 1, y + entry.height - 1, over(entry, mouseX, mouseY) ? PAPER : SIDE);
            boolean icon = !entry.icon.isEmpty();
            if (icon) g.item(entry.icon, entry.x + 2, y + 2);
            g.text(font, entry.text, entry.x + (icon ? 22 : 5), y + (entry.height - 8) / 2, INK, false);
        }
        g.disableScissor();

        if (maxScroll() > 0) {
            int trackX = left + panelW - 7;
            g.fill(trackX, viewTop, trackX + 3, viewTop + viewH, HOVER);
            int thumbH = Math.max(16, viewH * viewH / contentH);
            int thumbY = viewTop + (viewH - thumbH) * scroll / maxScroll();
            g.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, EDGE);
        }
        g.centeredText(font, Component.translatable("cheat.hint"), width / 2, top + panelH + 5, 0xFFFFFFFF);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        if (event.x() >= left && event.x() < left + SIDE_W && event.y() >= viewTop && event.y() < viewTop + tabs.size() * TAB_H) {
            select((int) (event.y() - viewTop) / TAB_H);
            return true;
        }
        for (Entry entry : entries) if (over(entry, event.x(), event.y())) {
            ClientPlayNetworking.send(new Payloads.Run(tabs.get(selected).id(), entry.row, entry.choice));
            if (!event.hasShiftDown()) onClose();
            return true;
        }
        return false;
    }

    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        scroll = Math.clamp(scroll - (int) Math.signum(scrollY) * 30, 0, maxScroll());
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (CheatClient.OPEN.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public boolean isPauseScreen() { return false; }
}
