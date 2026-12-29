package dev.alan.mechanism;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

/** All blueprints of a world, each in a file of its own, and the drawing of new ones. Reading, writing and packing are done beside the game. */
final class Blueprints {
    /** Blocks looked at in one tick by all who are drawing. */
    private static final int CELLS = 16384;
    private static final double FAR = 72;
    /** Blueprints that one player may ask for within a second. */
    private static final int MOST_ASKED = 8;

    private record Drawing(ServerLevel level, BlockPos from, String name, Blueprint.Sketch sketch) {}

    private static final Map<UUID, Drawing> DRAWINGS = new HashMap<>();
    private static final Map<UUID, CompletableFuture<@Nullable Blueprint>> PLANS = new HashMap<>();
    private static final Set<CompletableFuture<?>> WRITING = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Integer> ASKED = new HashMap<>();

    private Blueprints() {}

    /** Before the world is closed: nothing may be on a scroll that is not on the disk. */
    static void finish() { for (var each : List.copyOf(WRITING)) each.join(); }

    static void clear() {
        DRAWINGS.clear();
        PLANS.clear();
        ASKED.clear();
    }
    static void left(ServerPlayer player) {
        DRAWINGS.remove(player.getUUID());
        ASKED.remove(player.getUUID());
    }

    private static Path file(MinecraftServer server, UUID id) { return server.getWorldPath(LevelResource.ROOT).resolve("mechanism").resolve("plans").resolve(id + ".nbt"); }

    /** Completes with null if there is no such blueprint. Only to be called by the server itself. */
    static CompletableFuture<@Nullable Blueprint> find(MinecraftServer server, UUID id) {
        var known = PLANS.get(id);
        // One that was not there is looked for again, and does not fill the list.
        if (known != null && known.isDone() && known.join() == null) PLANS.remove(id);
        return PLANS.computeIfAbsent(id, key -> {
            Path file = file(server, id);
            return CompletableFuture.supplyAsync(() -> {
                if (!Files.isRegularFile(file)) return null;
                try {
                    return Blueprint.read(NbtIo.readCompressed(file, NbtAccounter.create(Blueprint.MOST_BYTES)));
                } catch (IOException | RuntimeException e) {
                    MechanismsMod.LOG.warn("Could not read {}", file, e);
                    return null;
                }
            }, Util.ioPool());
        });
    }

