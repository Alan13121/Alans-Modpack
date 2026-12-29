package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.Cultivations;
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

/** Every path on the left; realm, next tribulation and the path's own moves on the right. */
public final class CultivationScreen extends Screen {
    private static final int WIDTH = 340, HEIGHT = 212, LIST = 100, ROW = 24;
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFFA0A0A0, BLUE = 0xFF7FD4FF, GOLD = 0xFFE6C66B, GREEN = 0xFF7CFFB2;
    private final Map<Path, Button> paths = new LinkedHashMap<>();
    private Button tribulation, store, sword, sense;
    private int left, top;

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
        tribulation.visible = current != null && !Cultivations.progress(minecraft.player).atLastRealm(current.realms());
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
        if (path == CultivationMod.SPELL) y = energy(g, x, y, progress.realm());
        if (path == CultivationMod.SWORD) y = intent(g, x, y, progress.realm(), progress.mastery());
        if (path == CultivationMod.PILL) y = alchemy(g, x, y, progress.realm());
        if (path == CultivationMod.DEMON) y = demon(g, x, y, progress);
        if (path == CultivationMod.BODY) y = body(g, x, y, progress.realm());
        if (path == CultivationMod.SOUL) y = souls(g, x, y, progress.realm());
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
    private int energy(GuiGraphicsExtractor g, int x, int y, int realm) {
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
        if (realm >= Spell.SPELL_REALM) g.text(font, Component.translatable("cultivation.screen.wheel", CultivationClient.ARTS[SpellArts.WHEEL].getTranslatedKeyMessage(),
            CultivationClient.ARTS[SpellArts.CAST].getTranslatedKeyMessage()), x, y, GREY, false);
        y += 11;
        if (realm >= SpellArts.FLIGHT_REALM) g.text(font, Component.translatable("cultivation.screen.layer_key", Component.translatable(SwordIntent.SWORD_FLIGHT.translationKey()),
            CultivationClient.ARTS[SpellArts.FLIGHT].getTranslatedKeyMessage()), x, y, GREY, false);
        return y + 11;
    }

    /** Which pills were brewed at the own grade, and what the keys do. */
    private int alchemy(GuiGraphicsExtractor g, int x, int y, int realm) {
        var record = AlchemyContent.record(minecraft.player);
        g.text(font, Component.translatable("cultivation.screen.brewed", Grade.name(realm + 1)), x, y, WHITE, true);
        int at = x;
        for (Pill pill : Pill.values()) {
            boolean brewed = record.hasBrewed(pill, realm + 1);
            g.fakeItem(PillItem.stack(pill, realm + 1, 1), at, y + 11);
            if (!brewed) g.fill(at, y + 11, at + 16, y + 27, 0xB0101820);
            at += 22;
        }
        y += 32;
        g.text(font, Component.translatable("cultivation.screen.wheel", CultivationClient.ARTS[PillArts.WHEEL].getTranslatedKeyMessage(),
            CultivationClient.ARTS[PillArts.CAST].getTranslatedKeyMessage()), x, y, GREY, false);
        y = art(g, x, y + 11, realm, PillArts.FUSE_REALM, PillArts.FUSE, "cultivation.art.fuse");
        y = art(g, x, y, realm, PillArts.MIST_REALM, PillArts.MIST, "cultivation.art.mist");
        return art(g, x, y, realm, PillArts.NATIVE_REALM, PillArts.OPEN, "cultivation.alchemy.native");
    }

    private int nascent() { return DemonState.nascent(Avatar.cultivation(minecraft.player), CultivationMod.DEMON); }

    /** What the seed feeds on, its own moves, and how the other body is doing. */
    private int demon(GuiGraphicsExtractor g, int x, int y, PathProgress progress) {
        int realm = progress.realm(), food = DemonContent.state(minecraft.player).nourishment();
        g.text(font, food > 0 && realm < DemonState.INFANT ? Component.translatable("cultivation.screen.nourishment", food)
            : Component.translatable("cultivation.screen.leech", Math.round(DemonArts.leeching(realm) * 100)), x, y, WHITE, true);
        y += 12;
        g.text(font, Component.translatable("cultivation.screen.wheel", CultivationClient.ARTS[DemonArts.WHEEL].getTranslatedKeyMessage(),
            CultivationClient.ARTS[DemonArts.CAST].getTranslatedKeyMessage()), x, y, GREEN, false);
        y = art(g, x, y + 11, realm, DemonArts.ESCAPE_REALM, DemonArts.ESCAPE, "cultivation.art.blood_escape");
        y = art(g, x, y, realm, DemonArts.HAND_REALM, DemonArts.HAND, "cultivation.art.demon_hand");
        y = art(g, x, y, realm, DemonArts.HEAVENLY, DemonArts.DESCENT, "cultivation.art.descent");
        if (Avatar.made(minecraft.player)) g.text(font, Component.translatable("cultivation.screen.avatar", CultivationClient.SWAP.getTranslatedKeyMessage(), nascent()), x, y, GREEN, false);
        else g.text(font, Component.translatable("cultivation.screen.no_avatar"), x, y, GREY, false);
        return y + 11;
    }

