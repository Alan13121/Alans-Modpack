package dev.alan.mechanism;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Redstone in and out. A block that a mechanism or a sequence gives a signal at acts like a redstone block, see LevelMixin. */
public final class Signals {
    /** Signals that a sequence has given, and when they end. */
    private static final Map<Level, Map<BlockPos, Long>> PULSES = new HashMap<>();

    private Signals() {}

    static void clear() { PULSES.clear(); }

    static void pulse(ServerLevel level, BlockPos pos, int ticks) {
        PULSES.computeIfAbsent(level, key -> new HashMap<>()).put(pos.immutable(), level.getGameTime() + Math.max(2, ticks));
        refresh(level);
    }

    static void tick(ServerLevel level) {
        var pulses = PULSES.get(level);
        if (pulses != null && pulses.values().removeIf(end -> level.getGameTime() >= end)) refresh(level);
    }

    /** Works out again which blocks give a signal, and tells those around the ones that have changed. */
    static void refresh(ServerLevel level) {
        var wanted = new LongOpenHashSet();
        for (Mechanism mechanism : Mechanisms.store(level).in(level.dimension())) for (var signal : mechanism.triggers().signals())
            if (signal.open() ? mechanism.open() && !Mechanisms.moving(mechanism.id()) : Mechanisms.moving(mechanism.id())) wanted.add(signal.pos().asLong());
        var pulses = PULSES.get(level);
        if (pulses != null) for (BlockPos pos : pulses.keySet()) wanted.add(pos.asLong());
        LongSet now = MovingHolder.powered(level);
        var changed = new LongOpenHashSet();
        for (long pos : wanted) if (!now.contains(pos)) changed.add(pos);
        for (long pos : now) if (!wanted.contains(pos)) changed.add(pos);
        if (changed.isEmpty()) return;
        now.clear();
        now.addAll(wanted);
        for (long each : changed) {
            BlockPos pos = BlockPos.of(each);
            if (!level.isLoaded(pos)) continue;
            var block = level.getBlockState(pos).getBlock();
            level.neighborChanged(pos, block, null);
            level.updateNeighborsAt(pos, block);
        }
    }

    /** Whether redstone reaches a mechanism from outside. Its own signals do not count, or it would keep itself open. */
    static boolean reach(ServerLevel level, Mechanism mechanism) {
        // At home it is where the frame is; a lift is wherever it stands.
        Frame frame = mechanism.lift() ? mechanism.now() : mechanism.frame();
        LongSet powered = MovingHolder.powered(level);
        var own = new LongOpenHashSet();
        for (var signal : mechanism.triggers().signals()) if (powered.remove(signal.pos().asLong())) own.add(signal.pos().asLong());
        try {
            var next = new BlockPos.MutableBlockPos();
            for (BlockPos pos : BlockPos.betweenClosed(frame.min(), frame.max())) {
                if (!frame.has(pos)) continue;
                for (Direction side : Direction.values()) {
                    next.setWithOffset(pos, side);
                    if (!frame.has(next) && level.getSignal(next, side) > 0) return true;
                }
            }
            return false;
        } finally {
            powered.addAll(own);
        }
    }
}
