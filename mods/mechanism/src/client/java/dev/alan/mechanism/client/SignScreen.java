package dev.alan.mechanism.client;

import dev.alan.mechanism.FloorSignBlockEntity;
import dev.alan.mechanism.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** The name of a storey, and how high its floor is. */
public final class SignScreen extends ScrollScreen {
    private final BlockPos pos;
    private String name;
    private int floor;

    SignScreen(BlockPos pos, String name, int floor) {
        super(Component.translatable("mechanism.sign.title"));
        this.pos = pos;
        this.name = name;
        this.floor = floor;
    }

    @Override protected void init() {
        sheet((width - 180) / 2, 180, 3);
        var box = addRenderableWidget(new EditBox(font, left + EDGE + 1, row(0), inner() - 2, HIGH, Component.translatable("mechanism.sign.name")));
        box.setMaxLength(FloorSignBlockEntity.LONGEST_NAME);
        box.setHint(Component.translatable("mechanism.sign.name"));
        box.setValue(name);
        box.setResponder(text -> name = text);
        setInitialFocus(box);
        button(0, 1, 18, Component.literal("-"), () -> change(() -> floor = Math.max(pos.getY() - FloorSignBlockEntity.MOST_OFF, floor - 1)));
        button(20, 1, inner() - 40, Component.translatable("mechanism.sign.floor", floor), "mechanism.sign.floor.hint", () -> {});
        button(inner() - 18, 1, 18, Component.literal("+"), () -> change(() -> floor = Math.min(pos.getY() + FloorSignBlockEntity.MOST_OFF, floor + 1)));
        button(0, 2, inner(), Component.translatable("gui.done"), this::onClose);
    }

    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.isConfirmation()) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    /** However it is closed, what was typed counts. */
    @Override public void removed() { ClientPlayNetworking.send(new Payloads.SaveSign(pos, name, floor)); }
}
