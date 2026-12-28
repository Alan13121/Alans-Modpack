package dev.alan.cultivation.demon;

import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.Cultivation;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.Realm;
import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.alchemy.Brewing;
import dev.alan.cultivation.alchemy.ElementStore;
import dev.alan.cultivation.alchemy.Elements;
import dev.alan.cultivation.alchemy.PillArts;
import dev.alan.cultivation.alchemy.PillEffects;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.soul.SoulContent;
import dev.alan.cultivation.soul.SoulKind;
import dev.alan.cultivation.soul.SoulStore;
import dev.alan.cultivation.spell.Binding;
import dev.alan.cultivation.spell.Meditation;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.spell.SpellBook;
import dev.alan.cultivation.spell.SpellEntity;
import dev.alan.cultivation.spell.Spells;
import dev.alan.cultivation.sword.SwordArts;
import dev.alan.cultivation.sword.SwordFlight;
import dev.alan.cultivation.sword.SwordIntent;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The demonic path: it only grows by taking. Its own moves are strong; what it copies from other paths is a weaker likeness. */
public final class DemonArts implements Path.Arts {
    public static final DemonArts INSTANCE = new DemonArts();
    /** Slot 0 is the wheel, which lives on the client. */
    public static final int WHEEL = 0, CAST = 1, ESCAPE = 2, HAND = 3, DESCENT = 4;
    /** Bits after the slots: borrowed moves that are switched on. */
    public static final int FLIGHT_ON = 8, MYRIAD_ON = 9, WAVE_ON = 10;
    public static final int ESCAPE_REALM = 1, HAND_REALM = 2, INFANT = DemonState.INFANT, HEAVENLY = DemonState.HEAVENLY;
    /** Power of moves copied from other paths. */
    public static final float SHARE = 0.6f;
    /** Share of the damage dealt that comes back as health, by realm. */
    private static final float[] LEECH = {0.15f, 0.2f, 0.25f, 0.3f, 0.4f};
    public static final double DEVOUR_RANGE = 16;
    /** Half hearts of the own blood a rite takes; it never kills. */
    public static final float BLOOD = 10;
    private static final DustParticleOptions RED = new DustParticleOptions(0xB00A1A, 1.5f);
    /** Set while the altar deals its damage, which happens on the server thread only. */
    private static boolean sacrificing;
    private DemonArts() {}

