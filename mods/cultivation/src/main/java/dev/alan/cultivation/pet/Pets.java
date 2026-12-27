package dev.alan.cultivation.pet;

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
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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

    private static final Map<UUID, Out> OUT = new HashMap<>();
    /** Set while someone is taken off a pet on purpose. */
    private static boolean leaving;

    private Pets() {}

    static void clear() { OUT.clear(); }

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
        var made = Pet.tamed(UUID.randomUUID(), kind, PetLevel.grade(level), health);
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
        return true;
    }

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
        if (out.body != null && !out.body.isRemoved()) out.body.discard();
        var body = new SpiritPet(PetContent.TYPES.get(pet.kind()), player.level());
        body.apply(player, pet);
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
        roster(player).get(out.pet).ifPresent(p -> player.sendSystemMessage(Component.translatable("cultivation.pet.fell", p.title(), Pet.RECOVERY).withStyle(ChatFormatting.RED)));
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
            if (server.getTickCount() % 20 == 0) rest(player);
        }
    }

    private static void rest(ServerPlayer player) {
        Out out = OUT.get(player.getUUID());
        UUID active = out == null || out.body == null ? null : out.pet;
        if (active != null) note(player, out);
        change(player, r -> r.map(p -> p.id().equals(active) ? p : p.rest()));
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
