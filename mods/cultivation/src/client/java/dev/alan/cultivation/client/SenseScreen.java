package dev.alan.cultivation.client;

import dev.alan.cultivation.sense.SenseKind;
import dev.alan.cultivation.sense.SpiritSenses;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** What the spirit sense should look for. */
public final class SenseScreen extends Screen {
    private static final int WIDE = 150, HIGH = 20, GAP = 4;
    private static final String[] REALMS = {"qi_condensation", "foundation", "golden_core", "nascent_soul", "deity"};
    private final Screen parent;

    SenseScreen(Screen parent) {
        super(Component.translatable("cultivation.sense.title"));
        this.parent = parent;
    }

    private static Component label(SenseKind kind) {
        return Component.translatable("cultivation.sense.switch", Component.translatable(kind.translationKey()), CommonComponents.optionStatus(kind.in(SenseConfig.wanted())));
    }

    private int top() { return height / 2 - 2 * (HIGH + GAP); }

    @Override protected void init() {
        int count = 0, tier = SpiritSenses.tier(minecraft.player);
        for (SenseKind kind : SenseKind.values()) {
            int column = count % 2, row = count++ / 2;
            var button = addRenderableWidget(Button.builder(label(kind), b -> {
                SenseConfig.toggle(kind);
                b.setMessage(label(kind));
            }).bounds(width / 2 + (column == 0 ? -WIDE - GAP / 2 : GAP / 2), top() + row * (HIGH + GAP), WIDE, HIGH).build());
            if (tier < kind.tier) button.setTooltip(Tooltip.create(Component.translatable("cultivation.sense.from", Component.translatable("cultivation.realm." + REALMS[kind.tier]))));
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - WIDE / 2, top() + 4 * (HIGH + GAP) + 6, WIDE, HIGH).build());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.centeredText(font, title, width / 2, top() - 28, 0xFFE6C66B);
        g.centeredText(font, Component.translatable("cultivation.sense.hint", CultivationClient.SENSE.getTranslatedKeyMessage()), width / 2, top() - 15, 0xFFA0A0A0);
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
