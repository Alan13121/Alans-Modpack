package dev.alan.cultivation.spell;

import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.sword.SwordArts;
import dev.alan.cultivation.sword.SwordFlight;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The spell path: meditation, the shield, the second jump, sword flight, spells, soul walking and the giant form. */
public final class SpellArts implements Path.Arts {
    public static final SpellArts INSTANCE = new SpellArts();
    /** Slot 0 is the wheel, which lives on the client. */
    public static final int WHEEL = 0, CAST = 1, SOUL = 2, GIANT = 3, FLIGHT = 4;
    public static final int SHIELD_REALM = 1, FLIGHT_REALM = 1, SOUL_REALM = 3, GIANT_REALM = 4;
    /** Damage taken off by the spirit shield, by realm. */
    private static final float[] SHIELD = {0, 0.2f, 0.3f, 0.4f, 0.5f};
    private SpellArts() {}

    public static void register() { SoulWalk.register(); }

    public static void tickWorld() { Spells.tick(); }

    public static void clear() {
        Spells.clear();
        SoulWalk.clear();
    }

    public static SpellBook book(Player player) { return player.getAttachedOrElse(CultivationMod.SPELL_BOOK, SpellBook.EMPTY); }

    public static boolean learned(Player player, Spell spell) { return spell.learned(book(player), Cultivations.progress(player).realm()); }

    public static float shield(int realm) { return SHIELD[Math.clamp(realm, 0, SHIELD.length - 1)]; }

