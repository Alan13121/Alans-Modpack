package dev.alan.cultivation.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.treasure.ForgeMenu;
import dev.alan.cultivation.treasure.Forging;
import dev.alan.cultivation.treasure.Inlay;
import dev.alan.cultivation.treasure.Treasure;
import dev.alan.cultivation.treasure.TreasureItem;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** The refining forge: materials on top, below them the blank. A ring closes in on a bright spot; strike when it fits. */
public final class ForgeScreen extends AbstractContainerScreen<ForgeMenu> {
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFF9AA5A8, RED = 0xFFFF7A6A, GREEN = 0xFF7CFFB2, GOLD = 0xFFF0DC9A, FRAME = 0xFFB0673A;
    private static final int[] VERDICTS = {GREY, RED, GREEN, GOLD};
    private static final int BOX_X = 12, BOX_Y = 42, BOX_W = 206, BOX_H = 96, ICON_X = 126, ICON_Y = 4;
    /** Half the size of the blank, and how far from the spot a blow still counts. */
    private static final int BLANK = 40, REACH = 16;
    /** Ticks between a blow and the next spot. */
    private static final int PAUSE = 9;

    private static final class Spark { float x, y, vx, vy; int life; }

    private final RandomSource random = RandomSource.create();
    private final List<Spark> sparks = new ArrayList<>();
    private Button start;
    /** Blows this screen knows of; the server confirms each before the next spot lights up. */
    private int struck;
    private boolean working, lit;
    private int age, pause, verdict = -1, verdictAge, spotX, spotY;

