package dev.alan.cultivation.sword;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.treasure.TreasureContent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jspecify.annotations.Nullable;

/** The sword path: practice from hitting things, and the four layers of sword intent. */
public final class SwordArts implements Path.Arts {
    public static final SwordArts INSTANCE = new SwordArts();

    /** Share of the sword's full damage each move deals. */
    public static final float QI_DAMAGE = 1f, MYRIAD_DAMAGE = 0.5f, DOMAIN_DAMAGE = 0.5f;
    /** Moves that fight by themselves teach less than a hand on the hilt. */
    private static final double AUTO_PRACTICE = 0.25;
    public static final int DOMAIN_INTERVAL = 10;
    static final double HUNT_RANGE = 16;
    private static final int DOMAIN_SWORDS = 12;

    /** What a player is doing right now. Never saved. */
    private static final class State {
        /** The sword that was last in the hand, and what it looks like in the air: like any other, whatever it has grown into. */
        ItemStack weapon = ItemStack.EMPTY, plain = ItemStack.EMPTY;
        boolean hunting, domain;
        long lastSwing = Long.MIN_VALUE / 2, chargedHit = Long.MIN_VALUE / 2;
        int hitEntity = -1;
        final List<SwordEntity> swords = new ArrayList<>();
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Practice factor of the art hit being dealt right now; 1 outside of arts. */
    private static double practice = 1;
    private static boolean artHit;
    /** Whose native sword is striking right now, and that sword. */
    private static @Nullable ServerPlayer striker;
    private static @Nullable ItemStack striking;
    /** What the last quest about intent asks for. */
    public static final int BOUNDLESS = 24000;
    private SwordArts() {}

    private static State state(ServerPlayer player) { return STATES.computeIfAbsent(player.getUUID(), id -> new State()); }

    private static boolean on(ServerPlayer player, State state, SwordIntent layer) {
        return switch (layer) {
            case SWORD_QI -> false;
            case SWORD_FLIGHT -> SwordFlight.active(player);
            case MYRIAD_SWORDS -> state.hunting;
            case SWORD_DOMAIN -> state.domain;
        };
    }

    public static void clear() {
        STATES.clear();
        NativeSwords.clear();
        SwordFlight.clear();
    }

    public static void register() {
        NativeSwords.register();
        // Vanilla resets the attack charge inside attack(), before the swing packet arrives: remember it here.
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player instanceof ServerPlayer server && server.getAttackStrengthScale(0.5f) > 0.9f) {
                State state = state(server);
                state.chargedHit = server.level().getGameTime();
                state.hitEntity = entity.getId();
            }
            return InteractionResult.PASS;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            practise(entity, source);
            if (entity instanceof ServerPlayer player) NativeSwords.avenge(player, source, taken);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register(SwordArts::practise);
    }

    /** Demonic cultivators practise the first three layers as well. */
    private static boolean swordsman(ServerPlayer player) { return Cultivations.path(player) == CultivationMod.SWORD || DemonArts.is(player); }

    /** Whether a move that is switched on and off is on. */
    public static boolean running(ServerPlayer player, SwordIntent layer) {
        State state = STATES.get(player.getUUID());
        return state != null && on(player, state, layer);
    }

    // --- practice

