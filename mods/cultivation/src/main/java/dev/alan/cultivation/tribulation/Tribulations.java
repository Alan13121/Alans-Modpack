package dev.alan.cultivation.tribulation;

import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.secret.SecretRealms;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Starts, runs and settles tribulations; at most one per player. Failing never costs realm or cultivation. */
public final class Tribulations {
    private static final Map<UUID, Tribulation> RUNNING = new HashMap<>();
    /** Set while heaven strikes, so that whoever is hit can tell it from ordinary lightning. */
    private static boolean striking;
    private Tribulations() {}

    public static boolean striking() { return striking; }

    static void strike(ServerPlayer player, float damage) {
        striking = true;
        try {
            player.hurtServer(player.level(), player.level().damageSources().lightningBolt(), damage);
        } finally {
            striking = false;
        }
    }

    public static boolean active(ServerPlayer player) { return RUNNING.containsKey(player.getUUID()); }

    public static boolean start(ServerPlayer player) {
        if (active(player) || !player.isAlive() || player.isSpectator()) return false;
        Path path = Cultivations.path(player);
        if (path == null) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.no_path"));
            return false;
        }
        var progress = Cultivations.progress(player);
        if (progress.atLastRealm(path.realms())) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.last_realm"));
            return false;
        }
        if (SecretRealms.in(player.level())) {
            player.sendOverlayMessage(Component.translatable("cultivation.secret.no_tribulation"));
            return false;
        }
        int next = Cultivations.nextRealm(player);
        if (next < 0) {
            player.sendOverlayMessage(path.arts().unqualified(player));
            return false;
        }
        var tribulation = new Tribulation(player, next, path.realms().get(next), progress.stage(path.realms()));
        for (var defense : TribulationDefense.all()) defense.onStart(tribulation);
        if (tribulation.cancelled()) return false;
        RUNNING.put(player.getUUID(), tribulation);
        tribulation.begin();
        player.sendSystemMessage(Component.translatable("cultivation.message.tribulation", tribulation.strikes).withStyle(ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    public static void tick(MinecraftServer server) {
        for (var tribulation : java.util.List.copyOf(RUNNING.values())) {
            boolean goesOn = tribulation.tick();
            // A deadly strike settles the tribulation from inside tick().
            if (RUNNING.get(tribulation.player().getUUID()) != tribulation) continue;
            if (!goesOn) settle(tribulation, false);
            else if (tribulation.finished()) settle(tribulation, true);
        }
    }

    public static void onDeath(ServerPlayer player) {
        var tribulation = RUNNING.get(player.getUUID());
        if (tribulation != null) settle(tribulation, false);
    }

    /** Logging out ends the tribulation without a verdict. */
    public static void abandon(ServerPlayer player) { RUNNING.remove(player.getUUID()); }

    public static void clear() { RUNNING.clear(); }

    private static void settle(Tribulation tribulation, boolean survived) {
        var player = tribulation.player();
        RUNNING.remove(player.getUUID());
        tribulation.end();
        if (tribulation.judge(survived)) {
            tribulation.celebrate();
            player.sendSystemMessage(Component.translatable("cultivation.message.success", Cultivations.title(player)).withStyle(ChatFormatting.GOLD));
        } else {
            player.sendSystemMessage(Component.translatable("cultivation.message.failure").withStyle(ChatFormatting.GRAY));
        }
    }
}
