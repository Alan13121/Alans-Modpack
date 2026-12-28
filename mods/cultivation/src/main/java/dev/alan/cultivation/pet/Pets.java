package dev.alan.cultivation.pet;

import dev.alan.cultivation.garden.PlantArts;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.alchemy.Brewing;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.secret.ThunderPool;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.SoulWalk;
import dev.alan.cultivation.talisman.Support;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Looks after everybody's spirit pets: taming, calling, bringing along, resting. Server only, except for {@link #roster}. */
public final class Pets {
    /** Share of its health a beast may have left to be tamed, and from how far. */
    public static final float WEAK = 0.3f;
    public static final double REACH = 12;
    /** From this far away it is brought to its owner. */
    static final double LEASH = 24;
    /** Ticks without getting any closer after which it counts as stuck. */
    private static final int STUCK = 80;
    /** Whoever is this far from where they got off in the very same tick has been carried off, and not got off. */
    private static final double CARRIED = 0.9;

    /** The pet that somebody has out. It may have no body for a while: under thunder, or until there is ground to put it on. */
    private static final class Out {
        final UUID pet;
        @Nullable SpiritPet body;
        double nearest = Double.MAX_VALUE;
        int stuck;
        /** Where its rider got off without meaning to, this very tick. */
        @Nullable ServerLevel seatLevel;
        Vec3 seat = Vec3.ZERO;

        Out(UUID pet) { this.pet = pet; }
    }

    /** What a wolf adds to the blows of its owner, and what a turtle takes off them. */
    private static final float FANGS = 1.15f, SHARE = 0.3f;
    private static final AttributeModifier STANDS = new AttributeModifier(CultivationMod.id("bear_guard"), 1, AttributeModifier.Operation.ADD_VALUE);

    private static final Map<UUID, Out> OUT = new HashMap<>();
    /** Pets that fell beside a soul lotus and are about to come back. */
    private static final Map<UUID, UUID> RISING = new HashMap<>();
    /** Set while someone is taken off a pet on purpose. */
    private static boolean leaving;

    private Pets() {}

    static void clear() {
        OUT.clear();
        RISING.clear();
        PetFeeding.clear();
    }

    // --- the books

    public static PetRoster roster(Player player) { return player.getAttachedOrElse(PetContent.ROSTER, PetRoster.EMPTY); }
    /** The one that is out, on both sides. */
    public static @Nullable UUID out(Player player) { return player.getAttached(PetContent.OUT); }
    /** The one that is out as it walks around, or null. */
    public static @Nullable SpiritPet body(ServerPlayer player) {
        Out out = OUT.get(player.getUUID());
        return out == null || out.body == null || out.body.isRemoved() ? null : out.body;
    }

    private static void change(ServerPlayer player, UnaryOperator<PetRoster> change) {
        PetRoster before = roster(player), after = change.apply(before);
        if (after != before) player.setAttached(PetContent.ROSTER, after);
    }

    /** A new pet. It rests until it is called. */
    public static Pet add(ServerPlayer player, BeastKind kind, int level, float health) {
        var made = Pet.of(UUID.randomUUID(), kind, level, health);
        change(player, r -> r.add(made));
        return made;
    }

    // --- taming

    /** Why this beast cannot be tamed by anyone, however weak it is; null when it can. */
    private static @Nullable String untameable(Beast beast) { return beast.isKing() ? "cultivation.pet.king" : beast.conjured() ? "cultivation.pet.trial" : null; }

