package dev.alan.cultivation.array;

import dev.alan.cultivation.pet.Pets;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.tribulation.Tribulations;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Teleport arrays: which there are, which can be joined, and the journey itself. */
public final class ArrayTravel {
    /** Another teleport array. */
    public record Place(GlobalPos pos, int star) {
        static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(GlobalPos.CODEC.fieldOf("pos").forGetter(Place::pos),
            Codec.INT.fieldOf("star").forGetter(Place::star)).apply(i, Place::new));
        public static final StreamCodec<ByteBuf, Place> STREAM_CODEC = StreamCodec.composite(GlobalPos.STREAM_CODEC, Place::pos, ByteBufCodecs.VAR_INT, Place::star, Place::new);
    }

    /** Saved with the world, so that arrays in chunks that are not loaded can be chosen as well. */
    static final class Places extends SavedData {
        private static final Codec<Places> CODEC = Place.CODEC.listOf().xmap(Places::new, p -> p.stars.entrySet().stream().map(e -> new Place(e.getKey(), e.getValue())).toList());
        private static final SavedDataType<Places> TYPE = new SavedDataType<>(CultivationMod.id("teleport_arrays"), () -> new Places(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
        private final Map<GlobalPos, Integer> stars = new LinkedHashMap<>();

        private Places(List<Place> places) { for (Place place : places) stars.put(place.pos, place.star); }

        static Places get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

        void put(GlobalPos pos, int star) {
            Integer before = stars.put(pos, star);
            if (before == null || before != star) setDirty();
        }

        void remove(GlobalPos pos) { if (stars.remove(pos) != null) setDirty(); }
    }

    private ArrayTravel() {}

    static GlobalPos where(ArrayBlockEntity array) { return GlobalPos.of(array.getLevel().dimension(), array.getBlockPos()); }

    /** Where this array can lead the player: this dimension first, then by distance. */
    static List<Place> destinations(ArrayBlockEntity array, ServerPlayer player) {
        var out = new ArrayList<Place>();
        if (!array.running(ArrayType.TELEPORT) || !(array.getLevel() instanceof ServerLevel level)) return out;
        GlobalPos here = where(array);
        Places.get(level.getServer()).stars.forEach((pos, star) -> { if (!pos.equals(here) && Grottos.reachable(player, pos) && reaches(array, pos, star)) out.add(new Place(pos, star)); });
        out.sort(Comparator.<Place, Boolean>comparing(p -> !p.pos.dimension().equals(here.dimension())).thenComparingDouble(p -> p.pos.pos().distSqr(here.pos())));
        return out;
    }

    private static boolean reaches(ArrayBlockEntity array, GlobalPos to, int star) {
        return ArrayType.reaches(array.star(), star, to.dimension().equals(array.getLevel().dimension()), Math.sqrt(to.pos().distSqr(array.getBlockPos())));
    }

    /** Joins two arrays both ways. */
    static void join(ArrayBlockEntity array, GlobalPos to) {
        array.setTarget(to);
        ArrayBlockEntity other = arrive(array, to);
        if (other != null) other.setTarget(where(array));
    }

    /** The array on the other side if it runs; loads its chunk. */
    private static @org.jspecify.annotations.Nullable ArrayBlockEntity arrive(ArrayBlockEntity array, GlobalPos to) {
        ServerLevel level = array.getLevel().getServer().getLevel(to.dimension());
        return level != null && level.getBlockEntity(to.pos()) instanceof ArrayBlockEntity other && other.running(ArrayType.TELEPORT) ? other : null;
    }

    static boolean onPlate(ArrayBlockEntity array, ServerPlayer player) {
        BlockPos pos = array.getBlockPos();
        return player.level() == array.getLevel() && new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 2, pos.getZ() + 1).intersects(Pets.space(player));
    }

    static void tick(ServerLevel level, ArrayBlockEntity array, long time) {
        if (time % 20 == 0) Places.get(level.getServer()).put(where(array), array.star());
        if (time % 2 != 0) return;
        var present = new HashSet<UUID>();
        for (ServerPlayer player : List.copyOf(level.players())) {
            if (player.isSpectator() || !player.isAlive() || !onPlate(array, player)) continue;
            present.add(player.getUUID());
            if (!array.standing.add(player.getUUID()) || player.isShiftKeyDown()) continue;
            if (array.star() >= ArrayType.CHOOSES) ArrayMenu.open(player, array);
            else if (array.target() != null && send(array, player, array.target())) return;
        }
        array.standing.retainAll(present);
    }

    static boolean send(ArrayBlockEntity array, ServerPlayer player, GlobalPos to) {
        // Neither in nor out of a grotto under the lightning. A joined array remembers where it leads, so whoever steps on is asked again.
        if (Tribulations.active(player) && (Grottos.in(array.getLevel()) || to.dimension() == Grottos.DIMENSION)) {
            player.sendOverlayMessage(Component.translatable("cultivation.grotto.busy"));
            return false;
        }
        ArrayBlockEntity other = Grottos.reachable(player, to) ? arrive(array, to) : null;
        if (other == null || !reaches(array, to, other.star())) {
            player.sendOverlayMessage(Component.translatable("cultivation.array.no_answer"));
            return false;
        }
        // Whoever arrives stands on the other plate: that must not send them straight back.
        other.standing.add(player.getUUID());
        puff(player);
        var level = (ServerLevel) other.getLevel();
        if (Grottos.in(level)) Grottos.remember(player);
        player.teleport(new TeleportTransition(level, Vec3.atBottomCenterOf(to.pos()).add(0, 0.125, 0), Vec3.ZERO, player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
        puff(player);
        return true;
    }

    /** Someone was put on a plate by other means: it only sends them on after they stepped off. */
    public static void arrived(ServerPlayer player) {
        if (player.level().getBlockEntity(player.blockPosition()) instanceof ArrayBlockEntity array) array.standing.add(player.getUUID());
    }

    private static void puff(ServerPlayer player) {
        player.level().sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1, player.getZ(), 60, 0.4, 0.8, 0.4, 0.4);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1f, 1.1f);
    }
}
