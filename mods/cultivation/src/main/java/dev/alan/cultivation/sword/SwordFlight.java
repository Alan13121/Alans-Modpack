package dev.alan.cultivation.sword;

import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.spell.SpellArts;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Riding a sword, shared by the paths that can. Each path decides who has learned it and which key it is on. */
public final class SwordFlight {
    /** Twice as fast as in creative mode. */
    public static final float SPEED = 0.1f;
    private static final float DEFAULT_SPEED = 0.05f;
    /** Ticks after take-off during which a "landed" from the client is ignored: it is still leaving the ground. */
    private static final int TAKE_OFF = 10;

    private static final class Flight {
        ItemStack weapon;
        long takeOff;
        /** The soul is away and its body stands on the sword. */
        boolean hovering;
        @Nullable SwordEntity mount;
        Flight(ItemStack weapon) { this.weapon = weapon; }
    }

    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();
    private SwordFlight() {}

    static void clear() { FLIGHTS.clear(); }

    public static boolean active(ServerPlayer player) { return FLIGHTS.containsKey(player.getUUID()); }

    /** The same for the client, which only knows the switched-on arts of its own player. */
    public static boolean shown(Player player) {
        var path = Cultivations.path(player);
        int slot = path == CultivationMod.SWORD ? SwordIntent.SWORD_FLIGHT.slot : path == CultivationMod.SPELL ? SpellArts.FLIGHT : path == CultivationMod.DEMON ? DemonArts.FLIGHT_ON : -1;
        return slot >= 0 && (player.getAttachedOrElse(CultivationMod.ACTIVE_ARTS, 0) >> slot & 1) != 0;
    }

    public static void start(ServerPlayer player, ItemStack weapon) {
        Pets.dismount(player);
        var flight = new Flight(weapon.copy());
        FLIGHTS.put(player.getUUID(), flight);
        // The hop goes out first: a client that still stands on the ground would cancel the flight right away.
        var motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, 0.6, motion.z);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        lift(player, flight);
        sound(player, true);
    }

    /** Steps off. The fall that follows does not hurt. */
    public static void end(ServerPlayer player) {
        Flight flight = FLIGHTS.remove(player.getUUID());
        if (flight == null) return;
        if (flight.mount != null) flight.mount.discard();
        SafeFall.grant(player);
        resetAbilities(player);
    }

    static void sound(ServerPlayer player, boolean on) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), on ? SoundEvents.TRIDENT_RETURN : SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1f);
    }

    public static void toggle(ServerPlayer player, ItemStack weapon) {
        if (active(player)) {
            end(player);
            sound(player, false);
        } else start(player, weapon);
    }

    /** Once per server tick. Returns true when the flight ended in this very tick. */
    public static boolean tick(ServerPlayer player) {
        Flight flight = FLIGHTS.get(player.getUUID());
        if (flight == null || flight.hovering) return false;
        if (ShapeshiftLink.transformed(player) || player.isSpectator()) {
            end(player);
            return true;
        }
        player.resetFallDistance();
        // The native sword before any other.
        ItemStack held = NativeSwords.usable(player) ? NativeSwords.sword(player) : player.getMainHandItem();
        if (SwordArts.isSword(held) && !ItemStack.isSameItemSameComponents(held, flight.weapon)) flight.weapon = held.copy();
        if (!player.getAbilities().flying) {
            if (player.level().getGameTime() - flight.takeOff >= TAKE_OFF) {
                // Touched down, or stepped off with a double jump.
                end(player);
                return true;
            }
            abilities(player);
        }
        mount(flight, player);
        if (player.level().getGameTime() % 2 == 0)
            player.level().sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() - 0.1, player.getZ(), 1, 0.15, 0.02, 0.15, 0.01);
        return false;
    }

    /** The soul leaves: the sword stays under the body it left behind. */
    public static void hover(ServerPlayer player, Entity body) {
        Flight flight = FLIGHTS.get(player.getUUID());
        if (flight == null) return;
        flight.hovering = true;
        mount(flight, body);
        player.getAbilities().setFlyingSpeed(DEFAULT_SPEED);
        player.onUpdateAbilities();
    }

    /** The soul is back in its body: fly on. */
    public static void resume(ServerPlayer player) {
        Flight flight = FLIGHTS.get(player.getUUID());
        if (flight == null || !flight.hovering) return;
        flight.hovering = false;
        lift(player, flight);
    }

    private static void lift(ServerPlayer player, Flight flight) {
        flight.takeOff = player.level().getGameTime();
        abilities(player);
        mount(flight, player);
    }

    private static void mount(Flight flight, Entity rider) {
        if (flight.mount == null || flight.mount.isRemoved() || flight.mount.level() != rider.level()) {
            if (flight.mount != null) flight.mount.discard();
            flight.mount = SwordEntity.summon(rider, flight.weapon, SwordEntity.Role.MOUNT, 0, 1);
        } else flight.mount.follow(rider);
    }

    /** The sword to show for this mount, or null once nobody rides it any more. */
    static @Nullable ItemStack weapon(SwordEntity mount) {
        for (Flight flight : FLIGHTS.values()) if (flight.mount == mount) return flight.weapon;
        return null;
    }

    /** Whether the sword under these feet is the native one. */
    static boolean bound(SwordEntity mount) {
        for (var entry : FLIGHTS.entrySet()) if (entry.getValue().mount == mount) {
            var player = mount.level().getServer().getPlayerList().getPlayer(entry.getKey());
            return player != null && NativeSwords.usable(player) && ItemStack.isSameItemSameComponents(entry.getValue().weapon, NativeSwords.sword(player));
        }
        return false;
    }

    private static void abilities(ServerPlayer player) {
        var abilities = player.getAbilities();
        abilities.mayfly = true;
        abilities.flying = true;
        abilities.setFlyingSpeed(SPEED);
        player.onUpdateAbilities();
    }

    private static void resetAbilities(ServerPlayer player) {
        var abilities = player.getAbilities();
        abilities.setFlyingSpeed(DEFAULT_SPEED);
        if (!player.isCreative() && !player.isSpectator()) abilities.mayfly = abilities.flying = false;
        player.onUpdateAbilities();
    }

    /** The game saves abilities: a crash or an autosave in mid-flight must not leave a survival player flying for good. */
    public static void clearSaved(ServerPlayer player) {
        if (player.getAbilities().getFlyingSpeed() == SPEED && !ShapeshiftLink.transformed(player)) resetAbilities(player);
    }
}
