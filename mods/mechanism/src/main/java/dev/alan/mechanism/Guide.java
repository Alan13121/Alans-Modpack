package dev.alan.mechanism;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Hands out quest book advancements. Does nothing when the guide mod (and so the advancement) is not installed. */
final class Guide {
    private Guide() {}

    /** Awards {@code guide:<path>}; its only criterion is called "done". */
    static void grant(ServerPlayer player, String path) {
        var holder = player.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath("guide", path));
        if (holder != null) player.getAdvancements().award(holder, "done");
    }
}
