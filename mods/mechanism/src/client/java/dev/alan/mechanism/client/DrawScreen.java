package dev.alan.mechanism.client;

import dev.alan.mechanism.Blueprint;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Draws what stands in the frame on a scroll, once it has a name. */
public final class DrawScreen extends ScrollScreen {
    private final Frame area;
    private String name = "";

    DrawScreen(Frame area) {
        super(Component.translatable("mechanism.scroll.title"));
        this.area = area;
    }

    @Override protected void init() {
        sheet((width - 190) / 2, 190, 2);
        var box = addRenderableWidget(new EditBox(font, left + EDGE + 1, row(0), inner() - 2, HIGH, Component.translatable("mechanism.scroll.name")));
        box.setMaxLength(Blueprint.LONGEST_NAME);
        box.setHint(Component.translatable("mechanism.scroll.name"));
        box.setValue(name);
        box.setResponder(text -> name = text);
        setInitialFocus(box);
        button(0, 1, inner() / 2 - 1, Component.translatable("mechanism.scroll.save"), "mechanism.scroll.save.hint", this::save);
        button(inner() / 2 + 1, 1, inner() / 2 - 1, Component.translatable("gui.cancel"), this::onClose);
    }

    private void save() {
        ClientPlayNetworking.send(new Payloads.Draw(area, name));
        onClose();
    }

    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (!event.isConfirmation()) return super.keyPressed(event);
        save();
        return true;
    }
}
