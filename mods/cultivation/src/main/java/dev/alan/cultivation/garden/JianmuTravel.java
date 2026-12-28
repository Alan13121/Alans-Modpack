package dev.alan.cultivation.garden;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.pet.Pets;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The jianmu carries people between its foot and its top, and over to any other of its kind in the same world. */
public final class JianmuTravel {
    /** A jianmu one can go to. */
    public record Place(BlockPos pos, PlantStage stage) {
        public static final StreamCodec<ByteBuf, Place> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Place::pos, ByteBufCodecs.fromCodec(PlantStage.CODEC), Place::stage, Place::new);
    }

    /** Saved with the world: most of the time the other tree is not loaded. */
    static final class Places extends SavedData {
        private record Entry(GlobalPos pos, PlantStage stage) {
            static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(GlobalPos.CODEC.fieldOf("pos").forGetter(Entry::pos), PlantStage.CODEC.fieldOf("stage").forGetter(Entry::stage)).apply(i, Entry::new));
        }

        private static final Codec<Places> CODEC = Entry.CODEC.listOf().xmap(Places::new, p -> p.trees.entrySet().stream().map(e -> new Entry(e.getKey(), e.getValue())).toList());
        private static final SavedDataType<Places> TYPE = new SavedDataType<>(CultivationMod.id("jianmus"), () -> new Places(List.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
        private final Map<GlobalPos, PlantStage> trees = new LinkedHashMap<>();

        private Places(List<Entry> entries) { for (Entry entry : entries) trees.put(entry.pos, entry.stage); }
        static Places get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
        void put(GlobalPos pos, PlantStage stage) { if (trees.put(pos, stage) != stage) setDirty(); }
        void remove(GlobalPos pos) { if (trees.remove(pos) != null) setDirty(); }
    }

    /** How close one has to be to the root, or to the middle of the deck. */
    private static final int REACH = 8, DECK = 16;
    private JianmuTravel() {}

    static void note(ServerLevel level, BlockPos pos, PlantStage stage) { if (Jianmu.landing(stage) > 0) Places.get(level.getServer()).put(GlobalPos.of(level.dimension(), pos), stage); }
    static void forget(ServerLevel level, BlockPos pos) { Places.get(level.getServer()).remove(GlobalPos.of(level.dimension(), pos)); }

    /** The other trees of this world that the player may go to, the closest first. */
    public static List<Place> others(ServerPlayer player, BlockPos from) {
        var out = new ArrayList<Place>();
        Places.get(player.level().getServer()).trees.forEach((pos, stage) -> {
            if (pos.dimension() == player.level().dimension() && !pos.pos().equals(from) && Grottos.reachable(player, pos)) out.add(new Place(pos.pos(), stage));
        });
        out.sort(Comparator.comparingDouble(p -> p.pos.distSqr(from)));
        return out;
    }

    /** An empty hand on the root, or on the deck. @return false when this part of the tree carries nobody anywhere */
    static boolean use(ServerPlayer player, SpiritRootBlockEntity root, BlockPos at) {
        int deck = Jianmu.landing(root.shown());
        BlockPos foot = root.getBlockPos();
        boolean top = at.getY() - foot.getY() >= deck - 2;
        if (deck == 0 || !top && !at.equals(foot)) return false;
        var others = others(player, foot);
        if (others.isEmpty()) go(player, foot, !top);
        else ServerPlayNetworking.send(player, new CultivationPayloads.JianmuPlaces(foot, top, others));
        return true;
    }

    /** The player has chosen from the list: the other end of this tree, or the same end of another. */
    public static void choose(ServerPlayer player, BlockPos from, boolean top, BlockPos to) {
        if (!player.isAlive() || player.isSpectator() || !player.level().isLoaded(from) || !(player.level().getBlockEntity(from) instanceof SpiritRootBlockEntity root) || root.plant() != Plant.JIANMU) return;
        int deck = Jianmu.landing(root.shown());
        Vec3 stands = Vec3.atBottomCenterOf(top ? from.above(deck) : from);
        if (deck == 0 || player.position().distanceTo(stands) > (top ? DECK : REACH)) return;
        if (to.equals(from)) go(player, from, !top);
        else if (others(player, from).stream().anyMatch(p -> p.pos.equals(to))) go(player, to, top);
    }

    private static void go(ServerPlayer player, BlockPos to, boolean top) {
        ServerLevel level = player.level();
        // Loads the land over there.
        if (!(level.getBlockEntity(to) instanceof SpiritRootBlockEntity root) || root.plant() != Plant.JIANMU) {
            forget(level, to);
            player.sendOverlayMessage(Component.translatable("cultivation.jianmu.gone"));
            return;
        }
        int deck = Jianmu.landing(root.shown());
        Vec3 spot = top && deck > 0 ? stand(level, player, to.above(deck), 4, 1) : null;
        if (spot == null) spot = stand(level, player, to, 10, 5);
        if (spot == null) {
            player.sendOverlayMessage(Component.translatable("cultivation.jianmu.no_room"));
            return;
        }
        puff(player);
        Pets.dismount(player);
        player.stopRiding();
        player.teleportTo(level, spot.x, spot.y, spot.z, Set.of(), player.getYRot(), player.getXRot(), true);
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        puff(player);
    }

    /** The closest place around here with firm ground, room to stand and nothing that hurts. */
    private static @Nullable Vec3 stand(ServerLevel level, ServerPlayer player, BlockPos middle, int aside, int up) {
        var spots = new ArrayList<BlockPos>();
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-aside, -up, -aside), middle.offset(aside, up, aside))) spots.add(pos.immutable());
        spots.sort(Comparator.comparingDouble(p -> p.distSqr(middle)));
        for (BlockPos feet : spots) if (!feet.equals(middle.below()) && safe(level, player, feet)) return Vec3.atBottomCenterOf(feet);
        return null;
    }

    private static boolean safe(ServerLevel level, ServerPlayer player, BlockPos feet) {
        var ground = level.getBlockState(feet.below());
        if (!ground.isFaceSturdy(level, feet.below(), Direction.UP) || ground.is(Blocks.MAGMA_BLOCK) || ground.is(Blocks.CACTUS)) return false;
        for (BlockPos pos : new BlockPos[] {feet, feet.above()}) if (!level.getFluidState(pos).isEmpty() || level.getBlockState(pos).getBlock() instanceof BaseFireBlock) return false;
        return level.getWorldBorder().isWithinBounds(feet) && level.noCollision(player.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.atBottomCenterOf(feet)));
    }

    private static void puff(ServerPlayer player) {
        player.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1, player.getZ(), 30, 0.4, 0.8, 0.4, 0);
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.5, player.getZ(), 16, 0.4, 0.3, 0.4, 0.03);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.8f, 1.3f);
    }
}
