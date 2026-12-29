package dev.alan.atlas.client;

import java.util.Locale;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** How the map looks. The minimap itself stays in sight, so that every change shows at once. */
public final class SettingsScreen extends Screen {
    private static final int WIDTH = 140, HEIGHT = 20, GAP = 4;
    private final @Nullable Screen parent;
    private int count;

    SettingsScreen(@Nullable Screen parent) {
        super(Component.translatable("atlas.settings.title"));
        this.parent = parent;
    }

    @Override protected void init() {
        count = 0;
        add(() -> MapActions.state("map", AtlasConfig.get().map()), c -> c.withMap(!c.map()));
        add(() -> MapActions.state("corner", AtlasConfig.get().corner().name().toLowerCase(Locale.ROOT)), c -> c.withCorner(AtlasConfig.next(c.corner())));
        add(() -> Component.translatable("atlas.setting.size", AtlasConfig.get().size()),
            c -> c.withSize(c.size() >= AtlasConfig.LARGEST ? AtlasConfig.SMALLEST : c.size() + AtlasConfig.STEP));
        add(() -> Component.translatable("atlas.setting.blocks", AtlasConfig.get().blocks()), AtlasConfig::nextZoom);
        add(() -> MapActions.state("round", AtlasConfig.get().round()), c -> c.withRound(!c.round()));
        add(() -> MapActions.state("turning", AtlasConfig.get().turning()), c -> c.withTurning(!c.turning()));
        add(() -> MapActions.state("text", AtlasConfig.get().text()), c -> c.withText(!c.text()));
        add(() -> MapActions.state("markers", AtlasConfig.get().markers()), c -> c.withMarkers(!c.markers()));
        add(() -> MapActions.state("caves", AtlasConfig.get().caves().name().toLowerCase(Locale.ROOT)), c -> c.withCaves(AtlasConfig.next(c.caves())));
        int row = (count + 1) / 2;
        addRenderableWidget(new Plaque(width / 2 - WIDTH / 2, top() + row * (HEIGHT + GAP) + 4, WIDTH, HEIGHT, "atlas.settings.done", this::onClose));
    }

    private int top() { return Math.max(24, height / 2 - 3 * (HEIGHT + GAP)); }

    private void add(Supplier<Component> words, UnaryOperator<AtlasConfig> change) {
        int column = count % 2, row = count++ / 2;
        addRenderableWidget(new Plaque(width / 2 + (column == 0 ? -WIDTH - GAP / 2 : GAP / 2), top() + row * (HEIGHT + GAP), WIDTH, HEIGHT, words, () -> AtlasConfig.change(change)));
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {}

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.centeredText(font, title, width / 2, top() - 14, 0xFFF4EAD2);
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
