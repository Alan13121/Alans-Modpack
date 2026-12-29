package dev.alan.atlas.client;

import dev.alan.atlas.map.PlaceKind;
import dev.alan.atlas.map.Sign;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** What the icons mean, and which of them are shown. Counts for the large map and the minimap. */
public final class LegendScreen extends Screen {
    private static final int COLUMNS = 3, ROW = 18, GAP = 3;
    private final Screen parent;
    private int count, wide, high;

    LegendScreen(Screen parent) {
        super(Component.translatable("atlas.legend.title"));
        this.parent = parent;
    }

    @Override protected void init() {
        count = 0;
        wide = Math.min(130, (width - 20 - 2 * GAP) / COLUMNS);
        high = Math.min(ROW, (height - 60) / rows() - GAP);
        for (PlaceKind kind : PlaceKind.values())
            add(Component.translatable(kind.translationKey()), kind.sign, kind.color, true, () -> AtlasConfig.get().shows(kind), c -> c.toggle(kind));
        add(Component.translatable("atlas.legend.companions"), Sign.PAW, 0x2F7F63, false, () -> AtlasConfig.get().companions(), c -> c.withCompanions(!c.companions()));
        add(Component.translatable("atlas.legend.enemies"), Sign.BEAST, 0xB3221A, false, () -> AtlasConfig.get().enemies(), c -> c.withEnemies(!c.enemies()));
        int y = top() + rows() * (high + GAP) + 3;
        addRenderableWidget(new Plaque(width / 2 - wide - GAP / 2, y, wide, high, () -> Component.translatable(all() ? "atlas.legend.none" : "atlas.legend.all"),
            () -> AtlasConfig.change(c -> c.withHidden(all() ? Arrays.stream(PlaceKind.values()).map(PlaceKind::id).toList() : java.util.List.of()))));
        addRenderableWidget(new Plaque(width / 2 + GAP / 2, y, wide, high, "atlas.settings.done", this::onClose));
    }

    private static boolean all() { return AtlasConfig.get().hidden().isEmpty(); }
    private int rows() { return (PlaceKind.values().length + 2 + COLUMNS - 1) / COLUMNS; }
    private int top() { return Math.max(22, height / 2 - (rows() + 1) * (high + GAP) / 2 + 6); }

    private void add(Component name, Sign sign, int color, boolean paper, BooleanSupplier on, UnaryOperator<AtlasConfig> change) {
        int column = count % COLUMNS, row = count++ / COLUMNS, x = width / 2 - (COLUMNS * wide + (COLUMNS - 1) * GAP) / 2 + column * (wide + GAP), y = top() + row * (high + GAP);
        addRenderableWidget(new Plaque(x, y, wide, high, () -> name, () -> AtlasConfig.change(change)) {
            @Override protected int inset() { return 16; }
            @Override protected int ink() { return on.getAsBoolean() ? INK : 0xFF9A7F62; }

            @Override protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
                super.extractContents(g, mouseX, mouseY, a);
                Icons.sample(g, getX() + 9.5f, getY() + getHeight() / 2f, sign, color, paper, on.getAsBoolean());
            }
        });
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.centeredText(font, title, width / 2, top() - 14, 0xFFF4EAD2);
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