    static UUID add(MinecraftServer server, Blueprint plan) {
        UUID id = UUID.randomUUID();
        PLANS.put(id, CompletableFuture.completedFuture(plan));
        Path file = file(server, id);
        var writing = CompletableFuture.runAsync(() -> {
            try {
                Files.createDirectories(file.getParent());
                Path temporary = file.resolveSibling(id + ".tmp");
                NbtIo.writeCompressed(plan.write(true), temporary);
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, Util.ioPool());
        WRITING.add(writing);
        writing.whenComplete((done, problem) -> {
            WRITING.remove(writing);
            if (problem != null) MechanismsMod.LOG.error("Could not write {}", file, problem);
        });
        return id;
    }

    // --- drawing

    /** @return why it cannot be drawn, or null */
    static @Nullable Component draw(ServerPlayer player, Frame area, String name) {
        ServerLevel level = player.level();
        if (player.isSpectator() || !player.getMainHandItem().is(MechanismsMod.WARRANT)) return Component.translatable("mechanism.problem.not_allowed");
        Frame frame = Frame.of(area.min(), area.max());
        if (!Order.fits(frame)) return Component.translatable("mechanism.warrant.too_large", Blueprint.MOST_SIDE);
        if (net.minecraft.world.phys.AABB.encapsulatingFullBlocks(frame.min(), frame.max()).distanceToSqr(player.position()) > FAR * FAR) return Component.translatable("mechanism.problem.too_far");
        if (!loaded(level, frame)) return Component.translatable("mechanism.trouble.unloaded", 0);
        if (DRAWINGS.containsKey(player.getUUID())) return Component.translatable("mechanism.scroll.busy");
        DRAWINGS.put(player.getUUID(), new Drawing(level, frame.min(), name, new Blueprint.Sketch(new Vec3i(frame.size(Direction.Axis.X), frame.size(Direction.Axis.Y), frame.size(Direction.Axis.Z)))));
        return null;
    }

    static boolean loaded(ServerLevel level, Frame frame) {
        for (int x = SectionPos.blockToSectionCoord(frame.min().getX()); x <= SectionPos.blockToSectionCoord(frame.max().getX()); x++)
            for (int z = SectionPos.blockToSectionCoord(frame.min().getZ()); z <= SectionPos.blockToSectionCoord(frame.max().getZ()); z++) if (!level.hasChunk(x, z)) return false;
        return true;
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 == 0) ASKED.clear();
        if (DRAWINGS.isEmpty()) return;
        int left = Math.max(1, CELLS / DRAWINGS.size());
        for (var drawing : List.copyOf(DRAWINGS.entrySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(drawing.getKey());
            var it = drawing.getValue();
            if (player == null || player.level() != it.level) {
                DRAWINGS.remove(drawing.getKey());
                continue;
            }
            var ops = it.level.registryAccess();
            boolean gone = false;
            for (int i = 0; i < left && !it.sketch.full(); i++) {
                BlockPos pos = it.from.offset(it.sketch.next());
                var chunk = it.level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
                if (chunk == null) {
                    gone = true;
                    break;
                }
                var state = chunk.getBlockState(pos);
                var entity = state.hasBlockEntity() ? chunk.getBlockEntity(pos) : null;
                it.sketch.add(state, entity == null ? null : Blueprint.note(entity, ops));
            }
            if (!gone && !it.sketch.full()) continue;
            DRAWINGS.remove(drawing.getKey());
            if (gone) {
                player.sendOverlayMessage(Component.translatable("mechanism.trouble.unloaded", 0));
                continue;
            }
            CompletableFuture.supplyAsync(it.sketch::finish, Util.backgroundExecutor()).thenAcceptAsync(plan -> hand(server, drawing.getKey(), it.name, plan), server);
        }
    }

    private static void hand(MinecraftServer server, UUID who, String name, Blueprint plan) {
        ServerPlayer player = server.getPlayerList().getPlayer(who);
        if (player == null) return;
        if (plan.blocks == 0) {
            player.sendOverlayMessage(Component.translatable("mechanism.scroll.nothing"));
            return;
        }
        Need.give(player, List.of(ScrollItem.of(new Scroll(add(server, plan), name, plan.size, plan.blocks))));
        player.sendOverlayMessage(Component.translatable("mechanism.scroll.drawn", plan.blocks));
        player.level().playSound(null, player.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 0.8f, 1.1f);
    }

    // --- what players do with scrolls

    static void rename(ServerPlayer player, String name) {
        ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
        var scroll = stack.get(MechanismsMod.SCROLL);
        if (!player.isSpectator() && stack.is(MechanismsMod.SCROLL_ITEM) && scroll != null) stack.set(MechanismsMod.SCROLL, scroll.named(name));
    }

    /** Another one that says the same. The blueprint is there only once. */
    static void copy(ServerPlayer player) {
        ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
        var scroll = stack.get(MechanismsMod.SCROLL);
        if (player.isSpectator() || !stack.is(MechanismsMod.SCROLL_ITEM) || scroll == null) return;
        Need.give(player, List.of(ScrollItem.of(scroll)));
        player.sendOverlayMessage(Component.translatable("mechanism.scroll.copied"));
    }

    /** A client wants to show it. It gets the blocks, not what is written on signs. */
    static void ask(ServerPlayer player, UUID id) {
        if (ASKED.merge(player.getUUID(), 1, Integer::sum) > MOST_ASKED) return;
        var server = player.level().getServer();
        find(server, id).thenApplyAsync(plan -> plan == null ? new byte[0] : plan.pack(), Util.backgroundExecutor()).thenAcceptAsync(bytes -> {
            if (!player.hasDisconnected()) ServerPlayNetworking.send(player, new Payloads.Plan(id, bytes));
        }, server);
    }
}
