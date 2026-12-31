package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Lines;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.Realm;
import dev.alan.cultivation.Stage;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.ElementStore;
import dev.alan.cultivation.alchemy.Grade;
import dev.alan.cultivation.alchemy.Pill;
import dev.alan.cultivation.alchemy.PillArts;
import dev.alan.cultivation.alchemy.PillItem;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.body.Tempering;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonContent;
import dev.alan.cultivation.demon.DemonState;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.sword.NativeSwords;
import dev.alan.cultivation.sword.SwordIntent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Every path on the left. On the right the realm and the next tribulation, or, on the second page, every art of the path with its details. */
public final class CultivationScreen extends Screen {
    private static final int WIDTH = 340, HEIGHT = 212, LIST = 100, ROW = 24;
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFFA0A0A0, BLUE = 0xFF7FD4FF, GOLD = 0xFFE6C66B, GREEN = 0xFF7CFFB2;
    private final Map<Path, Button> paths = new LinkedHashMap<>();
    /** The arts page: this many signs in a row. */
    private static final int CELL = 20, COLUMNS = 11;
    private Button tribulation, store, sword, sense, realmTab, artsTab;
    private int left, top;
    private boolean arts;
    /** The art whose details are shown: the last one the mouse was on. */
    private int shown;
    private int end;

    private final CloseKey closeKey = new CloseKey(CultivationClient.MENU);

    public CultivationScreen() { super(Component.translatable("cultivation.screen.title")); }

    @Override protected void init() {
        left = (width - WIDTH) / 2;
        top = Math.max(2, (height - HEIGHT) / 2);
        paths.clear();
        int y = top + 24;
        for (Path path : Path.all()) {
            var button = Button.builder(Component.translatable(path.translationKey()),
                b -> ClientPlayNetworking.send(new CultivationPayloads.SelectPath(path.id()))).bounds(left + 8, y, LIST - 16, 20).build();
            button.setTooltip(Tooltip.create(path.open() ? Component.translatable(path.translationKey() + ".desc")
                : Component.translatable(path.translationKey() + ".desc").append("\n").append(Component.translatable("cultivation.screen.closed"))));
            paths.put(path, addRenderableWidget(button));
            y += ROW;
        }
        tribulation = addRenderableWidget(Button.builder(Component.translatable("cultivation.screen.tribulation", CultivationClient.TRIBULATION.getTranslatedKeyMessage()), b -> {
            ClientPlayNetworking.send(new CultivationPayloads.StartTribulation());
            onClose();
        }).bounds(left + LIST + 10, top + HEIGHT - 28, WIDTH - LIST - 20, 20).build());
        store = addRenderableWidget(Button.builder(Component.translatable("cultivation.screen.store"), b -> ClientPlayNetworking.send(new CultivationPayloads.OpenStore()))
            .bounds(left + WIDTH - 98, top + 3, 90, 16).build());
        sword = addRenderableWidget(Button.builder(Component.translatable("cultivation.native_sword"), b -> ClientPlayNetworking.send(new CultivationPayloads.OpenSword()))
            .bounds(left + WIDTH - 98, top + 3, 90, 16).build());
        sense = addRenderableWidget(Button.builder(Component.translatable("cultivation.sense.title"), b -> minecraft.gui.setScreen(new SenseScreen(this)))
            .bounds(left + 8, top + HEIGHT - 28, LIST - 16, 20).build());
        realmTab = addRenderableWidget(Button.builder(Component.translatable("cultivation.screen.tab.realm"), b -> turnTo(false)).bounds(left + LIST + 10, top + 23, 60, 15).build());
        artsTab = addRenderableWidget(Button.builder(Component.translatable("cultivation.screen.tab.arts"), b -> turnTo(true)).bounds(left + LIST + 73, top + 23, 60, 15).build());
        tick();
    }

    private void turnTo(boolean arts) {
        this.arts = arts;
        tick();
    }