    public ForgeScreen(ForgeMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, ForgeMenu.WIDTH, ForgeMenu.HEIGHT); }

    @Override protected void init() {
        super.init();
        start = addRenderableWidget(Button.builder(Component.translatable("cultivation.forge.start"), b -> send(ForgeMenu.START)).bounds(leftPos + BOX_X + BOX_W / 2 - 40, topPos + BOX_Y + BOX_H - 22, 80, 16).build());
        update();
    }

    private void send(int id) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }

    @Override protected void containerTick() {
        super.containerTick();
        update();
        for (Iterator<Spark> all = sparks.iterator(); all.hasNext(); ) {
            Spark spark = all.next();
            spark.x += spark.vx;
            spark.y += spark.vy;
            spark.vy += 0.35f;
            if (--spark.life <= 0) all.remove();
        }
        verdictAge++;
        if (!working) return;
        if (lit) {
            age++;
            if (Forging.gone(menu.star(), age)) blow(Forging.MISSED);
        } else if (struck == menu.blows() && --pause <= 0) {
            lit = true;
            age = 0;
            int x = spotX, y = spotY;
            // Never twice in nearly the same place.
            do {
                spotX = random.nextInt(BLANK * 2 - 16) - BLANK + 8;
                spotY = random.nextInt(BLANK) - BLANK / 2;
            } while (Math.abs(x - spotX) + Math.abs(y - spotY) < 20);
        }
    }

    private void update() {
        start.visible = menu.work() == null;
        start.active = menu.ready();
        start.setMessage(Component.translatable(menu.inlaying() != null ? "cultivation.forge.inlay" : menu.reforging() ? "cultivation.forge.again" : "cultivation.forge.start"));
        if (menu.work() != null == working) return;
        working = menu.work() != null;
        struck = 0;
        lit = false;
        pause = PAUSE * 2;
        if (working) verdict = -1;
    }

    private float partial() { return minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true); }

    // Where the bright spot is, for tests as well: relative to the corner of the window.
    public boolean lit() { return lit; }
    public int spotX() { return BOX_X + BOX_W / 2 + spotX; }
    public int spotY() { return BOX_Y + BOX_H / 2 + 2 + spotY; }
    public int age() { return age; }

    private void blow(int points) {
        lit = false;
        struck++;
        pause = PAUSE;
        verdict = points;
        verdictAge = 0;
        send(ForgeMenu.BLOW + points);
        for (int i = 0; i < points * 9; i++) {
            Spark spark = new Spark();
            spark.x = spotX();
            spark.y = spotY();
            spark.vx = (random.nextFloat() - 0.5f) * 7;
            spark.vy = -random.nextFloat() * 5;
            spark.life = 6 + random.nextInt(9);
            sparks.add(spark);
        }
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double dx = event.x() - leftPos - spotX(), dy = event.y() - topPos - spotY();
        if (!lit || event.button() != InputConstants.MOUSE_BUTTON_LEFT || dx * dx + dy * dy > REACH * REACH) return super.mouseClicked(event, doubleClick);
        blow(Forging.judge(menu.star(), age + partial()));
        return true;
    }

    // --- picture

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractBackground(g, mx, my, delta);
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1C1614);
        g.outline(x, y, imageWidth, imageHeight, FRAME);
        for (int i = 0; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF0F0B0A);
            g.outline(x + slot.x - 1, y + slot.y - 1, 18, 18, i < ForgeMenu.SLOTS ? FRAME : 0xFF4A3B34);
        }
        g.fill(x + BOX_X, y + BOX_Y, x + BOX_X + BOX_W, y + BOX_Y + BOX_H, 0xFF0F0B0A);
        g.fillGradient(x + BOX_X, y + BOX_Y + BOX_H / 2, x + BOX_X + BOX_W, y + BOX_Y + BOX_H, 0x00701E08, working ? 0xB0B03A0C : 0x60502010);
        g.outline(x + BOX_X, y + BOX_Y, BOX_W, BOX_H, FRAME);
        for (Treasure treasure : Treasure.values()) g.item(TreasureItem.stack(treasure, 1), x + ICON_X + treasure.ordinal() % 5 * 18, y + ICON_Y + treasure.ordinal() / 5 * 18);
        // The server may be done a moment before this screen notices.
        if (working && menu.work() != null) work(g, x, y, menu.work());
    }

    private void work(GuiGraphicsExtractor g, int x, int y, Treasure treasure) {
        int cx = x + BOX_X + BOX_W / 2, cy = y + BOX_Y + BOX_H / 2 + 2, blows = Math.max(struck, menu.blows());
        g.enableScissor(x + BOX_X + 1, y + BOX_Y + 1, x + BOX_X + BOX_W - 1, y + BOX_Y + BOX_H - 1);
        // The finished part grows from below; what is left is glowing metal.
        int done = cy + BLANK - BLANK * 2 * blows / Forging.BLOWS;
        for (int row = -BLANK / 2 - 4; row < BLANK / 2 + 4; row++) {
            double wide = Math.sqrt(1 - Math.pow(row / (BLANK / 2.0 + 4), 2)) * (BLANK + 6);
            float heat = 0.75f + 0.25f * (float) Math.sin((System.nanoTime() / 1e9 * 2 + row * 0.12));
            if (cy + row < done) g.fill(cx - (int) wide, cy + row, cx + (int) wide, cy + row + 1, 0xFF000000 | (int) (255 * heat) << 16 | (int) ((130 - row * 2) * heat) << 8 | 40);
        }
        g.enableScissor(cx - BLANK, done, cx + BLANK, cy + BLANK);
        g.pose().pushMatrix();
        g.pose().translate(cx - BLANK, cy - BLANK);
        g.pose().scale(BLANK / 8f, BLANK / 8f);
        g.item(TreasureItem.stack(treasure, 1), 0, 0);
        g.pose().popMatrix();
        g.disableScissor();
        if (lit) {
            int sx = x + spotX(), sy = y + spotY();
            for (int r = (int) Forging.SPOT; r > 0; r -= 2) disc(g, sx, sy, r, r > 6 ? 0x60FFE080 : 0x90FFF8D0);
            float ring = Forging.ring(menu.star(), age + partial());
            circle(g, sx, sy, Forging.SPOT, 0xFFFFF0A0);
            if (ring > 0) circle(g, sx, sy, ring, WHITE);
        }
        for (Spark spark : sparks) {
            int px = x + (int) spark.x, py = y + (int) spark.y;
            g.fill(px, py, px + 2, py + 2, spark.life > 6 ? 0xFFFFF0B0 : 0xFFFF9030);
        }
        g.disableScissor();
    }

    private static void disc(GuiGraphicsExtractor g, int x, int y, int r, int color) {
        for (int row = -r; row <= r; row++) {
            int wide = (int) Math.sqrt(r * r - row * row);
            g.fill(x - wide, y + row, x + wide + 1, y + row + 1, color);
        }
    }

    private static void circle(GuiGraphicsExtractor g, int x, int y, float r, int color) {
        int steps = Math.max(12, (int) (r * 6));
        for (int i = 0; i < steps; i++) {
            double angle = Math.PI * 2 * i / steps;
            int px = x + (int) Math.round(Math.cos(angle) * r), py = y + (int) Math.round(Math.sin(angle) * r);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        g.text(font, title, 8, 7, GOLD, false);
        g.text(font, "→", 78, ForgeMenu.SLOT_Y + 4, GREY, false);
        if (working) {
            g.text(font, Component.translatable("cultivation.forge.points", Math.min(Forging.BLOWS, menu.blows()), Forging.BLOWS, menu.points()), BOX_X + 5, BOX_Y + 5, WHITE, false);
            Component goal = Component.translatable("cultivation.forge.goal", Forging.FULL, TreasureItem.qualityName(menu.star()));
            g.text(font, goal, BOX_X + BOX_W - 5 - font.width(goal), BOX_Y + 5, GREY, false);
            if (verdict >= 0 && verdictAge < 16) g.centeredText(font, Component.translatable("cultivation.forge.verdict." + verdict), spotX(), spotY() - 18 - verdictAge / 2, VERDICTS[verdict]);
            return;
        }
        int y = BOX_Y + 8;
        for (Component line : hint()) {
            g.textWithWordWrap(font, line, BOX_X + 8, y, BOX_W - 16, line.getStyle().getColor() == null ? WHITE : 0xFF000000 | line.getStyle().getColor().getValue(), false);
            y += font.split(line, BOX_W - 16).size() * 10 + 3;
        }
    }

    /** What setting the core into the treasure would do, or why it cannot be done. */
    private List<Component> inlay(Treasure treasure) {
        if (!treasure.inlayable()) return List.of(Component.translatable("cultivation.forge.inlay.never", nameOf(treasure)).withStyle(ChatFormatting.RED), Component.translatable("cultivation.forge.inlay.which").withStyle(ChatFormatting.GRAY));
        var core = Inlay.ofCore(menu.item(ForgeMenu.SIDE));
        Inlay before = Inlay.of(menu.item(ForgeMenu.MAIN));
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable("cultivation.forge.inlay.ready", core.core().getHoverName(), nameOf(treasure)));
        lines.add(core.description().copy().withColor(core.element().color));
        lines.add((before == null ? Component.translatable("cultivation.forge.inlay.free") : Component.translatable("cultivation.forge.inlay.swap", before.core().getHoverName())).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private List<Component> hint() {
        if (menu.inlaying() != null) return inlay(menu.inlaying());
        Treasure plan = menu.plan();
        if (plan == null) return List.of(Component.translatable("cultivation.forge.hint"), Component.translatable("cultivation.forge.hint.again").withStyle(ChatFormatting.GRAY), Component.translatable("cultivation.forge.hint.inlay").withStyle(ChatFormatting.GRAY));
        SpiritStone stone = ArrayContent.stone(menu.item(ForgeMenu.STONE));
        Component name = nameOf(plan);
        if (!plan.graded) return List.of(Component.translatable("cultivation.forge.plain", name), stone == null || stone == SpiritStone.LOW ? Component.empty() : Component.translatable("cultivation.forge.plain.stone").withStyle(ChatFormatting.RED));
        if (stone == null) return List.of(Component.translatable("cultivation.forge.stone", name));
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable(menu.reforging() ? "cultivation.forge.reforge" : "cultivation.forge.ready", name, TreasureItem.qualityName(stone.star())));
        lines.add(Component.translatable("cultivation.forge.how").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    /** The bare name, without a quality. */
    private static Component nameOf(Treasure treasure) { return Component.translatable("item.cultivation." + treasure.key); }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        int dx = mx - leftPos - ICON_X, dy = my - topPos - ICON_Y, index = dx >= 0 && dx < 90 && dy >= 0 ? dx / 18 + dy / 18 * 5 : -1;
        if (index < 0 || index >= Treasure.values().length) return;
        Treasure treasure = Treasure.values()[index];
        var lines = new ArrayList<Component>();
        lines.add(nameOf(treasure).copy().withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("cultivation.forge.main", treasure == Treasure.BOAT ? Component.translatable("cultivation.forge.any_boat") : treasure.mains().getFirst().getHoverName()));
        lines.add(Component.translatable("cultivation.forge.side", new ItemStack(treasure.side).getHoverName(), treasure.sideCount));
        lines.add(Component.translatable(treasure.graded ? "cultivation.forge.any_stone" : "cultivation.forge.low_stone"));
        if (treasure.inlayable()) lines.add(Component.translatable("cultivation.forge.inlayable").withStyle(ChatFormatting.GRAY));
        g.setComponentTooltipForNextFrame(font, lines, mx, my);
    }
}
