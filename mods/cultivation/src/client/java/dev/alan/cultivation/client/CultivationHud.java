package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.alchemy.PillArts;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonMove;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.soul.SoulKind;
import dev.alan.cultivation.soul.SoulSkill;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.sword.NativeSwords;
import dev.alan.cultivation.sword.SwordIntent;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

/** Bottom-right: realm with its progress bar, and which arts are switched on. Shapeshift's form line owns the bottom-left. */
final class CultivationHud {
    private static final int BAR = 90;
    private CultivationHud() {}

    static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        var path = Cultivations.path(mc.player);
        if (path == null) {
            // A fresh avatar has nothing to show yet but the way on.
            if (Avatar.active(mc.player) && !mc.player.isSpectator())
                right(g, Component.translatable("cultivation.hud.avatar_choose", CultivationClient.MENU.getTranslatedKeyMessage()), g.guiWidth() - 4, g.guiHeight() - 68, 0xFFD8B0FF);
            return;
        }
        int active = mc.player.getAttachedOrElse(CultivationMod.ACTIVE_ARTS, 0);
        if (mc.player.isSpectator()) return;
        charge(g, NativeSwords.meter(mc.player), delta.getGameTimeDeltaPartialTick(false));
        var progress = Cultivations.progress(mc.player);
        var line = line(mc.player, path);
        int right = g.guiWidth() - 4, y = g.guiHeight() - 6;
        // In a narrow window the line would run into the hotbar and the food bar: sit above them.
        if (right - Math.max(BAR, mc.font.width(line)) < g.guiWidth() / 2 + 96) y -= 52;
        int need = progress.realm(path.realms()).need();
        bar(g, right - BAR, y, BAR, 2, progress.cultivation() / (float) need, 0xFF7FD4FF);
        y -= 11;
        right(g, line, right, y, 0xFFFFFFFF);
        if (path == CultivationMod.SPELL) {
            var spell = SpellArts.book(mc.player).selected().filter(s -> SpellArts.learned(mc.player, s));
            if (progress.realm() >= SpellArts.FLIGHT_REALM) art(g, right, y -= 10, SpellArts.FLIGHT, Component.translatable(SwordIntent.SWORD_FLIGHT.translationKey()), active);
            if (progress.realm() >= SpellArts.GIANT_REALM) art(g, right, y -= 10, SpellArts.GIANT, Component.translatable("cultivation.art.giant"), active);
            if (progress.realm() >= SpellArts.SOUL_REALM) art(g, right, y -= 10, SpellArts.SOUL, Component.translatable("cultivation.art.soul_walk"), active);
            if (spell.isPresent()) right(g, key(SpellArts.CAST).append(Component.translatable(spell.get().translationKey())), right, y - 10, 0xFF000000 | spell.get().first.color);
            return;
        }
        if (path == CultivationMod.PILL) {
            int realm = progress.realm();
            if (realm >= PillArts.NATIVE_REALM) plain(g, right, y -= 10, PillArts.OPEN, "cultivation.alchemy.native");
            if (realm >= PillArts.MIST_REALM) plain(g, right, y -= 10, PillArts.MIST, "cultivation.art.mist");
            if (realm >= PillArts.FUSE_REALM) plain(g, right, y -= 10, PillArts.FUSE, "cultivation.art.fuse");
            var skill = PillArts.selected(mc.player);
            right(g, key(PillArts.CAST).append(Component.translatable(skill.translationKey())), right, y - 10, 0xFF000000 | skill.color());
            return;
        }
        if (path == CultivationMod.SOUL) {
            int realm = progress.realm();
            var store = SoulArts.store(mc.player);
            if (realm >= SoulArts.PARADE_REALM) art(g, right, y -= 10, SoulArts.PARADE, Component.translatable("cultivation.art.parade"), active);
            if (realm >= SoulArts.WAR_REALM) art(g, right, y -= 10, SoulArts.WAR, Component.translatable("cultivation.art.war_soul"), active);
            var vessel = store.vessel().flatMap(SoulKind::type);
            if (realm >= SoulArts.MAIN_REALM) art(g, right, y -= 10, SoulArts.POSSESS, vessel.isEmpty() ? Component.translatable("cultivation.art.possess")
                : Component.translatable(SoulArts.on(mc.player, SoulArts.POSSESS) ? "cultivation.hud.possessed" : "cultivation.hud.vessel", vessel.get().getDescription(),
                    Component.translatable(SoulSkill.of(vessel.get()).translationKey())), active);
            if (realm >= SoulArts.WAVE_REALM) art(g, right, y -= 10, SoulArts.WAVE, Component.translatable("cultivation.art.wave"), active);
            if (store.pending() > 0) right(g, Component.translatable("cultivation.hud.pending", store.pending(), CultivationClient.MEDITATE.getTranslatedKeyMessage()), right, y - 10, 0xFF7FE8F0);
            return;
        }
        if (path == CultivationMod.DEMON) {
            int realm = progress.realm();
            if (realm >= DemonArts.HEAVENLY) art(g, right, y -= 10, DemonArts.DESCENT, Component.translatable("cultivation.art.descent"), active);
            if (realm >= DemonArts.HAND_REALM) plain(g, right, y -= 10, DemonArts.HAND, "cultivation.art.demon_hand");
            if (realm >= DemonArts.ESCAPE_REALM) plain(g, right, y -= 10, DemonArts.ESCAPE, "cultivation.art.blood_escape");
            var move = DemonArts.selected(mc.player);
            if (move != null) right(g, key(DemonArts.CAST).append(Component.translatable(move.translationKey())), right, y -= 10, 0xFF000000 | move.color);
            // Borrowed moves go on while the wheel already points at something else.
            for (DemonMove on : DemonMove.values()) {
                int bit = on == DemonMove.SWORD_FLIGHT ? DemonArts.FLIGHT_ON : on == DemonMove.MYRIAD_SWORDS ? DemonArts.MYRIAD_ON : on == DemonMove.WAVE ? DemonArts.WAVE_ON : -1;
                if (bit >= 0 && (active >> bit & 1) != 0) right(g, Component.translatable("cultivation.hud.running", Component.translatable(on.translationKey())), right, y -= 10, 0xFF7CFFB2);
            }
            return;
        }
        if (path == CultivationMod.BODY) {
            int realm = progress.realm();
            if (realm >= BodyArts.VOID_REALM) plain(g, right, y -= 10, BodyArts.VOID_FIST, "cultivation.art.void_fist");
            if (realm >= BodyArts.QUAKE_REALM) plain(g, right, y -= 10, BodyArts.QUAKE, "cultivation.art.quake");
            if (realm >= BodyArts.GOLDEN_REALM) art(g, right, y -= 10, BodyArts.GOLDEN, Component.translatable("cultivation.art.golden_body"), active);
            if (realm >= BodyArts.CHARGE_REALM) plain(g, right, y -= 10, BodyArts.CHARGE, "cultivation.art.iron_charge");
            boolean restrained = BodyArts.tempering(mc.player).restrained();
            right(g, key(BodyArts.RESTRAINT).append(Component.translatable(restrained ? "cultivation.hud.restrained" : "cultivation.hud.unrestrained")), right, y -= 10, restrained ? 0xFFFFD27A : 0xFFC8C8C8);
            if (BodyArts.stands(mc.player)) right(g, Component.translatable("cultivation.hud.stance", CultivationClient.MEDITATE.getTranslatedKeyMessage()), right, y - 10, 0xFF7CFFB2);
            return;
        }
        if (path != CultivationMod.SWORD) return;
        if (NativeSwords.usable(mc.player)) plain(g, right, y -= 10, NativeSwords.KEY, "cultivation.art.sword_steering");
        if (NativeSwords.usable(mc.player) && progress.realm() >= NativeSwords.UNITY_REALM)
            plain(g, right, y -= 10, NativeSwords.GREAT_KEY, progress.realm() >= NativeSwords.CLEAVE_REALM ? "cultivation.hud.great_moves" : "cultivation.art.sword_unity");
        for (SwordIntent layer : SwordIntent.values()) {
            if (layer.slot < 0 || !layer.learned(progress.mastery())) continue;
            art(g, right, y -= 10, layer.slot, Component.translatable(layer.translationKey()), active);
        }
    }

    /** Below the crosshair: how far the sky-splitting blow is. Full, it flashes, turns gold, and says what to do. */
    private static void charge(GuiGraphicsExtractor g, int meter, float partial) {
        if (meter <= 0) return;
        // Low enough for the game's own attack indicator to fit in between.
        int width = 82, x = (g.guiWidth() - width) / 2, y = g.guiHeight() / 2 + 20;
        boolean full = meter >= NativeSwords.METER;
        boolean flash = full && meter < NativeSwords.METER + NativeSwords.FLASH;
        int color = flash ? 0xFFFFFFFF : full ? 0xFFFFC83D : 0xFF7FD4FF;
        g.fill(x - 1, y - 1, x + width + 1, y + 6, full ? color : 0xFF000000);
        bar(g, x, y, width, 5, full ? 1 : (meter - 1 + partial) / (NativeSwords.METER - 1), color);
        if (full) g.centeredText(Minecraft.getInstance().font, Component.translatable("cultivation.hud.cleave_ready", CultivationClient.ARTS[NativeSwords.GREAT_KEY].getTranslatedKeyMessage()), g.guiWidth() / 2, y + 10, color);
    }

    /** "Sword · Foundation, middle stage", marked when it is the avatar's. */
    static Component line(Player player, Path path) {
        var line = Component.translatable("cultivation.hud.line", Component.translatable(path.translationKey()), Cultivations.title(player));
        return Avatar.active(player) ? Component.translatable("cultivation.hud.avatar", line) : line;
    }

    private static MutableComponent key(int slot) {
        return Component.literal("[").append(CultivationClient.ARTS[slot].getTranslatedKeyMessage()).append("] ");
    }

    /** A move that is not switched on or off. */
    private static void plain(GuiGraphicsExtractor g, int right, int y, int slot, String name) {
        right(g, key(slot).append(Component.translatable(name)), right, y, 0xFFC8C8C8);
    }

    private static void art(GuiGraphicsExtractor g, int right, int y, int slot, Component name, int active) {
        right(g, key(slot).append(name), right, y, (active >> slot & 1) != 0 ? 0xFF7CFFB2 : 0xFF9A9A9A);
    }

    /** How to get back into the body. A layer of its own: spectators have no hotbar for the other one to follow. */
    static void soul(GuiGraphicsExtractor g, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        // Other paths have other arts in that place.
        if (mc.player == null || !mc.player.isSpectator() || (mc.player.getAttachedOrElse(CultivationMod.ACTIVE_ARTS, 0) >> SpellArts.SOUL & 1) == 0) return;
        g.centeredText(mc.font, Component.translatable("cultivation.hud.soul", CultivationClient.ARTS[SpellArts.SOUL].getTranslatedKeyMessage()), g.guiWidth() / 2, g.guiHeight() - 40, 0xFFB8E8FF);
    }

    static void bar(GuiGraphicsExtractor g, int x, int y, int width, int height, float share, int color) {
        g.fill(x, y, x + width, y + height, 0x90000000);
        g.fill(x, y, x + Math.round(width * Math.clamp(share, 0f, 1f)), y + height, color);
    }

    private static void right(GuiGraphicsExtractor g, Component text, int right, int y, int color) {
        var font = Minecraft.getInstance().font;
        g.text(font, text, right - font.width(text), y, color, true);
    }
}