    /** The server answers a moment later, so the buttons follow the synced state instead of the click. */
    @Override public void tick() {
        Path current = Cultivations.path(minecraft.player);
        paths.forEach((path, button) -> button.active = path.open() && path != current && path != CultivationMod.DEMON && current != CultivationMod.DEMON);
        store.visible = ElementStore.nativeCauldron(minecraft.player).bound();
        sword.visible = NativeSwords.opens(minecraft.player);
        sword.setX(left + WIDTH - (store.visible ? 192 : 98));
        sense.visible = current != null;
        realmTab.visible = artsTab.visible = current != null;
        realmTab.active = arts;
        artsTab.active = !arts;
        tribulation.visible = !arts && current != null && !Cultivations.progress(minecraft.player).atLastRealm(current.realms());
        tribulation.active = tribulation.visible && Cultivations.nextRealm(minecraft.player) >= 0;
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(left, top, left + WIDTH, top + HEIGHT, 0xD0101820);
        g.outline(left, top, WIDTH, HEIGHT, 0xFF3C5A70);
        g.fill(left + LIST, top + 20, left + LIST + 1, top + HEIGHT - 6, 0xFF3C5A70);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        g.text(font, title, left + 8, top + 7, GOLD, true);
        int x = left + LIST + 10, y = top + 24;
        Path path = Cultivations.path(minecraft.player);
        if (path == null) {
            g.text(font, Component.translatable("cultivation.screen.mortal"), x, y, WHITE, false);
            g.text(font, Component.translatable("cultivation.screen.choose"), x, y + 12, GREY, false);
            return;
        }
        y += 20;
        if (arts) {
            arts(g, x, y, mouseX, mouseY);
            return;
        }
        PathProgress progress = Cultivations.progress(minecraft.player);
        Realm realm = progress.realm(path.realms());
        Stage stage = progress.stage(path.realms());
        int inner = WIDTH - LIST - 20;
        g.text(font, CultivationHud.line(minecraft.player, path), x, y, WHITE, true);
        CultivationHud.bar(g, x, y + 12, inner, 4, progress.cultivation() / (float) realm.need(), BLUE);
        boolean heavenly = path == CultivationMod.DEMON && progress.atLastRealm(path.realms());
        g.text(font, heavenly ? Component.translatable("cultivation.screen.nascent", nascent())
            : Component.translatable(realm.kinds() ? "cultivation.screen.kinds" : "cultivation.screen.cultivation", progress.cultivation(), realm.need()), x, y + 20, GREY, false);
        g.text(font, Component.translatable("cultivation.screen.bonus", (int) realm.health(), (int) realm.attack()), x, y + 31, GREY, false);
        y += 47;
        if (path == CultivationMod.SPELL) energy(g, x, y);
        if (path == CultivationMod.SWORD) intent(g, x, y, progress.realm(), progress.mastery());
        if (path == CultivationMod.PILL) alchemy(g, x, y);
        if (path == CultivationMod.DEMON) demon(g, x, y, progress);
        if (path == CultivationMod.BODY) body(g, x, y, progress.realm());
        if (path == CultivationMod.SOUL) souls(g, x, y);
        if (progress.atLastRealm(path.realms())) {
            g.text(font, Component.translatable("cultivation.message.last_realm"), x, top + HEIGHT - 40, GOLD, false);
            return;
        }
        int to = Cultivations.nextRealm(minecraft.player);
        y = top + HEIGHT - 51;
        if (to < 0) {
            var hint = path == CultivationMod.DEMON ? path.arts().unqualified(minecraft.player)
                : Component.translatable("cultivation.screen.brew_better", Component.translatable(path.realms().get(progress.realm() + 1).translationKey()));
            for (var line : font.split(hint, inner)) g.text(font, line, x, (y += 10) - 9, GREY, false);
            return;
        }
        Realm next = path.realms().get(to);
        g.text(font, Component.translatable("cultivation.screen.next", Component.translatable(next.translationKey()), next.trial().strikes()), x, y, GOLD, false);
        g.text(font, Component.translatable("cultivation.screen.lightning", Math.round(stage.lightning * 100),
            String.format(java.util.Locale.ROOT, "%.1f", next.trial().damage() * stage.lightning)), x, y + 11, stage == Stage.PEAK ? GREEN : GREY, false);
    }

    /** Spirit energy per element, and the spell it teaches. */
    private void energy(GuiGraphicsExtractor g, int x, int y) {
        var book = SpellArts.book(minecraft.player);
        g.text(font, Component.translatable("cultivation.screen.energy", CultivationClient.MEDITATE.getTranslatedKeyMessage()), x, y, WHITE, true);
        y += 13;
        for (Element element : Element.values()) {
            Spell spell = Spell.of(element, null);
            var name = Component.translatable(element.translationKey());
            var line = SpellArts.learned(minecraft.player, spell) ? Component.translatable("cultivation.screen.element_learned", name, Component.translatable(spell.translationKey()))
                : book.gathered(element) ? Component.translatable("cultivation.screen.element_ready", name)
                : Component.translatable("cultivation.screen.element", name, book.energy(element), Element.LEARN);
            g.text(font, line, x, y, book.gathered(element) ? 0xFF000000 | element.color : GREY, false);
            y += 11;
        }
    }

