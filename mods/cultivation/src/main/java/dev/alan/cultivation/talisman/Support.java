package dev.alan.cultivation.talisman;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.pet.PetLevel;
import dev.alan.cultivation.secret.SecretRealms;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** Talismans for friends: speed, hiding and size. How long they last is a status effect; what they do is worked out here. */
public final class Support {
    /** How much faster, how high a jump goes in blocks, and how many times larger and stronger a giant is. */
    public static final double SPEED = 0.8, LEAP = 3.1, SWELL = 1.5;
    /** On top of the jump everybody has. */
    private static final double JUMP = PetLevel.leap(LEAP) - 0.42;
    private static final Identifier SWIFT = CultivationMod.id("talisman.swift"), GIANT = CultivationMod.id("talisman.giant");
    private Support() {}

    private static Holder<MobEffect> effect(Talisman talisman) {
        return switch (talisman) {
            case SWIFT -> TalismanContent.DIVINE_SPEED;
            case STEALTH -> TalismanContent.CONCEALED;
            default -> TalismanContent.GIANT;
        };
    }

    /** Once more starts the time again. */
    static void give(LivingEntity target, Talisman talisman, int ticks) {
        target.removeEffect(effect(talisman));
        target.addEffect(new MobEffectInstance(effect(talisman), ticks, 0, false, false, true));
        wear(target);
    }

    static void end(LivingEntity target, Talisman talisman) {
        target.removeEffect(effect(talisman));
        wear(target);
    }

    static boolean active(LivingEntity target, Talisman talisman) { return target.hasEffect(effect(talisman)); }

    // --- speed

    /** Neither the pool nor the gallery can be run through. */
    private static boolean swift(LivingEntity one) { return one.hasEffect(TalismanContent.DIVINE_SPEED) && !(one instanceof ServerPlayer player && SecretRealms.trying(player)); }
    public static double speed(ServerPlayer player) { return swift(player) ? SPEED : 0; }
    public static double jump(ServerPlayer player) { return swift(player) ? JUMP : 0; }

    /** How much faster someone is right now. Unlike effects, modifiers are known to every client. */
    public static double haste(Entity one) {
        var speed = one instanceof LivingEntity living ? living.getAttribute(Attributes.MOVEMENT_SPEED) : null;
        var modifier = speed == null ? null : speed.getModifier(SWIFT);
        return modifier == null ? 0 : modifier.amount();
    }

    /** Brings the numbers in line with the effects. */
    public static void wear(LivingEntity one) {
        boolean swift = swift(one);
        set(one, Attributes.MOVEMENT_SPEED, SWIFT, swift ? SPEED : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(one, Attributes.JUMP_STRENGTH, SWIFT, swift ? JUMP : 0, AttributeModifier.Operation.ADD_VALUE);
        set(one, Attributes.FALL_DAMAGE_MULTIPLIER, SWIFT, swift ? -1 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(one, Attributes.ATTACK_DAMAGE, GIANT, one.hasEffect(TalismanContent.GIANT) ? SWELL - 1 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static void set(LivingEntity one, Holder<Attribute> attribute, Identifier id, double amount, AttributeModifier.Operation operation) {
        var instance = one.getAttribute(attribute);
        if (instance == null || instance.hasModifier(id) == (amount != 0)) return;
        if (amount == 0) instance.removeModifier(id);
        else instance.addTransientModifier(new AttributeModifier(id, amount, operation));
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            wear(player);
            if (player.tickCount % 3 == 0 && swift(player) && player.onGround() && player.getKnownMovement().horizontalDistanceSqr() > 0.01)
                player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), 1, 0.15, 0.02, 0.15, 0.01);
        }
    }

    // --- hiding

    /** Whether monsters cannot see this one. */
    public static boolean hidden(LivingEntity one) { return one instanceof Player && one.hasEffect(TalismanContent.CONCEALED); }

    /** Whoever attacks is seen again. */
    static void reveal(ServerPlayer player) {
        if (player.removeEffect(TalismanContent.CONCEALED)) player.sendOverlayMessage(Component.translatable("cultivation.talisman.revealed"));
    }

    /** A pet gets a new body on some journeys. */
    public static void carry(LivingEntity from, LivingEntity to) {
        for (var effect : java.util.List.of(TalismanContent.DIVINE_SPEED, TalismanContent.GIANT)) if (from.hasEffect(effect)) to.addEffect(new MobEffectInstance(from.getEffect(effect)));
        TalismanArts.carry(from, to);
    }
}
