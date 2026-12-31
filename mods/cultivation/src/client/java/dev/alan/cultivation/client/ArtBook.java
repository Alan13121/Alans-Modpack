package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.alchemy.CauldronSkill;
import dev.alan.cultivation.alchemy.CauldronSkills;
import dev.alan.cultivation.alchemy.ElementStore;
import dev.alan.cultivation.alchemy.PillArts;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonMove;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.soul.SoulKind;
import dev.alan.cultivation.soul.SoulSkill;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.spell.Spells;
import dev.alan.cultivation.sword.NativeSwords;
import dev.alan.cultivation.sword.SwordIntent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** The arts of every path: the few that have a key, for the plaque, and all of them with their details, for the arts page. */
public final class ArtBook {
    private ArtBook() {}

    /** Whether an art stays on once used, and is on. */
    public enum State { PLAIN, OFF, ON }

    /**
     * One art on the plaque.
     * @param key    null for something that goes on by itself
     * @param chosen what the wheel points at
     */
    public record Square(String icon, @Nullable KeyMapping key, State state, boolean chosen, Component name) {}

    /** Something it takes to learn an art. */
    public record Need(Component text, boolean met) {}

    /** One art on the arts page. @param note a last line, such as what 100% is worth; may be null */
    public record Card(String icon, Component name, Component use, Component description, List<Need> needs, @Nullable Component note, boolean on, boolean chosen) {
        public boolean learned() { return needs.stream().allMatch(Need::met); }
    }

    private static final String DESCRIPTION = "cultivation.arts.%s.desc";

    // --- the plaque

