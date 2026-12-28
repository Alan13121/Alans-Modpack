package dev.alan.cultivation.body;

import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.Realm;
import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.mixin.LivingEntityAccessor;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.spell.Spells;
import dev.alan.cultivation.sword.SwordArts;
import dev.alan.cultivation.sword.SwordIntent;
import dev.alan.cultivation.treasure.Stun;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The body path: bare hands, and a skin that learns from everything that hurts it. */
public final class BodyArts implements Path.Arts {
    public static final BodyArts INSTANCE = new BodyArts();
    public static final int CHARGE = 0, GOLDEN = 1, QUAKE = 2, VOID_FIST = 3, RESTRAINT = 4;
    /** Bit after the slots: the horse stance. */
    public static final int STANCE_ON = 8;
    public static final int STEP_REALM = 1, CHARGE_REALM = 1, GOLDEN_REALM = 2, REGROWTH_REALM = 3, QUAKE_REALM = 3, VOID_REALM = 4;
    /** Share of the full punch each move deals. */
    static final float BURST_DAMAGE = 0.6f, CHARGE_DAMAGE = 1.2f, QUAKE_DAMAGE = 2, VOID_DAMAGE = 5;
    static final double BURST_REACH = 5, CHARGE_REACH = 10, CHARGE_SPEED = 2, QUAKE_RADIUS = 8, VOID_REACH = 32, VOID_WIDTH = 3;
    private static final float GOLDEN_SKIN = 0.5f, REGROWTH = 0.04f, STANCE_HEAL = 0.08f;
    /** One bolt of ordinary lightning flashes, and strikes, several times within this many ticks. */
    private static final int BOLT_TICKS = 40;
    private static final DustParticleOptions GOLD = new DustParticleOptions(0xFFC83C, 1.2f);
    private static final AttributeModifier STEADY = new AttributeModifier(CultivationMod.id("golden_body"), 1, AttributeModifier.Operation.ADD_VALUE);

    /** What the body has been through. Survives death; only the owner needs it. */
    public static final AttachmentType<Tempering> TEMPERING = AttachmentRegistry.create(CultivationMod.id("tempering"), b -> b
        .persistent(Tempering.CODEC).copyOnDeath().syncWith(Tempering.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));
    /** Set while the golden body is on; everyone sees it shine. */
    public static final AttachmentType<Boolean> SHINING = AttachmentRegistry.create(CultivationMod.id("golden_body"), b -> b.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

    /** Harm by the element it tempers, in the order they are asked. */
    private static final Map<Element, TagKey<DamageType>> HARM = new java.util.EnumMap<>(Element.class);
    private static final TagKey<DamageType> MAGIC = harm("magic");
    static { for (Element element : Element.values()) HARM.put(element, harm(element.name().toLowerCase(Locale.ROOT))); }

    /** What a player is doing right now. Never saved. */
    private static final class State {
        boolean stance;
        long punched = Long.MIN_VALUE / 2, busy = Long.MIN_VALUE / 2, bolt = Long.MIN_VALUE / 2;
        /** The last harm that did nothing any more. It has a cooldown of its own, so it never protects from what does hurt. */
        long unhurt = Long.MIN_VALUE / 2;
        float unhurtBy;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Set while a move deals its damage; the hand may hold something else by then. */
    private static boolean artHit;
    private BodyArts() {}

    private static TagKey<DamageType> harm(String name) { return TagKey.create(Registries.DAMAGE_TYPE, CultivationMod.id("tempering/" + name)); }

    private static State state(ServerPlayer player) { return STATES.computeIfAbsent(player.getUUID(), id -> new State()); }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> practise(entity, source));
        ServerLivingEntityEvents.AFTER_DEATH.register(BodyArts::practise);
    }

    public static void clear() { STATES.clear(); }
    public static void forget(ServerPlayer player) { STATES.remove(player.getUUID()); }

    public static boolean is(Player player) { return Cultivations.path(player) == CultivationMod.BODY; }

    public static Tempering tempering(Player player) { return player.getAttachedOrElse(TEMPERING, Tempering.NONE); }

    public static void update(ServerPlayer player, UnaryOperator<Tempering> change) {
        var before = tempering(player);
        var after = change.apply(before);
        if (!after.equals(before)) player.setAttached(TEMPERING, after);
    }

    private static boolean emptyHanded(Player player) { return player.getMainHandItem().isEmpty(); }

