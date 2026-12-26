package dev.alan.cultivation.client;

import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.KingRules;
import dev.alan.cultivation.secret.GateMenu;
import dev.alan.cultivation.secret.SecretRealms;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** A gate: what lies behind it, and a grade to open it with. Opening it again takes a second click, because it wipes out what is there. */
public final class GateScreen extends AbstractContainerScreen<GateMenu> {
    private static final int WIDTH = 236, HEIGHT = 178, CHOICE_Y = 98, BUTTON_Y = 152;
    private static final int WHITE = 0xFFE8F0F0, GREY = 0xFF9AA5A8, RED = 0xFFFF7A6A, GREEN = 0xFF7CFFB2, PALE = 0xFF9FE8EC;

    private final Button[] grades = new Button[BeastGrade.MAX];
    private Button open;
    private int grade = 1;
    /** The first click on "open anew" only asks. */
    private boolean asked;

    public GateScreen(GateMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, WIDTH, HEIGHT); }

    @Override protected void init() {
        super.init();
        for (int i = 0; i < grades.length; i++) {
            int chosen = i + 1;
            grades[i] = addRenderableWidget(Button.builder(Component.translatable("cultivation.gate.grade." + chosen), b -> choose(chosen)).bounds(leftPos + 10 + i * 44, topPos + CHOICE_Y, 40, 18).build());
        }
        open = addRenderableWidget(Button.builder(Component.empty(), b -> open()).bounds(leftPos + 10, topPos + BUTTON_Y, WIDTH - 20, 18).build());
        update();
    }

    private void choose(int chosen) {
        grade = chosen;
        asked = false;
        update();
    }

    private void open() {
        boolean again = menu.grade() > 0;
        if (again && !asked) {
            asked = true;
            update();
            return;
        }
        asked = false;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, again ? GateMenu.AGAIN + grade : grade);
        update();
    }

    @Override protected void containerTick() {
        super.containerTick();
        update();
    }

    private void update() {
        for (int i = 0; i < grades.length; i++) grades[i].active = i + 1 != grade;
        boolean again = menu.grade() > 0;
        open.setMessage(Component.translatable(!again ? "cultivation.gate.open" : asked ? "cultivation.gate.sure" : "cultivation.gate.again", BeastGrade.name(grade)));
        open.active = menu.inside() == 0 && (!again || menu.progress() >= 100);
    }

    private int color() { return menu.grade() == 0 ? PALE : 0xFF000000 | menu.element().color; }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractBackground(g, mx, my, delta);
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xF0121820);
        g.outline(leftPos, topPos, imageWidth, imageHeight, color());
        g.fill(leftPos + 10, topPos + CHOICE_Y - 16, leftPos + imageWidth - 10, topPos + CHOICE_Y - 15, 0xFF38444C);
        int chosen = leftPos + 10 + (grade - 1) * 44;
        g.outline(chosen - 1, topPos + CHOICE_Y - 1, 42, 20, color());
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        g.text(font, title, 10, 8, color(), true);
        int y = 24;
        if (menu.grade() == 0) y = text(g, Component.translatable("cultivation.gate.unopened.text"), y, WHITE);
        else {
            y = text(g, SecretRealms.name(menu.element(), menu.grade()), y, color());
            y = text(g, Component.translatable("cultivation.gate.trial", Component.translatable(menu.trial().translationKey()), state(menu.passed(), "passed", "waiting")), y, menu.passed() ? GREEN : WHITE);
            y = text(g, Component.translatable("cultivation.gate.king", state(menu.kingDead(), "fallen", "alive")), y, menu.kingDead() ? GREEN : WHITE);
            if (menu.progress() < 100) text(g, Component.translatable("cultivation.gate.forming", menu.progress()), y, PALE);
            else text(g, menu.inside() > 0 ? Component.translatable("cultivation.gate.inside", menu.inside()) : Component.translatable("cultivation.gate.walk_in"), y, menu.inside() > 0 ? PALE : GREY);
        }
        g.text(font, Component.translatable("cultivation.gate.choose"), 10, CHOICE_Y - 11, GREY, false);
        text(g, asked ? Component.translatable("cultivation.gate.warning") : Component.translatable("cultivation.gate.grade", KingRules.health(grade, 1), KingRules.attack(grade)), CHOICE_Y + 21, asked ? RED : GREY);
    }

    private static Component state(boolean done, String yes, String no) { return Component.translatable("cultivation.gate.state." + (done ? yes : no)); }

    private int text(GuiGraphicsExtractor g, Component text, int y, int color) {
        for (var line : font.split(text, WIDTH - 20)) {
            g.text(font, line, 10, y, color, false);
            y += 10;
        }
        return y + 3;
    }
}
