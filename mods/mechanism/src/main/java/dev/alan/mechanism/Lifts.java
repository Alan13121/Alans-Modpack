package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** Storeys and how a lift gets to them. A storey is where a sign hangs next to the shaft; nothing has to be connected. */
public final class Lifts {
    /** How far from the platform a sign may hang, sideways. */
    public static final int NEAR = 5;

    /** @param at how far from home the platform stands there @param doors the mechanisms that open there */
    public record Storey(String name, int at, List<BlockPos> signs, List<Integer> doors) {}

    private static final Map<UUID, Input> INPUT = new HashMap<>();

    private Lifts() {}

    static void clear() { INPUT.clear(); }

    /** How many blocks lie between a platform and something, sideways. */
    public static int apart(Mechanism lift, BlockPos pos) {
        Frame frame = lift.frame();
        int x = Math.max(0, Math.max(frame.min().getX() - pos.getX(), pos.getX() - frame.max().getX())), z = Math.max(0, Math.max(frame.min().getZ() - pos.getZ(), pos.getZ() - frame.max().getZ()));
        return Math.max(x, z);
    }

    /** The lift that a sign belongs to: the nearest one. */
    public static @Nullable Mechanism of(ServerLevel level, BlockPos sign) {
        Mechanism best = null;
        for (Mechanism lift : Mechanisms.store(level).in(level.dimension()))
            if (lift.lift() && apart(lift, sign) <= NEAR && (best == null || apart(lift, sign) < apart(best, sign))) best = lift;
        return best;
    }

    private static List<FloorSignBlockEntity> signs(ServerLevel level, Mechanism lift) {
        var signs = new ArrayList<FloorSignBlockEntity>();
        Frame frame = lift.frame();
        for (int x = SectionPos.blockToSectionCoord(frame.min().getX() - NEAR); x <= SectionPos.blockToSectionCoord(frame.max().getX() + NEAR); x++)
            for (int z = SectionPos.blockToSectionCoord(frame.min().getZ() - NEAR); z <= SectionPos.blockToSectionCoord(frame.max().getZ() + NEAR); z++) {
                if (!level.hasChunk(x, z)) continue;
                for (var entity : level.getChunk(x, z).getBlockEntities().values())
                    if (entity instanceof FloorSignBlockEntity sign && !sign.isRemoved() && apart(lift, sign.getBlockPos()) <= NEAR && lift.equals(of(level, sign.getBlockPos()))) signs.add(sign);
            }
        return signs;
    }

    /** From the lowest to the highest. Where the platform was made is always one. */
    public static List<Storey> storeys(ServerLevel level, Mechanism lift) {
        var all = new TreeMap<Integer, Storey>();
        var signs = signs(level, lift);
        signs.sort(Comparator.comparing(FloorSignBlockEntity::getBlockPos));
        for (FloorSignBlockEntity sign : signs) all.merge(sign.floor() - lift.frame().min().getY(), new Storey(sign.name(), sign.floor() - lift.frame().min().getY(), List.of(sign.getBlockPos()), sign.doors()), (a, b) -> {
            var places = new ArrayList<>(a.signs);
            places.addAll(b.signs);
            var doors = new LinkedHashSet<>(a.doors);
            doors.addAll(b.doors);
            return new Storey(a.name.isEmpty() ? b.name : a.name, a.at, places, List.copyOf(doors));
        });
        all.putIfAbsent(0, new Storey("", 0, List.of(), List.of()));
        return List.copyOf(all.values());
    }

    /** @param stop whether it stays at the end; otherwise it goes on at the other one */
    static void step(ServerLevel level, Mechanism lift, int by, boolean stop, @Nullable ServerPlayer asker) {
        var storeys = storeys(level, lift);
        int here = lift.state().wish();
        Integer to = null;
        for (Storey storey : storeys) if (by > 0 ? storey.at > here && to == null : storey.at < here) to = storey.at;
        if (to == null && !stop && storeys.size() > 1) to = by > 0 ? storeys.getFirst().at : storeys.getLast().at;
        if (to != null) Mechanisms.go(level, lift, to, asker, false);
        else if (storeys.size() == 1 && asker != null) asker.sendOverlayMessage(Component.translatable("mechanism.lift.no_storeys"));
    }

    /** One storey up, and from the highest back to the lowest. */
    static void next(ServerLevel level, Mechanism lift, @Nullable ServerPlayer asker) { step(level, lift, 1, false, asker); }

