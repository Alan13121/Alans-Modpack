package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.pet.Pet;
import dev.alan.cultivation.pet.PetContent;
import dev.alan.cultivation.pet.PetLevel;
import dev.alan.cultivation.pet.PetOrder;
import dev.alan.cultivation.pet.PetRoster;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.pet.SpiritPet;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Every spirit pet on the left, what is known about the selected one and what can be done with it on the right. */
public final class PetScreen extends Screen {
    private static final int WIDTH = 380, HEIGHT = 218, ROWS = 6, ROW = 28, LIST = 148, SIDE = LIST + 18, INNER = WIDTH - SIDE - 8;
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFFA0A0A0, GOLD = 0xFFE6C66B, GREEN = 0xFF7CFFB2, RED = 0xFFFF8070, FRAME = 0xFF6E6A3F;
    /** Which kinds have been drawn already; what they are drawn from never enters the world. */
    private final Map<BeastKind, SpiritPet> models = new EnumMap<>(BeastKind.class);
    private Button field, rename, mood, compact, release, previous, next;
    private EditBox name;
    private @Nullable UUID selected;
    /** Set after the first of the two clicks it takes to let one go. */
    private boolean sure;
    private int page, left, top;

    public PetScreen() { super(Component.translatable("cultivation.pet.screen")); }

    private final CloseKey closeKey = new CloseKey(CultivationClient.PET);

    private PetRoster roster() { return Pets.roster(minecraft.player); }
    private @Nullable Pet pet() { return selected == null ? null : roster().get(selected).orElse(null); }
    private int pages() { return Math.max(1, (roster().pets().size() + ROWS - 1) / ROWS); }