    /** What the keys do now, in the order of the keys, and then whatever else is going on. */
    public static List<Square> squares(Player player) {
        Path path = Cultivations.path(player);
        var squares = new ArrayList<Square>();
        if (path == null) return squares;
        PathProgress progress = Cultivations.progress(player);
        int realm = progress.realm(), active = player.getAttachedOrElse(CultivationMod.ACTIVE_ARTS, 0);
        var keys = CultivationClient.ARTS;
        if (path == CultivationMod.SWORD) {
            for (SwordIntent layer : SwordIntent.values()) if (layer.slot >= 0 && layer.learned(progress.mastery())) squares.add(toggle(icon(layer), layer.slot, active, Component.translatable(layer.translationKey())));
            if (NativeSwords.usable(player)) squares.add(plain("sword_steering", keys[NativeSwords.KEY], "cultivation.art.sword_steering"));
            if (NativeSwords.usable(player) && realm >= NativeSwords.UNITY_REALM) squares.add(realm >= NativeSwords.CLEAVE_REALM
                ? plain("sword_cleave", keys[NativeSwords.GREAT_KEY], "cultivation.hud.great_moves") : plain("sword_unity", keys[NativeSwords.GREAT_KEY], "cultivation.art.sword_unity"));
        } else if (path == CultivationMod.SPELL) {
            if (realm >= Spell.SPELL_REALM) squares.add(plain("wheel", keys[SpellArts.WHEEL], "cultivation.arts.wheel"));
            SpellArts.book(player).selected().filter(s -> SpellArts.learned(player, s))
                .ifPresent(s -> squares.add(new Square(s.getSerializedName(), keys[SpellArts.CAST], State.PLAIN, true, Component.translatable(s.translationKey()))));
            if (realm >= SpellArts.SOUL_REALM) squares.add(toggle("soul_walk", SpellArts.SOUL, active, Component.translatable("cultivation.art.soul_walk")));
            if (realm >= SpellArts.GIANT_REALM) squares.add(toggle("giant", SpellArts.GIANT, active, Component.translatable("cultivation.art.giant")));
            if (realm >= SpellArts.FLIGHT_REALM) squares.add(toggle("sword_flight", SpellArts.FLIGHT, active, Component.translatable(SwordIntent.SWORD_FLIGHT.translationKey())));
        } else if (path == CultivationMod.PILL) {
            squares.add(plain("wheel", keys[PillArts.WHEEL], "cultivation.arts.wheel"));
            var skill = PillArts.selected(player);
            squares.add(new Square(icon(skill), keys[PillArts.CAST], State.PLAIN, true, Component.translatable(skill.translationKey())));
            if (realm >= PillArts.FUSE_REALM) squares.add(plain("fuse", keys[PillArts.FUSE], "cultivation.art.fuse"));
            if (realm >= PillArts.MIST_REALM) squares.add(plain("mist", keys[PillArts.MIST], "cultivation.art.mist"));
            if (realm >= PillArts.NATIVE_REALM) squares.add(plain("native_cauldron", keys[PillArts.OPEN], "cultivation.alchemy.native"));
        } else if (path == CultivationMod.SOUL) {
            var store = SoulArts.store(player);
            squares.add(plain("banner", keys[SoulArts.BANNER], "cultivation.art.banner"));
            if (realm >= SoulArts.WAVE_REALM) squares.add(toggle("wave", SoulArts.WAVE, active, Component.translatable("cultivation.art.wave")));
            var vessel = store.vessel().flatMap(SoulKind::type);
            if (realm >= SoulArts.MAIN_REALM) squares.add(toggle("possess", SoulArts.POSSESS, active, vessel.isEmpty() ? Component.translatable("cultivation.art.possess")
                : Component.translatable(SoulArts.on(player, SoulArts.POSSESS) ? "cultivation.hud.possessed" : "cultivation.hud.vessel", vessel.get().getDescription(),
                    Component.translatable(SoulSkill.of(vessel.get()).translationKey()))));
            if (realm >= SoulArts.WAR_REALM) squares.add(toggle("war_soul", SoulArts.WAR, active, Component.translatable("cultivation.art.war_soul")));
            if (realm >= SoulArts.PARADE_REALM) squares.add(toggle("parade", SoulArts.PARADE, active, Component.translatable("cultivation.art.parade")));
            if (store.pending() > 0) squares.add(new Square("meditate", CultivationClient.MEDITATE, State.PLAIN, false,
                Component.translatable("cultivation.hud.pending", store.pending(), CultivationClient.MEDITATE.getTranslatedKeyMessage())));
        } else if (path == CultivationMod.DEMON) {
            squares.add(plain("wheel", keys[DemonArts.WHEEL], "cultivation.arts.wheel"));
            var move = DemonArts.selected(player);
            if (move != null) squares.add(new Square(icon(move), keys[DemonArts.CAST], running(move, active), true, Component.translatable(move.translationKey())));
            if (realm >= DemonArts.ESCAPE_REALM) squares.add(plain("blood_escape", keys[DemonArts.ESCAPE], "cultivation.art.blood_escape"));
            if (realm >= DemonArts.HAND_REALM) squares.add(plain("demon_hand", keys[DemonArts.HAND], "cultivation.art.demon_hand"));
            if (realm >= DemonArts.HEAVENLY) squares.add(toggle("descent", DemonArts.DESCENT, active, Component.translatable("cultivation.art.descent")));
            // Borrowed moves go on while the wheel already points at something else.
            for (DemonMove on : DemonMove.values())
                if (on != move && running(on, active) == State.ON) squares.add(new Square(icon(on), null, State.ON, false, Component.translatable("cultivation.hud.running", Component.translatable(on.translationKey()))));
        } else if (path == CultivationMod.BODY) {
            if (realm >= BodyArts.CHARGE_REALM) squares.add(plain("iron_charge", keys[BodyArts.CHARGE], "cultivation.art.iron_charge"));
            if (realm >= BodyArts.GOLDEN_REALM) squares.add(toggle("golden_body", BodyArts.GOLDEN, active, Component.translatable("cultivation.art.golden_body")));
            if (realm >= BodyArts.QUAKE_REALM) squares.add(plain("quake", keys[BodyArts.QUAKE], "cultivation.art.quake"));
            if (realm >= BodyArts.VOID_REALM) squares.add(plain("void_fist", keys[BodyArts.VOID_FIST], "cultivation.art.void_fist"));
            boolean restrained = BodyArts.tempering(player).restrained();
            squares.add(new Square("restraint", keys[BodyArts.RESTRAINT], restrained ? State.ON : State.OFF, false, Component.translatable(restrained ? "cultivation.hud.restrained" : "cultivation.hud.unrestrained")));
            if (BodyArts.stands(player)) squares.add(new Square("meditate", CultivationClient.MEDITATE, State.ON, false,
                Component.translatable("cultivation.hud.stance", CultivationClient.MEDITATE.getTranslatedKeyMessage())));
        }
        return squares;
    }

