package dev.alan.cultivation.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.AlchemyMenu;
import dev.alan.cultivation.alchemy.Brewing;
import dev.alan.cultivation.alchemy.BrewOrder;
import dev.alan.cultivation.alchemy.Catalyst;
import dev.alan.cultivation.alchemy.CauldronType;
import dev.alan.cultivation.alchemy.ElementStore;
import dev.alan.cultivation.alchemy.ElementValues;
import dev.alan.cultivation.alchemy.Elements;
import dev.alan.cultivation.alchemy.Grade;
import dev.alan.cultivation.alchemy.Herb;
import dev.alan.cultivation.alchemy.Pill;
import dev.alan.cultivation.alchemy.PillItem;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.spell.Element;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Brewing and forging. What was picked last stays picked while the game runs. */
public final class AlchemyScreen extends AbstractContainerScreen<AlchemyMenu> {
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFF9AA5A8, RED = 0xFFFF7A6A, GREEN = 0xFF7CFFB2, GOLD = 0xFFF0DC9A, FRAME = 0xFFAE7B45;
    private static final int LEFT = 12, BODY = 34, BAR_Y = 108, BAR_W = 224;
    /** Milliseconds the needle takes from one end to the other. */
    private static final int SWEEP = 850;
    private static Pill pill = Pill.QI_GATHERING;
    private static Catalyst catalyst = Catalyst.of(Herb.SPIRIT_GRASS);
    /** The core offered in the slot next to the herbs: the last one picked. */
    private static Catalyst core = Catalyst.core(Element.WOOD, 1);
    private static int grade = 1;
    private static CauldronType kind = CauldronType.COPPER;

    private final Player player;
    /** Which tab is open; until one is picked it depends on what was opened, which arrives a moment after the screen. */
    private @org.jspecify.annotations.Nullable Boolean picked;
    private Button brewTab, forgeTab, one, eight, all, stop, forge;
    private long needleSince = -1;
    /** Whether the table of all cores is open. It takes the place of everything below the pills. */
    private boolean choosing;

