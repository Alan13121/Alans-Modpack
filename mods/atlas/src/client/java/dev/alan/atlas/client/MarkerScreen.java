package dev.alan.atlas.client;

import dev.alan.atlas.map.Marker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Makes a marker or changes one. A place where the player died keeps its look, but can be hidden or removed like the others. */
public final class MarkerScreen extends Screen {
    private static final int WIDTH = 200, HEIGHT = 128, CELL = 22;
    private final Screen parent;
    private final MapWorld world;
    private final boolean fresh;
    private Marker marker;
    private @Nullable EditBox name;

    MarkerScreen(Screen parent, MapWorld world, Marker marker, boolean fresh) {
        super(Component.translatable(fresh ? "atlas.marker.title.new" : "atlas.marker.title.edit"));
        this.parent = parent;
        this.world = world;
        this.marker = marker;
        this.fresh = fresh;
    }

    private int left() { return (width - WIDTH) / 2; }
    private int top() { return (height - HEIGHT) / 2; }

    @Override protected void init() {
        int x = left(), y = top();
        if (!marker.death()) {
            String text = name == null ? marker.name() : name.getValue();
            name = new EditBox(font, x + 12, y + 20, WIDTH - 24, 16, Component.translatable("atlas.marker.name"));
            name.setMaxLength(Marker.MAX_NAME);
            name.setValue(text);
            addRenderableWidget(name);
            setInitialFocus(name);
        }
        int third = (WIDTH - 24 - 8) / 3, bottom = y + HEIGHT - 26;
        addRenderableWidget(new Plaque(x + 12, bottom, third, 18, "atlas.marker.save", this::save));
        addRenderableWidget(new Plaque(x + 16 + third, bottom, third, 18, () -> MapActions.state("marker", !marker.hidden()), () -> marker = marker.hidden(!marker.hidden())));
        addRenderableWidget(new Plaque(x + 20 + 2 * third, bottom, third, 18, fresh ? "atlas.marker.cancel" : "atlas.marker.delete", () -> {
            if (!fresh) world.remove(marker.id());
            onClose();
        }));
    }

    private void save() {
        if (name != null) marker = new Marker(marker.id(), name.getValue().strip(), marker.x(), marker.y(), marker.z(), marker.color(), marker.icon(), marker.hidden(), false);
        MapActions.place(world, marker);
        onClose();
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        g.fill(0, 0, width, height, 0x60000000);
        g.fill(left() - 2, top() - 2, left() + WIDTH + 2, top() + HEIGHT + 2, Plaque.WOOD);
        g.fill(left(), top(), left() + WIDTH, top() + HEIGHT, 0xFFE4D8BC);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        var heading = Component.translatable("atlas.marker.heading", title, marker.x(), marker.y(), marker.z());
        g.text(font, heading, left() + 12, top() + 7, Plaque.DARK, false);
        if (marker.death()) {
            Seals.draw(g, width / 2f, top() + 44, 2, marker);
            g.text(font, Seals.name(marker), (width - font.width(Seals.name(marker))) / 2, top() + 64, Plaque.DARK, false);
            return;
        }
        for (int i = 0; i < Marker.COLORS.length; i++) {
            int x = left() + 12 + i * CELL, y = top() + 42;
            g.fill(x, y, x + CELL - 2, y + CELL - 4, i == marker.color() ? Plaque.DARK : 0xFFBBA98A);
            g.fill(x + 2, y + 2, x + CELL - 4, y + CELL - 6, 0xFF000000 | Marker.COLORS[i]);
        }
        for (int i = 0; i < Marker.ICONS; i++) {
            int x = left() + 12 + i * CELL, y = top() + 66;
            if (i == marker.icon()) g.fill(x, y, x + CELL - 2, y + CELL - 2, Plaque.DARK);
            g.fill(x + 1, y + 1, x + CELL - 3, y + CELL - 3, 0xFFF4EAD2);
            Seals.draw(g, x + CELL / 2f - 1, y + CELL / 2f - 1, 1.4f, i, marker.argb(), 0xFF);
        }
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!marker.death() && event.x() >= left() + 12 && event.x() < left() + 12 + 8 * CELL) {
            int i = (int) (event.x() - left() - 12) / CELL;
            double y = event.y() - top();
            if (y >= 42 && y < 42 + CELL - 4) {
                marker = with(i, marker.icon());
                return true;
            }
            if (y >= 66 && y < 66 + CELL - 2) {
                marker = with(marker.color(), i);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private Marker with(int color, int icon) { return new Marker(marker.id(), marker.name(), marker.x(), marker.y(), marker.z(), color, icon, marker.hidden(), marker.death()); }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.isConfirmation() && getFocused() == name) {
            save();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
