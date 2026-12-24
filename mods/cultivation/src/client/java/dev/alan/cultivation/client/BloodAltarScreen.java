package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.alchemy.Brewing;
import dev.alan.cultivation.alchemy.ElementStore;
import dev.alan.cultivation.alchemy.Elements;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonState;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.spell.Element;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

/** What the blood altar offers: the fall with everything it costs spelled out, later the rite of the avatar, and always how to bleed creatures. */
public final class BloodAltarScreen extends Screen {
    private static final int WIDTH = 270, HEIGHT = 186;
    private static final int WHITE = 0xFFE8DCDC, GREY = 0xFFA89A9A, RED = 0xFFFF6A5E, GREEN = 0xFF7CFFB2;
    private final BlockPos altar;
    private Button rite;
    private int left, top;

    public BloodAltarScreen(BlockPos altar) {
        super(Component.translatable("block.cultivation.blood_altar"));
        this.altar = altar;
    }

    private boolean falling() { return !DemonArts.is(minecraft.player) && !Avatar.active(minecraft.player); }
    private boolean shaping() {
        return DemonArts.is(minecraft.player) && Cultivations.progress(minecraft.player).realm() >= DemonState.INFANT && !Avatar.made(minecraft.player);
    }

    @Override protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        rite = addRenderableWidget(Button.builder(Component.translatable("cultivation.altar.fall"), b -> {
            ClientPlayNetworking.send(new CultivationPayloads.Rite(altar));
            onClose();
        }).bounds(left + 10, top + HEIGHT - 28, 160, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("cultivation.altar.leave"), b -> onClose()).bounds(left + 176, top + HEIGHT - 28, WIDTH - 186, 20).build());
        tick();
    }

    @Override public void tick() {
        rite.visible = falling() || shaping();
        rite.setMessage(Component.translatable(falling() ? "cultivation.altar.fall" : "cultivation.altar.shape"));
        rite.active = falling() || Avatar.canShape(minecraft.player);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(left, top, left + WIDTH, top + HEIGHT, 0xE0180A0E);
        g.outline(left, top, WIDTH, HEIGHT, 0xFF7A1C26);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.text(font, title, left + 10, top + 8, RED, true);
        int y = top + 24;
        if (Avatar.active(minecraft.player)) {
            text(g, "cultivation.message.avatar_pure", y, WHITE);
            return;
        }
        if (falling()) {
            y = text(g, "cultivation.altar.fall.what", y, WHITE);
            y = text(g, "cultivation.altar.fall.no_return", y, RED);
            y = text(g, "cultivation.altar.fall.lost", y, RED);
            long food = (long) DemonState.nourishment(Cultivations.of(minecraft.player)) + SoulArts.store(minecraft.player).pending();
            y = text(g, "cultivation.altar.fall.food", y, food > 0 ? GREEN : GREY, food);
            text(g, "cultivation.altar.blood", y, GREY, (int) DemonArts.BLOOD / 2);
            return;
        }
        if (shaping()) {
            y = text(g, "cultivation.altar.shape.what", y, WHITE);
            boolean totem = Brewing.count(minecraft.player, Items.TOTEM_OF_UNDYING) > 0;
            y = line(g, Component.literal(totem ? "✔ " : "✘ ").append(Component.translatable("item.minecraft.totem_of_undying")).append(" ×1"), y, totem ? GREEN : RED);
            var elements = ElementStore.total(minecraft.player);
            for (Element element : Element.values()) {
                boolean enough = elements.get(element) >= Avatar.ELEMENTS;
                y = line(g, Component.literal(enough ? "✔ " : "✘ ").append(Component.translatable(element.translationKey())).append(" " + elements.get(element) + " / " + Avatar.ELEMENTS), y, enough ? GREEN : RED);
            }
            text(g, "cultivation.altar.blood", y, GREY, (int) DemonArts.BLOOD / 2);
            return;
        }
        y = text(g, "cultivation.altar.sacrifice", y, WHITE, (int) DemonArts.DEVOUR_RANGE, DemonState.SACRIFICE);
        y = text(g, "cultivation.altar.sacrifice.spared", y, GREY);
        if (Cultivations.progress(minecraft.player).realm() >= DemonState.INFANT) text(g, "cultivation.message.too_weak", y, GREY);
        else text(g, "cultivation.altar.later", y, GREY);
    }

    private int line(GuiGraphicsExtractor g, Component text, int y, int color) {
        g.text(font, text, left + 14, y, color, false);
        return y + 11;
    }

    private int text(GuiGraphicsExtractor g, String key, int y, int color, Object... args) {
        for (var line : font.split(Component.translatable(key, args), WIDTH - 20)) {
            g.text(font, line, left + 10, y, color, false);
            y += 10;
        }
        return y + 5;
    }

    @Override public boolean isPauseScreen() { return false; }
}
