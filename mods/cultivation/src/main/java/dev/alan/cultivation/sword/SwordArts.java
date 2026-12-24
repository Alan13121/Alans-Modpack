package dev.alan.cultivation.sword;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.ShapeshiftLink;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/** The sword path: practice from hitting things, and the four layers of sword intent. */
public final class SwordArts implements Path.Arts {
    public static final SwordArts INSTANCE = new SwordArts();
    /** Mobs flying swords and the domain leave alone unless they attack first (city residents, for instance). */
    private static final TagKey<EntityType<?>> SPARED = TagKey.create(Registries.ENTITY_TYPE, CultivationMod.id("spared"));

    /** Share of the sword's full damage each move deals. */
    public static final float QI_DAMAGE = 1f, MYRIAD_DAMAGE = 0.5f, DOMAIN_DAMAGE = 0.5f;
    /** Moves that fight by themselves teach less than a hand on the hilt. */
    private static final double AUTO_PRACTICE = 0.25;
    public static final int DOMAIN_INTERVAL = 10;
    static final double HUNT_RANGE = 16;
    private static final int DOMAIN_SWORDS = 12;
    private static final float FLIGHT_SPEED = 0.1f, DEFAULT_FLYING_SPEED = 0.05f;
    /** Ticks after take-off during which a "landed" from the client is ignored: it is still leaving the ground. */
    private static final int TAKE_OFF = 10;

    /** What a player is doing right now. Never saved. */
    private static final class State {
        ItemStack weapon = ItemStack.EMPTY;
        boolean flying, hunting, domain;
        /** Falling off the sword: no fall damage until the feet touch something. */
        boolean dropping;
        long takeOff, lastSwing = Long.MIN_VALUE / 2, chargedHit = Long.MIN_VALUE / 2;
        int hitEntity = -1;
        final List<SwordEntity> swords = new ArrayList<>();

        boolean on(SwordIntent layer) {
            return switch (layer) {
                case SWORD_QI -> false;
                case SWORD_FLIGHT -> flying;
                case MYRIAD_SWORDS -> hunting;
                case SWORD_DOMAIN -> domain;
            };
        }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Practice factor of the art hit being dealt right now; 1 outside of arts. */
    private static double practice = 1;
    private static boolean artHit;
    private SwordArts() {}

    private static State state(ServerPlayer player) { return STATES.computeIfAbsent(player.getUUID(), id -> new State()); }

    public static void clear() { STATES.clear(); }