    static boolean tame(ServerPlayer player, Beast beast) {
        if (!beast.isAlive() || player.distanceToSqr(beast) > (REACH + beast.getBbWidth()) * (REACH + beast.getBbWidth())) return false;
        String why = untameable(beast);
        if (why != null) {
            player.sendOverlayMessage(Component.translatable(why));
            return false;
        }
        if (beast.getHealth() > beast.getMaxHealth() * WEAK) {
            player.sendOverlayMessage(Component.translatable("cultivation.pet.too_strong", beast.getDisplayName(), Math.round(WEAK * 100), (int) Math.ceil(100 * beast.getHealth() / beast.getMaxHealth())));
            return false;
        }
        var level = player.level();
        Vec3 from = beast.getBoundingBox().getCenter(), way = player.getEyePosition().add(0, -0.4, 0).subtract(from);
        for (int i = 0; i < 24; i++) level.sendParticles(new DustParticleOptions(beast.kind().element.color, 1.4f), from.x + way.x * i / 24, from.y + way.y * i / 24, from.z + way.z * i / 24, 2, 0.1, 0.1, 0.1, 0);
        level.sendParticles(ParticleTypes.HEART, from.x, from.y + beast.getBbHeight() / 2, from.z, 8, 0.5, 0.3, 0.5, 0);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.4f);
        Component name = beast.getDisplayName();
        beast.discard();
        add(player, beast.kind(), PetLevel.first(beast.grade()), beast.getHealth());
        player.sendSystemMessage(Component.translatable("cultivation.pet.tamed", name, Component.keybind("key.cultivation.pet")).withStyle(ChatFormatting.GOLD));
        Guide.grant(player, "ch7/first_pet");
        change(player, r -> r.remember(beast.kind()));
        if (kindsTamed(player) == BeastKind.values().length) Guide.grant(player, "ch7/five_pets");
        return true;
    }

    /** How many of the five kinds someone has ever tamed. */
    public static int kindsTamed(Player player) { return roster(player).tamed().size(); }

    /** Whether a beast must survive this hit: whoever is behind it carries the ring. Everything else still kills. */
    public static boolean spares(Beast beast, DamageSource source) {
        if (untameable(beast) != null) return false;
        ServerPlayer player = Targets.behind(source);
        // Fire goes on burning for whoever lit it.
        if (player == null && source.is(net.minecraft.world.damagesource.DamageTypes.ON_FIRE) && beast.getLastHurtByPlayer() instanceof ServerPlayer last) player = last;
        return player != null && (player.getMainHandItem().is(PetContent.RING) || player.getOffhandItem().is(PetContent.RING));
    }

    // --- orders

    public static void order(ServerPlayer player, PetOrder order, UUID id, String text) {
        if (!player.isAlive() || player.isSpectator()) return;
        var roster = roster(player);
        Pet pet = (order == PetOrder.CALL ? roster.favourite() : roster.get(id)).orElse(null);
        if (pet == null) return;
        switch (order) {
            case CALL, FIELD -> {
                change(player, r -> r.choose(pet.id()));
                if (pet.id().equals(out(player))) stow(player);
                else call(player, pet);
            }
            case CHOOSE -> change(player, r -> r.choose(pet.id()));
            case RENAME -> edit(player, pet, p -> p.rename(text));
            case MOOD -> edit(player, pet, p -> p.withEager(!p.eager()));
            case COMPACT -> edit(player, pet, p -> p.withCompact(!p.compact()));
            case RELEASE -> release(player, pet);
            case TAKE_OFF, LAND -> {
                if (player.getVehicle() instanceof SpiritPet body && keeps(player, body)) body.fly(order == PetOrder.TAKE_OFF);
            }
            case FEED -> PetFeeding.feed(player, pet, text);
            case BORROW -> {
                if (pet.king()) edit(player, pet, Pet::borrowNext);
            }
        }
    }

    private static void edit(ServerPlayer player, Pet pet, UnaryOperator<Pet> change) {
        change(player, r -> r.update(pet.id(), change));
        Out out = OUT.get(player.getUUID());
        if (out != null && out.body != null && out.pet.equals(pet.id())) roster(player).get(pet.id()).ifPresent(p -> out.body.apply(player, p));
    }

    private static void release(ServerPlayer player, Pet pet) {
        if (pet.id().equals(out(player))) stow(player);
        change(player, r -> r.remove(pet.id()));
        Brewing.give(player, InnerCoreItem.stack(pet.kind().element, pet.grade(), 1));
        player.sendOverlayMessage(Component.translatable("cultivation.pet.released", pet.title()));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 0.8f);
    }

    // --- growing up

    /** The body of this very pet, if it is out. */
    private static @Nullable SpiritPet shown(ServerPlayer player, UUID id) {
        SpiritPet body = body(player);
        return body != null && id.equals(body.pet()) ? body : null;
    }

    static void munch(ServerPlayer player, Pet pet) {
        SpiritPet body = shown(player, pet.id());
        var at = body == null ? player : body;
        player.level().playSound(null, at.getX(), at.getY(), at.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.8f, 1);
        if (body != null) player.level().sendParticles(new DustParticleOptions(pet.kind().element.color, 1.2f), body.getX(), body.getY(0.8), body.getZ(), 12, body.getBbWidth() / 3, 0.2, body.getBbWidth() / 3, 0);
    }

    /** Whoever falls to a player, their pet or their summons while the pet is around teaches it something. */
    static void slain(LivingEntity victim, DamageSource source) {
        if (!(victim instanceof Enemy) || Targets.isSpared(victim)) return;
        ServerPlayer player = Targets.behind(source);
        if (player == null && victim.getLastHurtByPlayer() instanceof ServerPlayer last) player = last;
        SpiritPet body = player == null ? null : body(player);
        if (body != null && body.isAlive() && body.level() == victim.level()) gain(player, body.pet(), PetLevel.prey(victim.getMaxHealth()));
    }

    static void gain(ServerPlayer player, UUID id, int amount) {
        SpiritPet body = shown(player, id);
        if (body != null) note(player, OUT.get(player.getUUID()));
        Pet before = roster(player).get(id).orElse(null);
        if (before == null) return;
        Pet after = before.gain(amount);
        change(player, r -> r.update(id, p -> after));
        if (after.level() == before.level()) return;
        boolean evolved = Pet.evolves(before.level(), after.level());
        if (body != null) {
            body.apply(player, after);
            body.setHealth(after.health());
            if (evolved) body.evolve();
            else player.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, body.getX(), body.getY(0.7), body.getZ(), 14, body.getBbWidth() / 2, body.getBbHeight() / 3, body.getBbWidth() / 2, 0);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), evolved ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, evolved ? 0.8f : 0.4f, evolved ? 1 : 1.5f);
        player.sendOverlayMessage(Component.translatable("cultivation.pet.level_up", after.title(), after.level()));
        if (!evolved) return;
        var learned = Component.empty();
        for (PetSkill skill : PetSkill.values()) if (skill.known(after.level()) && !skill.known(before.level())) {
            if (!learned.getSiblings().isEmpty()) learned.append(Component.translatable("cultivation.pet.and"));
            learned.append(skill.title());
        }
        player.sendSystemMessage(Component.translatable("cultivation.pet.evolved", before.title(), after.rank(), learned).withStyle(ChatFormatting.GOLD));
        Guide.grant(player, "ch7/pet_evolved");
        if (after.king()) Guide.grant(player, "ch7/pet_king");
    }

    // --- looking after its master

    /** Whether a pet of this kind stands by its owner right now, old enough to do something for them. */
    public static boolean guards(ServerPlayer player, BeastKind kind) {
        SpiritPet body = body(player);
        return body != null && body.kind() == kind && body.isAlive() && PetSkill.GUARD.known(body.petLevel()) && body.level() == player.level() && body.distanceToSqr(player) <= LEASH * LEASH;
    }

    /** What a blow of its owner's hand is multiplied by while a wolf is there. */
    public static float fangs(Player player) { return player instanceof ServerPlayer server && guards(server, BeastKind.GOLDREND_WOLF) ? FANGS : 1; }

    /** A turtle takes its share of what an enemy does to its owner. @return what is left for them */
    public static float shared(Player player, DamageSource source, float damage) {
        if (damage <= 0 || !(player instanceof ServerPlayer owner) || !(owner.level() instanceof ServerLevel level) || source.is(DamageTypeTags.IS_LIGHTNING) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return damage;
        if (!(source.getEntity() instanceof LivingEntity enemy) || !Targets.canHit(owner, enemy) && enemy.isAlive() || enemy == owner || !guards(owner, BeastKind.DARKWATER_TURTLE)) return damage;
        SpiritPet body = body(owner);
        int rest = body.damageCooldownTime;
        body.damageCooldownTime = 0;
        // Not the blow itself: that would also throw it back, wherever it stands.
        body.hurtServer(level, level.damageSources().magic(), damage * SHARE);
        body.damageCooldownTime = rest;
        level.sendParticles(new DustParticleOptions(Element.WATER.color, 1.2f), player.getX(), player.getY(0.6), player.getZ(), 10, 0.5, 0.5, 0.5, 0);
        return damage * (1 - SHARE);
    }

    /** A spider's poison slows down whatever its owner hurts. */
    static void slow(LivingEntity victim, DamageSource source, float taken) {
        if (taken > 0 && source.getEntity() instanceof ServerPlayer player && Targets.canHit(player, victim) && guards(player, BeastKind.VINE_SPIDER)) victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), player);
    }

    /** What has to be renewed all the time: nobody burns next to a fox, or is thrown back next to a bear. */
    private static void guard(ServerPlayer player) {
        if (player.getRemainingFireTicks() > 0 && guards(player, BeastKind.FLAME_FOX)) player.clearFire();
        var knockback = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        boolean stands = guards(player, BeastKind.MOUNTAIN_BEAR);
        if (knockback.hasModifier(STANDS.id()) == stands) return;
        if (stands) knockback.addTransientModifier(STANDS);
        else knockback.removeModifier(STANDS);
    }

    private static boolean thunder(ServerPlayer player) { return Tribulations.active(player) || ThunderPool.active(player); }

    private static void call(ServerPlayer player, Pet pet) {
        if (pet.fallen()) {
            player.sendOverlayMessage(Component.translatable("cultivation.pet.recovering", pet.title(), pet.recover()));
            return;
        }
        if (thunder(player)) {
            player.sendOverlayMessage(Component.translatable("cultivation.pet.thunder"));
            return;
        }
        stow(player);
        var out = new Out(pet.id());
        OUT.put(player.getUUID(), out);
        player.setAttached(PetContent.OUT, pet.id());
        Vec3 at = beside(player, pet);
        appear(player, out, pet, at == null ? player.position() : at);
    }

    // --- in and out of the world

    private static void appear(ServerPlayer player, Out out, Pet pet, Vec3 at) {
        var before = out.body;
        if (before != null && !before.isRemoved()) before.discard();
        var body = new SpiritPet(PetContent.TYPES.get(pet.kind()), player.level());
        body.apply(player, pet);
        if (before != null) Support.carry(before, body);
        body.setHealth(pet.health());
        body.snapTo(at.x, at.y, at.z, player.getYRot(), 0);
        body.setYHeadRot(player.getYRot());
        out.body = body;
        out.nearest = Double.MAX_VALUE;
        out.stuck = 0;
        player.level().addFreshEntity(body);
        puff(body);
        body.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.2f);
    }

    /** After a journey its owner made on foot: next to them at once, however near the other end is. */
    public static void bring(ServerPlayer player) {
        SpiritPet body = body(player);
        Pet pet = body == null || body.isVehicle() || body.level() != player.level() ? null : roster(player).get(body.pet()).orElse(null);
        Vec3 at = pet == null ? null : ground(player, pet);
        if (at == null) return;
        body.getNavigation().stop();
        body.setTarget(null);
        body.setDeltaMovement(Vec3.ZERO);
        body.teleportTo(at.x, at.y, at.z);
        puff(body);
    }

    static void puff(SpiritPet body) {
        if (!(body.level() instanceof ServerLevel level)) return;
        level.sendParticles(new DustParticleOptions(body.kind().element.color, 1.6f), body.getX(), body.getY(0.5), body.getZ(), 30, body.getBbWidth() / 2, body.getBbHeight() / 2, body.getBbWidth() / 2, 0);
        level.sendParticles(ParticleTypes.POOF, body.getX(), body.getY(0.5), body.getZ(), 8, body.getBbWidth() / 3, body.getBbHeight() / 3, body.getBbWidth() / 3, 0.02);
    }

    /** Takes the body away but remembers that the pet is out. */
    private static void hide(ServerPlayer player, Out out) {
        if (out.body == null) return;
        note(player, out);
        if (player.getVehicle() == out.body) dismount(player);
        if (!out.body.isRemoved()) {
            puff(out.body);
            out.body.discard();
        }
        out.body = null;
    }

    private static void note(ServerPlayer player, Out out) {
        if (out.body != null && out.body.isAlive()) change(player, r -> r.update(out.pet, p -> p.withHealth(out.body.getHealth())));
    }

    /** Back to rest. Whoever rides it is put down first and falls without harm. */
    public static void stow(ServerPlayer player) {
        Out out = OUT.remove(player.getUUID());
        player.removeAttached(PetContent.OUT);
        if (out != null) hide(player, out);
    }

    /** The body has lost all its health. It removes itself. */
    static void fell(ServerPlayer player, SpiritPet body) {
        Out out = OUT.get(player.getUUID());
        if (out == null || out.body != body) return;
        OUT.remove(player.getUUID());
        player.removeAttached(PetContent.OUT);
        change(player, r -> r.update(out.pet, Pet::fall));
        boolean nursed = PlantArts.nursing(player) > 0;
        if (nursed) RISING.put(player.getUUID(), out.pet);
        roster(player).get(out.pet).ifPresent(p -> player.sendSystemMessage(Component.translatable(nursed ? "cultivation.pet.nursed" : "cultivation.pet.fell", p.title(), Pet.RECOVERY).withStyle(nursed ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED)));
    }

    /** Whether this body is the one that is out. */
    static boolean keeps(ServerPlayer player, SpiritPet body) {
        Out out = OUT.get(player.getUUID());
        return out != null && out.body == body;
    }

    // --- riding

    /** Gets a player off their pet for good, in contrast to being carried away. Does nothing to anyone else. */
    public static void dismount(ServerPlayer player) {
        if (!(player.getVehicle() instanceof SpiritPet)) return;
        leaving = true;
        try {
            player.stopRiding();
        } finally {
            leaving = false;
        }
    }

    /** For what cannot be done in the saddle: gets off a pet if need be. @return whether the player sits on nothing now */
    public static boolean afoot(ServerPlayer player) {
        dismount(player);
        return !player.isPassenger();
    }

    /** Gets off a pet that stands or swims. @return whether the player did, and so has something under their feet */
    public static boolean alight(ServerPlayer player) {
        if (!(player.getVehicle() instanceof SpiritPet pet) || !pet.onGround() && !pet.isInWater()) return false;
        dismount(player);
        return true;
    }

    /** The space a player takes up together with the pet below: that is what walks through gates and onto plates. */
    public static AABB space(ServerPlayer player) { return player.getVehicle() instanceof SpiritPet pet ? player.getBoundingBox().minmax(pet.getBoundingBox()) : player.getBoundingBox(); }

    static void left(ServerPlayer player, SpiritPet body) {
        SafeFall.grant(player);
        Out out = OUT.get(player.getUUID());
        if (out == null || out.body != body || leaving || player.isShiftKeyDown() || body.isRemoved() && !body.isAlive()) return;
        out.seatLevel = player.level();
        out.seat = body.position();
    }

    /** A turtle's rider breathes and sees under water. */
    static void breathe(ServerPlayer player) {
        if (player.isInWater() && player.tickCount % 10 == 0) player.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 60, 0, true, false, false));
    }

    // --- every tick

    /** Has to run after everything that takes players elsewhere. */
    public static void tick(MinecraftServer server) {
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            Out out = OUT.get(player.getUUID());
            if (out != null) {
                if (!player.isAlive()) stow(player);
                else follow(player, out);
            }
            guard(player);
            if (server.getTickCount() % 20 == 0) rest(player);
        }
    }

    private static void rest(ServerPlayer player) {
        Out out = OUT.get(player.getUUID());
        UUID active = out == null || out.body == null ? null : out.pet;
        if (active != null) note(player, out);
        double nursing = PlantArts.nursing(player);
        change(player, r -> r.map(p -> p.id().equals(active) ? p : p.fallen() && nursing > 0 ? p.risen() : p.rest(1 + (PlantArts.NURSING - 1) * nursing)));
        // Whoever fell beside a soul lotus comes straight back, unless another has been called since.
        UUID rising = RISING.remove(player.getUUID());
        if (rising != null && OUT.get(player.getUUID()) == null && player.isAlive()) roster(player).get(rising).filter(p -> !p.fallen()).ifPresent(p -> call(player, p));
    }

    private static void follow(ServerPlayer player, Out out) {
        Pet pet = roster(player).get(out.pet).orElse(null);
        if (pet == null) {
            stow(player);
            return;
        }
        if (player.getVehicle() instanceof SpiritPet ridden && ridden != out.body && out.pet.equals(ridden.pet())) {
            // Through a portal the game itself carries both, and makes a new body on the other side.
            out.body = ridden;
            ridden.apply(player, pet);
        }
        ServerLevel seat = out.seatLevel;
        out.seatLevel = null;
        if (thunder(player)) {
            hide(player, out);
            return;
        }
        // Whoever left their body behind leaves the pet with it.
        if (player.isSpectator() || SoulWalk.away(player)) return;
        if (seat != null && !player.isPassenger() && (seat != player.level() || out.seat.subtract(player.position()).lengthSqr() > CARRIED * CARRIED)) {
            settle(player, out, pet);
            return;
        }
        SpiritPet body = out.body;
        if (body == null || body.isRemoved() || body.level() != player.level()) {
            Vec3 at = ground(player, pet);
            if (at != null) {
                note(player, out);
                appear(player, out, roster(player).get(out.pet).orElse(pet), at);
            }
            return;
        }
        if (body.isVehicle()) {
            if (ShapeshiftLink.transformed(player)) dismount(player);
            return;
        }
        double distance = body.distanceTo(player);
        // Only while it tries to follow.
        if (body.getTarget() != null || distance < 7) {
            out.stuck = 0;
            out.nearest = Double.MAX_VALUE;
        } else if (distance < out.nearest - 0.5) {
            out.stuck = 0;
            out.nearest = distance;
        } else out.stuck++;
        if (distance <= LEASH && out.stuck < STUCK && body.getY() > player.level().getMinY()) return;
        Vec3 at = ground(player, pet);
        if (at == null) return;
        out.stuck = 0;
        out.nearest = Double.MAX_VALUE;
        body.getNavigation().stop();
        body.setTarget(null);
        body.setDeltaMovement(Vec3.ZERO);
        body.teleportTo(at.x, at.y, at.z);
        puff(body);
    }

    /** After a journey: on its back again when there is room for both, else next to each other. */
    private static void settle(ServerPlayer player, Out out, Pet pet) {
        note(player, out);
        Pet now = roster(player).get(out.pet).orElse(pet);
        Vec3 at = player.position();
        boolean room = player.level().noCollision(SpiritPet.room(now, at, true).deflate(1.0e-3).expandTowards(0, 1, 0));
        // A fresh body, because the client would keep one it steers where it was.
        Vec3 beside = room ? at : beside(player, now);
        appear(player, out, now, beside == null ? at : beside);
        if (room) player.startRiding(out.body, true, true);
        else SafeFall.grant(player);
    }

    /** Where it can come to its owner, or null while they are in mid-air. */
    private static @Nullable Vec3 ground(ServerPlayer player, Pet pet) {
        Vec3 at = beside(player, pet);
        return at == null && (player.onGround() || player.isInWater()) ? player.position() : at;
    }

    /** Somewhere to stand next to a player, in sight if possible. */
    private static @Nullable Vec3 beside(ServerPlayer player, Pet pet) {
        var level = player.level();
        AABB room = SpiritPet.room(pet, Vec3.ZERO, false);
        double near = room.getXsize() / 2 + 1;
        boolean swims = pet.kind().element == Element.WATER, burns = pet.kind().element != Element.FIRE;
        Vec3 hidden = null;
        for (double radius = near; radius <= near + 2.5; radius += 0.8) for (int turn : new int[] {130, -130, 90, -90, 180, 50, -50, 0}) {
            Vec3 way = Vec3.directionFromRotation(0, player.getYRot() + turn).scale(radius);
            for (int up : new int[] {0, 1, -1, 2, -2, -3}) {
                BlockPos feet = BlockPos.containing(player.getX() + way.x, player.getY() + 0.01 + up, player.getZ() + way.z);
                var below = level.getBlockState(feet.below()).getCollisionShape(level, feet.below());
                boolean water = level.getFluidState(feet).is(FluidTags.WATER);
                if (below.isEmpty() && !(water && swims) || burns && (level.getFluidState(feet).is(FluidTags.LAVA) || level.getFluidState(feet.below()).is(FluidTags.LAVA))) continue;
                double top = below.isEmpty() ? 0 : below.max(net.minecraft.core.Direction.Axis.Y) - 1;
                Vec3 at = new Vec3(player.getX() + way.x, feet.getY() + Math.min(0, top), player.getZ() + way.z);
                AABB box = room.move(at).deflate(1.0e-3);
                if (!level.noCollision(box) || !level.getWorldBorder().isWithinBounds(box)) continue;
                var sight = level.clip(new ClipContext(player.getEyePosition(), box.getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (sight.getType() == HitResult.Type.MISS) return at;
                if (hidden == null) hidden = at;
            }
        }
        return hidden;
    }
}
