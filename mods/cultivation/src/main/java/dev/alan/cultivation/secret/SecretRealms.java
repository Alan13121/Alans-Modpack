package dev.alan.cultivation.secret;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.SafeFall;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.grotto.Plot;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.SoulWalk;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The secret realms: one behind every gate that has been opened, all in one dimension, far from each other. */
public final class SecretRealms {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, CultivationMod.id("secret_realm"));
    /** Whoever and whatever falls below this is brought back to the entrance. */
    public static final int ABYSS = 40;
    /** Ticks someone has to be out of a vortex before it takes them again. */
    private static final int STEP_OUT = 10;

    private static final AttachmentType<Visit> VISIT = AttachmentRegistry.create(CultivationMod.id("secret_visit"), b -> b.persistent(Visit.CODEC));

    private static final Map<Integer, RealmBuilder> BUILDING = new HashMap<>();
    /** Realms with someone in them. */
    private static final Map<Integer, RealmLife> ALIVE = new HashMap<>();
    /** Who touched a vortex in this tick, and where. */
    private static final Map<UUID, BlockPos> TOUCHED = new HashMap<>();
    /** When someone was last in a vortex that had already done its work. */
    private static final Map<UUID, Long> THROUGH = new HashMap<>();
    private SecretRealms() {}

    /** Loads the class, and with it the attachment. */
    static void register() {}

    public static boolean in(Level level) { return level.dimension() == DIMENSION; }

    public static @Nullable SecretRealm realm(MinecraftServer server, int index) { return RealmStore.get(server).realm(index); }

    /** The realm on whose land this place is; null everywhere else. */
    public static @Nullable SecretRealm at(ServerLevel level, double x, double z) { return in(level) ? realm(level.getServer(), Plot.indexAt(x, z)) : null; }

    /** What a realm is called: its grade and its scenery. */
    public static MutableComponent name(Element element, int grade) {
        return Component.translatable("cultivation.secret.name", BeastGrade.name(grade), Component.translatable("cultivation.secret.land." + element.getSerializedName()));
    }

    /** Everybody who is in a realm right now. */
    public static List<ServerPlayer> inside(MinecraftServer server, int index) {
        ServerLevel level = server.getLevel(DIMENSION);
        return level == null || index < 0 ? List.of() : level.players().stream().filter(p -> !p.isSpectator() && Plot.indexAt(p.getX(), p.getZ()) == index).toList();
    }

    /** Whether someone is in there, which is what this player is told then. */
    static boolean occupied(ServerPlayer player, int index, String message) {
        var occupants = occupants(player.level().getServer(), index, message);
        if (occupants != null) player.sendOverlayMessage(occupants);
        return occupants != null;
    }

    /** The message with the names of everybody who is in there; null when nobody is. */
    private static @Nullable Component occupants(MinecraftServer server, int index, String message) {
        var inside = inside(server, index);
        return inside.isEmpty() ? null : Component.translatable(message, inside.stream().map(p -> p.getGameProfile().name()).collect(Collectors.joining(", ")));
    }

    static float progress(MinecraftServer server, SecretRealm realm) {
        var builder = BUILDING.get(realm.index());
        return realm.built() ? 1 : builder == null ? 0 : builder.progress();
    }

    // --- gates

    /** Opens a gate for the first time, or gives it an entirely new realm. Without an element or a trial it is left to chance. */
    public static boolean open(ServerPlayer player, GateCoreBlockEntity core, int grade, @Nullable Element element, @Nullable Trial trial) {
        var server = player.level().getServer();
        if (occupied(player, core.realm(), "cultivation.gate.no_reopening")) return false;
        var random = player.getRandom();
        renew(server, core, random.nextLong(), element == null ? Element.values()[random.nextInt(Element.values().length)] : element, grade,
            trial == null ? Trial.values()[random.nextInt(Trial.values().length)] : trial);
        var pos = core.getBlockPos();
        core.getLevel().playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.6f, 1.4f);
        return true;
    }

    /** For testing: the gate at hand, or else a new one six blocks ahead, with exactly this realm. @return why it could not be done, null when it was */
    public static @Nullable Component command(ServerPlayer player, Element element, int grade, Trial trial) {
        ServerLevel level = player.level();
        var core = nearestCore(level, player.blockPosition(), 16);
        if (core == null) {
            Direction facing = player.getDirection();
            BlockPos base = player.blockPosition().relative(facing, 6);
            for (int up = 0; up < 8 && !GateShape.fits(level, base, facing); up++) base = base.above();
            if (!GateShape.fits(level, base, facing)) return Component.translatable("cultivation.gate.no_room", GateShape.WIDTH, GateShape.HEIGHT, GateShape.DEPTH);
            core = GateCoreItem.raise(level, base, facing, null);
        }
        var occupants = occupants(level.getServer(), core.realm(), "cultivation.gate.no_reopening");
        if (occupants == null) open(player, core, grade, element, trial);
        return occupants;
    }

    /** The same with nothing left to chance. */
    public static SecretRealm renew(MinecraftServer server, GateCoreBlockEntity core, long seed, Element element, int grade, Trial trial) {
        var store = RealmStore.get(server);
        var old = store.realm(core.realm());
        var realm = store.put((old == null ? new SecretRealm(store.next(), 0, seed, element, grade, trial, false, false, false, Optional.empty(), false) : old)
            .anew(seed, element, grade, trial).withGate(core.gate()));
        core.setRealm(realm.index());
        dress(core, realm);
        end(realm.index());
        BUILDING.remove(realm.index());
        build(server, realm);
        return realm;
    }

    private static void build(MinecraftServer server, SecretRealm realm) {
        ServerLevel level = server.getLevel(DIMENSION);
        if (level != null) BUILDING.computeIfAbsent(realm.index(), i -> new RealmBuilder(level, realm));
    }

    /** Joins a gate that has just been put up to the realm it had before. */
    static void hang(ServerLevel level, GateCoreBlockEntity core, int index) {
        var store = RealmStore.get(level.getServer());
        var realm = store.realm(index);
        if (realm == null) return;
        core.setRealm(index);
        dress(core, store.put(realm.withGate(core.gate())));
    }

    /** A gate is gone. Its realm waits for another. */
    static void unhinge(ServerLevel level, int index, BlockPos base) {
        var store = RealmStore.get(level.getServer());
        var realm = store.realm(index);
        if (realm != null && realm.gate().filter(g -> g.pos().dimension() == level.dimension() && g.pos().pos().equals(base)).isPresent()) store.put(realm.withoutGate());
    }

    /** Core and vortex show what lies behind them. */
    private static void dress(GateCoreBlockEntity core, SecretRealm realm) {
        var level = core.getLevel();
        level.setBlock(core.getBlockPos(), core.getBlockState().setValue(GateCoreBlock.OPEN, true).setValue(GateCoreBlock.ELEMENT, realm.element()).setValue(GateCoreBlock.GRADE, realm.grade()), Block.UPDATE_ALL);
        GateShape.fill(level, core.base(), core.facing(), realm.element());
    }

    /** The core of the gate nearest to a place, at most this far away; null when there is none. */
    public static @Nullable GateCoreBlockEntity nearestCore(ServerLevel level, BlockPos at, int reach) {
        // Nearest first.
        for (BlockPos pos : BlockPos.withinManhattan(at, reach))
            if (level.getBlockState(pos).is(SecretContent.GATE_CORE) && level.getBlockEntity(pos) instanceof GateCoreBlockEntity core) return core;
        return null;
    }

    // --- in and out

    /** Called by the vortex while a player is in it. What follows has to wait until the player has finished moving. */
    /** Whether someone stands in the thunder pool or walks the sword gallery right now: nothing may carry them through. */
    public static boolean trying(ServerPlayer player) {
        if (!in(player.level())) return false;
        for (var life : ALIVE.values()) if (life.trial() != null && life.trial().holds(player)) return true;
        return false;
    }

    static void touch(ServerPlayer player, BlockPos pos) { if (player.isAlive() && !player.isSpectator() && !SoulWalk.away(player)) TOUCHED.put(player.getUUID(), pos.immutable()); }

    private static void through(ServerPlayer player, BlockPos pos) {
        long now = player.level().getServer().getTickCount();
        Long last = THROUGH.get(player.getUUID());
        if (last != null && now - last < STEP_OUT) {
            THROUGH.put(player.getUUID(), now);
            return;
        }
        var server = player.level().getServer();
        SecretRealm realm;
        if (in(player.level())) realm = at(player.level(), player.getX(), player.getZ());
        else {
            var core = nearestCore(player.level(), pos.above(2), 2);
            realm = core == null ? null : realm(server, core.realm());
        }
        if (realm == null) return;
        if (Tribulations.active(player)) {
            player.sendOverlayMessage(Component.translatable("cultivation.gate.busy"));
            return;
        }
        if (in(player.level())) exit(player, realm);
        else if (!realm.built()) {
            // Also after the game was closed while it was being built.
            build(server, realm);
            player.sendOverlayMessage(Component.translatable("cultivation.gate.forming", (int) (progress(server, realm) * 100)));
        } else enter(player, realm);
    }

    public static void enter(ServerPlayer player, SecretRealm realm) {
        leaveBehind(player);
        toEntrance(player, realm);
        player.sendOverlayMessage(name(realm.element(), realm.grade()).withColor(realm.element().color));
        Guide.grant(player, "ch7/secret_realm");
    }

    /** To the place where one arrives, in whatever part of the dimension or outside of it. */
    private static void toEntrance(ServerPlayer player, SecretRealm realm) {
        ServerLevel level = player.level().getServer().getLevel(DIMENSION);
        Isle isle = realm.layout().entrance();
        BlockPos at = realm.world(RealmTerrain.arrival(isle));
        float yaw = Direction.getApproximateNearest(isle.dx(), 0, isle.dz()).toYRot();
        arrive(player, level, Vec3.atBottomCenterOf(at), yaw);
        player.setAttached(VISIT, new Visit(realm.index(), realm.age()));
    }

    /** Out through the gate, or to where it last stood. */
    public static void exit(ServerPlayer player, SecretRealm realm) {
        leaveBehind(player);
        var place = outside(player.level().getServer(), realm);
        if (place == null) {
            player.teleport(TeleportTransition.createDefault(player, TeleportTransition.DO_NOTHING));
            SafeFall.grant(player);
        } else arrive(player, place.level(), place.at(), place.yaw());
    }

    /** Somewhere to be. */
    public record Place(ServerLevel level, Vec3 at, float yaw) {}

    /** Beside the gate of a realm; null when it never had one or that world is gone. */
    private static @Nullable Place outside(MinecraftServer server, SecretRealm realm) {
        var gate = realm.gate().orElse(null);
        ServerLevel level = gate == null ? null : server.getLevel(gate.pos().dimension());
        if (level == null) return null;
        BlockPos base = gate.pos().pos();
        Direction facing = gate.facing();
        for (int away = 2; away <= 5; away++) for (int side : new int[] {-1, 1}) for (int right : new int[] {0, -1, 1, -2, 2}) for (int up : new int[] {0, 1, -1, 2, -2, -3}) {
            BlockPos at = base.relative(facing, away * side).relative(facing.getClockWise(), right).above(up);
            if (level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP) && level.getFluidState(at).isEmpty()
                && level.noCollision(net.minecraft.world.entity.EntityTypes.PLAYER.getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(at))))
                return new Place(level, Vec3.atBottomCenterOf(at), (side < 0 ? facing.getOpposite() : facing).toYRot());
        }
        // A gate in mid-air or walled in: in the doorway, which does not take anyone in again before they have stepped out.
        return new Place(level, Vec3.atBottomCenterOf(base.above()), facing.getOpposite().toYRot());
    }

    /** Swords, summons and spells stay behind; end them properly. */
    private static void leaveBehind(ServerPlayer player) {
        puff(player);
        Cultivations.stopArts(player);
        player.stopRiding();
    }

    private static void arrive(ServerPlayer player, ServerLevel level, Vec3 at, float yaw) {
        player.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 0, true);
        player.setDeltaMovement(Vec3.ZERO);
        SafeFall.grant(player);
        THROUGH.put(player.getUUID(), (long) level.getServer().getTickCount());
        puff(player);
    }

    private static void puff(ServerPlayer player) {
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 1, player.getZ(), 30, 0.4, 0.7, 0.4, 0.03);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.7f, 0.8f);
    }

    // --- coming back after a while

    /** Which of the realms of a gate a place belongs to; 0 outside the dimension. To be remembered together with the place. */
    public static int age(ServerLevel level, Vec3 at) {
        var realm = at(level, at.x, at.z);
        return realm == null ? 0 : realm.age();
    }

    /** Where to go instead of a remembered place when the realm it was in is no longer there; null when nothing has changed. */
    public static @Nullable Place refuge(MinecraftServer server, ResourceKey<Level> dimension, Vec3 at, int age) {
        if (dimension != DIMENSION) return null;
        var realm = realm(server, Plot.indexAt(at.x, at.z));
        if (realm != null && realm.age() == age && realm.built()) return null;
        var place = realm == null ? null : outside(server, realm);
        if (place != null) return place;
        var spawn = server.getRespawnData();
        ServerLevel level = server.getLevel(spawn.dimension());
        return new Place(level == null ? server.overworld() : level, Vec3.atBottomCenterOf(spawn.pos()), 0);
    }

    /** Someone logs in where they logged out: the realm may be another by now, or its gate may have been taken away. */
    public static void joined(ServerPlayer player) {
        if (!in(player.level())) return;
        var realm = at(player.level(), player.getX(), player.getZ());
        var visit = player.getAttached(VISIT);
        if (realm == null) {
            player.teleport(TeleportTransition.createDefault(player, TeleportTransition.DO_NOTHING));
            SafeFall.grant(player);
        } else if (!realm.built() || !realm.standing() || visit != null && (visit.realm() != realm.index() || visit.age() != realm.age())) {
            exit(player, realm);
            player.sendSystemMessage(Component.translatable(realm.standing() ? "cultivation.gate.was_reopened" : "cultivation.gate.was_moved"));
        }
    }

    // --- every tick

    public static void tick(MinecraftServer server) {
        for (var entry : List.copyOf(BUILDING.entrySet())) {
            entry.getValue().tick();
            if (!entry.getValue().done()) continue;
            BUILDING.remove(entry.getKey());
            var realm = realm(server, entry.getKey());
            if (realm != null) RealmStore.get(server).put(realm.finished());
        }
        if (!TOUCHED.isEmpty()) {
            var touched = Map.copyOf(TOUCHED);
            TOUCHED.clear();
            touched.forEach((id, pos) -> {
                var player = server.getPlayerList().getPlayer(id);
                if (player != null) through(player, pos);
            });
        }
        RealmRewards.tick(server);
        ServerLevel level = server.getLevel(DIMENSION);
        if (level == null) return;
        for (ServerPlayer player : List.copyOf(level.players())) if (player.isAlive() && !player.isSpectator()) guard(level, player);
        for (ServerPlayer player : level.players()) {
            var realm = player.isSpectator() ? null : at(level, player.getX(), player.getZ());
            if (realm != null && realm.built()) ALIVE.computeIfAbsent(realm.index(), i -> new RealmLife(level, realm.index()));
        }
        for (var life : List.copyOf(ALIVE.values())) if (inside(server, life.index()).isEmpty()) end(life.index()); else life.tick();
    }

    private static void end(int index) {
        var life = ALIVE.remove(index);
        if (life != null) life.end();
    }

    static void useStele(ServerPlayer player) {
        var life = in(player.level()) ? ALIVE.get(Plot.indexAt(player.getX(), player.getZ())) : null;
        if (life != null) life.useStele(player);
    }

    /** The king of a realm has been defeated: it will not come back before the gate is opened anew. */
    public static void kingFell(ServerLevel level, Beast king) {
        var realm = at(level, king.getX(), king.getZ());
        if (realm == null) return;
        RealmStore.get(level.getServer()).put(realm.withKingDead());
        for (ServerPlayer player : inside(level.getServer(), realm.index()))
            player.sendSystemMessage(Component.translatable("cultivation.secret.king_fell", king.getDisplayName()).withStyle(ChatFormatting.GOLD));
    }

    /** How many rewards still wait for someone. */
    public static int owed(MinecraftServer server, UUID player) { return (int) RealmStore.get(server).owed().stream().filter(o -> o.player().equals(player)).count(); }

    /** Nobody falls out of a realm or strays from it. */
    private static void guard(ServerLevel level, ServerPlayer player) {
        var realm = at(level, player.getX(), player.getZ());
        if (realm == null || !realm.built()) {
            if (realm != null) exit(player, realm);
            else player.teleport(TeleportTransition.createDefault(player, TeleportTransition.DO_NOTHING));
            return;
        }
        var visit = new Visit(realm.index(), realm.age());
        if (!visit.equals(player.getAttached(VISIT))) player.setAttached(VISIT, visit);
        if (player.getY() < ABYSS) {
            leaveBehind(player);
            toEntrance(player, realm);
            return;
        }
        var plot = realm.plot();
        double x = Math.clamp(player.getX(), plot.x() - RealmLayout.HALF, plot.x() + RealmLayout.HALF), z = Math.clamp(player.getZ(), plot.z() - RealmLayout.HALF, plot.z() + RealmLayout.HALF);
        if (x == player.getX() && z == player.getZ()) return;
        player.stopRiding();
        // A little further in than the border, or the next step would touch it again.
        player.teleportTo(level, x - Math.signum(player.getX() - x), player.getY(), z - Math.signum(player.getZ() - z), Set.of(), player.getYRot(), player.getXRot(), false);
        player.sendOverlayMessage(Component.translatable("cultivation.secret.border"));
    }

    /** Things that fall out of a realm land at its entrance. */
    public static void catchFalling(Entity entity) {
        if (entity.getY() >= ABYSS || !(entity.level() instanceof ServerLevel level) || !in(level)) return;
        var realm = at(level, entity.getX(), entity.getZ());
        if (realm == null || !realm.built()) return;
        var at = Vec3.atBottomCenterOf(realm.world(RealmTerrain.arrival(realm.layout().entrance())));
        entity.setDeltaMovement(Vec3.ZERO);
        entity.teleportTo(at.x, at.y + 0.2, at.z);
    }

    public static void clear() {
        BUILDING.clear();
        ALIVE.clear();
        TOUCHED.clear();
        THROUGH.clear();
        ThunderPool.clear();
    }
}