    public static void register() {
        // Vanilla resets the attack charge inside attack(), before the swing packet arrives: remember it here.
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player instanceof ServerPlayer server && server.getAttackStrengthScale(0.5f) > 0.9f) {
                State state = state(server);
                state.chargedHit = server.level().getGameTime();
                state.hitEntity = entity.getId();
            }
            return InteractionResult.PASS;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> practise(entity, source));
        ServerLivingEntityEvents.AFTER_DEATH.register(SwordArts::practise);
    }

    // --- practice

    private static void practise(LivingEntity victim, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer player) || victim == player || victim instanceof ArmorStand) return;
        if (Cultivations.path(player) != CultivationMod.SWORD) return;
        if (!artHit && (source.getDirectEntity() != player || !isSword(player.getMainHandItem()))) return;
        gain(player, SwordIntent.gain(victim.getMaxHealth(), artHit ? practice : 1));
    }

    private static void gain(ServerPlayer player, int amount) {
        int before = Cultivations.progress(player).mastery();
        Cultivations.practise(player, amount, amount);
        announce(player, before, Cultivations.progress(player).mastery());
    }

    private static void announce(ServerPlayer player, int before, int after) {
        for (SwordIntent layer : SwordIntent.values()) {
            if (layer.learned(before) || !layer.learned(after)) continue;
            player.sendSystemMessage(Component.translatable("cultivation.message.layer", Component.translatable(layer.translationKey())).withStyle(ChatFormatting.GOLD));
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7f, 1.3f);
            if (layer != SwordIntent.MYRIAD_SWORDS) Guide.grant(player, "ch7/" + layer.name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    // --- swinging

    /** Called for every main-hand swing the client reports, before the attack charge is reset. */
    public static void onSwing(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        if (!isSword(held) || player.isSpectator()) return;
        State state = state(player);
        long now = player.level().getGameTime();
        state.lastSwing = now;
        boolean hit = now - state.chargedHit <= 1;
        // Only full swings count, like the vanilla sweep; digging with a sword is not practice.
        if (!hit && player.getAttackStrengthScale(0.5f) <= 0.9f) return;
        if (Cultivations.path(player) != CultivationMod.SWORD) return;
        if (!hit) gain(player, SwordIntent.AIR_GAIN);
        if (learned(player, SwordIntent.SWORD_QI) && !ShapeshiftLink.transformed(player))
            SwordQi.release(player, held.copy(), hit ? state.hitEntity : -1);
        state.chargedHit = Long.MIN_VALUE / 2;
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
        var level = player.level();
        var source = level.damageSources().playerAttack(player);
        float damage = EnchantmentHelper.modifyDamage(level, weapon, target, source, (float) damage(player, weapon)) * share;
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

    /** What sword qi may cut: anything but the player, their pets and armor stands. */
    static boolean canHit(ServerPlayer player, Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && living != player && !(living instanceof ArmorStand)
            && !living.isSpectator() && !(living instanceof OwnableEntity pet && pet.getOwner() == player);
    }

    /** What swords attack on their own: monsters, and whatever is fighting the player. */
    static boolean isEnemy(ServerPlayer player, Entity entity) {
        if (!canHit(player, entity)) return false;
        if (entity instanceof Mob mob && mob.getTarget() == player) return true;
        if (entity.is(SPARED) || entity instanceof NeutralMob) return false;
        return entity instanceof Enemy;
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
            if (!state.on(layer)) {
                if (isSword(player.getMainHandItem())) state.weapon = player.getMainHandItem().copy();
                else if (state.weapon.isEmpty() || !state.hunting && !state.domain && !state.flying) {
                    player.sendOverlayMessage(Component.translatable("cultivation.message.need_sword"));
                    return;
                }
            }
            switch (layer) {
                case SWORD_FLIGHT -> { if (state.flying) land(player, state); else takeOff(player, state); }
                case MYRIAD_SWORDS -> state.hunting = !state.hunting;
                case SWORD_DOMAIN -> state.domain = !state.domain;
                default -> { return; }
            }
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                state.on(layer) ? SoundEvents.TRIDENT_RETURN : SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1f);
            sync(player, state);
        }
    }

    @Override public void tick(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null) return;
        if (state.dropping) {
            player.resetFallDistance();
            if (player.onGround() || player.isInWater()) state.dropping = false;
        }
        if (!state.flying && !state.hunting && !state.domain) return;
        if (ShapeshiftLink.transformed(player) || player.isSpectator()) {
            stop(player);
            return;
        }
        // A better sword in hand is picked up by the running arts at once.
        if (isSword(player.getMainHandItem()) && !ItemStack.isSameItemSameComponents(player.getMainHandItem(), state.weapon))
            state.weapon = player.getMainHandItem().copy();
        if (state.flying) fly(player, state);
        if (state.domain && player.level().getGameTime() % DOMAIN_INTERVAL == 0) slash(player, state);
        muster(player, state);
    }

    @Override public void stop(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        if (state == null) return;
        if (state.flying) land(player, state);
        state.hunting = state.domain = false;
        state.swords.forEach(Entity::discard);
        state.swords.clear();
        sync(player, state);
        if (player.isRemoved() || player.hasDisconnected()) STATES.remove(player.getUUID());
    }

    private static void sync(ServerPlayer player, State state) {
        int bits = 0;
        for (SwordIntent layer : SwordIntent.values()) if (state.on(layer)) bits |= 1 << layer.slot;
        player.setAttached(CultivationMod.ACTIVE_ARTS, bits);
    }

    // --- sword flight

    private static void takeOff(ServerPlayer player, State state) {
        state.flying = true;
        state.dropping = false;
        state.takeOff = player.level().getGameTime();
        // The hop goes out first: a client that still stands on the ground would cancel the flight right away.
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, 0.6, motion.z);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        flight(player);
    }

    private static void flight(ServerPlayer player) {
        var abilities = player.getAbilities();
        abilities.mayfly = true;
        abilities.flying = true;
        abilities.setFlyingSpeed(FLIGHT_SPEED);
        player.onUpdateAbilities();
    }

    private static void fly(ServerPlayer player, State state) {
        player.resetFallDistance();
        if (!player.getAbilities().flying) {
            if (player.level().getGameTime() - state.takeOff < TAKE_OFF) flight(player);
            else {
                // Touched down, or stepped off with a double jump.
                land(player, state);
                sync(player, state);
                return;
            }
        }
        if (player.level().getGameTime() % 2 == 0)
            player.level().sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() - 0.1, player.getZ(), 1, 0.15, 0.02, 0.15, 0.01);
    }

    private static void land(ServerPlayer player, State state) {
        state.flying = false;
        state.dropping = true;
        endFlight(player);
    }

    private static void endFlight(ServerPlayer player) {
        var abilities = player.getAbilities();
        abilities.setFlyingSpeed(DEFAULT_FLYING_SPEED);
        if (!player.isCreative() && !player.isSpectator()) abilities.mayfly = abilities.flying = false;
        player.onUpdateAbilities();
    }

    /** The game saves abilities: a crash or an autosave in mid-flight must not leave a survival player flying for good. */
    public static void clearSavedFlight(ServerPlayer player) {
        if (player.getAbilities().getFlyingSpeed() == FLIGHT_SPEED && !ShapeshiftLink.transformed(player)) endFlight(player);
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
        fill(player, state, SwordEntity.Role.MOUNT, state.flying ? 1 : 0);
    }

    private static void fill(ServerPlayer player, State state, SwordEntity.Role role, int count) {
        for (int i = 0; i < count; i++) {
            final int index = i;
            if (state.swords.stream().anyMatch(s -> s.role() == role && s.index() == index)) continue;
            state.swords.add(SwordEntity.summon(player, state.weapon, role, index, count));
        }
    }

    /** Whether this sword still has a job; asked by the sword itself every tick. */
    static boolean serves(ServerPlayer owner, SwordEntity sword) {
        State state = STATES.get(owner.getUUID());
        if (state == null || !owner.isAlive() || sword.level() != owner.level() || !state.swords.contains(sword)) return false;
        return switch (sword.role()) {
            case MOUNT -> state.flying;
            case HUNTER -> state.hunting && sword.count() == huntingSwords(Cultivations.progress(owner).realm());
            case DOMAIN -> state.domain;
        };
    }

    static ItemStack weapon(ServerPlayer owner) { return state(owner).weapon; }

    private static void slash(ServerPlayer player, State state) {
        var level = player.level();
        double radius = Formation.DOMAIN_RADIUS;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius, 4, radius), e -> isEnemy(player, e))) {
            double dx = target.getX() - player.getX(), dz = target.getZ() - player.getZ();
            if (dx * dx + dz * dz > radius * radius) continue;
            if (hit(player, state.weapon, target, DOMAIN_DAMAGE, true))
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.5), target.getZ(), 1, 0.2, 0.2, 0.2, 0);
        }
    }
}
