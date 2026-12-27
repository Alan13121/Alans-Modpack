package dev.alan.guide.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.guide.quest.ClaimReward;
import dev.alan.guide.quest.QuestBook;
import dev.alan.guide.quest.QuestBook.Group;
import dev.alan.guide.quest.QuestBook.Page;
import dev.alan.guide.quest.QuestBook.Quest;
import dev.alan.guide.quest.QuestBook.Reward;
import dev.alan.guide.quest.QuestProgress;
import dev.alan.guide.quest.QuestProgress.State;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The quest book: modules on the left; on the right the chosen module's quests as nodes, one column per stage, with the picked
 * quest explained below. The first row on the left is an overview with the stage and the next quest of every module.
 * Rewards are claimed here. What there is comes from {@link QuestBook}, how far the player is from {@link ClientQuests}.
 */
public final class QuestScreen extends Screen {
    static final int SIDE_W = 108, ROW_H = 18, HEAD_H = 18, STAGE_H = 13, DETAIL_H = 72, NODE = 26, COLUMN_W = 80, NODE_ROW_H = 43, OVERVIEW_ROW_H = 26;
    private static final int PAPER = 0xFFEBDDB8, SIDE = 0xFFD6C198, SELECT = 0xFFEBDDB8, HOVER = 0xFFE0CDA2, EDGE = 0xFF5A3E1B, BAND = 0xFFE3D2A8;
    private static final int INK = 0xFF3B2A14, HEADING = 0xFF8B2E16, FAINT = 0xFF8A7653, GOLD = 0xFFB8790A, GREEN = 0xFF3F7A2A, BLUE = 0xFF2C5F8A, LINE = 0xFFA58E62;
    private static final String OVERVIEW = "";

    /** One line of the list on the left; exactly one of page and group is set, or neither for the overview. */
    private record Row(@Nullable Page page, @Nullable Group group) {}

    // Remembered between openings, so the book opens where it was closed.
    private static String page = OVERVIEW, picked = "";
    private static boolean folded = true;

    private static final Map<String, ItemStack> ICONS = new HashMap<>();

    private final @Nullable Screen parent;
    private int left, top, panelW, panelH, mapX, mapW, mapY, mapH, sideScroll, scrollX, scrollY;
    private boolean dragging;
    private Button claim, claimAll, read;

    public QuestScreen() { this(null); }

    /** {@code parent} (the inventory, when opened from its button) is shown again on close. */
    public QuestScreen(@Nullable Screen parent) {
        super(Component.translatable("quest.guide.title"));
        this.parent = parent;
    }

    /** Opens the book on a page, with a quest picked when the id is not empty. */
    public static void show(String pageId, String questId) {
        page = pageId;
        picked = questId;
        if (!pageId.isEmpty() && !QuestBook.get().page(pageId).group().isEmpty()) folded = false;
    }

    public static String shownPage() { return page; }
    public static String shownQuest() { return picked; }

    private static QuestBook book() { return QuestBook.get(); }
    private static QuestProgress progress() { return ClientQuests.progress(); }
    private static @Nullable Page current() { return page.isEmpty() ? null : book().page(page); }
    private static Component tr(String key, Object... args) { return Component.translatable("quest.guide." + key, args); }

