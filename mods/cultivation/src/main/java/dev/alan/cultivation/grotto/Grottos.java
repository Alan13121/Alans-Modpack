package dev.alan.cultivation.grotto;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.array.ArrayTravel;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.demon.DemonContent;
import dev.alan.cultivation.secret.SecretRealms;
import dev.alan.cultivation.spell.SoulWalk;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The grotto-heavens: everybody's own island in one shared dimension, entered and left with a key. */
public final class Grottos {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, CultivationMod.id("grotto"));
    /** What grows in arrays grows this many times as fast here. */
    public static final int GROWTH = 3;
    /** Ticks between two rings while the island grows. */
    private static final int RING_TICKS = 4;

    public static final AttachmentType<WayBack> WAY_BACK = AttachmentRegistry.create(CultivationMod.id("grotto_way_back"), b -> b.persistent(WayBack.CODEC).copyOnDeath());
    private Grottos() {}

    /** Loads the class, and with it the attachment. */
    public static void register() {}

    public static boolean in(Level level) { return level.dimension() == DIMENSION; }

    public static @Nullable Plot plot(ServerPlayer player) { return GrottoStore.get(player.level().getServer()).plot(player.getUUID()); }

    /** How far one can go around this place, or null outside of the grotto. It widens with the island; only the sides count. */
    public static @Nullable AABB border(ServerLevel level, BlockPos pos) {
        if (!in(level)) return null;
        int index = Plot.indexAt(pos.getX(), pos.getZ());
        Plot plot = index < 0 ? null : GrottoStore.get(level.getServer()).plot(index);
        if (plot == null) return new AABB(pos);
        int reach = plot.half() + Plot.MARGIN;
        return new AABB(plot.x() - reach, level.getMinY(), plot.z() - reach, plot.x() + reach, level.getMaxY(), plot.z() + reach);
    }

    /** Half the width the player's cultivation is worth: the best path of either body. An island never shrinks. */
    public static int worth(Player player) {
        int other = DemonContent.state(player).other().map(body -> Plot.halfFor(body.cultivation())).orElse(0);
        return Math.max(other, Plot.halfFor(Cultivations.of(player)));
    }

    /** The key: in, or back out. */
    public static void toggle(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || SoulWalk.away(player)) return;
        if (Tribulations.active(player)) player.sendOverlayMessage(Component.translatable("cultivation.grotto.busy"));
        else if (in(player.level())) leave(player);
        else enter(player);
    }

    private static void enter(ServerPlayer player) {
        ServerLevel level = player.level().getServer().getLevel(DIMENSION);
        if (level == null) return;
        boolean first = plot(player) == null;
        if (first && worth(player) == 0) {
            player.sendOverlayMessage(Component.translatable("cultivation.grotto.too_weak"));
            return;
        }
        remember(player);
        prepare(player);
        toCentre(player, level);
        if (first) player.sendSystemMessage(Component.translatable("cultivation.grotto.opened", Component.keybind("key.cultivation.grotto")).withStyle(ChatFormatting.AQUA));
    }

    private static void leave(ServerPlayer player) {
        var server = player.level().getServer();
        prepare(player);
        var spot = player.getAttachedOrElse(WAY_BACK, WayBack.NONE).of(Avatar.active(player)).orElse(null);
        ServerLevel level = spot == null ? null : server.getLevel(spot.dimension());
        var instead = level == null ? null : SecretRealms.refuge(server, spot.dimension(), spot.position(), spot.age());
        if (instead != null) {
            player.teleportTo(instead.level(), instead.at().x, instead.at().y, instead.at().z, Set.of(), instead.yaw(), 0, true);
            player.sendOverlayMessage(Component.translatable("cultivation.gate.was_reopened"));
        } else if (level == null) {
            // Nobody knows where this player came from, or that world is gone: the world's spawn.
            player.teleport(TeleportTransition.createDefault(player, TeleportTransition.DO_NOTHING));
        } else {
            Vec3 at = spot.position();
            player.teleportTo(level, at.x, at.y, at.z, Set.of(), spot.yaw(), spot.pitch(), true);
            // Whoever came by array stands on its plate again: that must not send them straight back in.
            ArrayTravel.arrived(player);
        }
        arrive(player);
    }

    /** Call before a player goes into the grotto from outside, by whatever way. */
    public static void remember(ServerPlayer player) {
        if (in(player.level())) return;
        var spot = new WayBack.Spot(player.level().dimension(), player.position(), player.getYRot(), player.getXRot(), SecretRealms.age(player.level(), player.position()));
        player.setAttached(WAY_BACK, player.getAttachedOrElse(WAY_BACK, WayBack.NONE).with(Avatar.active(player), spot));
    }

    private static void prepare(ServerPlayer player) {
        puff(player);
        // Swords, summons and spells stay behind; end them properly.
        Cultivations.stopArts(player);
        player.stopRiding();
    }

    private static void arrive(ServerPlayer player) {
        SafeFall.grant(player);
        puff(player);
    }

    private static void puff(ServerPlayer player) {
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 1, player.getZ(), 30, 0.4, 0.7, 0.4, 0.03);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.4f);
    }

    /** To the middle of the player's own island, which is built on the first visit. */
    private static void toCentre(ServerPlayer player, ServerLevel level) {
        var store = GrottoStore.get(level.getServer());
        Plot plot = store.claim(player.getUUID());
        if (plot.half() < Plot.half(1)) {
            for (int ring = plot.half() + 1; ring <= Plot.half(1); ring++) Island.ring(level, plot, ring, Plot.half(1));
            if (plot.half() == 0) Island.scenery(level, plot);
            plot = store.put(player.getUUID(), plot.withHalf(Plot.half(1)));
        }
        Vec3 at = landing(level, plot, player);
        player.teleportTo(level, at.x, at.y, at.z, Set.of(), player.getYRot(), player.getXRot(), true);
        player.setDeltaMovement(Vec3.ZERO);
        arrive(player);
    }

    /** Somewhere to stand as close to the centre as possible, whatever has been built or dug there. */
    private static Vec3 landing(ServerLevel level, Plot plot, ServerPlayer player) {
        BlockPos centre = plot.centre();
        for (int ring = 1; ring <= Plot.half(1); ring++)
            for (int dx = -ring; dx < ring; dx++) for (int dz = -ring; dz < ring; dz++) {
                if (Plot.ring(dx, dz) != ring) continue;
                for (int y = Plot.GROUND + 1; y < level.getMaxY() - 2; y++) {
                    BlockPos feet = new BlockPos(centre.getX() + dx, y, centre.getZ() + dz);
                    // Above the highest block there is nothing left to stand on.
                    if (y > level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, feet.getX(), feet.getZ())) break;
                    if (free(level, feet, player)) return Vec3.atBottomCenterOf(feet);
                }
            }
        // Nothing left of the middle: one block to stand on.
        level.setBlock(centre, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        return Vec3.atBottomCenterOf(centre.above());
    }

    private static boolean free(ServerLevel level, BlockPos feet, ServerPlayer player) {
        return level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
            && level.getFluidState(feet).isEmpty() && level.getFluidState(feet.above()).isEmpty()
            && level.noCollision(player.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(Vec3.atBottomCenterOf(feet)));
    }

    // --- every tick

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.getLevel(DIMENSION);
        if (level == null || level.players().isEmpty()) return;
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (!player.isAlive()) continue;
            Plot plot = plot(player);
            if (server.getTickCount() % RING_TICKS == 0 && plot != null && plot.half() >= Plot.half(1) && plot.half() < worth(player) && plot.owns(player.getX(), player.getZ())) {
                int ring = plot.half() + 1;
                Island.ring(level, plot, ring, worth(player));
                plot = GrottoStore.get(server).put(player.getUUID(), plot.withHalf(ring));
            }
            keepHome(level, player, plot);
        }
    }

    /** Nobody leaves their island by foot, by air or by falling, and nobody but an operator is on somebody else's. */
    private static void keepHome(ServerLevel level, ServerPlayer player, @Nullable Plot plot) {
        if (plot == null || !plot.owns(player.getX(), player.getZ())) {
            if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) return;
            Cultivations.stopArts(player);
            player.stopRiding();
            if (plot != null || worth(player) > 0) toCentre(player, level);
            else leave(player);
            player.sendOverlayMessage(Component.translatable("cultivation.grotto.not_yours"));
            return;
        }
        if (player.getY() < level.getMinY()) {
            player.stopRiding();
            toCentre(player, level);
            return;
        }
        double x = Plot.inside(player.getX(), plot.x(), plot.half()), z = Plot.inside(player.getZ(), plot.z(), plot.half());
        if (x == player.getX() && z == player.getZ()) return;
        player.stopRiding();
        // A little further in than the border, or the next step would touch it again.
        x -= Math.signum(player.getX() - x);
        z -= Math.signum(player.getZ() - z);
        player.teleportTo(level, x, player.getY(), z, Set.of(), player.getYRot(), player.getXRot(), false);
        player.sendOverlayMessage(Component.translatable("cultivation.grotto.border"));
    }

    // --- teleport arrays

    /** Whether an array may show this place to the player and take them there: arrays on an island answer its owner only, and none leads into a secret realm. */
    public static boolean reachable(ServerPlayer player, GlobalPos to) {
        if (to.dimension() == SecretRealms.DIMENSION) return false;
        if (to.dimension() != DIMENSION) return true;
        Plot plot = plot(player);
        return plot != null && plot.owns(to.pos().getX(), to.pos().getZ());
    }

    /** Called when a realm is reached: from foundation on there is a grotto to open. */
    public static void tell(ServerPlayer player) {
        if (worth(player) > 0 && plot(player) == null)
            player.sendSystemMessage(Component.translatable("cultivation.grotto.can_open", Component.keybind("key.cultivation.grotto")).withStyle(ChatFormatting.AQUA));
    }
}
