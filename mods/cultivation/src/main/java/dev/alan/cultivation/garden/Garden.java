package dev.alan.cultivation.garden;

import net.minecraft.world.level.material.Fluids;
import net.minecraft.core.particles.ParticleTypes;
import java.util.Collection;
import dev.alan.cultivation.array.ArrayType;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.secret.SecretRealms;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Every spirit root that is loaded, how they are planted and dug up, and how much all of them together may do in one tick. */
public final class Garden {
    private static final Map<Level, Map<BlockPos, SpiritRootBlockEntity>> ROOTS = new HashMap<>();
    /** What all roots may do in one tick: looking at a block costs 1, changing one costs {@link #CHANGE}. */
    private static final int EFFORT = 2048;
    static final int CHANGE = 8;
    private static int effort;
    private static boolean drawn;

    /** Ticks in which a second go at a root digs it up, and the pause that tells a new go from a button that was never let go. */
    private static final int SURE = 200, PAUSE = 10;
    private static final Map<UUID, Ask> ASKED = new HashMap<>();
    private Garden() {}

    private static final class Ask {
        final BlockPos pos;
        final long since;
        long refused;
        boolean held = true;

        Ask(BlockPos pos, long now) {
            this.pos = pos;
            since = refused = now;
        }
    }

    static void register() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            if (level.isClientSide()) return InteractionResult.PASS;
            var ask = ASKED.get(player.getUUID());
            if (ask != null && ask.pos.equals(pos)) ask.held = level.getGameTime() - ask.refused <= PAUSE;
            return InteractionResult.PASS;
        });
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> !(state.getBlock() instanceof SpiritRootBlock) || sure(player, level, pos));
    }

    /** Digging up a root takes the whole tree along: the player has to mean it. */
    private static boolean sure(Player player, Level level, BlockPos pos) {
        long now = level.getGameTime();
        var ask = ASKED.get(player.getUUID());
        if (ask != null && ask.pos.equals(pos) && now - ask.since <= SURE && now >= ask.since) {
            if (!ask.held) {
                ASKED.remove(player.getUUID());
                return true;
            }
            ask.refused = now;
        } else ASKED.put(player.getUUID(), new Ask(pos.immutable(), now));
        if (player instanceof ServerPlayer server) server.sendOverlayMessage(Component.translatable("cultivation.garden.dig_again"));
        return false;
    }

    // --- which roots there are

    static void add(ServerLevel level, SpiritRootBlockEntity root) { ROOTS.computeIfAbsent(level, l -> new LinkedHashMap<>()).put(root.getBlockPos(), root); }

    static void remove(ServerLevel level, SpiritRootBlockEntity root) {
        var here = ROOTS.get(level);
        if (here != null) here.remove(root.getBlockPos(), root);
    }

    public static void clear() {
        ROOTS.clear();
        ASKED.clear();
    }

    /** The loaded roots within so many blocks of a place. */
    public static List<SpiritRootBlockEntity> near(Level level, Vec3 place, double range) {
        var out = new ArrayList<SpiritRootBlockEntity>();
        for (var root : ROOTS.getOrDefault(level, Map.of()).values()) if (Vec3.atCenterOf(root.getBlockPos()).distanceToSqr(place) <= range * range) out.add(root);
        return out;
    }

    /** The root that has grown this block, if it is loaded. */
    static @Nullable SpiritRootBlockEntity owner(ServerLevel level, BlockPos pos) {
        for (var root : ROOTS.getOrDefault(level, Map.of()).values()) if (root.owns(pos)) return root;
        return null;
    }

    public static Collection<SpiritRootBlockEntity> roots(Level level) { return ROOTS.getOrDefault(level, Map.of()).values(); }

    /** The jade vase: every plant close by grows a little. */
    public static void water(ServerLevel level, BlockPos middle, int range) {
        for (var root : roots(level)) {
            var pos = root.getBlockPos();
            if (Math.abs(pos.getY() - middle.getY()) > range || Math.hypot(pos.getX() - middle.getX(), pos.getZ() - middle.getZ()) > range || root.growth().stage() == PlantStage.ANCIENT) continue;
            root.give(Feeding.VASE);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 12, 0.5, 0.6, 0.5, 0);
        }
    }

    // --- planting

    /** Why nothing can be planted here, or null. */
    static @Nullable Component problem(ServerLevel level, BlockPos pos, Plant plant) {
        if (SecretRealms.in(level)) return Component.translatable("cultivation.garden.not_in_realm");
        if (plant.floats()) return water(level, pos.below()) ? null : Component.translatable("cultivation.garden.needs_water", Component.translatable(plant.translationKey()));
        return level.getBlockState(pos.below()).is(GardenContent.SOIL) ? null : Component.translatable("cultivation.garden.needs_soil");
    }

    static boolean water(Level level, BlockPos pos) { return level.getFluidState(pos).isSourceOfType(Fluids.WATER) && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(); }

    /** Whether a root could stand here, whatever the ground may be made of. */
    public static boolean room(ServerLevel level, BlockPos pos, Plant plant) { return yields(level.getBlockState(pos)) && !yields(level.getBlockState(pos.below())) && (level.getFluidState(pos.below()).isEmpty() || plant.floats() && water(level, pos.below())); }

    /** Whether only water one block deep keeps a plant from standing here. */
    public static boolean puddle(ServerLevel level, BlockPos pos, Plant plant) {
        return !plant.floats() && yields(level.getBlockState(pos)) && level.getFluidState(pos).isEmpty() && water(level, pos.below()) && level.getBlockState(pos.below(2)).isFaceSturdy(level, pos.below(2), net.minecraft.core.Direction.UP);
    }

    /** Puts a root into the ground; the rest of the tree follows by itself. */
    public static boolean plant(ServerLevel level, BlockPos pos, Plant plant, SpiritTree tree, @Nullable UUID planter) {
        if (SecretRealms.in(level) || !level.setBlock(pos, GardenContent.ROOTS.get(plant).defaultBlockState(), Block.UPDATE_ALL)) return false;
        if (!(level.getBlockEntity(pos) instanceof SpiritRootBlockEntity root)) return false;
        FallenTrees.get(level).forget(pos);
        root.settle(level, tree, planter);
        if (planter != null && level.getServer().getPlayerList().getPlayer(planter) instanceof ServerPlayer player) GardenRecord.planted(player, plant);
        return true;
    }

    /** How fast plants grow here, everything included. */
    static double speed(ServerLevel level, BlockPos pos) {
        int star = star(level, pos);
        return Growth.speed(Grottos.in(level) ? Grottos.GROWTH : 1, star == 0 ? 1 : ArrayType.gather(star));
    }

    static int star(ServerLevel level, BlockPos pos) { return Arrays.star(level, ArrayType.GATHERING, Vec3.atCenterOf(pos)); }

    static MutableComponent name(Plant plant, int days) {
        var name = Component.translatable(plant.translationKey());
        return days >= Growth.MILLENNIUM ? Component.translatable("cultivation.garden.millennium", name) : days >= Growth.CENTURY ? Component.translatable("cultivation.garden.century", name) : name;
    }

    // --- the world

    /** A chunk whose blocks may be changed without loading any other, or null. */
    static @Nullable LevelChunk chunk(ServerLevel level, int x, int z) {
        var chunk = level.getChunkSource().getChunkNow(x, z);
        return chunk != null && chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING) ? chunk : null;
    }

    /** What a growing plant may take the place of: air, grass, and the thin snow that falls on its own leaves. */
    static boolean yields(BlockState state) {
        return state.isAir() || state.is(GardenContent.YIELDS) || state.is(net.minecraft.world.level.block.Blocks.SNOW) && state.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS) == 1;
    }

    // --- every tick

    public static void tick(MinecraftServer server) {
        effort = EFFORT;
        drawn = false;
        if (server.getTickCount() % 20 == 0) for (ServerLevel level : server.getAllLevels()) PlantArts.soothe(level, roots(level));
        Teas.tick(server);
        for (ServerLevel level : server.getAllLevels()) FallenTrees.get(level).tick(level);
    }

    /** Asks for leave to do something. */
    static boolean spend(int cost) {
        if (effort < cost) return false;
        effort -= cost;
        return true;
    }

    static boolean rested() { return effort >= CHANGE; }

    /** Working out a whole tree takes longest: one in each tick. */
    static boolean draw() {
        if (drawn) return false;
        return drawn = true;
    }
}
