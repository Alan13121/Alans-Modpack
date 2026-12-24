package dev.alan.cultivation;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** After a move throws its user into the air, the next landing does not hurt. */
public final class SafeFall {
    /** Player to the tick from which touching the ground counts as landing. */
    private static final Map<UUID, Long> FALLING = new HashMap<>();
    private SafeFall() {}

    public static void grant(ServerPlayer player) {
        player.resetFallDistance();
        FALLING.put(player.getUUID(), player.level().getGameTime() + 8);
    }

    static void tick(ServerPlayer player) {
        Long from = FALLING.get(player.getUUID());
        if (from == null) return;
        player.resetFallDistance();
        if (player.level().getGameTime() >= from && (player.onGround() || player.isInWater())) FALLING.remove(player.getUUID());
    }

    static void clear() { FALLING.clear(); }
}