    /** Somebody clicks on a storey sign. */
    static void call(ServerLevel level, FloorSignBlockEntity sign, ServerPlayer player) {
        Mechanism lift = of(level, sign.getBlockPos());
        if (lift == null) {
            player.sendOverlayMessage(Component.translatable("mechanism.sign.no_lift"));
            return;
        }
        int at = sign.floor() - lift.frame().min().getY();
        if (lift.state().wish() == at && !Mechanisms.moving(lift.id())) player.sendOverlayMessage(Component.translatable("mechanism.sign.here"));
        else Mechanisms.go(level, lift, at, player, false);
    }

    /** Whether somebody is in or on it. */
    static boolean aboard(Mechanism lift, ServerPlayer player) {
        Frame now = lift.now();
        var box = player.getBoundingBox();
        return player.isAlive() && !player.isSpectator() && box.maxX > now.min().getX() && box.minX < now.max().getX() + 1 && box.maxZ > now.min().getZ() && box.minZ < now.max().getZ() + 1
            && player.getY() >= now.min().getY() && player.getY() <= now.max().getY() + 2;
    }

    /** Jumping goes up, sneaking goes down. */
    static void tick(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            Input input = player.getLastClientInput(), before = INPUT.put(player.getUUID(), input);
            if (before == null) continue;
            boolean up = input.jump() && !before.jump(), down = input.shift() && !before.shift();
            if (!up && !down || player.getAbilities().flying || player.isPassenger()) continue;
            for (Mechanism lift : Mechanisms.store(level).in(level.dimension())) {
                if (!lift.lift() || !lift.plan().steer() || Mechanisms.moving(lift.id()) || lift.state().wish() != lift.state().at() || !aboard(lift, player)) continue;
                step(level, lift, up ? 1 : -1, true, null);
                break;
            }
        }
    }

    /** An empty hand on any side of the car, from inside, shows the storeys. */
    static InteractionResult use(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty() || player.isSpectator() || player.isSecondaryUseActive()) return InteractionResult.PASS;
        ServerLevel level = player.level();
        for (Mechanism lift : Mechanisms.store(level).in(level.dimension())) {
            if (!lift.lift() || !lift.now().has(hit.getBlockPos()) || !aboard(lift, player)) continue;
            var state = level.getBlockState(hit.getBlockPos());
            var block = state.getBlock();
            if (state.hasBlockEntity() || block instanceof ButtonBlock || block instanceof LeverBlock || block instanceof DoorBlock) continue;
            ServerPlayNetworking.send(player, new Payloads.Storeys(lift.id(), Mechanisms.name(lift), storeys(level, lift).stream().map(storey -> new Payloads.Stop(storey.name, storey.at)).toList(), lift.state().at()));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /** Somebody has chosen a storey from the list. */
    static void choose(ServerPlayer player, int id, int at) {
        ServerLevel level = player.level();
        Mechanism lift = Mechanisms.store(level).get(id);
        if (lift == null || !lift.lift() || lift.dimension() != level.dimension() || !aboard(lift, player)) return;
        if (storeys(level, lift).stream().anyMatch(storey -> storey.at == at)) Mechanisms.go(level, lift, at, player, false);
    }

    private static void doors(ServerLevel level, Storey storey, boolean open) { for (int door : Set.copyOf(storey.doors)) if (Mechanisms.store(level).get(door) instanceof Mechanism each && !each.lift()) Mechanisms.hold(level, door, open, true, null); }

    static void left(ServerLevel level, Mechanism lift) {
        for (Storey storey : storeys(level, lift)) {
            doors(level, storey, false);
            for (BlockPos sign : storey.signs) light(level, sign, false);
        }
    }

    static void arrived(ServerLevel level, Mechanism lift) {
        for (Storey storey : storeys(level, lift)) {
            boolean here = storey.at == lift.state().at();
            if (here) doors(level, storey, true);
            for (BlockPos sign : storey.signs) light(level, sign, here);
        }
        for (ServerPlayer player : level.players()) if (aboard(lift, player)) Guide.grant(player, "ch9/ride_lift");
    }

    /** Signs that were hung or changed while the platform was there. */
    static void look(ServerLevel level, FloorSignBlockEntity sign) {
        Mechanism lift = of(level, sign.getBlockPos());
        light(level, sign.getBlockPos(), lift != null && !Mechanisms.moving(lift.id()) && sign.floor() - lift.frame().min().getY() == lift.state().at());
    }

    private static void light(ServerLevel level, BlockPos pos, boolean on) {
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof FloorSignBlock && state.getValue(FloorSignBlock.LIT) != on) level.setBlockAndUpdate(pos, state.setValue(FloorSignBlock.LIT, on));
    }
}
