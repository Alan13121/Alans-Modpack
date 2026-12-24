package dev.alan.cultivation.soul;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.SafeFall;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** A soul inside the own body: the looks stay human, the creature's gifts come along. */
public final class Possession {
    private static final Identifier MODIFIER = CultivationMod.id("possession");
    /** Unlike any other speed, so that a leftover from a crash can be told apart. */
    private static final float FLYING_SPEED = 0.0525f, DEFAULT_SPEED = 0.05f;
    /** Effects are renewed well before the last ten seconds, in which night vision flickers. */
    private static final int EFFECT = 500, RENEW = 260;
    private static final Map<UUID, EntityType<?>> HOSTS = new HashMap<>();
    private Possession() {}

    static void clear() { HOSTS.clear(); }

    public static Optional<EntityType<?>> of(ServerPlayer player) { return Optional.ofNullable(HOSTS.get(player.getUUID())); }

    /** What a soul adds to the body. The same numbers are shown in the banner. */
    public static double attack(EntityType<?> type) { return SoulKind.attribute(type, Attributes.ATTACK_DAMAGE); }
    public static double armor(EntityType<?> type) { return SoulKind.attribute(type, Attributes.ARMOR); }
    public static double health(EntityType<?> type) { return Math.round(SoulKind.health(type) / 2); }
    public static double speed(EntityType<?> type) { return SoulKind.is(type, SoulKind.SWIFT) ? 0.5 : 0; }

    /** Both sides ask, so that climbing agrees with the server. */
    public static boolean climbs(Player player) {
        return Cultivations.path(player) == CultivationMod.SOUL && SoulArts.on(player, SoulArts.POSSESS)
            && SoulArts.store(player).vessel().flatMap(SoulKind::type).filter(type -> SoulKind.is(type, SoulKind.CLIMBS)).isPresent();
    }

    static void start(ServerPlayer player, EntityType<?> type) {
        end(player);
        HOSTS.put(player.getUUID(), type);
        modifier(player, Attributes.ATTACK_DAMAGE, attack(type), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.ARMOR, armor(type), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.MAX_HEALTH, health(type), AttributeModifier.Operation.ADD_VALUE);
        modifier(player, Attributes.MOVEMENT_SPEED, speed(type), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (SoulKind.is(type, SoulKind.LEAPS)) modifier(player, Attributes.JUMP_STRENGTH, 0.8, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (SoulKind.is(type, SoulKind.SWIMS)) modifier(player, Attributes.WATER_MOVEMENT_EFFICIENCY, 1, AttributeModifier.Operation.ADD_VALUE);
        player.heal((float) health(type));
        gifts(player, type);
        var level = player.level();
        level.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1, player.getZ(), 40, 0.4, 0.8, 0.4, 0.03);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.5f, 0.7f);
    }

    static void tick(ServerPlayer player) {
        EntityType<?> type = HOSTS.get(player.getUUID());
        if (type == null) return;
        gifts(player, type);
        if (SoulKind.is(type, SoulKind.LEAPS) || SoulKind.is(type, SoulKind.FLIES) || SoulKind.is(type, SoulKind.CLIMBS)) player.resetFallDistance();
        if (player.tickCount % 8 == 0) player.level().sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1, player.getZ(), 1, 0.3, 0.5, 0.3, 0.01);
    }

    private static void gifts(ServerPlayer player, EntityType<?> type) {
        if (type.fireImmune()) effect(player, MobEffects.FIRE_RESISTANCE);
        if (SoulKind.is(type, SoulKind.SWIMS)) effect(player, MobEffects.WATER_BREATHING);
        if (SoulKind.is(type, SoulKind.SEES)) effect(player, MobEffects.NIGHT_VISION);
        if (!SoulKind.is(type, SoulKind.FLIES) || player.isCreative() || player.isSpectator()) return;
        var abilities = player.getAbilities();
        if (abilities.mayfly && abilities.getFlyingSpeed() == FLYING_SPEED) return;
        abilities.mayfly = true;
        abilities.setFlyingSpeed(FLYING_SPEED);
        player.onUpdateAbilities();
    }

    private static void effect(ServerPlayer player, Holder<MobEffect> effect) {
        var now = player.getEffect(effect);
        if (now == null || now.getDuration() < RENEW && !now.isInfiniteDuration()) player.addEffect(new MobEffectInstance(effect, EFFECT, 0, true, false, true));
    }

    private static boolean ours(ServerPlayer player, Holder<MobEffect> effect) {
        var now = player.getEffect(effect);
        return now != null && now.isAmbient() && !now.isVisible() && now.getDuration() <= EFFECT && !now.isInfiniteDuration();
    }

    static void end(ServerPlayer player) {
        EntityType<?> type = HOSTS.remove(player.getUUID());
        if (type == null) return;
        for (Holder<Attribute> attribute : java.util.List.of(Attributes.ATTACK_DAMAGE, Attributes.ARMOR, Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED,
            Attributes.JUMP_STRENGTH, Attributes.WATER_MOVEMENT_EFFICIENCY)) modifier(player, attribute, 0, AttributeModifier.Operation.ADD_VALUE);
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
        for (var effect : java.util.List.of(MobEffects.FIRE_RESISTANCE, MobEffects.WATER_BREATHING, MobEffects.NIGHT_VISION)) if (ours(player, effect)) player.removeEffect(effect);
        clearSaved(player);
        SafeFall.grant(player);
    }

    /** The game saves abilities: a crash must not leave a survival player flying for good. */
    public static void clearSaved(ServerPlayer player) {
        var abilities = player.getAbilities();
        if (abilities.getFlyingSpeed() != FLYING_SPEED) return;
        abilities.setFlyingSpeed(DEFAULT_SPEED);
        if (!player.isCreative() && !player.isSpectator()) abilities.mayfly = abilities.flying = false;
        player.onUpdateAbilities();
    }

    private static void modifier(ServerPlayer player, Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        var instance = player.getAttribute(attribute);
        if (instance == null) return;
        if (amount == 0) instance.removeModifier(MODIFIER);
        else instance.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, amount, operation));
    }
}