    @Override protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        int x = left + SIDE, half = (INNER - 4) / 2, y = top + HEIGHT - 70;
        field = button("cultivation.pet.call", x, y, half, () -> send(PetOrder.FIELD));
        rename = button("cultivation.pet.rename", x + half + 4, y, half, this::rename);
        mood = button("cultivation.pet.helping", x, y + 22, half, () -> send(PetOrder.MOOD));
        compact = button("cultivation.pet.full_size", x + half + 4, y + 22, half, () -> send(PetOrder.COMPACT));
        release = button("cultivation.pet.release", x, y + 44, INNER, () -> {
            if (sure) send(PetOrder.RELEASE);
            sure = !sure;
            tick();
        });
        previous = button("<", left + 8, top + HEIGHT - 24, 20, () -> turn(-1));
        next = button(">", left + LIST - 12, top + HEIGHT - 24, 20, () -> turn(1));
        String typed = name != null && name.isVisible() ? name.getValue() : null;
        name = addRenderableWidget(new EditBox(font, x, top + 5, INNER, 16, Component.translatable("cultivation.pet.rename")));
        name.setMaxLength(Pet.NAME_LENGTH);
        name.setVisible(typed != null);
        if (typed != null) name.setValue(typed);
        if (selected == null) {
            select(Pets.out(minecraft.player) != null ? Pets.out(minecraft.player) : roster().favourite().map(Pet::id).orElse(null));
            for (int i = 0; i < roster().pets().size(); i++) if (roster().pets().get(i).id().equals(selected)) page = i / ROWS;
        }
        tick();
    }

    private Button button(String text, int x, int y, int width, Runnable action) {
        return addRenderableWidget(Button.builder(Component.translatable(text), b -> action.run()).bounds(x, y, width, 20).build());
    }

    private void send(PetOrder order) { send(order, ""); }
    private void send(PetOrder order, String text) { if (selected != null) ClientPlayNetworking.send(new CultivationPayloads.OrderPet(order.ordinal(), selected, text)); }

    private void turn(int by) {
        page = Math.clamp(page + by, 0, pages() - 1);
        tick();
    }

    private void select(@Nullable UUID id) {
        selected = id;
        sure = false;
        if (name != null) name.setVisible(false);
    }

    /** The first click opens a field for the name, the second one sends it. */
    private void rename() {
        if (name.isVisible()) {
            send(PetOrder.RENAME, name.getValue());
            name.setVisible(false);
            setFocused(null);
        } else if (pet() != null) {
            name.setValue(pet().name().orElse(""));
            name.setVisible(true);
            setFocused(name);
        }
        tick();
    }

    /** The server answers a moment later, so everything follows the synced list instead of the clicks. */
    @Override public void tick() {
        var pet = pet();
        if (pet == null && !roster().pets().isEmpty()) {
            select(roster().favourite().orElse(roster().pets().getFirst()).id());
            pet = pet();
        }
        page = Math.clamp(page, 0, pages() - 1);
        previous.active = page > 0;
        next.active = page < pages() - 1;
        previous.visible = next.visible = pages() > 1;
        field.visible = rename.visible = mood.visible = compact.visible = release.visible = pet != null;
        if (pet == null) return;
        boolean out = pet.id().equals(Pets.out(minecraft.player));
        field.setMessage(pet.fallen() ? Component.translatable("cultivation.pet.wait", pet.recover()) : Component.translatable(out ? "cultivation.pet.recall" : "cultivation.pet.call"));
        field.active = !pet.fallen();
        rename.setMessage(Component.translatable(name.isVisible() ? "cultivation.pet.rename_done" : "cultivation.pet.rename"));
        mood.setMessage(Component.translatable(pet.eager() ? "cultivation.pet.eager" : "cultivation.pet.helping"));
        compact.setMessage(Component.translatable(pet.compact() ? "cultivation.pet.compact" : "cultivation.pet.full_size"));
        release.setMessage(Component.translatable(sure ? "cultivation.pet.release_sure" : "cultivation.pet.release"));
    }

    private int rowY(int row) { return top + 24 + row * ROW; }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        var pets = roster().pets();
        for (int row = 0; row < ROWS && page * ROWS + row < pets.size(); row++) {
            if (event.x() < left + 8 || event.x() >= left + 8 + LIST || event.y() < rowY(row) || event.y() >= rowY(row) + ROW - 2) continue;
            select(pets.get(page * ROWS + row).id());
            send(PetOrder.CHOOSE);
            tick();
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        turn(-(int) Math.signum(dy));
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (name.isVisible() && name.isFocused()) {
            if (event.isConfirmation()) {
                rename();
                return true;
            }
            if (event.isEscape()) {
                name.setVisible(false);
                setFocused(null);
                tick();
                return true;
            }
        } else if (closeKey.pressed(event)) return true;
        return super.keyPressed(event);
    }

    @Override public boolean keyReleased(KeyEvent event) {
        if (!closeKey.released(event)) return super.keyReleased(event);
        onClose();
        return true;
    }

    // --- drawing

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(left, top, left + WIDTH, top + HEIGHT, 0xD8161810);
        g.outline(left, top, WIDTH, HEIGHT, FRAME);
        g.fill(left + SIDE - 6, top + 6, left + SIDE - 5, top + HEIGHT - 6, FRAME);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        var pets = roster().pets();
        fitted(g, Component.translatable("cultivation.pet.count", title, pets.size()), left + 8, top + 9, LIST, GOLD);
        if (pets.isEmpty()) {
            int y = top + 24;
            for (var line : font.split(Component.translatable("cultivation.pet.empty"), LIST - 8)) g.text(font, line, left + 12, y += 11, GREY, false);
            return;
        }
        for (int row = 0; row < ROWS && page * ROWS + row < pets.size(); row++) row(g, pets.get(page * ROWS + row), left + 8, rowY(row));
        if (pages() > 1) {
            var number = Component.literal(page + 1 + " / " + pages());
            g.text(font, number, left + 8 + (LIST - font.width(number)) / 2, top + HEIGHT - 18, GREY, false);
        }
        var pet = pet();
        if (pet != null) details(g, pet, left + SIDE, top + 9, a);
    }

    private static int color(Pet pet) { return ARGB.opaque(pet.kind().element.color); }

    private void row(GuiGraphicsExtractor g, Pet pet, int x, int y) {
        boolean marked = pet.id().equals(selected), out = pet.id().equals(Pets.out(minecraft.player));
        g.fill(x, y, x + LIST, y + ROW - 2, marked ? 0x60807840 : 0x40000000);
        g.outline(x, y, LIST, ROW - 2, marked ? WHITE : 0xFF46442E);
        g.fill(x + 2, y + 2, x + 4, y + ROW - 4, color(pet));
        fitted(g, pet.title(), x + 8, y + 4, LIST - 52, color(pet));
        var state = pet.fallen() ? Component.translatable("cultivation.pet.wait", pet.recover()) : out ? Component.translatable("cultivation.pet.is_out") : Component.empty();
        fitted(g, state, x + LIST - 4 - Math.min(38, font.width(state)), y + 4, 38, pet.fallen() ? RED : GREEN);
        fitted(g, Component.translatable("cultivation.pet.brief", BeastGrade.name(pet.grade()), pet.level()), x + 8, y + 14, 70, GREY);
        int bar = LIST - 88, filled = Math.round(bar * pet.health() / pet.maxHealth());
        g.fill(x + 82, y + 16, x + 82 + bar, y + 20, 0xFF302018);
        g.fill(x + 82, y + 16, x + 82 + filled, y + 20, 0xFFC04038);
    }

    private void details(GuiGraphicsExtractor g, Pet pet, int x, int y, float a) {
        if (!name.isVisible()) fitted(g, pet.title(), x, y, INNER, color(pet));
        g.fill(x, y + 13, x + 88, y + 77, 0x40000000);
        turning(g, pet, x, y + 13, x + 88, y + 77, a);
        int at = x + 94, room = INNER - 94, line = y + 14;
        // Its kind, when the name does not say it already.
        fitted(g, Component.translatable("cultivation.beast.name", BeastGrade.name(pet.grade()), Component.translatable("entity.cultivation." + pet.kind().key())), at, line, room, WHITE);
        fitted(g, Component.translatable("cultivation.pet.level", pet.level()), at, line + 13, room, GREY);
        fitted(g, Component.translatable("cultivation.pet.health", (int) Math.ceil(pet.health()), pet.maxHealth()), at, line + 26, room, GREY);
        fitted(g, Component.translatable("cultivation.pet.attack", pet.attack()), at, line + 39, room, GREY);
        fitted(g, Component.translatable("cultivation.pet.speed", Math.round(PetLevel.speed(pet.kind(), pet.grade(), pet.kind() == BeastKind.DARKWATER_TURTLE))), at, line + 52, room, GREY);
        fitted(g, Component.translatable("cultivation.pet.move", Component.translatable("cultivation.pet.move." + pet.kind().key())), x, y + 82, INNER, GOLD);
        int row = y + 95;
        for (var part : font.split(Component.translatable("cultivation.pet.ride", Component.translatable("cultivation.pet.ride." + pet.kind().key())), INNER)) {
            g.text(font, part, x, row, GREEN, false);
            row += 10;
        }
    }

    /** The beast itself, turning round slowly. All grades fill the box; a stronger glow tells them apart. */
    private void turning(GuiGraphicsExtractor g, Pet pet, int x0, int y0, int x1, int y1, float a) {
        var model = models.computeIfAbsent(pet.kind(), kind -> {
            var made = new SpiritPet(PetContent.TYPES.get(kind), minecraft.level);
            // Drawing asks for the number, which only what is in the world gets by itself.
            made.setId(Integer.MIN_VALUE + kind.ordinal());
            return made;
        });
        if (model.grade() != pet.grade()) model.setGrade(pet.grade());
        var state = minecraft.getEntityRenderDispatcher().getRenderer(model).createRenderState(model, a);
        state.shadowPieces.clear();
        state.nameTag = null;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = Util.getMillis() % 9000 / 25f;
            living.yRot = living.xRot = 0;
            living.scale = 1;
        }
        float size = Math.min((y1 - y0) * 0.72f / pet.kind().height, (x1 - x0) * 0.42f / pet.kind().width);
        var tilt = new Quaternionf().rotateX(-0.3f);
        g.entity(state, Math.min(size, 36), new Vector3f(0, pet.kind().height / 2, 0), new Quaternionf().rotateZ((float) Math.PI).mul(tilt), tilt, x0, y0, x1, y1);
    }

    /** Shrinks a line that would run out of its column. */
    private void fitted(GuiGraphicsExtractor g, Component text, int x, int y, int room, int color) {
        float scale = Math.min(1, room / (float) Math.max(1, font.width(text)));
        g.pose().pushMatrix();
        g.pose().translate(x, y + (1 - scale) * 4);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    @Override public boolean isPauseScreen() { return false; }
}