    private static void practise(LivingEntity victim, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer player) || victim == player || victim instanceof ArmorStand) return;
        if (!swordsman(player)) return;
        if (!artHit && (source.getDirectEntity() != player || !isSword(player.getMainHandItem()))) return;
        gain(player, SwordIntent.gain(victim.getMaxHealth(), artHit ? practice : 1));
    }

    private static void gain(ServerPlayer player, int amount) {
        // A demon only learns the moves this way; its cultivation has to be taken from others.
        learn(player, DemonArts.is(player) ? 0 : amount, amount);
    }

    /** Adds cultivation and sword intent, and announces the layers reached with it. */
    public static void learn(ServerPlayer player, int cultivation, int intent) {
        int before = Cultivations.progress(player).mastery();
        Cultivations.practise(player, cultivation, intent);
        announce(player, before, Cultivations.progress(player).mastery());
        boundless(player);
    }

    private static void boundless(ServerPlayer player) {
        if (Cultivations.path(player) == CultivationMod.SWORD && Cultivations.progress(player).mastery() >= BOUNDLESS) Guide.grant(player, "ch7/boundless_intent");
    }

    /** Also when the path is taken up again. */
    @Override public void brokeThrough(ServerPlayer player) { boundless(player); }

    private static void announce(ServerPlayer player, int before, int after) {
        for (SwordIntent layer : SwordIntent.values()) {
            if (layer.learned(before) || !layer.learned(after) || layer == SwordIntent.SWORD_DOMAIN && DemonArts.is(player)) continue;
            player.sendSystemMessage(Component.translatable("cultivation.message.layer", Component.translatable(layer.translationKey())).withStyle(ChatFormatting.GOLD));
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7f, 1.3f);
            if (layer != SwordIntent.MYRIAD_SWORDS) Guide.grant(player, "ch7/" + layer.name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    // --- swinging

    /** What {@link #fullSwing} says about a swing that was not charged, and about one that hit nothing. */
    public static final int WEAK = -2, MISS = -1;

    /** Which creature the swing going on right now hit, if it was a full one. Only full swings count, like the vanilla sweep; digging is not practice. */
    public static int fullSwing(ServerPlayer player) {
        State state = state(player);
        boolean hit = player.level().getGameTime() - state.chargedHit <= 1;
        state.chargedHit = Long.MIN_VALUE / 2;
        return hit ? state.hitEntity : player.getAttackStrengthScale(0.5f) > 0.9f ? MISS : WEAK;
    }

    /** Called for every main-hand swing the client reports, before the attack charge is reset. */
    public static void onSwing(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        if (!isSword(held) || player.isSpectator()) return;
        state(player).lastSwing = player.level().getGameTime();
        int hit = fullSwing(player);
        if (hit == WEAK || !swordsman(player)) return;
        if (hit == MISS) gain(player, SwordIntent.AIR_GAIN);
        if (learned(player, SwordIntent.SWORD_QI) && !ShapeshiftLink.transformed(player)) SwordQi.release(player, held.copy(), hit);
    }

    /** Whether a sword was swung in the last few ticks and is still in hand; any path can parry lightning this way. */
    public static boolean swungWithin(ServerPlayer player, int ticks) {
        State state = STATES.get(player.getUUID());
        return state != null && isSword(player.getMainHandItem()) && player.level().getGameTime() - state.lastSwing <= ticks;
    }

    public static boolean isSword(ItemStack stack) { return stack.is(ItemTags.SWORDS); }

    private static boolean learned(ServerPlayer player, SwordIntent layer) { return layer.learned(Cultivations.progress(player).mastery()); }

    // --- damage

    /** One hit of an art with the given sword: its damage, the player's realm and its enchantments, scaled. */
    static boolean hit(ServerPlayer player, ItemStack weapon, LivingEntity target, float share, boolean auto) {
        return deal(player, weapon, target, damage(player, weapon), share * DemonArts.share(player), auto);
    }

    /** One hit of the native sword. Its enchantments count for the loot as well, whatever is in the hand. */
    static boolean strike(ServerPlayer player, ItemStack sword, LivingEntity target, double damage, boolean auto) {
        striker = player;
        striking = sword;
        try {
            return deal(player, sword, target, damage, 1, auto);
        } finally {
            striker = null;
            striking = null;
        }
    }

    /** The native sword of this one, while it strikes; otherwise null. */
    public static @Nullable ItemStack striking(LivingEntity entity) { return entity == striker ? striking : null; }

    /** @param share what the damage is multiplied by after the enchantments */
    private static boolean deal(ServerPlayer player, ItemStack weapon, LivingEntity target, double base, float share, boolean auto) {
        var level = player.level();
        var source = level.damageSources().playerAttack(player);
        float damage = EnchantmentHelper.modifyDamage(level, weapon, target, source, (float) base) * share;
        artHit = true;
        practice = auto ? AUTO_PRACTICE : 1;
        try {
            // Several swords may strike in the same moment; none of them should be swallowed by the hurt cooldown.
            target.damageCooldownTime = 0;
            if (!target.hurtServer(level, source, damage)) return false;
            EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, weapon);
        } finally {
            artHit = false;
            practice = 1;
        }
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY(0.6), target.getZ(), 6, 0.2, 0.2, 0.2, 0.2);
        return true;
    }

    private static double damage(ServerPlayer player, ItemStack weapon) {
        if (ItemStack.isSameItemSameComponents(weapon, player.getMainHandItem())) return player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        // The sword is no longer in hand (mining while the swords fight): work its damage out from the item.
        double base = player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) + Cultivations.attackBonus(player);
        return weapon.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).compute(Attributes.ATTACK_DAMAGE, base, EquipmentSlot.MAINHAND);
    }

    // --- arts

    @Override public void use(ServerPlayer player, int slot) {
        for (SwordIntent layer : SwordIntent.values()) {
            if (layer.slot != slot) continue;
            if (!learned(player, layer)) {
                player.sendOverlayMessage(Component.translatable("cultivation.message.not_learned", Component.translatable(layer.translationKey()), layer.need));
                return;
            }
            State state = state(player);
            boolean mirrored = NativeSwords.usable(player);
            if (layer == SwordIntent.SWORD_FLIGHT && mirrored) {
                // Its own sword carries it, with empty hands as well.
                SwordFlight.toggle(player, NativeSwords.sword(player));
                sync(player, state);
                return;
            }
            // The other two are images of it.
            if (!mirrored && !on(player, state, layer)) {
                if (isSword(player.getMainHandItem())) hold(state, player.getMainHandItem());
                else if (state.weapon.isEmpty() || !state.hunting && !state.domain && !SwordFlight.active(player)) {
                    player.sendOverlayMessage(Component.translatable("cultivation.message.need_sword"));
                    return;
                }
            }
            switch (layer) {
                case SWORD_FLIGHT -> SwordFlight.toggle(player, state.weapon);
                case MYRIAD_SWORDS -> state.hunting = !state.hunting;
                case SWORD_DOMAIN -> state.domain = !state.domain;
                default -> { return; }
            }
            if (layer != SwordIntent.SWORD_FLIGHT) SwordFlight.sound(player, on(player, state, layer));
            sync(player, state);
        }
    }

    @Override public void tick(ServerPlayer player) {
        NativeSwords.tick(player);
        State state = STATES.get(player.getUUID());
        if (state == null) return;
        if (!SwordFlight.active(player) && !state.hunting && !state.domain) return;
        if (ShapeshiftLink.transformed(player) || player.isSpectator()) {
            stop(player);
            return;
        }
        // A better sword in hand is picked up by the running arts at once.
        if (isSword(player.getMainHandItem()) && !ItemStack.isSameItemSameComponents(player.getMainHandItem(), state.weapon))
            hold(state, player.getMainHandItem());
        // The native sword was taken out, and there is no other.
        if ((state.hunting || state.domain) && state.weapon.isEmpty() && !NativeSwords.usable(player)) {
            state.hunting = state.domain = false;
            sync(player, state);
        }
        if (SwordFlight.tick(player)) sync(player, state);
        if (state.domain && player.level().getGameTime() % DOMAIN_INTERVAL == 0) slash(player);
        muster(player, state);
    }

    @Override public void stop(ServerPlayer player) {
        NativeSwords.recall(player);
        State state = STATES.get(player.getUUID());
        if (state == null) return;
        SwordFlight.end(player);
        state.hunting = state.domain = false;
        state.swords.forEach(Entity::discard);
        state.swords.clear();
        sync(player, state);
        if (player.isRemoved() || player.hasDisconnected()) STATES.remove(player.getUUID());
    }

    private static void sync(ServerPlayer player, State state) {
        if (DemonArts.is(player)) {
            DemonArts.sync(player);
            return;
        }
        int bits = 0;
        for (SwordIntent layer : SwordIntent.values()) if (on(player, state, layer)) bits |= 1 << layer.slot;
        player.setAttached(CultivationMod.ACTIVE_ARTS, bits);
    }

    // --- flying swords and the domain

    /** Flying swords at a realm: 6, two more per realm. */
    public static int huntingSwords(int realm) { return 6 + 2 * realm; }

    /** Keeps exactly the swords that should exist: missing ones appear, the rest leave by themselves. */
    private static void muster(ServerPlayer player, State state) {
        state.swords.removeIf(sword -> sword.isRemoved() || sword.level() != player.level());
        int hunters = state.hunting ? huntingSwords(Cultivations.progress(player).realm()) : 0;
        fill(player, state, SwordEntity.Role.HUNTER, hunters);
        fill(player, state, SwordEntity.Role.DOMAIN, state.domain ? DOMAIN_SWORDS : 0);
    }

    private static void fill(ServerPlayer player, State state, SwordEntity.Role role, int count) {
        for (int i = 0; i < count; i++) {
            final int index = i;
            if (state.swords.stream().anyMatch(s -> s.role() == role && s.index() == index)) continue;
            state.swords.add(SwordEntity.summon(player, look(player), role, index, count));
        }
    }

    /** Whether this sword still has a job; asked by the sword itself every tick. */
    static boolean serves(ServerPlayer owner, SwordEntity sword) {
        if (sword.role() == SwordEntity.Role.NATIVE) return NativeSwords.serves(owner, sword);
        State state = STATES.get(owner.getUUID());
        if (state == null || !owner.isAlive() || sword.level() != owner.level() || !state.swords.contains(sword)) return false;
        return switch (sword.role()) {
            case MOUNT, NATIVE -> false;
            case HUNTER -> state.hunting && sword.count() == huntingSwords(Cultivations.progress(owner).realm());
            case DOMAIN -> state.domain;
        };
    }

    private static void hold(State state, ItemStack sword) {
        state.weapon = sword.copy();
        state.plain = sword.copy();
        state.plain.remove(NativeSwords.DEVOURED);
        state.plain.remove(TreasureContent.INLAY);
    }

    /** What the flying swords and those of the domain look like: the native sword, if there is one to use. */
    static ItemStack look(ServerPlayer owner) { return NativeSwords.usable(owner) ? NativeSwords.sword(owner) : state(owner).plain; }

    /** One hit of a sword that fights by itself. As an image of the native sword it has all of its strength. */
    static boolean cut(ServerPlayer owner, LivingEntity target, float share) {
        return NativeSwords.usable(owner) ? NativeSwords.strike(owner, target, share, true) : hit(owner, state(owner).weapon, target, share, true);
    }

    private static void slash(ServerPlayer player) {
        var level = player.level();
        double radius = Formation.DOMAIN_RADIUS;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius, 4, radius), e -> Targets.isEnemy(player, e))) {
            double dx = target.getX() - player.getX(), dz = target.getZ() - player.getZ();
            if (dx * dx + dz * dz > radius * radius) continue;
            if (cut(player, target, DOMAIN_DAMAGE))
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.5), target.getZ(), 1, 0.2, 0.2, 0.2, 0);
        }
    }
}
