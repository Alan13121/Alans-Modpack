package dev.alan.cultivation.treasure;

import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayEye;
import dev.alan.cultivation.sword.SwordFlight;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A flying boat in the eye of an array: whoever is inside can fly. Anything else that lets a player fly goes first. */
final class ArrayFlight {
    private static final float DEFAULT_SPEED = 0.05f;
    /** Players some array carried in this tick. */
    private static final Set<UUID> INSIDE = new HashSet<>();
    /** Players who fly because of that. */
    private static final Set<UUID> CARRIED = new HashSet<>();
    private ArrayFlight() {}

    static final ArrayEye EYE = new ArrayEye() {
        @Override public void tick(ArrayBlockEntity array, ItemStack eye) {
            if (array.getLevel() instanceof ServerLevel level)
                for (ServerPlayer player : level.players()) if (array.covers(player.position())) INSIDE.add(player.getUUID());
        }
    };

    static void clear() {
        INSIDE.clear();
        CARRIED.clear();
    }

    /** After the arrays have had their turn. */
    static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            var abilities = player.getAbilities();
            UUID id = player.getUUID();
            boolean transformed = ShapeshiftLink.transformed(player), inside = INSIDE.contains(id) && !transformed;
            // Sword flight and flying forms or hosts bring abilities of their own.
            if (CARRIED.contains(id) && (SwordFlight.active(player) || abilities.mayfly && abilities.getFlyingSpeed() != SwordFlight.SPEED)) CARRIED.remove(id);
            if (SwordFlight.active(player)) continue;
            if (inside && !abilities.mayfly) {
                abilities.mayfly = true;
                abilities.setFlyingSpeed(SwordFlight.SPEED);
                player.onUpdateAbilities();
                CARRIED.add(id);
            } else if (!inside && CARRIED.remove(id)) {
                boolean aloft = abilities.flying;
                abilities.setFlyingSpeed(DEFAULT_SPEED);
                if (!player.isCreative() && !player.isSpectator()) abilities.mayfly = abilities.flying = false;
                player.onUpdateAbilities();
                if (aloft) SafeFall.grant(player);
            }
        }
        INSIDE.clear();
        CARRIED.removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }
}