    /** Which pills were brewed at the own grade. */
    private void alchemy(GuiGraphicsExtractor g, int x, int y) {
        int realm = Cultivations.progress(minecraft.player).realm();
        var record = AlchemyContent.record(minecraft.player);
        g.text(font, Component.translatable("cultivation.screen.brewed", Grade.name(realm + 1)), x, y, WHITE, true);
        int at = x;
        for (Pill pill : Pill.values()) {
            boolean brewed = record.hasBrewed(pill, realm + 1);
            g.fakeItem(PillItem.stack(pill, realm + 1, 1), at, y + 11);
            if (!brewed) g.fill(at, y + 11, at + 16, y + 27, 0xB0101820);
            at += 22;
        }
    }

    private int nascent() { return DemonState.nascent(Avatar.cultivation(minecraft.player), CultivationMod.DEMON); }

    /** What the seed feeds on, and how the other body is doing. */
    private void demon(GuiGraphicsExtractor g, int x, int y, PathProgress progress) {
        int realm = progress.realm(), food = DemonContent.state(minecraft.player).nourishment();
        g.text(font, food > 0 && realm < DemonState.INFANT ? Component.translatable("cultivation.screen.nourishment", food)
            : Component.translatable("cultivation.screen.leech", Math.round(DemonArts.leeching(realm) * 100)), x, y, WHITE, true);
        y += 12;
        if (Avatar.made(minecraft.player)) g.text(font, Component.translatable("cultivation.screen.avatar", CultivationClient.SWAP.getTranslatedKeyMessage(), nascent()), x, y, GREEN, false);
        else g.text(font, Component.translatable("cultivation.screen.no_avatar"), x, y, GREY, false);
    }

    /** What the skin has learned. */
    private void body(GuiGraphicsExtractor g, int x, int y, int realm) {
        var tempering = BodyArts.tempering(minecraft.player);
        g.text(font, Component.translatable("cultivation.screen.tempering", CultivationClient.MEDITATE.getTranslatedKeyMessage(), tempering.thunder(), Tempering.MAX_THUNDER), x, y, WHITE, true);
        y += 12;
        int cell = (WIDTH - LIST - 20) / 5, at = x;
        for (Element element : List.of(Element.METAL, Element.WOOD, Element.WATER, Element.FIRE, Element.EARTH)) {
            int points = tempering.points(element);
            g.text(font, Component.translatable(element.translationKey()), at, y, points > 0 ? 0xFF000000 | element.color : GREY, false);
            g.text(font, Integer.toString(points), at, y + 10, points > 0 ? WHITE : GREY, false);
            CultivationHud.bar(g, at, y + 20, cell - 5, 2, points / (float) Tempering.FULL, 0xFF000000 | element.color);
            at += cell;
        }
        y += 26;
        g.text(font, Component.translatable(tempering.restrained() ? "cultivation.screen.restrained" : "cultivation.screen.unrestrained", Component.translatable("cultivation.body_title." + realm), CultivationClient.ARTS[BodyArts.RESTRAINT].getTranslatedKeyMessage()), x, y, GREEN, false);
    }

    /** What the banner holds. */
    private void souls(GuiGraphicsExtractor g, int x, int y) {
        var store = SoulArts.store(minecraft.player);
        g.text(font, Component.translatable("cultivation.banner.total", store.total(), Math.round(store.strength() * 100)), x, y, WHITE, true);
        g.text(font, Component.translatable("cultivation.screen.refine", store.pending(), CultivationClient.MEDITATE.getTranslatedKeyMessage()), x, y + 12, store.pending() > 0 ? GREEN : GREY, false);
    }

