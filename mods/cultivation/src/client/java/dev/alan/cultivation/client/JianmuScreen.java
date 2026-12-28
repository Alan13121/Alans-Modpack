package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Where a jianmu can take one: to its own other end, or over to another. */
public final class JianmuScreen extends Screen {
    private static final int WIDTH = 220, ROWS = 6, ROW = 22;
    private final CultivationPayloads.JianmuPlaces trees;
    private int page;

    public JianmuScreen(CultivationPayloads.JianmuPlaces trees) {
        super(Component.translatable("cultivation.jianmu"));
        this.trees = trees;
    }

    @Override public boolean isPauseScreen() { return false; }

    private int pages() { return Math.max(1, (trees.places().size() + ROWS - 1) / ROWS); }
    private int top() { return Math.max(18, height / 2 - 100); }

    @Override protected void init() {
        int left = (width - WIDTH) / 2, y = top() + 16;
        button(Component.translatable(trees.top() ? "cultivation.jianmu.down" : "cultivation.jianmu.up"), left, y, WIDTH, () -> go(trees.root()));
        y += ROW + 6;
        for (int i = page * ROWS; i < Math.min(trees.places().size(), (page + 1) * ROWS); i++, y += ROW) {
            var place = trees.places().get(i);
            BlockPos pos = place.pos();
            button(Component.translatable("cultivation.jianmu.place", Component.translatable(place.stage().translationKey()), pos.getX(), pos.getY(), pos.getZ(), Math.round(Math.sqrt(pos.distSqr(trees.root())))), left, y, WIDTH, () -> go(pos));
        }
        if (pages() == 1) return;
        y = top() + 24 + ROW * (ROWS + 1);
        button(Component.literal("<"), left, y, 20, () -> turn(-1)).active = page > 0;
        button(Component.literal(">"), left + WIDTH - 20, y, 20, () -> turn(1)).active = page < pages() - 1;
    }

    private Button button(Component text, int x, int y, int wide, Runnable action) { return addRenderableWidget(Button.builder(text, b -> action.run()).bounds(x, y, wide, 20).build()); }

    private void turn(int by) {
        page = Math.clamp(page + by, 0, pages() - 1);
        rebuildWidgets();
    }

    private void go(BlockPos to) {
        ClientPlayNetworking.send(new CultivationPayloads.JianmuGo(trees.root(), trees.top(), to));
        onClose();
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        g.centeredText(font, title, width / 2, top(), 0xFFA8F0D0);
    }
}