    private static Square plain(String icon, KeyMapping key, String name) { return new Square(icon, key, State.PLAIN, false, Component.translatable(name)); }

    private static Square toggle(String icon, int slot, int active, Component name) {
        return new Square(icon, CultivationClient.ARTS[slot], (active >> slot & 1) != 0 ? State.ON : State.OFF, false, name);
    }

    private static State running(DemonMove move, int active) {
        int bit = move == DemonMove.SWORD_FLIGHT ? DemonArts.FLIGHT_ON : move == DemonMove.MYRIAD_SWORDS ? DemonArts.MYRIAD_ON : move == DemonMove.WAVE ? DemonArts.WAVE_ON : -1;
        return bit < 0 ? State.PLAIN : (active >> bit & 1) != 0 ? State.ON : State.OFF;
    }

    private static String icon(SwordIntent layer) { return layer.name().toLowerCase(java.util.Locale.ROOT); }
    /** An instant refinement lets go a spell, and looks like it. */
    private static String icon(CauldronSkill skill) { return skill.element != null ? skill.spell().getSerializedName() : skill.getSerializedName(); }
    private static String icon(DemonMove move) { return move == DemonMove.CHARGE ? "iron_charge" : move.getSerializedName(); }

    // --- the arts page

    /** Every art of the player's path, learned or not. */
    public static List<Card> cards(Player player) {
        Path path = Cultivations.path(player);
        return path == null ? List.of() : new Writer(player, path).write();
    }

    private static final class Writer {
        private final Player player;
        private final Path path;
        private final PathProgress progress;
        private final int active;
        private final List<Card> cards = new ArrayList<>();

        Writer(Player player, Path path) {
            this.player = player;
            this.path = path;
            progress = Cultivations.progress(player);
            active = player.getAttachedOrElse(CultivationMod.ACTIVE_ARTS, 0);
        }

        List<Card> write() {
            if (path == CultivationMod.SWORD) sword();
            else if (path == CultivationMod.SPELL) spell();
            else if (path == CultivationMod.PILL) pill();
            else if (path == CultivationMod.SOUL) soul();
            else if (path == CultivationMod.BODY) body();
            else if (path == CultivationMod.DEMON) demon();
            return cards;
        }

        private void sword() {
            for (SwordIntent layer : SwordIntent.values()) {
                if (layer.slot < 0) add(icon(layer), layer.translationKey(), use("swing"), intent(layer));
                else on(layer.slot, icon(layer), layer.translationKey(), intent(layer));
            }
            var own = new Need(Component.translatable("cultivation.native_sword"), !NativeSwords.sword(player).isEmpty());
            add("sword_steering", "cultivation.art.sword_steering", use("hold", key(NativeSwords.KEY)), own);
            add("piercing", "cultivation.arts.piercing", use("passive"), own, realm(NativeSwords.PIERCING_REALM));
            add("guard", "cultivation.arts.guard", use("guard"), own, realm(NativeSwords.GUARD_REALM));
            add("sword_unity", "cultivation.art.sword_unity", use("tap", key(NativeSwords.GREAT_KEY)), own, realm(NativeSwords.UNITY_REALM));
            add("sword_spirit", "cultivation.arts.sword_spirit", use("passive"), own, realm(NativeSwords.SPIRIT_REALM));
            add("sword_cleave", "cultivation.art.sword_cleave", use("release", key(NativeSwords.GREAT_KEY)), own, realm(NativeSwords.CLEAVE_REALM));
        }