    /** What is left of a hit after the spirit shield. The void and /kill go straight through. */
    public static float shielded(Player player, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || Cultivations.path(player) != CultivationMod.SPELL) return damage;
        return damage * (1 - shield(Cultivations.progress(player).realm()));
    }

    @Override public boolean repeats(ServerPlayer player, int slot) { return slot == CAST; }

    @Override public void use(ServerPlayer player, int slot) {
        // A soul without its body can only go back.
        if (slot != SOUL && SoulWalk.away(player)) return;
        int realm = Cultivations.progress(player).realm();
        if (Meditation.active(player) && (slot == SOUL || slot == GIANT || slot == FLIGHT)) player.stopRiding();
        switch (slot) {
            case CAST -> {
                var spell = book(player).selected().filter(s -> learned(player, s)).orElse(null);
                if (spell == null) player.sendOverlayMessage(Component.translatable("cultivation.message.no_spell"));
                else {
                    Spells.cast(player, spell);
                    if (spell.combo()) Guide.grant(player, "ch7/first_combo");
                }
            }
            case SOUL -> {
                if (SoulWalk.away(player)) SoulWalk.comeBack(player);
                else if (realm < SOUL_REALM) needs(player, "cultivation.art.soul_walk", SOUL_REALM);
                else if (!dev.alan.cultivation.tribulation.Tribulations.active(player) && Pets.afoot(player)) {
                    GiantForm.end(player);
                    SoulWalk.leave(player);
                }
            }
            case GIANT -> {
                if (realm < GIANT_REALM) needs(player, "cultivation.art.giant", GIANT_REALM);
                else if (Pets.afoot(player)) {
                    GiantForm.toggle(player);
                    if (GiantForm.active(player)) {
                        SwordFlight.end(player);
                        Guide.grant(player, "ch7/giant");
                        player.level().sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 3, player.getZ(), 80, 1, 2.5, 1, 0.1);
                    }
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5f, GiantForm.active(player) ? 0.6f : 1.4f);
                }
            }
            case FLIGHT -> {
                ItemStack held = player.getMainHandItem();
                if (SwordFlight.active(player)) SwordFlight.toggle(player, held);
                else if (realm < FLIGHT_REALM) needs(player, "cultivation.sword.sword_flight", FLIGHT_REALM);
                else if (!SwordArts.isSword(held)) player.sendOverlayMessage(Component.translatable("cultivation.message.need_sword"));
                else if (Pets.afoot(player)) {
                    // No sword carries a giant: shrink first.
                    GiantForm.end(player);
                    SwordFlight.toggle(player, held);
                }
            }
            default -> { return; }
        }
        sync(player);
    }

    /** For paths that borrow a spell; they decide themselves who has learned it. */
    public static void cast(ServerPlayer player, Spell spell) { Spells.cast(player, spell); }

    private static void needs(ServerPlayer player, String art, int realm) {
        player.sendOverlayMessage(Component.translatable("cultivation.message.needs_realm", Component.translatable(art),
            Component.translatable(CultivationMod.SPELL.realms().get(realm).translationKey())));
    }

    @Override public void meditate(ServerPlayer player) {
        Meditation.toggle(player);
        if (Meditation.active(player)) Guide.grant(player, "ch7/meditation");
        if (!Meditation.active(player) || !SwordFlight.active(player)) return;
        SwordFlight.end(player);
        sync(player);
    }

    @Override public void tick(ServerPlayer player) {
        Meditation.tick(player);
        if (SwordFlight.tick(player)) sync(player);
        if (GiantForm.active(player) && ShapeshiftLink.transformed(player)) {
            GiantForm.end(player);
            sync(player);
        }
    }

    @Override public void stop(ServerPlayer player) {
        if (Meditation.active(player)) player.stopRiding();
        if (SoulWalk.away(player)) SoulWalk.comeBack(player);
        SwordFlight.end(player);
        GiantForm.end(player);
        sync(player);
    }

    @Override public void brokeThrough(ServerPlayer player) { checkLearned(player); }

    private static void sync(ServerPlayer player) {
        player.setAttached(CultivationMod.ACTIVE_ARTS, (SoulWalk.away(player) ? 1 << SOUL : 0) | (GiantForm.active(player) ? 1 << GIANT : 0)
            | (SwordFlight.active(player) ? 1 << FLIGHT : 0));
    }

    /** Picks a first spell, and hands out the quests for what is learned by now. */
    static void checkLearned(ServerPlayer player) {
        int count = 0;
        for (Element element : Element.values()) {
            Spell spell = Spell.of(element, null);
            if (!learned(player, spell)) continue;
            count++;
            if (book(player).selected().filter(s -> learned(player, s)).isEmpty()) {
                player.setAttached(CultivationMod.SPELL_BOOK, book(player).select(spell));
                player.sendSystemMessage(Component.translatable("cultivation.message.first_spell", Component.translatable(spell.translationKey())).withStyle(ChatFormatting.GOLD));
            }
        }
        if (count > 0) Guide.grant(player, "ch7/first_spell");
        if (count == Element.values().length) Guide.grant(player, "ch7/five_elements");
    }

    /** Sets the energy of all five elements; for the command. */
    public static void setEnergy(ServerPlayer player, int value) {
        var energy = new java.util.EnumMap<Element, Integer>(Element.class);
        for (Element element : Element.values()) energy.put(element, value);
        player.setAttached(CultivationMod.SPELL_BOOK, new SpellBook(energy, book(player).selected()));
        if (Cultivations.path(player) == CultivationMod.SPELL) checkLearned(player);
    }

    public static void select(ServerPlayer player, Spell spell) {
        if (Cultivations.path(player) == CultivationMod.SPELL && learned(player, spell))
            player.setAttached(CultivationMod.SPELL_BOOK, book(player).select(spell));
    }

    /** The client already jumped; here the fall starts over and everyone sees the puff. */
    public static void airJump(ServerPlayer player) {
        boolean steps = BodyArts.steps(player);
        if (!steps && Cultivations.path(player) != CultivationMod.SPELL || ShapeshiftLink.transformed(player) || player.onGround() || player.isSpectator()) return;
        if (steps) SafeFall.grant(player);
        else player.resetFallDistance();
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 10, 0.25, 0.05, 0.25, 0.02);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.4f, 1.4f);
    }

    /** Throws someone into the air; the landing does not hurt. */
    public static void launch(ServerPlayer player, double speed) {
        var motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, speed, motion.z);
        player.syncVelocity = true;
        SafeFall.grant(player);
    }
}