    /** How far the hand has come with the sword, what comes next, and the sword inside the body. */
    private void intent(GuiGraphicsExtractor g, int x, int y, int realm, int intent) {
        g.text(font, Component.translatable("cultivation.screen.intent", intent), x, y, WHITE, true);
        SwordIntent next = null;
        int from = 0;
        for (SwordIntent layer : SwordIntent.values()) {
            if (!layer.learned(intent)) {
                next = layer;
                break;
            }
            from = layer.need;
        }
        CultivationHud.bar(g, x, y + 12, WIDTH - LIST - 20, 3, next == null ? 1 : (intent - from) / (float) (next.need - from), GOLD);
        g.text(font, next == null ? Component.translatable("cultivation.screen.all_layers") : Component.translatable("cultivation.screen.next_layer", Component.translatable(next.translationKey()), next.need), x, y + 19, GREY, false);
        y += 33;
        if (NativeSwords.sword(minecraft.player).isEmpty()) g.text(font, Component.translatable("cultivation.screen.no_native_sword"), x, y, GREY, false);
        else if (realm >= NativeSwords.GUARD_REALM) g.text(font, Component.translatable(NativeSwords.guards(minecraft.player) ? "cultivation.screen.guarding" : "cultivation.screen.unguarded"), x, y, NativeSwords.guards(minecraft.player) ? GREEN : GREY, false);
    }

    /** All arts of the path as signs, and below them the one the mouse was on last. */
    private void arts(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        var cards = ArtBook.cards(minecraft.player);
        if (cards.isEmpty()) return;
        shown = Math.min(shown, cards.size() - 1);
        int column = Math.floorDiv(mouseX - x, CELL), row = Math.floorDiv(mouseY - y, CELL), under = row * COLUMNS + column;
        if (column >= 0 && column < COLUMNS && row >= 0 && under < cards.size()) shown = under;
        for (int i = 0; i < cards.size(); i++) {
            var card = cards.get(i);
            int at = x + 1 + i % COLUMNS * CELL, down = y + 1 + i / COLUMNS * CELL;
            if (i == shown) g.fill(at - 2, down - 2, at + 18, down + 18, WHITE);
            ArtPlaque.square(g, at, down, card.icon(), card.on(), card.chosen(), card.learned() ? 0xFFFFFFFF : 0xFF4C4C4C);
        }
        end = details(g, cards.get(shown), x, y + ((cards.size() - 1) / COLUMNS + 1) * CELL + 3);
    }

    /** @return where the text ends */
    private int details(GuiGraphicsExtractor g, ArtBook.Card card, int x, int y) {
        int inner = WIDTH - LIST - 20;
        g.fill(x, y, x + inner, y + 1, 0xFF3C5A70);
        ArtPlaque.picture(g, x, y + 5, 24, card.icon(), card.learned() ? 0xFFFFFFFF : 0xFF707070);
        g.text(font, card.name(), x + 30, y + 6, card.learned() ? WHITE : GREY, true);
        int down = y + 17;
        for (var line : font.split(card.use(), inner - 30)) {
            g.text(font, line, x + 30, down, card.learned() ? BLUE : GREY, false);
            down += 10;
        }
        y = Math.max(down, y + 30) + 3;
        for (String line : Lines.of(card.description().getString(), inner, font::width)) {
            g.text(font, line, x, y, 0xFFE0E0E0, false);
            y += 10;
        }
        if (card.learned() && card.note() != null) {
            y += 2;
            for (String line : Lines.of(card.note().getString(), inner, font::width)) {
                g.text(font, line, x, y, GOLD, false);
                y += 10;
            }
        }
        if (card.needs().isEmpty()) return y;
        MutableComponent needs = Component.translatable(card.learned() ? "cultivation.arts.needed" : "cultivation.arts.locked").withColor(card.learned() ? GREY : 0xFFFF9A7A);
        for (int i = 0; i < card.needs().size(); i++) {
            var need = card.needs().get(i);
            if (i > 0) needs.append(Component.translatable("cultivation.arts.and"));
            needs.append(need.text().copy().withColor(card.learned() ? GREY : need.met() ? GREEN : 0xFFFF9A7A));
        }
        y += 2;
        for (var line : font.split(needs, inner)) {
            g.text(font, line, x, y, WHITE, false);
            y += 10;
        }
        return y;
    }

    /** Shows an art as if the mouse had been on it. */
    public void show(int art) { shown = art; }

    /** The room that the details drawn last leave below them. */
    public int spare() { return top + HEIGHT - 4 - end; }

    @Override public boolean keyPressed(KeyEvent event) {
        return closeKey.pressed(event) || super.keyPressed(event);
    }

    @Override public boolean keyReleased(KeyEvent event) {
        if (!closeKey.released(event)) return super.keyReleased(event);
        onClose();
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}
