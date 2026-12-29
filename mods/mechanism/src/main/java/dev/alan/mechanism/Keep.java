package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** What puppets leave alone, whatever they are told. */
final class Keep {
    /** Where the mechanisms of a level are in this tick. @param ways everything they pass through @param knocks blocks that set them going */
    private record Known(ServerLevel level, long time, List<Frame> ways, Set<BlockPos> knocks) {}

    private static @Nullable Known known;

    private Keep() {}

    static void clear() { known = null; }

    /** @param state what is there */
    static boolean kept(ServerLevel level, BlockPos pos, BlockState state) {
        return state.hasBlockEntity() || state.is(MechanismsMod.FIXED) || state.getDestroySpeed(level, pos) < 0 || mechanism(level, pos, state);
    }

    /** Whether this belongs to a mechanism: its blocks wherever they are, its whole way, so that a door in a wall stays hidden, what hangs on it, and what sets it going. */
    private static boolean mechanism(ServerLevel level, BlockPos pos, BlockState state) {
        if (known == null || known.level != level || known.time != level.getGameTime()) known = look(level);
        if (known.knocks.contains(pos)) return true;
        for (Frame way : known.ways) {
            if (way.inside(pos)) return true;
            if (pos.getX() >= way.min().getX() - 1 && pos.getX() <= way.max().getX() + 1 && pos.getY() >= way.min().getY() - 1 && pos.getY() <= way.max().getY() + 1
                && pos.getZ() >= way.min().getZ() - 1 && pos.getZ() <= way.max().getZ() + 1 && !state.isCollisionShapeFullBlock(level, pos)) return true;
        }
        return false;
    }

    private static Known look(ServerLevel level) {
        var ways = new ArrayList<Frame>();
        var knocks = new HashSet<BlockPos>();
        for (Mechanism mechanism : Mechanisms.store(level).in(level.dimension())) {
            mechanism.triggers().knockAt().ifPresent(knocks::add);
            var plan = mechanism.plan();
            // A lift has no end: it goes to whatever storey there is, and is now somewhere between here and there.
            int from = mechanism.lift() ? Math.min(mechanism.state().at(), mechanism.state().wish()) : plan.kind() == Kind.SPLIT ? -plan.distance() : 0;
            int to = mechanism.lift() ? Math.max(mechanism.state().at(), mechanism.state().wish()) : plan.distance();
            Frame home = mechanism.frame();
            BlockPos a = home.min().relative(plan.way(), from), b = home.min().relative(plan.way(), to), c = home.max().relative(plan.way(), from), d = home.max().relative(plan.way(), to);
            ways.add(Frame.of(BlockPos.min(a, b), BlockPos.max(c, d)));
        }
        return new Known(level, level.getGameTime(), ways, knocks);
    }
}
