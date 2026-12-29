package dev.alan.cultivation.sense;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.Realm;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.grotto.Plot;
import dev.alan.cultivation.secret.SecretRealms;
import dev.alan.cultivation.spell.SoulWalk;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The server's part of the spirit sense: whether it may be used, how far it reaches, and what clients cannot know by themselves. */
public final class SpiritSenses {
    /** So many at once are worth a quest. */
    public static final int MANY = 10;
    /** Clients are not told of monsters further away than this. */
    private static final int TOLD = 128;
    private static final int EVERY = 10, MOST = 200;

    /** Enemies are followed for as long as they are lit. */
    private record Watch(ServerLevel level, Vec3 from, int range, long until) {}
    private static final Map<UUID, Watch> WATCHES = new HashMap<>();
    private SpiritSenses() {}

    /** One of the five realms, of the body the player is in; -1 for a mortal. */
    public static int tier(Player player) {
        Path path = Cultivations.path(player);
        return path == null ? -1 : Senses.tier(Cultivations.progress(player).realm(), path.realms() == Realm.ALCHEMIST);
    }

    private static boolean able(ServerPlayer player) { return player.isAlive() && (!player.isSpectator() || SoulWalk.away(player)); }

    /** @param wanted the kinds the player has not switched off */
    public static void use(ServerPlayer player, int wanted) {
        int tier = tier(player);
        if (!able(player)) return;
        if (tier < 0) player.sendOverlayMessage(Component.translatable("cultivation.message.no_path"));
        else if (ShapeshiftLink.transformed(player)) player.sendOverlayMessage(Component.translatable("cultivation.message.human_only"));
        else {
            int range = Senses.range(tier, Cultivations.path(player) == CultivationMod.SOUL), kinds = SenseKind.found(tier, wanted);
            ServerPlayNetworking.send(player, new CultivationPayloads.Sensed(kinds, range));
            Guide.grant(player, "ch7/spirit_sense");
            var watch = new Watch(player.level(), player.getEyePosition(), range, player.level().getGameTime() + Senses.WAVE + Senses.STAYS);
            if (!SenseKind.ENEMY.in(kinds)) return;
            if (enemies(player, watch, TOLD).size() >= MANY) Guide.grant(player, "ch7/ten_enemies");
            if (tier < Senses.NASCENT) return;
            WATCHES.put(player.getUUID(), watch);
            tell(player, watch);
        }
    }

    public static void clear() { WATCHES.clear(); }

    public static void tick(MinecraftServer server) {
        if (WATCHES.isEmpty() || server.getTickCount() % EVERY != 0) return;
        WATCHES.entrySet().removeIf(entry -> {
            var player = server.getPlayerList().getPlayer(entry.getKey());
            var watch = entry.getValue();
            if (player == null || player.level() != watch.level || !able(player) || tier(player) < Senses.NASCENT || ShapeshiftLink.transformed(player) || watch.level.getGameTime() > watch.until) return true;
            tell(player, watch);
            return false;
        });
    }

    private static List<LivingEntity> enemies(ServerPlayer player, Watch watch, int most) {
        double range = Math.min(watch.range, most);
        return watch.level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(watch.from, 2 * range, 2 * range, 2 * range),
            e -> e != player && e.distanceToSqr(watch.from) <= range * range && Sensing.of(e) == SenseKind.ENEMY);
    }

    private static void tell(ServerPlayer player, Watch watch) {
        var foes = new ArrayList<Foe>();
        for (LivingEntity one : enemies(player, watch, watch.range).stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(watch.from))).limit(MOST).toList()) {
            var target = one instanceof Mob mob ? mob.getTargetUnchecked() : null;
            // Whom the sense does not show is not given away by who chases them.
            boolean shown = target != null && target != player && target.isAlive() && Sensing.of(target) != null;
            foes.add(new Foe(one.getId(), one.getHealth(), one.getMaxHealth(), target == player, shown ? Optional.of(Sensing.name(target)) : Optional.empty()));
        }
        ServerPlayNetworking.send(player, new CultivationPayloads.Foes(foes));
    }

    // --- looking at distant places on the map, for deities

    /** Never into the grotto of somebody else, and into a secret realm only from inside of it. */
    public static boolean far(ServerPlayer player, ChunkPos chunk) {
        if (!able(player) || tier(player) < Senses.DEITY || ShapeshiftLink.transformed(player)) return false;
        int there = Plot.indexAt(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
        if (Grottos.in(player.level())) {
            var own = Grottos.plot(player);
            return own != null && own.index() == there;
        }
        return !SecretRealms.in(player.level()) || there >= 0 && there == Plot.indexAt(player.getX(), player.getZ());
    }
}