        private void spell() {
            var book = SpellArts.book(player);
            var selected = book.selected().orElse(null);
            var power = Component.translatable("cultivation.arts.power", number(Spells.power(progress.realm())));
            for (Spell spell : Spell.values()) {
                var needs = new ArrayList<Need>();
                needs.add(realm(spell.combo() ? Spell.COMBO_REALM : Spell.SPELL_REALM));
                needs.add(element(book.gathered(spell.first), spell.first));
                if (spell.second != null) needs.add(element(book.gathered(spell.second), spell.second));
                var use = spell.second == null ? use("spell", key(SpellArts.WHEEL), Component.translatable(spell.first.translationKey()), key(SpellArts.CAST))
                    : use("combo", key(SpellArts.WHEEL), Component.translatable(spell.first.translationKey()), Component.translatable(spell.second.translationKey()), key(SpellArts.CAST));
                boolean harmless = spell == Spell.STONE_WALL || spell == Spell.TREE_SPIRIT;
                cards.add(new Card(spell.getSerializedName(), Component.translatable(spell.translationKey()), use, description(spell.getSerializedName()), needs, harmless ? null : power, false, spell == selected));
            }
            add("light_step", "cultivation.arts.light_step", use("jump"));
            add("spirit_shield", "cultivation.arts.spirit_shield", use("passive"), realm(SpellArts.SHIELD_REALM));
            card("sword_flight", SwordIntent.SWORD_FLIGHT.translationKey(), use("toggle", key(SpellArts.FLIGHT)), Component.translatable(DESCRIPTION.formatted("spell_flight")), SpellArts.FLIGHT, realm(SpellArts.FLIGHT_REALM));
            on(SpellArts.SOUL, "soul_walk", "cultivation.art.soul_walk", realm(SpellArts.SOUL_REALM));
            on(SpellArts.GIANT, "giant", "cultivation.art.giant", realm(SpellArts.GIANT_REALM));
        }

        private void pill() {
            var cauldron = ElementStore.nativeCauldron(player);
            var selected = PillArts.selected(player);
            var power = Component.translatable("cultivation.arts.power", number(CauldronSkills.power(progress.realm())));
            for (CauldronSkill skill : CauldronSkill.values()) {
                var needs = skill.element != null ? List.<Need>of() : List.of(skill.source == null ? new Need(Component.translatable("cultivation.alchemy.native"), cauldron.bound())
                    : new Need(Component.translatable("block.cultivation." + skill.source.key()), cauldron.kinds().contains(skill.source)));
                boolean harmless = switch (skill) { case REFINE_EARTH, WARD, SPIRIT, BLINK, GATHER, CREATION -> true; default -> false; };
                cards.add(new Card(icon(skill), Component.translatable(skill.translationKey()), use("cast", key(PillArts.WHEEL), key(PillArts.CAST)), skill.element != null
                    ? Component.translatable("cultivation.arts.refine.desc", Component.translatable(skill.element.translationKey()), description(icon(skill))) : description(icon(skill)), needs, harmless ? null : power, false, skill == selected));
            }
            add("fuse", "cultivation.art.fuse", use("press", key(PillArts.FUSE)), realm(PillArts.FUSE_REALM));
            add("mist", "cultivation.art.mist", use("press", key(PillArts.MIST)), realm(PillArts.MIST_REALM));
            add("native_cauldron", "cultivation.alchemy.native", use("press", key(PillArts.OPEN)), realm(PillArts.NATIVE_REALM));
        }

        private void soul() {
            add("soul_sight", "cultivation.arts.soul_sight", use("sight"));
            add("banner", "cultivation.art.banner", use("press", key(SoulArts.BANNER)));
            on(SoulArts.WAVE, "wave", "cultivation.art.wave", realm(SoulArts.WAVE_REALM));
            on(SoulArts.POSSESS, "possess", "cultivation.art.possess", realm(SoulArts.MAIN_REALM));
            on(SoulArts.WAR, "war_soul", "cultivation.art.war_soul", realm(SoulArts.WAR_REALM));
            card("parade", "cultivation.art.parade", use("press", key(SoulArts.PARADE)), description("parade"), SoulArts.PARADE, realm(SoulArts.PARADE_REALM));
        }

