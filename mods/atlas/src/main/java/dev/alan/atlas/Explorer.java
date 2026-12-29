package dev.alan.atlas;

import dev.alan.atlas.api.AtlasPlugin;
import dev.alan.atlas.map.Place;
import dev.alan.atlas.map.PlaceKind;
import dev.alan.atlas.map.Places;
import dev.alan.atlas.map.WorldKind;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jspecify.annotations.Nullable;

/** Notices the places players come close to. Only ever looks into chunks that are loaded anyway. */
public final class Explorer {
    /** How close one has to come, and how many ticks pass until it looks again. */
    public static final int REACH = 48, EVERY = 20;
    /** Ticks from one player's turn to the next one's: twenty players each have a tick of their own. */
    private static final int STAGGER = 7;
    static final int QUEST_KINDS = 5;

    /** Where a player is who is in a world that will be another one next time. Not saved. */
    private record Visit(ResourceKey<Level> dimension, Places places) {}
    private static final Map<UUID, Visit> VISITS = new HashMap<>();
    private static @Nullable Map<Structure, PlaceKind> buildings;
    /** For the measurements in the game tests. */
    private static long time, worst;
    private static int looks;

    private Explorer() {}

    static TagKey<Structure> tag(PlaceKind kind) { return TagKey.create(Registries.STRUCTURE, AtlasMod.id(kind.id())); }

    static void clear() {
        VISITS.clear();
        buildings = null;
    }

    /** The tags may say something else now. */
    static void reloaded() { buildings = null; }

    static boolean listens(ServerPlayer player) { return ServerPlayNetworking.canSend(player, AtlasPayloads.Found.TYPE); }