    public AlchemyScreen(AlchemyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, AlchemyMenu.WIDTH, AlchemyMenu.HEIGHT);
        player = inventory.player;
    }

    private Button button(Component text, int x, int y, int width, Runnable action) {
        return addRenderableWidget(Button.builder(text, b -> action.run()).bounds(leftPos + x, topPos + y, width, 16).build());
    }

    @Override protected void init() {
        super.init();
        brewTab = button(Component.translatable("cultivation.alchemy.brew"), 146, 4, 46, () -> picked = false);
        forgeTab = button(Component.translatable("cultivation.alchemy.forge"), 194, 4, 46, () -> picked = true);
        one = button(Component.translatable("cultivation.alchemy.start", 1), 12, 120, 60, () -> brew(1));
        eight = button(Component.translatable("cultivation.alchemy.start", 8), 76, 120, 60, () -> brew(8));
        all = button(Component.empty(), 140, 120, 96, () -> brew(possible()));
        stop = button(Component.translatable("cultivation.alchemy.stop"), 12, 120, 224, this::stop);
        forge = button(Component.translatable("cultivation.alchemy.forge_now"), 12, 120, 224, () -> send(AlchemyMenu.FORGE + kind.ordinal()));
        update();
    }

    @Override protected void containerTick() {
        super.containerTick();
        update();
    }

    private boolean forging() { return picked != null ? picked : menu.cauldron() == null; }
    private double chance() { return menu.cauldron() == null ? 0 : Grade.chance(menu.cauldron().grade, grade); }
    private int limit() { return Math.min(catalyst.limit(), Brewing.limit(player)); }
    private int possible() { return Brewing.possible(player, pill, catalyst, grade, menu.free()); }

    private void update() {
        boolean needle = menu.needleRuns();
        if (needle && needleSince < 0) needleSince = Util.getMillis();
        if (!needle) needleSince = -1;
        grade = Math.clamp(grade, 1, limit());
        if (forging() || needle) choosing = false;
        boolean brewing = !forging() && !needle && !choosing, certain = chance() == 1;
        int possible = menu.cauldron() == null ? 0 : possible();
        brewTab.active = forging() && menu.cauldron() != null && !needle;
        forgeTab.active = !forging() && !needle;
        one.visible = brewing;
        one.active = possible >= 1;
        eight.visible = all.visible = brewing && certain;
        eight.active = possible >= 8;
        all.active = possible >= 1;
        all.setMessage(Component.translatable("cultivation.alchemy.start_all", possible));
        stop.visible = needle;
        forge.visible = forging() && !needle;
        forge.active = Brewing.canForge(player, kind);
    }

    private void send(int id) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }
    private void brew(int count) { if (count > 0) send(new BrewOrder(pill, catalyst, grade, count).encode()); }

    private int needle() {
        long time = (Util.getMillis() - needleSince) % (SWEEP * 2L);
        return (int) ((time < SWEEP ? time : SWEEP * 2L - time) * AlchemyMenu.SCALE / SWEEP);
    }

    private void stop() {
        if (needleSince >= 0) send(AlchemyMenu.STOP + needle());
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (menu.needleRuns() && event.key() == InputConstants.KEY_SPACE) {
            stop();
            return true;
        }
        return super.keyPressed(event);
    }

    // --- picking

    private static int pillX(int i) { return LEFT + i * 22; }
    private static int herbX(int i) { return 172 + i * 22; }
    private static final int CORE_X = 147;
    private static int coreX(int grade) { return 70 + (grade - 1) * 34; }
    private static int coreY(Element element) { return 56 + element.ordinal() * 17; }
    private static int gradeX(int i) { return LEFT + i * 25; }
    private static int kindX(int i) { return LEFT + i % 7 * 22; }
    private static int kindY(int i) { return BODY + i / 7 * 22; }

    private boolean over(double mx, double my, int x, int y, int w, int h) {
        double dx = mx - leftPos - x, dy = my - topPos - y;
        return dx >= 0 && dx < w && dy >= 0 && dy < h;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x(), y = event.y();
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && !menu.needleRuns()) {
            if (forging()) {
                for (CauldronType type : CauldronType.values()) if (over(x, y, kindX(type.ordinal()), kindY(type.ordinal()), 20, 20)) {
                    kind = type;
                    update();
                    return true;
                }
            } else {
                for (Pill p : Pill.values()) if (over(x, y, pillX(p.ordinal()), BODY, 20, 20)) {
                    pill = p;
                    update();
                    return true;
                }
                for (Herb h : Herb.values()) if (over(x, y, herbX(h.ordinal()), BODY, 20, 20)) {
                    catalyst = Catalyst.of(h);
                    choosing = false;
                    update();
                    return true;
                }
                if (menu.cauldron() != null && over(x, y, CORE_X, BODY, 20, 20)) {
                    choosing = !choosing;
                    update();
                    return true;
                }
                if (choosing) {
                    Catalyst picked = coreAt(x, y);
                    if (picked != null) {
                        catalyst = core = picked;
                        choosing = false;
                        update();
                        return true;
                    }
                } else for (int i = 0; i < Grade.MAX; i++) if (i < limit() && over(x, y, gradeX(i), 58, 23, 13)) {
                    grade = i + 1;
                    update();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** The core under the mouse while the table is open, or null. */
    private @org.jspecify.annotations.Nullable Catalyst coreAt(double mx, double my) {
        for (Element element : Element.values()) for (int g = 1; g <= BeastGrade.MAX; g++)
            if (over(mx, my, coreX(g), coreY(element), 33, 16)) return Catalyst.core(element, g);
        return null;
    }

    // --- drawing

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractBackground(g, mx, my, delta);
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF231A17);
        g.outline(x, y, imageWidth, imageHeight, FRAME);
        g.fill(x + 8, y + AlchemyMenu.INVENTORY_TOP - 3, x + imageWidth - 8, y + AlchemyMenu.INVENTORY_TOP - 2, 0xFF5A4030);
        for (int i = 0; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF120D0B);
            g.outline(x + slot.x - 1, y + slot.y - 1, 18, 18, i == 0 ? FRAME : 0xFF5A4A40);
        }
    }

    @Override protected void extractLabels(GuiGraphicsExtractor g, int mx, int my) {
        g.text(font, title, 8, 7, GOLD, false);
        var store = ElementStore.total(player);
        var amounts = new ArrayList<MutableComponent>();
        for (Element element : Element.values())
            amounts.add(Component.translatable("cultivation.alchemy.amount", Component.translatable(element.translationKey()), shorten(store.get(element))).withColor(element.color));
        row(g, amounts, 22, 10);
        // The slot that dissolves things.
        int middle = AlchemyMenu.DISSOLVE_X + 8;
        g.centeredText(font, Component.translatable("cultivation.alchemy.dissolve"), middle, AlchemyMenu.DISSOLVE_Y - 12, GOLD);
        g.textWithWordWrap(font, Component.translatable(ElementStore.exists(player) ? "cultivation.alchemy.dissolve_hint" : "cultivation.alchemy.no_store"),
            180, AlchemyMenu.DISSOLVE_Y + 21, 62, ElementStore.exists(player) ? GREY : RED, false);
        if (forging()) forgeLabels(g);
        else brewLabels(g);
    }

    /** Texts next to each other, squeezed when they would not fit. */
    private void row(GuiGraphicsExtractor g, List<? extends Component> texts, int y, int gap) {
        int width = (texts.size() - 1) * gap;
        for (Component text : texts) width += font.width(text);
        float scale = Math.min(1, BAR_W / (float) Math.max(1, width));
        g.pose().pushMatrix();
        g.pose().translate(LEFT, y + 4 * (1 - scale));
        g.pose().scale(scale, scale);
        int x = 0;
        for (Component text : texts) {
            g.text(font, text, x, 0, WHITE, false);
            x += font.width(text) + gap;
        }
        g.pose().popMatrix();
    }

    private static String shorten(long amount) {
        return amount < 10_000 ? Long.toString(amount) : amount < 1_000_000 ? amount / 1000 + "K" : amount < 1_000_000_000 ? amount / 1_000_000 + "M" : "999M+";
    }

    private void box(GuiGraphicsExtractor g, int x, int y, boolean picked, ItemStack stack, boolean dim) {
        g.fill(x, y, x + 20, y + 20, picked ? 0xFF5A3A20 : 0xFF17100D);
        g.outline(x, y, 20, 20, picked ? GOLD : 0xFF5A4A40);
        g.fakeItem(stack, x + 2, y + 2);
        if (dim) g.fill(x + 1, y + 1, x + 19, y + 19, 0x68171010);
    }

    private void brewLabels(GuiGraphicsExtractor g) {
        CauldronType cauldron = menu.cauldron();
        if (cauldron == null) return;
        for (Pill p : Pill.values()) box(g, pillX(p.ordinal()), BODY, p == pill, PillItem.stack(p, grade, 1), false);
        for (Herb h : Herb.values()) {
            var item = AlchemyContent.HERBS.get(h).asItem();
            int count = Brewing.count(player, item);
            box(g, herbX(h.ordinal()), BODY, catalyst.herb() == h, new ItemStack(item), count == 0 && !menu.free());
            g.itemDecorations(font, new ItemStack(item), herbX(h.ordinal()) + 2, BODY + 2, shorten(count));
        }
        int cores = Brewing.count(player, core::matches);
        box(g, CORE_X, BODY, catalyst == core || choosing, core.stack(), cores == 0 && !menu.free());
        g.itemDecorations(font, core.stack(), CORE_X + 2, BODY + 2, shorten(cores));
        if (choosing) {
            coreTable(g);
            return;
        }
        for (int i = 0; i < Grade.MAX; i++) {
            boolean open = i < limit(), picked = i + 1 == grade;
            g.fill(gradeX(i), 58, gradeX(i) + 23, 71, picked ? 0xFF5A3A20 : 0xFF17100D);
            g.outline(gradeX(i), 58, 23, 13, picked ? GOLD : 0xFF5A4A40);
            g.centeredText(font, Component.translatable("cultivation.grade.short", i + 1), gradeX(i) + 12, 61, !open ? 0xFF5A5250 : i + 1 <= cauldron.grade ? GREEN : GOLD);
        }
        g.text(font, PillItem.stack(pill, grade, 1).getHoverName(), LEFT, 74, WHITE, false);
        cost(g, catalyst.cost(pill, grade), 85, menu.free());
        double chance = chance();
        Component line = chance == 1 ? Component.translatable("cultivation.alchemy.certain", Math.round(Grade.doubling(cauldron.grade) * 100))
            : Component.translatable("cultivation.alchemy.chance", percent(chance), Grade.name(cauldron.grade));
        if (!menu.needleRuns()) g.text(font, line, LEFT, 96, chance == 1 ? GREEN : GOLD, false);
        ItemStack result = menu.result();
        if (menu.needleRuns()) {
            int start = BAR_W * menu.zoneStart() / AlchemyMenu.SCALE, size = Math.max(1, BAR_W * menu.zoneSize() / AlchemyMenu.SCALE), at = BAR_W * needle() / AlchemyMenu.SCALE;
            g.fill(LEFT, BAR_Y - 2, LEFT + BAR_W, BAR_Y + 8, 0xFF5A1F14);
            g.fill(LEFT + start, BAR_Y - 2, LEFT + start + size, BAR_Y + 8, 0xFFFFB030);
            g.outline(LEFT - 1, BAR_Y - 3, BAR_W + 2, 12, FRAME);
            g.fill(LEFT + at - 1, BAR_Y - 5, LEFT + at + 1, BAR_Y + 11, WHITE);
            g.text(font, Component.translatable("cultivation.alchemy.needle_hint"), LEFT, 95, WHITE, false);
        } else if (!result.isEmpty()) {
            var text = Component.translatable(menu.missed() ? "cultivation.alchemy.result_missed" : "cultivation.alchemy.result", result.getHoverName(), result.getCount());
            g.text(font, text, LEFT, 108, menu.missed() ? RED : GREEN, false);
        } else if (menu.free()) {
            g.text(font, Component.translatable("cultivation.alchemy.free"), LEFT, 108, GOLD, false);
        } else if (Brewing.limit(player) < Grade.MAX) {
            g.text(font, Component.translatable("cultivation.alchemy.layman", Grade.name(Grade.LAYMAN)), LEFT, 108, GREY, false);
        }
    }

    /** Every core by element and grade, with how many the player has. */
    private void coreTable(GuiGraphicsExtractor g) {
        for (Element element : Element.values()) {
            g.text(font, Component.translatable("cultivation.alchemy.core_row", Component.translatable(element.translationKey())), LEFT, coreY(element) + 4, element.color | 0xFF000000, false);
            for (int grade = 1; grade <= BeastGrade.MAX; grade++) {
                Catalyst each = Catalyst.core(element, grade);
                int x = coreX(grade), y = coreY(element), count = Brewing.count(player, each::matches);
                g.fill(x, y, x + 33, y + 16, each == catalyst ? 0xFF5A3A20 : 0xFF17100D);
                g.outline(x, y, 33, 16, each == catalyst ? GOLD : 0xFF5A4A40);
                g.fakeItem(each.stack(), x + 1, y);
                g.text(font, shorten(count), x + 19, y + 4, count > 0 ? WHITE : 0xFF5A5250, false);
                if (count == 0 && !menu.free()) g.fill(x + 1, y + 1, x + 18, y + 15, 0x88171010);
            }
        }
    }

    private static String percent(double chance) {
        double value = chance * 100;
        return value >= 10 ? Long.toString(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
    }

    /** Amounts in the colour of their element; red when there is not enough. */
    private void cost(GuiGraphicsExtractor g, Elements cost, int y, boolean free) {
        var store = ElementStore.total(player);
        var texts = new ArrayList<MutableComponent>();
        for (Element element : Element.values()) {
            long need = cost.get(element);
            if (need == 0) continue;
            texts.add(Component.translatable("cultivation.alchemy.amount", Component.translatable(element.translationKey()), need).withColor(free || store.get(element) >= need ? element.color : RED));
        }
        row(g, texts, y, 6);
    }

    private void forgeLabels(GuiGraphicsExtractor g) {
        for (CauldronType type : CauldronType.values())
            box(g, kindX(type.ordinal()), kindY(type.ordinal()), type == kind, new ItemStack(AlchemyContent.CAULDRONS.get(type)), !Brewing.canForge(player, type));
        g.text(font, Component.translatable("cultivation.pill.name", Grade.name(kind.grade), Component.translatable("block.cultivation." + kind.key())), LEFT, 80, WHITE, false);
        int x = 172;
        for (var material : kind.materials()) {
            int have = Brewing.count(player, material.item());
            var stack = new ItemStack(material.item());
            g.fakeItem(stack, x, BODY + 8);
            g.itemDecorations(font, stack, x, BODY + 8, null);
            var text = have + "/" + material.count();
            g.pose().pushMatrix();
            g.pose().translate(x + 8, BODY + 27);
            g.pose().scale(0.75f, 0.75f);
            g.centeredText(font, text, 0, 0, have >= material.count() ? GREEN : RED);
            g.pose().popMatrix();
            x += 24;
        }
        cost(g, kind.elements(), 91, false);
        g.text(font, kind.bindable() ? Component.translatable("cultivation.alchemy.kind_skill", Component.translatable(skill(kind)))
            : Component.translatable("cultivation.alchemy.brews", Grade.name(kind.grade)), LEFT, 103, kind.bindable() ? GOLD : GREY, false);
    }

    private static String skill(CauldronType type) {
        for (var skill : dev.alan.cultivation.alchemy.CauldronSkill.values()) if (skill.source == type) return skill.translationKey();
        throw new IllegalStateException("No skill for " + type);
    }

    @Override protected void extractTooltip(GuiGraphicsExtractor g, int mx, int my) {
        super.extractTooltip(g, mx, my);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null && hoveredSlot.hasItem()) return;
        if (forging()) {
            for (CauldronType type : CauldronType.values()) if (over(mx, my, kindX(type.ordinal()), kindY(type.ordinal()), 20, 20))
                g.setTooltipForNextFrame(font, new ItemStack(AlchemyContent.CAULDRONS.get(type)), mx, my);
            int x = 172;
            for (var material : kind.materials()) {
                if (over(mx, my, x, BODY + 8, 16, 16)) g.setTooltipForNextFrame(font, new ItemStack(material.item()), mx, my);
                x += 24;
            }
        } else if (menu.cauldron() != null) {
            for (Pill p : Pill.values()) if (over(mx, my, pillX(p.ordinal()), BODY, 20, 20)) g.setTooltipForNextFrame(font, PillItem.stack(p, grade, 1), mx, my);
            for (Herb h : Herb.values()) if (over(mx, my, herbX(h.ordinal()), BODY, 20, 20)) g.setTooltipForNextFrame(font, new ItemStack(AlchemyContent.HERBS.get(h)), mx, my);
            if (over(mx, my, CORE_X, BODY, 20, 20)) g.setTooltipForNextFrame(font, Component.translatable("cultivation.alchemy.pick_core"), mx, my);
            Catalyst hovered = choosing ? coreAt(mx, my) : null;
            if (hovered != null) g.setTooltipForNextFrame(font, hovered.stack(), mx, my);
        }
    }

    /** What a thing would dissolve into. */
    @Override protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        var lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        Elements value = ElementValues.of(stack);
        if (!value.isEmpty()) lines.add(Component.translatable("cultivation.alchemy.dissolves", list(value)).withStyle(ChatFormatting.GRAY));
        return lines;
    }

    static MutableComponent list(Elements elements) {
        var text = Component.empty();
        for (Element element : Element.values()) {
            if (elements.get(element) == 0) continue;
            if (!text.getSiblings().isEmpty()) text.append(" ");
            text.append(Component.translatable("cultivation.alchemy.amount", Component.translatable(element.translationKey()), elements.get(element)).withColor(element.color));
        }
        return text;
    }
}