    static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> leech(entity, source, taken));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            // The last blow is not reported as damage; it can have taken no more than there was.
            if (source.getEntity() instanceof ServerPlayer player) leech(entity, source, (float) Math.min(entity.getMaxHealth(), player.getAttributeValue(Attributes.ATTACK_DAMAGE)));
            devour(entity);
        });
    }

    public static void clear() {
        DemonForm.clear();
        Avatar.clear();
    }

    public static void tickWorld(MinecraftServer server) { Avatar.tick(server); }

    static void update(ServerPlayer player, UnaryOperator<DemonState> change) {
        var before = DemonContent.state(player);
        var after = change.apply(before);
        if (!after.equals(before)) player.setAttached(DemonContent.STATE, after);
    }

    /** Whether this is a demonic cultivator in the body that fell; the avatar is an ordinary cultivator. */
    public static boolean is(Player player) { return Cultivations.path(player) == CultivationMod.DEMON; }

    /** What a move of another path keeps of its power. */
    public static float share(ServerPlayer player) { return is(player) && !DemonForm.active(player) ? SHARE : 1; }

    public static float leeching(int realm) { return LEECH[Math.clamp(realm, 0, LEECH.length - 1)]; }

    // --- falling

    /** Leaves everything behind for a demon seed. What was reached before feeds it. */
    public static void fall(ServerPlayer player) {
        if (is(player) || Avatar.active(player) || Tribulations.active(player)) return;
        Cultivation before = Cultivations.of(player);
        SoulStore souls = SoulArts.store(player);
        int nourishment = (int) Math.min(Integer.MAX_VALUE, (long) DemonState.nourishment(before) + souls.pending());
        Cultivations.stopArts(player);
        // The hand remembers the sword, and the banner its souls; realms are gone for good.
        int intent = before.on(CultivationMod.SWORD.id()).mastery();
        var id = CultivationMod.DEMON.id();
        player.setAttached(CultivationMod.CULTIVATION, new Cultivation(Optional.of(id), Map.of(id, new PathProgress(0, 0, intent))));
        player.setAttached(CultivationMod.SPELL_BOOK, SpellBook.EMPTY);
        player.removeAttached(BodyArts.TEMPERING);
        player.setAttached(SoulContent.SOULS, new SoulStore(souls.souls(), 0, List.of(), Optional.empty(), souls.sight()));
        player.setAttached(DemonContent.STATE, new DemonState(false, nourishment, Optional.empty(), Optional.empty()));
        Cultivations.applyRealm(player);
        digest(player);
        player.sendSystemMessage(Component.translatable("cultivation.message.fallen", nourishment).withStyle(ChatFormatting.DARK_RED));
        var level = player.level();
        level.sendParticles(RED, player.getX(), player.getY() + 1, player.getZ(), 150, 0.8, 1.2, 0.8, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 0.5, player.getZ(), 60, 0.6, 0.8, 0.6, 0.04);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.6f, 1.2f);
        Guide.grant(player, "ch7/first_path");
        Guide.grant(player, "ch7/demon");
    }

    /** The seed takes in as much of the old cultivation as its realm can hold. The infant wants other food. */
    private static void digest(ServerPlayer player) {
        var progress = Cultivations.progress(player);
        int amount = Math.min(DemonContent.state(player).nourishment(), progress.realm(Realm.DEMON).need() - progress.cultivation());
        if (progress.realm() >= INFANT || amount <= 0) return;
        update(player, s -> s.digest(amount));
        Cultivations.practise(player, amount, 0);
    }

    /** The button on the altar's screen: whatever the altar has to offer this player. */
    public static void rite(ServerPlayer player, BlockPos pos) {
        if (!player.isAlive() || player.isSpectator() || player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64 || !player.level().getBlockState(pos).is(DemonContent.ALTAR)) return;
        if (Avatar.active(player)) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.avatar_pure"));
        } else if (Tribulations.active(player)) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.busy"));
        } else if (!is(player)) {
            fall(player);
            bleed(player, pos);
        } else if (Cultivations.progress(player).realm() >= INFANT && !Avatar.made(player)) {
            if (!Avatar.canShape(player) || !ElementStore.spend(player, Elements.each(Avatar.ELEMENTS))) {
                player.sendOverlayMessage(Component.translatable("cultivation.message.avatar_needs"));
                return;
            }
            Brewing.take(player, Items.TOTEM_OF_UNDYING, 1);
            Avatar.shape(player);
            bleed(player, pos);
        }
    }

    private static void bleed(ServerPlayer player, BlockPos pos) {
        player.setHealth(Math.max(1, player.getHealth() - BLOOD));
        trail(player.level(), player.position().add(0, 1, 0), Vec3.atCenterOf(pos));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1f, 0.8f);
    }

    // --- taking

    /** Something stands on an altar: with its master near, it does not come off again. */
    static void bleed(ServerLevel level, BlockPos pos, LivingEntity victim) {
        if (victim instanceof Player || !victim.isAlive() || victim.hasCustomName() || victim instanceof OwnableEntity pet && pet.getOwnerReference() != null || !SoulArts.hasSoul(victim)) return;
        ServerPlayer master = null;
        for (ServerPlayer player : level.players())
            if (is(player) && player.isAlive() && !player.isSpectator() && player.distanceToSqr(victim) <= DEVOUR_RANGE * DEVOUR_RANGE && (master == null || player.distanceToSqr(victim) < master.distanceToSqr(victim))) master = player;
        if (master == null) return;
        Binding.hold(victim, 12);
        if (victim.tickCount % 10 != 0) return;
        level.sendParticles(RED, victim.getX(), victim.getY(0.5), victim.getZ(), 14, 0.3, 0.4, 0.3, 0);
        level.playSound(null, pos, SoundEvents.SCULK_BLOCK_CHARGE, SoundSource.BLOCKS, 0.8f, 0.6f);
        sacrificing = true;
        try {
            victim.damageCooldownTime = 0;
            victim.hurtServer(level, level.damageSources().indirectMagic(master, master), Math.max(4, victim.getMaxHealth() / 10));
        } finally {
            sacrificing = false;
        }
    }

    private static void devour(LivingEntity dead) {
        if (!(dead.level() instanceof ServerLevel level) || !SoulArts.hasSoul(dead)) return;
        boolean boss = SoulKind.boss(dead), mighty = dead.getMaxHealth() >= SoulKind.MIGHTY;
        int soul = SoulStore.worth(dead.getMaxHealth(), !(dead instanceof Enemy), mighty, boss);
        Entity killer = dead.getKillCredit();
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (!is(player) || !player.isAlive() || player.isSpectator()) continue;
            int realm = Cultivations.progress(player).realm();
            boolean near = player.distanceToSqr(dead) <= DEVOUR_RANGE * DEVOUR_RANGE;
            int gain = DemonState.worth(realm, soul, boss || mighty, killer == player, near, sacrificing);
            if (killer == player && sacrificing) Guide.grant(player, "ch7/blood_sacrifice");
            if (gain <= 0) {
                if (killer == player && realm == INFANT) player.sendOverlayMessage(Component.translatable("cultivation.message.too_weak"));
                continue;
            }
            Cultivations.practise(player, gain, 0);
            player.sendOverlayMessage(Component.translatable(killer == player ? sacrificing ? "cultivation.message.sacrificed" : "cultivation.message.plundered" : "cultivation.message.devoured_soul",
                dead.getType().getDescription(), gain).withStyle(ChatFormatting.RED));
            trail(level, dead.getBoundingBox().getCenter(), player.position().add(0, 1.2, 0));
        }
    }

    private static void trail(ServerLevel level, Vec3 from, Vec3 to) {
        int steps = (int) Math.clamp(from.distanceTo(to) * 2, 4, 50);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps).add(0, Math.sin(i * Math.PI / steps) * 0.6, 0);
            level.sendParticles(RED, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
        }
    }

    /** Any pill feeds a demon, on top of what it does anyway. */
    public static void swallow(ServerPlayer player, int grade) {
        if (is(player)) Cultivations.practise(player, PillEffects.cultivation(grade), 0);
    }

    private static void leech(LivingEntity victim, DamageSource source, float damage) {
        if (sacrificing || !(source.getEntity() instanceof ServerPlayer player) || victim == player || !is(player) || !SoulArts.hasSoul(victim) || !player.isAlive()) return;
        player.heal(damage * leeching(Cultivations.progress(player).realm()) * (DemonForm.active(player) ? 2 : 1));
    }

    // --- moves

    @Override public int nextRealm(Player player, PathProgress progress, List<Realm> ladder) {
        if (progress.realm() == INFANT && DemonState.nascent(Avatar.cultivation(player), CultivationMod.DEMON) < DemonState.FOR_HEAVENLY) return -1;
        return Path.Arts.super.nextRealm(player, progress, ladder);
    }

    @Override public Component unqualified(Player player) {
        return Component.translatable("cultivation.message.avatar_first", DemonState.nascent(Avatar.cultivation(player), CultivationMod.DEMON), DemonState.FOR_HEAVENLY);
    }

    public static DemonMove selected(Player player) {
        var progress = Cultivations.progress(player);
        return DemonContent.state(player).move().filter(m -> m.learned(progress)).orElse(null);
    }

    public static void select(ServerPlayer player, DemonMove move) {
        if (is(player) && move.learned(Cultivations.progress(player))) update(player, s -> s.select(move));
    }

    @Override public boolean repeats(ServerPlayer player, int slot) {
        if (slot != CAST) return slot == ESCAPE || slot == HAND;
        DemonMove move = selected(player);
        return move != null && (move.spell != null || move == DemonMove.BURST || move == DemonMove.CHARGE);
    }

    @Override public void use(ServerPlayer player, int slot) {
        int realm = Cultivations.progress(player).realm();
        if (Meditation.active(player)) player.stopRiding();
        switch (slot) {
            case CAST -> cast(player);
            case ESCAPE -> { if (reached(player, realm, ESCAPE_REALM, "cultivation.art.blood_escape")) escape(player, realm); }
            case HAND -> { if (reached(player, realm, HAND_REALM, "cultivation.art.demon_hand")) hand(player, realm); }
            case DESCENT -> { if (reached(player, realm, HEAVENLY, "cultivation.art.descent")) descend(player); }
            default -> {}
        }
        sync(player);
    }

    private static boolean reached(ServerPlayer player, int realm, int needed, String art) {
        if (realm >= needed) return true;
        player.sendOverlayMessage(Component.translatable("cultivation.message.needs_realm", Component.translatable(art), Component.translatable(Realm.DEMON.get(needed).translationKey())));
        return false;
    }

    private static void cast(ServerPlayer player) {
        DemonMove move = selected(player);
        if (move == null) player.sendOverlayMessage(Component.translatable("cultivation.message.no_move", Component.keybind("key.cultivation.art_1")));
        else if (move.spell != null) SpellArts.cast(player, move.spell);
        else if (move.layer != null) SwordArts.INSTANCE.use(player, move.layer.slot);
        else if (move == DemonMove.FUSE) PillArts.fuse(player);
        else if (move == DemonMove.BURST) BodyArts.borrowBurst(player);
        else if (move == DemonMove.CHARGE) BodyArts.borrowCharge(player);
        else SoulArts.INSTANCE.use(player, SoulArts.WAVE);
    }

    /** A dash as blood mist: through creatures, which it cuts, and up to the first wall. */
    private static void escape(ServerPlayer player, int realm) {
        var cast = Spells.aim(player, Spells.power(realm), 1, Spells.RANGE);
        var level = player.level();
        Vec3 from = player.position(), eye = player.getEyePosition();
        double reach = 12 + 4 * realm;
        var wall = level.clip(new ClipContext(eye, eye.add(cast.look().scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) reach = Math.max(0, eye.distanceTo(wall.getLocation()) - 0.4);
        // Back from the far end until there is room to stand.
        for (double d = reach; d >= 1; d -= 0.5) {
            Vec3 to = from.add(cast.look().scale(d));
            for (double up : new double[] {0, 0.5, 1}) {
                Vec3 spot = to.add(0, up, 0);
                if (!level.noCollision(player, player.getBoundingBox().move(spot.subtract(from)))) continue;
                player.stopRiding();
                player.teleportTo(spot.x, spot.y, spot.z);
                SafeFall.grant(player);
                int steps = (int) Math.ceil(d * 3);
                for (int i = 0; i <= steps; i++) {
                    Vec3 at = from.lerp(spot, i / (double) steps);
                    level.sendParticles(RED, at.x, at.y + 1, at.z, 4, 0.25, 0.5, 0.25, 0);
                }
                Vec3 a = from.add(0, 1, 0), b = spot.add(0, 1, 0);
                for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(1.5), e -> Targets.isEnemy(player, e)))
                    if (victim.getBoundingBox().inflate(0.8).clip(a, b).isPresent()) cast.hurt(victim, 0.8f);
                cast.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 0.6f);
                cast.sound(SoundEvents.PLAYER_SPLASH, 0.6f, 0.6f);
                return;
            }
        }
        player.sendOverlayMessage(Component.translatable("cultivation.message.no_landing"));
    }

    private static final int REACH_TICKS = 6, PULL_TICKS = 6, HOLD_TICKS = 4;

    /** A huge hand shoots out, closes around what was aimed at and drags it back. */
    private static void hand(ServerPlayer player, int realm) {
        var cast = Spells.aim(player, Spells.power(realm), 1, Spells.RANGE);
        LivingEntity prey = cast.target();
        Vec3 start = player.getEyePosition().add(cast.look().scale(1.5));
        float size = prey == null ? 1.2f : (float) Math.clamp(Math.max(prey.getBbWidth(), prey.getBbHeight() * 0.6), 1.1, 4);
        var hand = SpellEntity.spawn(cast, SpellEntity.Kind.HAND, start, cast.look(), size, 0);
        cast.sound(SoundEvents.WARDEN_ATTACK_IMPACT, 1f, 0.6f);
        Spells.run(cast, null, age -> {
            if (hand.isRemoved()) return false;
            boolean caught = prey != null && prey.isAlive() && prey.level() == cast.level();
            Vec3 far = caught ? prey.getBoundingBox().getCenter() : cast.aim();
            if (age <= REACH_TICKS) {
                hand.setPos(start.lerp(far, age / (double) REACH_TICKS));
                blood(cast, player, hand);
                if (age < REACH_TICKS) return true;
                if (!caught) return false;
                seize(player, cast, prey);
                return true;
            }
            if (!caught) {
                hand.discard();
                return false;
            }
            if (age <= REACH_TICKS + PULL_TICKS && !(prey instanceof EnderDragon)) {
                // A little closer every tick; the last one sets it down in front of the player.
                Vec3 front = Spells.floor(cast, player.position().add(Spells.flat(cast).scale(1.6 + prey.getBbWidth() / 2)));
                Vec3 at = prey.position().lerp(front, 1.0 / (REACH_TICKS + PULL_TICKS - age + 1));
                if (cast.level().noCollision(prey, prey.getBoundingBox().move(at.subtract(prey.position()))) || age == REACH_TICKS + PULL_TICKS) prey.teleportTo(at.x, at.y, at.z);
                prey.setDeltaMovement(Vec3.ZERO);
                prey.resetFallDistance();
            }
            hand.setPos(prey.getBoundingBox().getCenter());
            blood(cast, player, hand);
            if (age < REACH_TICKS + PULL_TICKS + HOLD_TICKS) return true;
            hand.discard();
            return false;
        });
    }

    /** An arm of blood between the player and the hand. */
    private static void blood(Spells.Cast cast, ServerPlayer player, SpellEntity hand) {
        Vec3 from = player.position().add(0, 1.2, 0), to = hand.position();
        int steps = (int) Math.clamp(from.distanceTo(to) * 2, 2, 60);
        for (int i = 1; i < steps; i++) cast.particles(RED, from.lerp(to, i / (double) steps), 1, 0.08, 0.08, 0);
    }

    private static void seize(ServerPlayer player, Spells.Cast cast, LivingEntity prey) {
        Binding.hold(prey, PULL_TICKS + HOLD_TICKS + 20);
        for (MobEffectInstance effect : List.copyOf(prey.getActiveEffects())) {
            if (!effect.getEffect().value().isBeneficial()) continue;
            prey.removeEffect(effect.getEffect());
            player.addEffect(new MobEffectInstance(effect));
        }
        player.heal(cast.power());
        cast.hurt(prey, 1.5f);
        cast.particles(ParticleTypes.DAMAGE_INDICATOR, prey.getBoundingBox().getCenter(), 12, 0.4, 0.4, 0.1);
        cast.sound(SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.8f);
        Guide.grant(player, "ch7/demon_hand");
    }

    private static void descend(ServerPlayer player) {
        if (DemonForm.active(player)) DemonForm.end(player);
        else if (Pets.afoot(player)) {
            if (DemonForm.start(player)) Guide.grant(player, "ch7/descent");
        }
    }

    // --- running

    /** Sitting down only mends the body: a demon cannot take in energy of any sort. */
    @Override public void meditate(ServerPlayer player) {
        if (SwordFlight.active(player)) SwordFlight.end(player);
        Meditation.toggle(player);
        sync(player);
    }

    @Override public void tick(ServerPlayer player) {
        SwordArts.INSTANCE.tick(player);
        SoulArts.INSTANCE.tick(player);
        if (DemonForm.active(player) && ShapeshiftLink.transformed(player)) {
            DemonForm.end(player);
            sync(player);
        } else if (DemonForm.tick(player)) sync(player);
        if (!Meditation.active(player)) return;
        if (player.tickCount % 4 == 0) {
            double angle = player.tickCount * 0.2;
            for (int i = 0; i < 2; i++) player.level().sendParticles(RED, player.getX() + Math.cos(angle + i * Math.PI) * 0.9, player.getY() + 0.3 + player.tickCount % 24 / 20.0,
                player.getZ() + Math.sin(angle + i * Math.PI) * 0.9, 1, 0, 0, 0, 0);
        }
        if (player.tickCount % 20 != 0) return;
        player.heal(Math.max(2, player.getMaxHealth() * 0.08f));
        for (MobEffectInstance effect : List.copyOf(player.getActiveEffects()))
            if (effect.getEffect().value().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL) player.removeEffect(effect.getEffect());
        player.sendOverlayMessage(Component.translatable("cultivation.message.recovering"));
    }

    @Override public void stop(ServerPlayer player) {
        if (Meditation.active(player)) player.stopRiding();
        SwordArts.INSTANCE.stop(player);
        SoulArts.INSTANCE.stop(player);
        DemonForm.end(player);
        sync(player);
    }

    @Override public void brokeThrough(ServerPlayer player) {
        digest(player);
        follow(player);
        int realm = Cultivations.progress(player).realm();
        if (realm >= INFANT) {
            Guide.grant(player, "ch7/demon_infant");
            if (!Avatar.made(player)) player.sendSystemMessage(Component.translatable("cultivation.message.infant").withStyle(ChatFormatting.GRAY));
        }
        if (realm >= HEAVENLY) Guide.grant(player, "ch7/heavenly_demon");
        if (realm < HEAVENLY) DemonForm.end(player);
        sync(player);
    }

    /** The heavenly demon has no cultivation of its own: how far it is only depends on the avatar. */
    public static void follow(ServerPlayer player) {
        if (!is(player) || Cultivations.progress(player).realm() < HEAVENLY) return;
        int value = DemonState.heavenly(Avatar.cultivation(player), CultivationMod.DEMON);
        Cultivations.update(player, p -> new PathProgress(p.realm(), value, p.mastery()));
    }

    /** Also called by the borrowed arts when they start or end. */
    public static void sync(ServerPlayer player) {
        int bits = (DemonForm.active(player) ? 1 << DESCENT : 0) | (SwordFlight.active(player) ? 1 << FLIGHT_ON : 0)
            | (SwordArts.running(player, SwordIntent.MYRIAD_SWORDS) ? 1 << MYRIAD_ON : 0) | (SoulArts.waving(player) ? 1 << WAVE_ON : 0);
        player.setAttached(CultivationMod.ACTIVE_ARTS, bits);
    }
}