    private static ItemStack icon(String id) {
        return ICONS.computeIfAbsent(id, key -> BuiltInRegistries.ITEM.getOptional(Identifier.parse(key)).map(i -> i.getDefaultInstance()).orElse(ItemStack.EMPTY));
    }

    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }

    // ---- layout

    @Override protected void init() {
        panelW = Math.min(width - 16, SIDE_W + 4 * COLUMN_W + 40);
        panelH = Math.min(height - 30, 300);
        left = (width - panelW) / 2;
        top = Math.max(4, (height - panelH - 24) / 2);
        mapX = left + SIDE_W;
        mapW = panelW - SIDE_W;
        mapY = top + HEAD_H + STAGE_H;
        mapH = panelH - HEAD_H - STAGE_H - DETAIL_H;
        int buttons = top + panelH + 4;
        claimAll = addRenderableWidget(Button.builder(tr("claim_all"), b -> claim("")).bounds(left, buttons, SIDE_W, 20).build());
        addRenderableWidget(Button.builder(tr("manual"), b -> minecraft.gui.setScreen(new HandbookScreen(this))).bounds(left + panelW - 144, buttons, 70, 20).build());
        addRenderableWidget(Button.builder(tr("close"), b -> onClose()).bounds(left + panelW - 70, buttons, 70, 20).build());
        int detailButtons = top + panelH - 21;
        read = addRenderableWidget(Button.builder(tr("read_more"), b -> readMore()).bounds(left + panelW - 148, detailButtons, 70, 18).build());
        claim = addRenderableWidget(Button.builder(tr("claim"), b -> claim(picked)).bounds(left + panelW - 74, detailButtons, 70, 18).build());
        revealPage();
        revealPicked();
        updateButtons();
    }

    private void claim(String quest) { ClientPlayNetworking.send(new ClaimReward(quest)); }

    private void readMore() {
        Quest quest = book().quest(picked);
        if (quest != null) minecraft.gui.setScreen(new HandbookScreen(this, quest.chapter()));
    }

    private void updateButtons() {
        Quest quest = current() == null ? null : book().quest(picked);
        read.visible = quest != null;
        claim.visible = quest != null && progress().state(quest) == State.CLAIMABLE;
        claimAll.active = progress().anyClaimable();
    }

    @Override public void tick() { updateButtons(); }

    private static List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(null, null));
        for (Page p : book().pages()) if (p.group().isEmpty()) rows.add(new Row(p, null));
        for (Group group : book().groups()) {
            rows.add(new Row(null, group));
            if (!folded) for (Page p : book().pages()) if (p.group().equals(group.id())) rows.add(new Row(p, null));
        }
        return rows;
    }

    private int maxSideScroll() { return Math.max(0, rows().size() * ROW_H - panelH); }

    private void revealPage() {
        var rows = rows();
        for (int i = 0; i < rows.size(); i++)
            if (rows.get(i).group() == null && (rows.get(i).page() == null ? page.isEmpty() : rows.get(i).page().id().equals(page)))
                sideScroll = Math.max(Math.min(sideScroll, i * ROW_H), (i + 1) * ROW_H - panelH);
        sideScroll = Math.clamp(sideScroll, 0, maxSideScroll());
    }

    private void open(String pageId) {
        if (!pageId.equals(page)) {
            Quest next = pageId.isEmpty() ? null : progress().next(book().page(pageId));
            show(pageId, next == null ? "" : next.id());
            scrollX = scrollY = 0;
        }
        revealPage();
        revealPicked();
        updateButtons();
    }

    private void pick(Quest quest) {
        if (!quest.page().equals(page)) scrollX = scrollY = 0;
        show(quest.page(), quest.id());
        revealPage();
        revealPicked();
        updateButtons();
    }

    private int columnW(Page p) { return Math.max(COLUMN_W, Math.min(mapW / p.stages(), COLUMN_W + 24)); }
    private int mapContentW(Page p) { return columnW(p) * p.stages(); }

    private int contentH() {
        Page p = current();
        if (p == null) return overview().size() * OVERVIEW_ROW_H + 14;
        int rows = 0;
        for (Quest quest : book().quests(p)) rows = Math.max(rows, quest.row() + 1);
        return rows * NODE_ROW_H + 4;
    }

    /** The overview has no stage names and no detail pane, so its list is taller. */
    private int viewY() { return current() == null ? top + HEAD_H : mapY; }
    private int viewH() { return current() == null ? panelH - HEAD_H : mapH; }

    private void scrollTo(int x, int y) {
        Page p = current();
        scrollX = Math.clamp(x, 0, p == null ? 0 : Math.max(0, mapContentW(p) - mapW));
        scrollY = Math.clamp(y, 0, Math.max(0, contentH() - viewH()));
    }

    private void revealPicked() {
        Quest quest = book().quest(picked);
        Page p = current();
        if (p == null || quest == null) {
            scrollTo(scrollX, scrollY);
            return;
        }
        int x = quest.stage() * columnW(p), y = quest.row() * NODE_ROW_H;
        scrollTo(Math.max(Math.min(scrollX, x), x + columnW(p) - mapW), Math.max(Math.min(scrollY, y), y + NODE_ROW_H + 4 - mapH));
    }

    private int nodeX(Page p, Quest quest) { return mapX + quest.stage() * columnW(p) + (columnW(p) - NODE) / 2 - scrollX; }
    private int nodeY(Quest quest) { return mapY + 3 + quest.row() * NODE_ROW_H - scrollY; }

    /** Middle of a quest's node on the screen, for the tests. */
    public int[] nodeCenter(String id) {
        Quest quest = book().quest(id);
        return new int[] {nodeX(book().page(quest.page()), quest) + NODE / 2, nodeY(quest) + NODE / 2};
    }

    /** Middle of a page's row in the list on the left, for the tests. */
    public int[] rowCenter(String pageId) {
        var rows = rows();
        for (int i = 0; i < rows.size(); i++)
            if (rows.get(i).page() != null && rows.get(i).page().id().equals(pageId)) return new int[] {left + SIDE_W / 2, top + i * ROW_H - sideScroll + ROW_H / 2};
        throw new IllegalArgumentException("No row for " + pageId);
    }

    public int[] claimButton() { return new int[] {claim.getX() + claim.getWidth() / 2, claim.getY() + claim.getHeight() / 2}; }
    public int[] claimAllButton() { return new int[] {claimAll.getX() + claimAll.getWidth() / 2, claimAll.getY() + claimAll.getHeight() / 2}; }
    /** On the "after: ..." line of a quest whose turn has not come. */
    public int[] parentLine() { return new int[] {mapX + 12, detailY() + 44}; }
    public int[] readButton() { return new int[] {read.getX() + read.getWidth() / 2, read.getY() + read.getHeight() / 2}; }

    /** Modules, and of the grouped pages those the player has started; the first of a group stands in until then. */
    private static List<Page> overview() {
        List<Page> list = new ArrayList<>();
        for (Page p : book().pages()) if (p.group().isEmpty()) list.add(p);
        for (Group group : book().groups()) {
            var pages = book().pages().stream().filter(p -> p.group().equals(group.id())).toList();
            var started = pages.stream().filter(p -> progress().done(p) > 0).toList();
            list.addAll(started.isEmpty() ? pages.subList(0, 1) : started);
        }
        return list;
    }

    // ---- drawing

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(left - 2, top - 2, left + panelW + 2, top + panelH + 2, EDGE);
        g.fill(left, top, left + panelW, top + panelH, PAPER);
        g.fill(left, top, left + SIDE_W, top + panelH, SIDE);
        g.fill(left + SIDE_W - 1, top, left + SIDE_W, top + panelH, EDGE);
        drawSide(g, mouseX, mouseY);
        Page p = current();
        if (p == null) drawOverview(g, mouseX, mouseY);
        else {
            drawHead(g, p);
            drawMap(g, p, mouseX, mouseY);
            drawDetail(g, p, mouseX, mouseY);
        }
    }

    private void clipped(GuiGraphicsExtractor g, Component text, int x, int y, int w, int color) {
        g.text(font, fit(text.getString(), w), x, y, color, false);
    }

    private String fit(String text, int w) {
        return font.width(text) <= w ? text : font.plainSubstrByWidth(text, w - font.width("…")) + "…";
    }

    private void right(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        g.text(font, text, x - font.width(text), y, color, false);
    }

    private void drawSide(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        var rows = rows();
        g.enableScissor(left, top, left + SIDE_W - 1, top + panelH);
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int y = top + i * ROW_H - sideScroll;
            if (y + ROW_H < top || y > top + panelH) continue;
            boolean selected = row.group() == null && (row.page() == null ? page.isEmpty() : row.page().id().equals(page));
            boolean hover = row == rowAt(rows, mouseX, mouseY);
            if (selected || hover) g.fill(left, y, left + SIDE_W - 1, y + ROW_H, selected ? SELECT : HOVER);
            int indent = row.page() != null && !row.page().group().isEmpty() ? 6 : 0;
            Component name = row.page() != null ? Component.translatable(row.page().nameKey())
                : row.group() != null ? Component.translatable(row.group().nameKey()) : tr("overview");
            g.item(icon(row.page() != null ? row.page().icon() : row.group() != null ? row.group().icon() : "minecraft:compass"), left + 2 + indent, y + 1);
            int end = left + SIDE_W - 5;
            boolean waiting = false;
            if (row.page() != null) {
                int done = progress().done(row.page()), total = book().quests(row.page()).size();
                Component count = Component.literal(done + "/" + total);
                right(g, count, end, y + 5, done == total ? GREEN : FAINT);
                end -= font.width(count) + 2;
                waiting = progress().claimable(row.page());
            } else if (row.group() != null) {
                g.text(font, folded ? "▸" : "▾", end - 6, y + 5, INK, false);
                end -= 9;
                waiting = folded && book().pages().stream().anyMatch(p -> p.group().equals(row.group().id()) && progress().claimable(p));
            }
            if (waiting) {
                g.text(font, "!", end - 3, y + 5, HEADING, false);
                end -= 6;
            }
            int x = left + 21 + indent;
            clipped(g, name, x, y + 5, end - x, selected ? HEADING : INK);
        }
        g.disableScissor();
        if (maxSideScroll() > 0) scrollbar(g, left + SIDE_W - 3, top, panelH, sideScroll, rows.size() * ROW_H);
    }

    private static void scrollbar(GuiGraphicsExtractor g, int x, int y, int h, int scroll, int content) {
        int thumb = Math.max(12, h * h / content);
        int thumbY = y + (h - thumb) * scroll / Math.max(1, content - h);
        g.fill(x, thumbY, x + 2, thumbY + thumb, EDGE);
    }

    private Component stageText(Page p) {
        int stage = progress().stage(p);
        return stage == p.stages() ? tr("page_done") : tr("stage_now", Component.translatable(p.stageKey(stage)));
    }

    private void drawHead(GuiGraphicsExtractor g, Page p) {
        int done = progress().done(p), total = book().quests(p).size();
        Component name = Component.translatable(p.nameKey());
        g.text(font, name, mapX + 7, top + 6, HEADING, false);
        g.text(font, stageText(p), mapX + 7 + font.width(name) + 12, top + 6, done == total ? GREEN : BLUE, false);
        right(g, Component.literal(done + "/" + total), left + panelW - 7, top + 6, done == total ? GREEN : FAINT);
    }

    private void drawMap(GuiGraphicsExtractor g, Page p, int mouseX, int mouseY) {
        int w = columnW(p), now = progress().stage(p);
        int bandY = top + HEAD_H;
        g.enableScissor(mapX, bandY, left + panelW, mapY + mapH);
        for (int i = 0; i < p.stages(); i++) {
            int x = mapX + i * w - scrollX;
            if (i % 2 == 0) g.fill(x, bandY, x + w, mapY + mapH, BAND);
            if (i == now) g.fill(x + 2, bandY + STAGE_H - 2, x + w - 2, bandY + STAGE_H - 1, BLUE);
            String label = fit((i + 1) + " " + Component.translatable(p.stageKey(i)).getString(), w - 4);
            g.text(font, label, x + (w - font.width(label)) / 2, bandY + 2, i == now ? BLUE : i < now ? GREEN : FAINT, false);
        }
        g.disableScissor();
        g.enableScissor(mapX, mapY, left + panelW, mapY + mapH);
        for (Quest quest : book().quests(p)) {
            Quest before = book().quest(quest.parent());
            if (before != null && before.page().equals(p.id())) drawLink(g, p, before, quest);
        }
        Quest hovered = questAt(mouseX, mouseY);
        for (Quest quest : book().quests(p)) drawNode(g, p, quest, quest == hovered);
        g.disableScissor();
        if (contentH() > mapH) scrollbar(g, left + panelW - 3, mapY, mapH, scrollY, contentH());
        if (hovered != null) g.setTooltipForNextFrame(font, Component.translatable(hovered.titleKey()), mouseX, mouseY);
    }

    /** From the quest before to the next one: straight down inside a stage, otherwise across and then along the gap in front of the next column. */
    private void drawLink(GuiGraphicsExtractor g, Page p, Quest from, Quest to) {
        int color = progress().of(from).done() ? GREEN : LINE;
        int x0 = nodeX(p, from) + NODE / 2, y0 = nodeY(from) + NODE / 2, x1 = nodeX(p, to) + NODE / 2, y1 = nodeY(to) + NODE / 2;
        if (from.stage() == to.stage()) {
            if (Math.abs(to.row() - from.row()) == 1) g.fill(x0 - 1, Math.min(y0, y1), x0 + 1, Math.max(y0, y1), color);
            else {   // around the quests in between
                int side = x0 - NODE / 2 - 5;
                g.fill(side, y0 - 1, x0, y0 + 1, color);
                g.fill(side, Math.min(y0, y1), side + 2, Math.max(y0, y1), color);
                g.fill(side, y1 - 1, x1, y1 + 1, color);
            }
            return;
        }
        int gap = to.stage() > from.stage() ? x1 - columnW(p) / 2 : x1 + columnW(p) / 2;
        g.fill(Math.min(x0, gap), y0 - 1, Math.max(x0, gap), y0 + 1, color);
        g.fill(gap - 1, Math.min(y0, y1) - 1, gap + 1, Math.max(y0, y1) + 1, color);
        g.fill(Math.min(gap, x1), y1 - 1, Math.max(gap, x1), y1 + 1, color);
    }

    private void drawNode(GuiGraphicsExtractor g, Page p, Quest quest, boolean hover) {
        int x = nodeX(p, quest), y = nodeY(quest);
        State state = progress().state(quest);
        boolean chosen = quest.id().equals(picked);
        if (chosen || hover) g.fill(x - 3, y - 2, x + NODE + 3, y + NODE + 11, chosen ? 0xFFCDB37C : HOVER);
        if (state == State.OPEN) g.outline(x - 1, y - 1, NODE + 2, NODE + 2, BLUE);
        if (state == State.CLAIMABLE && Util.getMillis() / 400 % 2 == 0) g.outline(x - 1, y - 1, NODE + 2, NODE + 2, 0xFFFFB400);
        var frame = Identifier.withDefaultNamespace("advancements/" + quest.frame() + "_frame_" + (state == State.DONE || state == State.CLAIMABLE ? "obtained" : "unobtained"));
        g.blitSprite(RenderPipelines.GUI_TEXTURED, frame, x, y, NODE, NODE, state == State.LOCKED ? 0xFF9A9A9A : state == State.DONE ? 0xFF9FE08A : 0xFFFFFFFF);
        g.item(icon(quest.icon()), x + 5, y + 5);
        if (state == State.LOCKED) g.fill(x + 4, y + 4, x + NODE - 4, y + NODE - 4, 0x90808080);
        if (state == State.DONE) g.text(font, "✔", x + NODE - 8, y + NODE - 9, 0xFF55FF55, true);
        if (state == State.CLAIMABLE) g.text(font, "!", x + NODE - 5, y - 1, 0xFFFFE000, true);
        String title = fit(Component.translatable(quest.titleKey()).getString(), columnW(p) - 4);
        int color = switch (state) { case LOCKED -> FAINT; case OPEN -> INK; case CLAIMABLE -> GOLD; case DONE -> GREEN; };
        int titleX = x + NODE / 2 - font.width(title) / 2;
        // The links pass behind the names.
        g.fill(titleX - 1, y + NODE + 1, titleX + font.width(title) + 1, y + NODE + 11, chosen ? 0xFFCDB37C : hover ? HOVER : quest.stage() % 2 == 0 ? BAND : PAPER);
        g.text(font, title, titleX, y + NODE + 2, color, false);
    }

    private int detailY() { return top + panelH - DETAIL_H; }

    private void drawDetail(GuiGraphicsExtractor g, Page p, int mouseX, int mouseY) {
        int x = mapX + 7, y = detailY(), end = left + panelW - 7;
        g.fill(mapX, y, left + panelW, y + 1, EDGE);
        Quest quest = book().quest(picked);
        if (quest == null) {
            int line = y + 8;
            for (FormattedCharSequence part : font.split(tr("pick"), end - x)) {
                g.text(font, part, x, line, FAINT, false);
                line += 10;
            }
            return;
        }
        State state = progress().state(quest);
        Component status = tr("state." + state.name().toLowerCase(java.util.Locale.ROOT));
        int statusColor = switch (state) { case LOCKED -> FAINT; case OPEN -> BLUE; case CLAIMABLE -> GOLD; case DONE -> GREEN; };
        right(g, status, end, y + 5, statusColor);
        int titleEnd = end - font.width(status) - 6;
        if (quest.side()) {
            right(g, tr("side"), titleEnd, y + 5, FAINT);
            titleEnd -= font.width(tr("side")) + 6;
        }
        clipped(g, Component.translatable(quest.titleKey()), x, y + 5, titleEnd - x, HEADING);

        Component description = Component.translatable(quest.descriptionKey());
        var lines = font.split(description, end - x);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.text(font, lines.get(i), x, y + 17 + i * 10, INK, false);
        if (lines.size() > 2 && inside(mouseX, mouseY, x, y + 17, end - x, 20)) g.setTooltipForNextFrame(font, lines, mouseX, mouseY);

        int noteY = y + 40, noteEnd = end;
        Component count = countText(quest);
        if (count != null) {
            right(g, count, end, noteY, BLUE);
            noteEnd -= font.width(count) + 8;
        }
        if (state == State.LOCKED) {
            Quest before = book().quest(quest.parent());
            boolean hover = overParent(mouseX, mouseY);
            clipped(g, parentText(before), x, noteY, noteEnd - x, hover ? HEADING : BLUE);
        } else if (quest.steps() > 1) {
            int met = state == State.OPEN ? Math.min(progress().of(quest).steps(), quest.steps()) : quest.steps();
            g.text(font, tr("progress", met, quest.steps()), x, noteY, state == State.OPEN ? BLUE : GREEN, false);
        }

        int rewardY = y + DETAIL_H - 20;
        int color = state == State.DONE ? FAINT : INK;
        Component xp = tr("xp", quest.exp());
        g.text(font, xp, x, rewardY + 5, color, false);
        int itemX = x + font.width(xp) + 8;
        for (Reward reward : quest.rewards()) {
            ItemStack stack = icon(reward.item()).copyWithCount(reward.count());
            g.item(stack, itemX, rewardY);
            g.itemDecorations(font, stack, itemX, rewardY);
            if (inside(mouseX, mouseY, itemX, rewardY, 16, 16))
                g.setTooltipForNextFrame(font, reward.label().isEmpty() ? stack.getHoverName() : Component.translatable(reward.label()), mouseX, mouseY);
            itemX += 20;
        }
    }

    /** The running total of an unfinished quest, or null when nobody counts for it. */
    public static @Nullable Component countText(Quest quest) {
        var entry = progress().of(quest);
        return entry.counted() ? Component.translatable(quest.countKey(), entry.count(), entry.goal()) : null;
    }

    private static Component parentText(Quest before) {
        Component title = Component.translatable(before.titleKey());
        return before.page().equals(page) ? tr("parent", title) : tr("parent_elsewhere", title, Component.translatable(book().page(before.page()).nameKey()));
    }

    /** Whether the mouse is on the "after: ..." line, which leads to that quest. */
    private boolean overParent(double mouseX, double mouseY) {
        Quest quest = current() == null ? null : book().quest(picked);
        return quest != null && progress().state(quest) == State.LOCKED
            && inside(mouseX, mouseY, mapX + 7, detailY() + 38, font.width(parentText(book().quest(quest.parent()))), 12);
    }

    private void drawOverview(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, tr("overview"), mapX + 7, top + 6, HEADING, false);
        int done = book().pages().stream().mapToInt(progress()::done).sum(), all = book().pages().stream().mapToInt(p -> book().quests(p).size()).sum();
        right(g, Component.literal(done + "/" + all), left + panelW - 7, top + 6, FAINT);
        int y0 = top + HEAD_H;
        g.enableScissor(mapX, y0, left + panelW, top + panelH);
        var list = overview();
        Page hovered = overviewAt(mouseX, mouseY);
        for (int i = 0; i < list.size(); i++) {
            Page p = list.get(i);
            int y = y0 + i * OVERVIEW_ROW_H - scrollY, end = left + panelW - 8;
            if (p == hovered) g.fill(mapX, y, left + panelW, y + OVERVIEW_ROW_H, HOVER);
            else if (i % 2 == 0) g.fill(mapX, y, left + panelW, y + OVERVIEW_ROW_H, BAND);
            g.item(icon(p.icon()), mapX + 6, y + 5);
            int count = progress().done(p), total = book().quests(p).size();
            Component name = Component.translatable(p.nameKey());
            g.text(font, name, mapX + 28, y + 3, INK, false);
            g.text(font, stageText(p), mapX + 28 + font.width(name) + 10, y + 3, count == total ? GREEN : BLUE, false);
            right(g, Component.literal(count + "/" + total), end, y + 3, count == total ? GREEN : FAINT);
            if (progress().claimable(p)) right(g, tr("state.claimable"), end, y + 14, GOLD);
            Quest next = progress().next(p);
            if (next != null) {
                var line = tr("next", Component.translatable(next.titleKey())).copy();
                Component sum = countText(next);
                clipped(g, sum == null ? line : line.append("  ").append(sum), mapX + 28, y + 14, end - mapX - 28 - 60, FAINT);
            }
        }
        if (!book().groups().isEmpty()) clipped(g, tr("other_paths"), mapX + 7, y0 + list.size() * OVERVIEW_ROW_H - scrollY + 4, mapW - 14, FAINT);
        g.disableScissor();
        if (contentH() > viewH()) scrollbar(g, left + panelW - 3, y0, viewH(), scrollY, contentH());
    }

    // ---- input

    private static boolean inside(double x, double y, int x0, int y0, int w, int h) { return x >= x0 && x < x0 + w && y >= y0 && y < y0 + h; }

    private @Nullable Row rowAt(List<Row> rows, double x, double y) {
        if (!inside(x, y, left, top, SIDE_W - 1, panelH)) return null;
        int i = (int) (y - top + sideScroll) / ROW_H;
        return i < rows.size() ? rows.get(i) : null;
    }

    private @Nullable Quest questAt(double x, double y) {
        Page p = current();
        if (p == null || !inside(x, y, mapX, mapY, mapW, mapH)) return null;
        for (Quest quest : book().quests(p)) if (inside(x, y, nodeX(p, quest) - 3, nodeY(quest) - 2, NODE + 6, NODE + 13)) return quest;
        return null;
    }

    private @Nullable Page overviewAt(double x, double y) {
        if (current() != null || !inside(x, y, mapX, top + HEAD_H, mapW, panelH - HEAD_H)) return null;
        int i = (int) (y - top - HEAD_H + scrollY) / OVERVIEW_ROW_H;
        var list = overview();
        return i < list.size() ? list.get(i) : null;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        dragging = false;
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        Row row = rowAt(rows(), event.x(), event.y());
        if (row != null) {
            if (row.group() != null) {
                folded = !folded;
                sideScroll = Math.clamp(sideScroll, 0, maxSideScroll());
            } else open(row.page() == null ? OVERVIEW : row.page().id());
            return true;
        }
        Page listed = overviewAt(event.x(), event.y());
        if (listed != null) {
            open(listed.id());
            return true;
        }
        Quest quest = questAt(event.x(), event.y());
        if (quest != null) {
            pick(quest);
            return true;
        }
        if (overParent(event.x(), event.y())) {
            pick(book().quest(book().quest(picked).parent()));
            return true;
        }
        dragging = inside(event.x(), event.y(), mapX, viewY(), mapW, viewH());
        return dragging;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!dragging) return super.mouseDragged(event, dx, dy);
        dragX += dx;
        dragY += dy;
        int x = (int) dragX, y = (int) dragY;   // whole pixels now, the rest with the next movement
        dragX -= x;
        dragY -= y;
        scrollTo(scrollX - x, scrollY - y);
        return true;
    }
    private double dragX, dragY;

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        dragX = dragY = 0;
        return super.mouseReleased(event);
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        int step = (int) Math.signum(dy);
        if (inside(x, y, left, top, SIDE_W, panelH)) sideScroll = Math.clamp(sideScroll - step * ROW_H, 0, maxSideScroll());
        else if (contentH() > viewH()) scrollTo(scrollX - (int) Math.signum(dx) * 20, scrollY - step * 20);
        else scrollTo(scrollX - step * 20, scrollY);   // nothing above or below: the wheel goes sideways
        return true;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (minecraft.options.keyInventory.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
