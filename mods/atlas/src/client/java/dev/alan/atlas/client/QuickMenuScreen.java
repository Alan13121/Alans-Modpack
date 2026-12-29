package dev.alan.atlas.client;

import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** What one wants in passing, without opening the large map. */
public final class QuickMenuScreen extends Screen {
    private static final int WIDTH = 112, HEIGHT = 24, GAP = 4;
    private final CloseKey close = new CloseKey(MapKey.KEY);
    private int count;

    QuickMenuScreen() { super(Component.translatable("atlas.quick.title")); }

    @Override protected void init() {
        count = 0;
        add(() -> Component.translatable("atlas.quick.mark"), () -> {
            onClose();
            MapActions.markHere(minecraft);
        });
        add(() -> Component.translatable("atlas.setting.blocks", AtlasConfig.get().blocks()), () -> AtlasConfig.change(AtlasConfig::nextZoom));
        add(() -> MapActions.state("map", AtlasConfig.get().map()), () -> AtlasConfig.change(c -> c.withMap(!c.map())));
        add(() -> MapActions.state("caves", AtlasConfig.get().caves().name().toLowerCase(java.util.Locale.ROOT)), () -> AtlasConfig.change(c -> c.withCaves(AtlasConfig.next(c.caves()))));
        add(() -> MapActions.state("markers", AtlasConfig.get().markers()), () -> AtlasConfig.change(c -> c.withMarkers(!c.markers())));
        add(() -> Component.translatable("atlas.quick.settings"), () -> minecraft.gui.setScreen(new SettingsScreen(null)));
    }

    private void add(Supplier<Component> words, Runnable action) {
        int column = count % 2, row = count++ / 2;
        addRenderableWidget(new Plaque(width / 2 + (column == 0 ? -WIDTH - GAP / 2 : GAP / 2), height / 2 - (3 * HEIGHT + 2 * GAP) / 2 + row * (HEIGHT + GAP), WIDTH, HEIGHT, words, action));
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int wide = WIDTH + GAP / 2 + 8, high = (3 * HEIGHT + 2 * GAP) / 2 + 8;
        g.fill(width / 2 - wide, height / 2 - high, width / 2 + wide, height / 2 + high, 0xB0E4D8BC);
        g.outline(width / 2 - wide, height / 2 - high, wide * 2, high * 2, Plaque.WOOD);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.centeredText(font, title, width / 2, height / 2 - (3 * HEIGHT + 2 * GAP) / 2 - 20, 0xFFF4EAD2);
    }

    @Override public boolean keyPressed(KeyEvent event) { return close.pressed(event) || super.keyPressed(event); }

    @Override public boolean keyReleased(KeyEvent event) {
        if (!close.released(event)) return super.keyReleased(event);
        onClose();
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}