    /** What the skin has learned, and what the keys do. */
    private int body(GuiGraphicsExtractor g, int x, int y, int realm) {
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
        y = art(g, x, y + 11, realm, BodyArts.CHARGE_REALM, BodyArts.CHARGE, "cultivation.art.iron_charge");
        y = art(g, x, y, realm, BodyArts.GOLDEN_REALM, BodyArts.GOLDEN, "cultivation.art.golden_body");
        y = art(g, x, y, realm, BodyArts.QUAKE_REALM, BodyArts.QUAKE, "cultivation.art.quake");
        return art(g, x, y, realm, BodyArts.VOID_REALM, BodyArts.VOID_FIST, "cultivation.art.void_fist");
    }

    /** What the banner holds, and what the keys do. */
    private int souls(GuiGraphicsExtractor g, int x, int y, int realm) {
        var store = SoulArts.store(minecraft.player);
        g.text(font, Component.translatable("cultivation.banner.total", store.total(), Math.round(store.strength() * 100)), x, y, WHITE, true);
        g.text(font, Component.translatable("cultivation.screen.refine", store.pending(), CultivationClient.MEDITATE.getTranslatedKeyMessage()), x, y + 12, store.pending() > 0 ? GREEN : GREY, false);
        y = art(g, x, y + 24, realm, 0, SoulArts.BANNER, "cultivation.art.banner");
        y = art(g, x, y, realm, SoulArts.WAVE_REALM, SoulArts.WAVE, "cultivation.art.wave");
        y = art(g, x, y, realm, SoulArts.MAIN_REALM, SoulArts.POSSESS, "cultivation.art.possess");
        y = art(g, x, y, realm, SoulArts.WAR_REALM, SoulArts.WAR, "cultivation.art.war_soul");
        return art(g, x, y, realm, SoulArts.PARADE_REALM, SoulArts.PARADE, "cultivation.art.parade");
    }

    private int art(GuiGraphicsExtractor g, int x, int y, int realm, int needed, int slot, String name) {
        boolean learned = realm >= needed;
        g.text(font, learned ? Component.translatable("cultivation.screen.layer_key", Component.translatable(name), CultivationClient.ARTS[slot].getTranslatedKeyMessage())
            : Component.translatable("cultivation.screen.art_locked", Component.translatable(name), Component.translatable(Cultivations.path(minecraft.player).realms().get(needed).translationKey())), x, y, learned ? GREEN : GREY, false);
        return y + 11;
    }

    private int intent(GuiGraphicsExtractor g, int x, int y, int realm, int intent) {
        g.text(font, Component.translatable("cultivation.screen.intent", intent), x, y, WHITE, true);
        y += 13;
        for (SwordIntent layer : SwordIntent.values()) {
            boolean learned = layer.learned(intent);
            var name = Component.translatable(layer.translationKey());
            var line = !learned ? Component.translatable("cultivation.screen.layer_locked", name, layer.need)
                : layer.slot < 0 ? Component.translatable("cultivation.screen.layer_swing", name)
                : Component.translatable("cultivation.screen.layer_key", name, CultivationClient.ARTS[layer.slot].getTranslatedKeyMessage());
            g.text(font, line, x, y, learned ? GREEN : GREY, false);
            y += 11;
        }
        if (NativeSwords.sword(minecraft.player).isEmpty()) {
            g.text(font, Component.translatable("cultivation.screen.no_native_sword"), x, y, GREY, false);
            return y + 11;
        }
        g.text(font, Component.translatable("cultivation.screen.hold_key", Component.translatable("cultivation.art.sword_steering"), CultivationClient.ARTS[NativeSwords.KEY].getTranslatedKeyMessage()), x, y, GREEN, false);
        y += 11;
        if (realm >= NativeSwords.GUARD_REALM) g.text(font, Component.translatable(NativeSwords.guards(minecraft.player) ? "cultivation.screen.guarding" : "cultivation.screen.unguarded"), x, y, NativeSwords.guards(minecraft.player) ? GREEN : GREY, false);
        return y + 11;
    }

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