    static void tick(MinecraftServer server) {
        int turn = 0;
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            left(player);
            if ((server.getTickCount() + STAGGER * turn++) % EVERY != 0 || !player.isAlive() || !listens(player)) continue;
            long start = System.nanoTime();
            look(player);
            long took = System.nanoTime() - start;
            time += took;
            worst = Math.max(worst, took);
            looks++;
        }
    }

    /** What was in a passing world is gone as soon as its visitor is. */
    private static void left(ServerPlayer player) {
        var visit = VISITS.get(player.getUUID());
        if (visit == null || visit.dimension == player.level().dimension()) return;
        VISITS.remove(player.getUUID());
        if (listens(player)) ServerPlayNetworking.send(player, new AtlasPayloads.Found(visit.dimension, List.of()));
    }

    static void joined(ServerPlayer player) {
        if (!listens(player)) return;
        var explored = PlaceStore.get(player.level().getServer()).of(player.getUUID());
        explored.worlds().forEach((world, places) -> {
            var id = Identifier.tryParse(world);
            if (id != null) ServerPlayNetworking.send(player, new AtlasPayloads.Found(ResourceKey.create(Registries.DIMENSION, id), places.all()));
        });
        quests(player);
    }

    static void leaves(ServerPlayer player) { VISITS.remove(player.getUUID()); }

    private static boolean passing(ServerLevel level) { return kind(level) == WorldKind.PASSING; }

    static WorldKind kind(ServerLevel level) {
        var id = level.dimension().identifier();
        return WorldKind.of(id.getNamespace(), id.getPath(), level.dimensionType().hasCeiling());
    }

    /** What the player has found in the world they are in. */
    public static Places known(ServerPlayer player) {
        var level = player.level();
        if (!passing(level)) return PlaceStore.get(level.getServer()).of(player.getUUID()).in(level.dimension().identifier().toString());
        var visit = VISITS.get(player.getUUID());
        return visit == null || visit.dimension != level.dimension() ? Places.NONE : visit.places;
    }

    private static void remember(ServerPlayer player, Places places) {
        var level = player.level();
        if (passing(level)) VISITS.put(player.getUUID(), new Visit(level.dimension(), places));
        else PlaceStore.get(level.getServer()).change(player.getUUID(), e -> e.with(level.dimension().identifier().toString(), places));
        ServerPlayNetworking.send(player, new AtlasPayloads.Found(level.dimension(), places.all()));
    }

    /** Forgets the places of this world. Those around the player are found again at once. */
    static void forget(ServerPlayer player) { remember(player, Places.NONE); }

    private static void look(ServerPlayer player) {
        var level = player.level();
        Places before = known(player), left = before.without(place -> gone(player, level, place)), after = left;
        var fresh = new ArrayList<Place>();
        around(player, level, fresh::add);
        fresh.removeIf(left::knows);
        for (Place place : fresh) after = after.with(place);
        if (after == before) return;
        remember(player, after);
        if (fresh.isEmpty()) return;
        PlaceStore.get(level.getServer()).change(player.getUUID(), e -> e.learn(fresh));
        tell(player, fresh);
        quests(player);
    }

    private static void tell(ServerPlayer player, List<Place> fresh) {
        // What somebody else has built, or nobody, is news. What one has just put there oneself is not.
        var first = fresh.stream().filter(p -> !p.kind().own()).findFirst().orElse(fresh.getFirst());
        String key = first.kind().own() ? "atlas.message.noted" : "atlas.message.found";
        Component name = Component.translatable(first.kind().translationKey());
        player.sendOverlayMessage(fresh.size() == 1 ? Component.translatable(key, name) : Component.translatable(key + "_more", name, fresh.size() - 1));
    }

    private static void quests(ServerPlayer player) {
        var kinds = PlaceStore.get(player.level().getServer()).of(player.getUUID()).kinds();
        if (kinds.size() >= QUEST_KINDS) Guide.grant(player, "ch8/five_places");
        if (kinds.contains(PlaceKind.MONSTER_CITY)) Guide.grant(player, "ch8/monster_city");
    }

    /** How many kinds of places somebody has found, for the quest book. */
    static int kinds(ServerPlayer player) { return PlaceStore.get(player.level().getServer()).of(player.getUUID()).kinds().size(); }

    /** Whether a place is no more. Nobody knows as long as its chunk is not loaded. */
    private static boolean gone(ServerPlayer player, ServerLevel level, Place place) {
        if (place.kind().structure()) return false;
        var chunk = level.getChunkSource().getChunkNow(place.x() >> 4, place.z() >> 4);
        if (chunk == null) return false;
        var block = chunk.getBlockEntities().get(new BlockPos(place.x(), place.y(), place.z()));
        return block == null || judge(player, block) != place.kind();
    }

    @SuppressWarnings("unchecked") private static @Nullable PlaceKind judge(ServerPlayer player, BlockEntity block) {
        var judge = (AtlasPlugin.Judge<BlockEntity>) Plugins.get().judges.get(block.getType());
        return judge == null || block.isRemoved() ? null : judge.kind(player, block);
    }

    private static void around(ServerPlayer player, ServerLevel level, Consumer<Place> out) {
        BlockPos at = player.blockPosition();
        var seen = new HashMap<Structure, LongSet>();
        for (int z = at.getZ() - REACH >> 4; z <= at.getZ() + REACH >> 4; z++) for (int x = at.getX() - REACH >> 4; x <= at.getX() + REACH >> 4; x++) {
            var chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            for (BlockEntity block : chunk.getBlockEntities().values()) {
                BlockPos pos = block.getBlockPos();
                if (!pos.closerThan(at, REACH)) continue;
                var kind = judge(player, block);
                if (kind != null) out.accept(new Place(kind, pos.getX(), pos.getY(), pos.getZ()));
            }
            chunk.getAllReferences().forEach((structure, starts) -> {
                var kind = building(level, structure);
                if (kind == null) return;
                for (long start : starts) if (seen.computeIfAbsent(structure, s -> new LongOpenHashSet()).add(start)) building(level, structure, kind, start, at, out);
            });
        }
    }

    private static @Nullable PlaceKind building(ServerLevel level, Structure structure) {
        if (buildings == null) {
            buildings = new IdentityHashMap<>();
            var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
            for (PlaceKind kind : PlaceKind.values()) if (kind.structure())
                for (var holder : registry.getTagOrEmpty(tag(kind))) buildings.putIfAbsent(holder.value(), kind);
        }
        var kind = buildings.get(structure);
        // Elsewhere there is one below every other hill.
        return kind == PlaceKind.MINESHAFT && !level.dimension().identifier().getNamespace().equals("mineworld") ? null : kind;
    }

    /** A building is as close as its closest room. Where its first chunk is not loaded nobody knows its rooms: it is found when that one is. */
    private static void building(ServerLevel level, Structure structure, PlaceKind kind, long at, BlockPos near, Consumer<Place> out) {
        var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(at), ChunkPos.getZ(at));
        StructureStart start = chunk == null ? null : chunk.getStartForStructure(structure);
        if (start == null || !start.isValid()) return;
        for (var piece : start.getPieces()) if (distance(piece.getBoundingBox(), near) <= REACH) {
            BlockPos middle = start.getBoundingBox().getCenter();
            out.accept(new Place(kind, middle.getX(), middle.getY(), middle.getZ()));
            return;
        }
    }

    private static double distance(BoundingBox box, BlockPos at) {
        double x = Math.max(0, Math.max(box.minX() - at.getX(), at.getX() - box.maxX())), y = Math.max(0, Math.max(box.minY() - at.getY(), at.getY() - box.maxY())),
            z = Math.max(0, Math.max(box.minZ() - at.getZ(), at.getZ() - box.maxZ()));
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** Since the last call: how often it looked around, and the mean and the longest time in milliseconds. */
    public static double[] cost() {
        var out = new double[] {looks, looks == 0 ? 0 : time / 1e6 / looks, worst / 1e6};
        time = worst = 0;
        looks = 0;
        return out;
    }
}