    // --- fists

    /** The damage of a plain punch, before the attack charge. Restraint leaves out what cultivation adds. */
    public static double punch(ServerPlayer player, double damage) {
        if (!is(player) || !emptyHanded(player) || ShapeshiftLink.transformed(player)) return damage;
        return strength(player, tempering(player).restrained() ? -Cultivations.attackBonus(player) : Fists.iron(Cultivations.progress(player).realm()));
    }

    private static double strength(ServerPlayer player, double extra) {
        var attribute = player.getAttribute(Attributes.ATTACK_DAMAGE);
        return Fists.with(attribute.getBaseValue(), attribute.getModifiers(), extra);
    }

    /** What a move at 100% deals. Demonic cultivators borrow two of them. */
    private static float power(ServerPlayer player) { return (float) strength(player, Fists.iron(Cultivations.progress(player).realm())) * DemonArts.share(player); }

    /** Hitting things with bare hands is practice, restrained or not. */
    private static void practise(LivingEntity victim, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer player) || victim == player || victim instanceof ArmorStand || !is(player)) return;
        if (!artHit && (source.getDirectEntity() != player || !source.is(DamageTypes.PLAYER_ATTACK) || !emptyHanded(player))) return;
        Cultivations.practise(player, SwordIntent.gain(victim.getMaxHealth(), 1), 0);
        Guide.grant(player, "ch7/iron_fist");
    }

    /** Called for every main-hand swing the client reports, before the attack charge is reset. */
    public static void onSwing(ServerPlayer player) {
        if (!emptyHanded(player) || player.isSpectator()) return;
        state(player).punched = player.level().getGameTime();
        int hit = SwordArts.fullSwing(player);
        if (hit == SwordArts.WEAK || !is(player) || tempering(player).restrained() || ShapeshiftLink.transformed(player)) return;
        burst(player, hit);
    }

    /** Whether a bare fist was swung in the last few ticks and is still bare; any path can break lightning this way. */
    public static boolean punchedWithin(ServerPlayer player, int ticks) {
        State state = STATES.get(player.getUUID());
        return state != null && emptyHanded(player) && player.level().getGameTime() - state.punched <= ticks;
    }

    private static boolean hit(ServerPlayer player, LivingEntity victim, float damage, Vec3 push) {
        // A plain punch may have landed in this very tick; the hurt cooldown must not swallow the move.
        victim.damageCooldownTime = 0;
        artHit = true;
        try {
            if (!victim.hurtServer(player.level(), player.level().damageSources().playerAttack(player), damage)) return false;
        } finally {
            artHit = false;
        }
        double hold = 1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        if (hold > 0) {
            victim.setDeltaMovement(push.scale(hold));
            victim.syncVelocity = true;
        }
        return true;
    }

    /** Whoever a blow along a line reaches, up to a distance on either side. */
    private static List<LivingEntity> along(Spells.Cast cast, Vec3 from, Vec3 to, double side) {
        return cast.level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(side + 1), e -> {
            var box = e.getBoundingBox().inflate(side);
            return cast.harms(e) && (box.contains(from) || box.clip(from, to).isPresent());
        });
    }

    private static Vec3 wall(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
    }

    // --- moves

    /** The wind of a full punch. @param struck the creature the fist itself hit, or -1 */
    private static void burst(ServerPlayer player, int struck) {
        var cast = Spells.aim(player, power(player), 1, BURST_REACH);
        Vec3 from = player.getEyePosition().add(0, -0.3, 0), to = wall(player, from, from.add(cast.look().scale(BURST_REACH)));
        for (LivingEntity victim : along(cast, from, to, 1))
            if (victim.getId() != struck) hit(player, victim, cast.power() * BURST_DAMAGE * Pets.fangs(player), cast.look().multiply(0.7, 0, 0.7).add(0, 0.25, 0));
        double length = from.distanceTo(to);
        for (double d = 1; d <= length; d += 0.7) cast.particles(ParticleTypes.CLOUD, from.add(cast.look().scale(d)), 2, 0.1 + d * 0.05, 0.1 + d * 0.05, 0.02);
        cast.sound(SoundEvents.PLAYER_ATTACK_STRONG, 0.8f, 0.7f);
    }

    /** For demonic cultivators, who have to do on purpose what a real fist does by itself. */
    public static void borrowBurst(ServerPlayer player) {
        if (needsHand(player)) return;
        swing(player);
        burst(player, -1);
    }

    public static void borrowCharge(ServerPlayer player) { if (!needsHand(player)) charge(player); }

    private static boolean needsHand(ServerPlayer player) {
        if (emptyHanded(player)) return false;
        player.sendOverlayMessage(Component.translatable("cultivation.message.need_fist"));
        return true;
    }

    private static void swing(ServerPlayer player) { player.swing(InteractionHand.MAIN_HAND, player.getMainHandItem().getAttackAnimation(), true); }

    /** Whether the last move is still going on; otherwise the next one starts now. */
    private static boolean busy(ServerPlayer player) {
        State state = state(player);
        long now = player.level().getGameTime();
        if (now <= state.busy) return true;
        state.busy = now + 1;
        return false;
    }

    /** Every step of a move says that it still goes on, so nothing can stay blocked. */
    private static void occupy(ServerPlayer player) { state(player).busy = player.level().getGameTime() + 1; }

    /** Shoulder first through everything, 10 blocks or up to a wall. */
    private static void charge(ServerPlayer player) {
        if (player.isPassenger() || busy(player)) return;
        var cast = Spells.aim(player, power(player), 1, CHARGE_REACH);
        Vec3 way = Spells.flat(cast), start = player.position();
        Set<Integer> struck = new HashSet<>();
        Vec3[] last = {start};
        // The client moves, and the server hears of it later: what counts is how far it was told to go, not where it seems to be.
        double[] told = {0};
        int[] stuck = {0}, stopped = {-1};
        cast.sound(SoundEvents.RAVAGER_ATTACK, 0.9f, 0.8f);
        Spells.run(cast, null, age -> {
            if (!player.isAlive()) return false;
            occupy(player);
            Vec3 at = player.position(), body = new Vec3(0, player.getBbHeight() / 2, 0);
            for (LivingEntity victim : along(cast, last[0].add(body), at.add(body).add(way.scale(1.5)), 0.9))
                if (struck.add(victim.getId())) {
                    hit(player, victim, cast.power() * CHARGE_DAMAGE, way.scale(1.4).add(0, 0.5, 0));
                    cast.particles(ParticleTypes.CRIT, victim.getBoundingBox().getCenter(), 12, 0.3, 0.3, 0.3);
                    cast.sound(SoundEvents.IRON_GOLEM_ATTACK, 1f, 0.8f);
                }
            cast.particles(ParticleTypes.CLOUD, at.add(0, 0.2, 0), 4, 0.3, 0.1, 0.02);
            stuck[0] = player.horizontalCollision && at.subtract(last[0]).dot(way) < 0.1 ? stuck[0] + 1 : 0;
            last[0] = at;
            SafeFall.grant(player);
            // Told to stop, but the last steps are still on their way here, and whoever they ran into has to feel it.
            if (stopped[0] >= 0) return at.subtract(start).dot(way) < told[0] - 0.5 && age - stopped[0] < 6;
            double step = stuck[0] > 3 || age > 20 ? 0 : Math.min(CHARGE_SPEED, CHARGE_REACH - told[0]);
            if (step <= 0) stopped[0] = age;
            // Up a single step like a jump would; a real wall ends it.
            else if (stuck[0] == 0) told[0] += step;
            player.setDeltaMovement(way.scale(step).add(0, stuck[0] > 0 ? 0.45 : Math.min(0, player.getDeltaMovement().y), 0));
            player.syncVelocity = true;
            return true;
        });
    }

    private static final int RISE_TICKS = 9;

    /** Up, and down on everybody's feet. */
    private static void quake(ServerPlayer player) {
        if (player.isPassenger() || busy(player)) return;
        var cast = Spells.aim(player, power(player), 1, Spells.RANGE);
        SpellArts.launch(player, 0.9);
        cast.sound(SoundEvents.MACE_SMASH_AIR, 1f, 0.7f);
        Spells.run(cast, null, age -> {
            if (!player.isAlive() || age > 100) return false;
            occupy(player);
            if (age < RISE_TICKS) return true;
            if (!player.onGround() && !player.isInWater() && !player.isInLava()) {
                player.setDeltaMovement(player.getDeltaMovement().x, -1.8, player.getDeltaMovement().z);
                player.syncVelocity = true;
                SafeFall.grant(player);
                return true;
            }
            Vec3 centre = player.position();
            for (LivingEntity victim : cast.around(centre, QUAKE_RADIUS)) {
                Vec3 away = victim.position().subtract(centre).multiply(1, 0, 1).normalize();
                if (hit(player, victim, cast.power() * QUAKE_DAMAGE, away.scale(0.6).add(0, 0.7, 0)) && victim instanceof Mob mob) Stun.hold(mob, 20);
            }
            for (int ring = 2; ring <= QUAKE_RADIUS; ring += 2) for (int i = 0; i < ring * 6; i++) {
                double angle = Math.PI * 2 * i / (ring * 6);
                cast.particles(ParticleTypes.CLOUD, centre.add(Math.cos(angle) * ring, 0.2, Math.sin(angle) * ring), 1, 0.1, 0.1, 0.03);
            }
            cast.particles(ParticleTypes.EXPLOSION, centre.add(0, 0.3, 0), 4, 1.5, 0.1, 0);
            cast.sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5f, 0.7f);
            return false;
        });
    }

    private static final int WIND_UP = 6;
    private static final double VOID_SPEED = 4;

    /** One punch, felt 32 blocks away by everyone in between. */
    private static void voidFist(ServerPlayer player) {
        if (busy(player)) return;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.8f, 2f);
        Vec3[] line = new Vec3[2];
        Spells.Cast[] blow = new Spells.Cast[1];
        Set<Integer> struck = new HashSet<>();
        Spells.run(Spells.aim(player, 0, 1, VOID_REACH), null, age -> {
            if (!player.isAlive()) return false;
            occupy(player);
            if (age < WIND_UP) {
                Vec3 fist = player.getEyePosition().add(player.getLookAngle().scale(0.8)).add(0, -0.4, 0);
                player.level().sendParticles(GOLD, fist.x, fist.y, fist.z, 10, 0.35, 0.35, 0.35, 0);
                return true;
            }
            if (age == WIND_UP) {
                // Aimed at the end of the wind-up, where the player looks by then.
                blow[0] = Spells.aim(player, power(player), 1, VOID_REACH);
                line[0] = player.getEyePosition().add(0, -0.3, 0);
                line[1] = wall(player, line[0], line[0].add(blow[0].look().scale(VOID_REACH)));
                swing(player);
                blow[0].sound(SoundEvents.WARDEN_SONIC_BOOM, 1.5f, 1.1f);
                blow[0].sound(SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.4f);
            }
            var cast = blow[0];
            double length = line[0].distanceTo(line[1]), begin = (age - WIND_UP) * VOID_SPEED, end = Math.min(length, begin + VOID_SPEED);
            Vec3 from = line[0].add(cast.look().scale(Math.min(length, begin))), to = line[0].add(cast.look().scale(end));
            for (LivingEntity victim : along(cast, from, to, VOID_WIDTH / 2))
                if (struck.add(victim.getId())) hit(player, victim, cast.power() * VOID_DAMAGE, cast.look().multiply(1.6, 0, 1.6).add(0, 0.4, 0));
            for (double d = begin; d < end; d += 2) {
                Vec3 at = line[0].add(cast.look().scale(d));
                // Any closer it would only blind the one who punches.
                if (d < 3) continue;
                cast.particles(ParticleTypes.SONIC_BOOM, at, 1, 0, 0, 0);
                cast.particles(GOLD, at, 14, VOID_WIDTH / 4, VOID_WIDTH / 4, 0);
            }
            return end < length;
        });
    }

    @Override public boolean repeats(ServerPlayer player, int slot) { return slot == CHARGE || slot == QUAKE || slot == VOID_FIST; }

    @Override public void use(ServerPlayer player, int slot) {
        int realm = Cultivations.progress(player).realm();
        switch (slot) {
            case CHARGE -> { if (reached(player, realm, CHARGE_REALM, "cultivation.art.iron_charge") && !needsHand(player)) charge(player); }
            case GOLDEN -> { if (reached(player, realm, GOLDEN_REALM, "cultivation.art.golden_body")) shine(player, !shining(player)); }
            case QUAKE -> { if (reached(player, realm, QUAKE_REALM, "cultivation.art.quake") && !needsHand(player)) quake(player); }
            case VOID_FIST -> { if (reached(player, realm, VOID_REALM, "cultivation.art.void_fist") && !needsHand(player)) voidFist(player); }
            case RESTRAINT -> {
                update(player, t -> t.restrain(!t.restrained()));
                player.sendOverlayMessage(Component.translatable(tempering(player).restrained() ? "cultivation.message.restrained" : "cultivation.message.unrestrained"));
            }
            default -> {}
        }
    }

    private static boolean reached(ServerPlayer player, int realm, int needed, String art) {
        if (realm >= needed) return true;
        player.sendOverlayMessage(Component.translatable("cultivation.message.needs_realm", Component.translatable(art), Component.translatable(Realm.COMMON.get(needed).translationKey())));
        return false;
    }

    public static boolean shining(Player player) { return player.hasAttached(SHINING); }

    private static void shine(ServerPlayer player, boolean on) {
        if (on == shining(player)) return;
        for (var attribute : List.of(Attributes.KNOCKBACK_RESISTANCE, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE)) {
            if (on) player.getAttribute(attribute).addOrUpdateTransientModifier(STEADY);
            else player.getAttribute(attribute).removeModifier(STEADY.id());
        }
        if (on) {
            player.setAttached(SHINING, true);
            player.level().sendParticles(GOLD, player.getX(), player.getY() + 1, player.getZ(), 60, 0.4, 0.7, 0.4, 0);
            Guide.grant(player, "ch7/golden_body");
        } else player.removeAttached(SHINING);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), on ? SoundEvents.IRON_GOLEM_REPAIR : SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1f, on ? 0.7f : 1.5f);
        sync(player);
    }

    /** Both sides ask: who may push off thin air, as often as they like. */
    public static boolean steps(Player player) { return is(player) && Cultivations.progress(player).realm() >= STEP_REALM; }

    // --- horse stance

    /** Both sides ask: rooted to the ground. In a liquid one can still swim, which is the way out of lava. */
    public static boolean stands(Player player) { return (player.getAttachedOrElse(CultivationMod.ACTIVE_ARTS, 0) >> STANCE_ON & 1) != 0 && is(player); }

    private static boolean standing(ServerPlayer player) {
        State state = STATES.get(player.getUUID());
        return state != null && state.stance && is(player);
    }

    @Override public void meditate(ServerPlayer player) {
        State state = state(player);
        if (!state.stance && !Pets.alight(player) && (player.isPassenger() || !player.onGround() && !player.isInWater() && !player.isInLava())) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.stance_ground"));
            return;
        }
        stance(player, !state.stance);
    }

    private static void stance(ServerPlayer player, boolean on) {
        state(player).stance = on;
        sync(player);
        player.sendOverlayMessage(Component.translatable(on ? "cultivation.message.stance" : "cultivation.message.stance_over"));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), on ? SoundEvents.MACE_SMASH_AIR : SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 0.6f, 0.6f);
    }

    /**
     * What a hit may leave of someone's health. In the horse stance no surroundings kill: not lava, not a fall, not even one's own explosives.
     * Creatures do, and so does heaven.
     */
    public static float floor(Player hurt, DamageSource source, float health) {
        if (!(hurt instanceof ServerPlayer player) || health >= 1 || !standing(player) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || Tribulations.striking()
            || source.getEntity() instanceof LivingEntity attacker && attacker != player) return health;
        return Math.min(1, player.getHealth());
    }

    // --- being hurt

    /** Deals a hit whose strength was changed on the way. */
    public interface Blow { boolean land(float amount); }

    private static @Nullable Element element(DamageSource source) {
        // Fireballs are fire before they are projectiles, and thorns are plants before they are blows.
        for (Element element : List.of(Element.FIRE, Element.WATER, Element.EARTH, Element.WOOD, Element.METAL)) if (source.is(HARM.get(element))) return element;
        return null;
    }

    /** Poison has no damage type of its own; it always bites for one. */
    private static boolean poison(ServerPlayer player, DamageSource source, float amount) { return amount <= 1 && source.is(DamageTypes.MAGIC) && player.hasEffect(MobEffects.POISON); }

    /** Takes a hit: the skin turns part of it away, and what really arrived teaches. */
    public static boolean endure(ServerPlayer player, ServerLevel level, DamageSource source, float raw, Blow blow) {
        if (!is(player) || raw <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return blow.land(raw);
        float skin = shining(player) ? GOLDEN_SKIN : 1;
        if (source.is(DamageTypeTags.IS_LIGHTNING)) {
            boolean struck = blow.land(raw * skin);
            if (struck) thunder(player);
            return struck;
        }
        Element element = element(source);
        float left = 1;
        if (element != null) left -= tempering(player).resistance(element, element == Element.EARTH ? source.is(DamageTypeTags.IS_EXPLOSION) : source.is(MAGIC) && !poison(player, source, raw));
        if (left <= 0) {
            unhurt(player, source, element, raw);
            return false;
        }
        var victim = (LivingEntityAccessor) player;
        float last = player.damageCooldownTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN) ? victim.cultivation$lastHurt() : 0;
        if (!blow.land(raw * left * skin)) return false;
        learn(player, source, element, Tempering.counted(raw, victim.cultivation$lastHurt(), last));
        return true;
    }

    /** Mastered harm passes over the body, but goes on teaching as often as it would have hurt. */
    private static void unhurt(ServerPlayer player, DamageSource source, Element element, float raw) {
        // Protected by a potion or a trinket there would have been nothing to master.
        if (source.is(DamageTypeTags.IS_FIRE) && player.hasEffect(MobEffects.FIRE_RESISTANCE) || !ServerLivingEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(player, source, raw)) return;
        State state = state(player);
        long now = player.level().getGameTime();
        float last = now - state.unhurt < 10 ? state.unhurtBy : 0;
        if (raw <= last) return;
        if (last == 0) state.unhurt = now;
        state.unhurtBy = raw;
        learn(player, source, element, raw - last);
    }

    private static void learn(ServerPlayer player, DamageSource source, @Nullable Element element, float damage) {
        if (damage <= 0 || source.is(DamageTypes.STARVE)) return;
        Cultivations.practise(player, Tempering.cultivation(Cultivations.progress(player).realm(), damage), 0);
        if (standing(player)) Guide.grant(player, "ch7/horse_stance");
        if (element == null) return;
        boolean before = tempering(player).full(element);
        update(player, t -> t.temper(element, Tempering.lesson(element, damage) * (Avatar.active(player) ? Avatar.SPEED : 1)));
        if (before || !tempering(player).full(element)) return;
        player.sendSystemMessage(Component.translatable("cultivation.message.tempered", Component.translatable("cultivation.tempering." + element.getSerializedName())).withStyle(ChatFormatting.GOLD));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7f, 1.3f);
        Guide.grant(player, "ch7/full_tempering");
    }

    private static void thunder(ServerPlayer player) {
        State state = state(player);
        long now = player.level().getGameTime();
        if (!Tribulations.striking()) {
            if (now - state.bolt < BOLT_TICKS) return;
            state.bolt = now;
        }
        if (tempering(player).thunder() >= Tempering.MAX_THUNDER) return;
        update(player, t -> t.withThunder(t.thunder() + 1));
        Cultivations.applyRealm(player);
        player.sendOverlayMessage(Component.translatable("cultivation.message.thunder", tempering(player).thunder(), Tempering.MAX_THUNDER).withStyle(ChatFormatting.AQUA));
        Guide.grant(player, "ch7/thunder_tempering");
    }

    // --- running

    @Override public void tick(ServerPlayer player) {
        if (!player.isAlive()) return;
        if (shining(player)) {
            if (ShapeshiftLink.transformed(player)) shine(player, false);
            else if (player.tickCount % 5 == 0) player.level().sendParticles(GOLD, player.getX(), player.getY() + 1, player.getZ(), 1, 0.4, 0.6, 0.4, 0);
        }
        boolean standing = standing(player);
        if (standing && (player.isShiftKeyDown() || player.isPassenger() || player.isSpectator())) stance(player, standing = false);
        if (player.tickCount % 20 != 0) return;
        if (standing) player.heal(player.getMaxHealth() * STANCE_HEAL);
        if (Cultivations.progress(player).realm() >= REGROWTH_REALM) player.heal(player.getMaxHealth() * REGROWTH);
    }

    @Override public void stop(ServerPlayer player) {
        state(player).stance = false;
        shine(player, false);
        sync(player);
    }

    @Override public void brokeThrough(ServerPlayer player) { if (Cultivations.progress(player).realm() < GOLDEN_REALM) shine(player, false); }

    private static void sync(ServerPlayer player) {
        player.setAttached(CultivationMod.ACTIVE_ARTS, (shining(player) ? 1 << GOLDEN : 0) | (state(player).stance ? 1 << STANCE_ON : 0));
    }
}
