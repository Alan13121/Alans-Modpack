package dev.alan.cultivation.treasure;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** A held mouse button uses an item again and again. For things that are switched, only the first counts. */
public final class HeldButton {
    private static final int REPEAT = 8;
    private static final Map<UUID, Long> USED = new HashMap<>();
    private HeldButton() {}

    static void clear() { USED.clear(); }

    public static boolean fresh(ServerPlayer player) {
        long now = player.level().getGameTime();
        Long last = USED.put(player.getUUID(), now);
        return last == null || now < last || now - last >= REPEAT;
    }
}
