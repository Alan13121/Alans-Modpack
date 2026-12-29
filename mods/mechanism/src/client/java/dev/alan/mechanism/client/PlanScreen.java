package dev.alan.mechanism.client;

import dev.alan.mechanism.Blueprint;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.Scroll;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

/** Moves a blueprint block by block, turns it, and gives it another name. At the edge, so that one sees what one does. */
public final class PlanScreen extends ScrollScreen {
    private final Scroll scroll;
    private String name;

    PlanScreen(Scroll scroll) {
        super(Component.translatable("mechanism.scroll.title"));
        this.scroll = scroll;
        name = scroll.name();
    }

    @Override protected void init() {
        sheet(14, 158, 6);
        var box = addRenderableWidget(new EditBox(font, left + EDGE + 1, row(0), inner() - 2, HIGH, Component.translatable("mechanism.scroll.name")));
        box.setMaxLength(Blueprint.LONGEST_NAME);
        box.setHint(Component.translatable("mechanism.scroll.name"));
        box.setValue(name);
        box.setResponder(text -> name = text);
        // Left and right as one looks at it.
        Direction ahead = minecraft.player.getDirection();
        int third = inner() / 3;
        move(0, 1, third, "turn", Drawing::turn);
        move(third, 1, third, "ahead", () -> Drawing.move(ahead));
        move(2 * third, 1, third, "up", () -> Drawing.move(Direction.UP));
        move(0, 2, third, "left", () -> Drawing.move(ahead.getCounterClockWise()));
        move(third, 2, third, "back", () -> Drawing.move(ahead.getOpposite()));
        move(2 * third, 2, third, "right", () -> Drawing.move(ahead.getClockWise()));
        move(2 * third, 3, third, "down", () -> Drawing.move(Direction.DOWN));
        button(0, 3, 2 * third - 2, Component.translatable("mechanism.scroll.pick_up"), "mechanism.scroll.pick_up.hint", () -> {
            Drawing.pickUp();
            onClose();
        });
        button(0, 4, inner() / 2 - 1, Component.translatable("mechanism.scroll.copy"), "mechanism.scroll.copy.hint", () -> {
            save();
            ClientPlayNetworking.send(new Payloads.Copy());
        });
        button(inner() / 2 + 1, 4, inner() / 2 - 1, Component.translatable("mechanism.scroll.cancel"), "mechanism.scroll.cancel.hint", () -> {
            Drawing.cancel();
            onClose();
        });
        button(0, 5, inner(), Component.translatable("gui.done"), this::onClose);
    }

    private void move(int x, int row, int wide, String key, Runnable what) { button(x, row, wide - 2, Component.translatable("mechanism.scroll." + key), what); }
    private void save() { if (!name.equals(scroll.name())) ClientPlayNetworking.send(new Payloads.Rename(name)); }

    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (!event.isConfirmation()) return super.keyPressed(event);
        onClose();
        return true;
    }

    @Override public void removed() { save(); }
}