        private void body() {
            add("iron_fist", "cultivation.arts.iron_fist", use("passive"));
            add("burst", "cultivation.art.burst", use("punch"));
            add("air_step", "cultivation.arts.air_step", use("jump"), realm(BodyArts.STEP_REALM));
            add("iron_charge", "cultivation.art.iron_charge", use("press", key(BodyArts.CHARGE)), realm(BodyArts.CHARGE_REALM));
            on(BodyArts.GOLDEN, "golden_body", "cultivation.art.golden_body", realm(BodyArts.GOLDEN_REALM));
            add("regrowth", "cultivation.arts.regrowth", use("passive"), realm(BodyArts.REGROWTH_REALM));
            add("quake", "cultivation.art.quake", use("press", key(BodyArts.QUAKE)), realm(BodyArts.QUAKE_REALM));
            add("void_fist", "cultivation.art.void_fist", use("press", key(BodyArts.VOID_FIST)), realm(BodyArts.VOID_REALM));
            cards.add(new Card("restraint", Component.translatable("cultivation.hud.restrained"), use("toggle", key(BodyArts.RESTRAINT)), description("restraint"), List.of(), null, BodyArts.tempering(player).restrained(), false));
        }

        private void demon() {
            cards.add(new Card("leech", Component.translatable("cultivation.arts.leech"), use("passive"), Component.translatable(DESCRIPTION.formatted("leech"), Math.round(DemonArts.leeching(progress.realm()) * 100)), List.of(), null, false, false));
            add("blood_escape", "cultivation.art.blood_escape", use("press", key(DemonArts.ESCAPE)), realm(DemonArts.ESCAPE_REALM));
            add("demon_hand", "cultivation.art.demon_hand", use("press", key(DemonArts.HAND)), realm(DemonArts.HAND_REALM));
            add("avatar", "cultivation.arts.avatar", use("press", CultivationClient.SWAP.getTranslatedKeyMessage()), realm(DemonArts.INFANT));
            on(DemonArts.DESCENT, "descent", "cultivation.art.descent", realm(DemonArts.HEAVENLY));
            add("sword_qi", SwordIntent.SWORD_QI.translationKey(), use("swing"), intent(SwordIntent.SWORD_QI));
            var selected = DemonArts.selected(player);
            for (DemonMove move : DemonMove.values()) {
                // What it does on its own path, unless a demon does it in a way of its own.
                boolean same = move.spell != null || move == DemonMove.BURST || move == DemonMove.CHARGE;
                boolean spell = move.spell != null && move.spell != Spell.STONE_WALL;
                cards.add(new Card(icon(move), Component.translatable(move.translationKey()), use("cast", key(DemonArts.WHEEL), key(DemonArts.CAST)),
                    same ? description(icon(move)) : Component.translatable(move.descriptionKey()), List.of(move.layer != null ? intent(move.layer) : realm(move.realm)),
                    spell ? Component.translatable("cultivation.arts.power_share", number(Spells.power(progress.realm()) * DemonArts.SHARE)) : Component.translatable("cultivation.arts.share"),
                    running(move, active) == State.ON, move == selected));
            }
        }

        private void add(String icon, String name, Component use, Need... needs) { card(icon, name, use, description(icon), -1, needs); }

        /** An art that its key switches on and off. */
        private void on(int slot, String icon, String name, Need... needs) { card(icon, name, use("toggle", key(slot)), description(icon), slot, needs); }

        private void card(String icon, String name, Component use, Component description, int slot, Need... needs) {
            cards.add(new Card(icon, Component.translatable(name), use, description, List.of(needs), null, slot >= 0 && (active >> slot & 1) != 0, false));
        }

        private Need realm(int realm) { return new Need(Component.translatable(path.realms().get(realm).translationKey()), progress.realm() >= realm); }
        private Need intent(SwordIntent layer) { return new Need(Component.translatable("cultivation.arts.need.intent", layer.need, progress.mastery()), layer.learned(progress.mastery())); }
        private static Need element(boolean gathered, Element element) { return new Need(Component.translatable("cultivation.arts.need.element", Component.translatable(element.translationKey()), Element.LEARN), gathered); }
        private static Component key(int slot) { return CultivationClient.ARTS[slot].getTranslatedKeyMessage(); }
        private static Component use(String how, Object... with) { return Component.translatable("cultivation.arts.use." + how, with); }
        private static Component description(String art) { return Component.translatable(DESCRIPTION.formatted(art)); }
        private static String number(float value) { return value == Math.round(value) ? Integer.toString(Math.round(value)) : String.format(java.util.Locale.ROOT, "%.1f", value); }
    }
}
