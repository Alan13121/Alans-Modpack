package dev.alan.atlas;

import dev.alan.atlas.api.Companion;
import dev.alan.atlas.map.Sign;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Tells everybody where those are who are always on their map. A client knows only about what is near. */
final class Company {
    static final int EVERY = 10;
    private static final int FRIEND = 0x3466C2;
    /** Those whose map has somebody on it. */
    private static final Set<UUID> SHOWN = new HashSet<>();
    private Company() {}

    static void clear() { SHOWN.clear(); }
    static void leaves(ServerPlayer player) { SHOWN.remove(player.getUUID()); }

    static void tick(MinecraftServer server) {
        int turn = 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if ((server.getTickCount() + 3 * turn++) % EVERY != 0 || !ServerPlayNetworking.canSend(player, AtlasPayloads.Company.TYPE)) continue;
            var all = of(player);
            if (all.isEmpty() ? SHOWN.remove(player.getUUID()) : SHOWN.add(player.getUUID()) || true) ServerPlayNetworking.send(player, new AtlasPayloads.Company(player.level().dimension(), all));
        }
    }

    static List<Companion> of(ServerPlayer player) {
        var out = new ArrayList<Companion>();
        for (ServerPlayer other : player.level().players()) {
            if (other == player || !other.isAlive()) continue;
            // Nobody who hides is given away.
            Vec3 at = other.isSpectator() || other.isInvisible() ? null : other.position();
            for (var where : Plugins.get().whereabouts) at = where.shown(other, at);
            if (at != null) out.add(new Companion(other.getUUID(), other.getName(), at, Sign.PERSON, FRIEND));
        }
        for (var company : Plugins.get().companies) company.list(player, out::add);
        return out;
    }
}
