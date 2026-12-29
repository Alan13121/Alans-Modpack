package dev.alan.mechanism;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Everything on its way on the server. */
public final class Moves {
    public static final int MOST_BLOCKS = 4096;
    /** The picture stays a moment longer, until the client has drawn the real blocks. */
    private static final int LINGER = 6;

    /** @param blocked what is in the way, if it did not start for that reason */
    public record Result(String problem, @Nullable BlockPos blocked) {
        public static final Result OK = new Result("", null);
        public boolean ok() { return problem.isEmpty(); }
        public Component message() { return Component.translatable("mechanism.problem." + problem, blocked == null ? "" : blocked.toShortString()); }
    }

    /** What to do when it is over. @param through whether it came through, or had to go back */
    interface Then { void arrived(ServerLevel level, List<Group> groups, int at, boolean through); }

    /** How long the last start and the last arrival took, for the measurement. */
    public record Times(double check, double take, double write, double remove, double place) {}
    private static double check, take, write, remove, place;
    public static Times times() { return new Times(check, take, write, remove, place); }

    private static final class Move {
        final long id;
        final ServerLevel level;
        final Mechanism mechanism;
        final List<Group> groups;
        final List<MovingBlocks> blocks;
        final int from;
        int to;
        final Then then;

        Move(long id, ServerLevel level, Mechanism mechanism, List<Group> groups, List<MovingBlocks> blocks, int from, int to, Then then) {
            this.id = id;
            this.level = level;
            this.mechanism = mechanism;
            this.groups = groups;
            this.blocks = blocks;
            this.from = from;
            this.to = to;
            this.then = then;
        }
    }

    private static final List<Move> MOVES = new ArrayList<>();
    private static final List<MovingBlocks> LINGERING = new ArrayList<>();
    private static @Nullable Journal journal;

    private Moves() {}

    static void started(MinecraftServer server) {
        journal = new Journal(server);
        journal.recover(server);
    }

    /** Everything that is still on its way arrives now, before the world is saved. */
    static void stopping() {
        for (Move move : List.copyOf(MOVES)) {
            for (ServerPlayer player : move.level.players()) for (MovingBlocks blocks : move.blocks) blocks.bring(player);
            finish(move);
        }
    }

    static void saved(boolean flushed) { if (journal != null) journal.saved(flushed); }

    static void stopped() {
        saved(true);
        MOVES.clear();
        LINGERING.clear();
        journal = null;
    }

    static void join(ServerPlayer player) { if (journal != null) journal.join(player); }

    static void leave(ServerPlayer player) { for (Move move : MOVES) if (move.level == player.level()) for (MovingBlocks blocks : move.blocks) blocks.bring(player); }

    public static boolean moving(ServerLevel level) { return MOVES.stream().anyMatch(move -> move.level == level); }

    static void forget(int mechanism) { journal.keep(mechanism, List.of()); }

    private static double since(long start) { return (System.nanoTime() - start) / 1e6; }

    // --- what goes along

    /** Gathers the blocks of a mechanism and finds out where they can go. */
    private static final class Gathering {
        final ServerLevel level;
        final Mechanism mechanism;
        final int from, to, sign;
        final Map<Direction, List<Cells.Cell>> cells = new HashMap<>();
        /** Where the blocks are now, which will be free, and where they are at home. */
        final LongSet leaving = new LongOpenHashSet(), homes = new LongOpenHashSet();
        /** What has been taken out of the world so far. */
        final List<Cells.Cell> taken = new ArrayList<>();
        final List<BlockPos> takenFrom = new ArrayList<>();
        Result problem = Result.OK;

        Gathering(ServerLevel level, Mechanism mechanism, int from, int to) {
            this.level = level;
            this.mechanism = mechanism;
            this.from = from;
            this.to = to;
            sign = Integer.signum(to - from);
        }

        boolean fail(String what, @Nullable BlockPos pos) {
            problem = new Result(what, pos == null ? null : pos.immutable());
            return false;
        }

        private static boolean fixed(ServerLevel level, BlockPos pos, BlockState state) {
            return state.is(MechanismsMod.FIXED) || state.getDestroySpeed(level, pos) < 0 || state.getBlock() instanceof PistonBaseBlock && state.getValue(PistonBaseBlock.EXTENDED);
        }

        /** Whether it may pass here. What is not loaded counts as solid. */
        private boolean free(BlockPos at) { return leaving.contains(at.asLong()) || level.isInWorldBounds(at) && level.isLoaded(at) && Swap.free(level, at); }

        /** The blocks of the frame. Nothing is changed yet. */
        boolean frame() {
            var own = new ArrayList<BlockPos>();
            for (BlockPos home : from == 0 || mechanism.lift() ? mechanism.frame().all() : mechanism.state().out()) {
                if (mechanism.stays(home)) continue;
                BlockPos at = home.relative(mechanism.way(home), mechanism.reach(home, from));
                if (!level.isLoaded(at)) return fail("unloaded", at);
                BlockState state = level.getBlockState(at);
                if (state.isAir() || state.getBlock() instanceof LiquidBlock) continue;
                if (fixed(level, at, state)) return fail("fixed", at);
                own.add(home);
                leaving.add(at.asLong());
                homes.add(home.asLong());
            }
            if (own.size() > MOST_BLOCKS) return fail("too_many", null);
            // The first ones first: whatever is behind another one goes where that one has been.
            own.sort(Comparator.comparingInt(home -> -sign * along(home)));
            var limits = new HashMap<Long, Integer>();
            for (BlockPos home : own) {
                Direction way = mechanism.way(home);
                Integer ahead = limits.get(home.relative(way, sign).asLong());
                int limit;
                if (ahead == null) limit = way(home, way);
                else limit = ahead == 0 || ahead + 1 > mechanism.reach(home, to) ? 0 : ahead + 1;
                if (limit < 0) return false;
                limits.put(home.asLong(), limit);
            }
            for (BlockPos home : own) {
                Direction way = mechanism.way(home);
                cells.computeIfAbsent(way, key -> new ArrayList<>()).add(Cells.Cell.take(level, home, home.relative(way, mechanism.reach(home, from)), limits.get(home.asLong()), mechanism.step(home)));
            }
            return true;
        }

        private int along(BlockPos home) {
            Direction way = mechanism.way(home);
            return home.get(way.getAxis()) * way.getAxisDirection().getStep();
        }

        /** Follows a block to its end. @return where it vanishes into something solid, 0 if it does not, or -1 if it is blocked */
        private int way(BlockPos home, Direction way) {
            boolean opening = from == 0 && !mechanism.lift(), bridge = mechanism.plan().kind() == Kind.BRIDGE;
            int edge = !bridge ? 0 : 1 + (way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? mechanism.frame().max().get(way.getAxis()) - home.get(way.getAxis()) : home.get(way.getAxis()) - mechanism.frame().min().get(way.getAxis()));
            var at = new BlockPos.MutableBlockPos();
            boolean touches = true;
            int from = mechanism.reach(home, this.from), to = mechanism.reach(home, this.to);
            for (int i = from + sign; i != to + sign; i += sign) {
                at.setWithOffset(home, way.getStepX() * i, way.getStepY() * i, way.getStepZ() * i);
                // A bridge goes into the wall wherever its frame ends, whatever is behind it.
                if (opening && bridge && i == edge) return i;
                if (free(at)) {
                    touches = leaving.contains(at.asLong());
                    continue;
                }
                // A lantern below a floor or a carpet on it goes along.
                if (opening && i == from + sign && level.isLoaded(at) && Swap.holds(level, home, at)) continue;
                // Stairs go down through a room and end in its floor.
                if (opening && mechanism.plan().into() && (touches || mechanism.stairs())) return i;
                fail(level.isInWorldBounds(at) && level.isLoaded(at) ? "blocked" : "unloaded", at);
                return -1;
            }
            return 0;
        }

        /** Those inside walls come out again, if there is room. */
        boolean kept(List<Group> kept) {
            for (Group group : kept) for (Cells.Cell cell : group.cells().all) {
                for (int i = Math.min((int) cell.reach(from), cell.limit() - 1); i >= to; i--) {
                    BlockPos at = cell.pos().relative(group.way(), i);
                    if (!free(at)) return fail(level.isLoaded(at) ? "blocked" : "unloaded", at);
                }
                if (homes.add(cell.pos().asLong())) cells.computeIfAbsent(group.way(), key -> new ArrayList<>()).add(cell);
            }
            return true;
        }

        private void remove(Cells.Cell cell, BlockPos at) {
            taken.add(cell);
            takenFrom.add(at);
            Swap.remove(level, at);
        }

        /** Takes the blocks out of the world, and with them the torches, buttons and carpets that would fall off. */
        boolean remove() {
            record Hold(BlockPos at, Cells.Cell cell, Direction way) {}
            var queue = new ArrayDeque<Hold>();
            cells.forEach((way, all) -> {
                for (Cells.Cell cell : all) {
                    BlockPos at = cell.at(way, from);
                    if (cell.hidden(from)) continue;
                    remove(cell, at);
                    queue.add(new Hold(at, cell, way));
                }
            });
            while (!queue.isEmpty()) {
                Hold hold = queue.remove();
                for (Direction side : Direction.values()) {
                    BlockPos at = hold.at.relative(side);
                    if (leaving.contains(at.asLong()) || !level.isLoaded(at)) continue;
                    BlockState state = level.getBlockState(at);
                    if (state.isAir() || !(other(hold.cell.state(), side, state) || !state.isCollisionShapeFullBlock(level, at) && !state.canSurvive(level, at))) continue;
                    BlockPos home = at.relative(hold.way, -(int) hold.cell.reach(from));
                    // What was left out on purpose stays, and so does what belongs to somebody else.
                    if (mechanism.frame().inside(home) || homes.contains(home.asLong()) || Mechanisms.at(level, at, mechanism.id()) != null) continue;
                    if (fixed(level, at, state)) return fail("fixed", at);
                    int limit = along(home, hold.way, hold.cell);
                    if (limit < 0) return false;
                    var cell = Cells.Cell.take(level, home, at, limit, hold.cell.most());
                    leaving.add(at.asLong());
                    homes.add(home.asLong());
                    cells.get(hold.way).add(cell);
                    remove(cell, at);
                    queue.add(new Hold(at.immutable(), cell, hold.way));
                }
            }
            return !mechanism.stairs() || apart();
        }

        /** What hangs on one step may get to where another step goes. */
        private boolean apart() {
            var ends = new LongOpenHashSet();
            for (var all : cells.entrySet()) for (Cells.Cell cell : all.getValue()) {
                BlockPos end = cell.at(all.getKey(), to);
                if (!cell.hidden(to) && !ends.add(end.asLong())) return fail("blocked", end);
            }
            return true;
        }

        /** What hangs on a door goes into the first wall it meets, at the latest together with the door. @return as for {@link #way(BlockPos, Direction)} */
        private int along(BlockPos home, Direction way, Cells.Cell hold) {
            int from = (int) hold.reach(this.from), to = (int) hold.reach(this.to), limit = hold.limit();
            for (int i = from + sign; i != to + sign && i != limit; i += sign) {
                BlockPos at = home.relative(way, i);
                if (free(at)) continue;
                if (from == 0 && !mechanism.lift() && mechanism.plan().into() && level.isLoaded(at)) return i;
                fail(level.isLoaded(at) ? "blocked" : "unloaded", at);
                return -1;
            }
            return limit;
        }

        /** Whether it is the other half of a bed, a door or a tall plant. */
        private static boolean other(BlockState one, Direction side, BlockState next) {
            if (one.getBlock() != next.getBlock()) return false;
            if (one.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && one.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != next.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF))
                return side == (one.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN);
            if (one.hasProperty(BlockStateProperties.BED_PART) && one.getValue(BlockStateProperties.BED_PART) != next.getValue(BlockStateProperties.BED_PART)) {
                Direction facing = one.getValue(BlockStateProperties.HORIZONTAL_FACING);
                return side == (one.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT ? facing : facing.getOpposite());
            }
            return false;
        }

        void undo() { for (int i = 0; i < taken.size(); i++) Swap.restore(level, taken.get(i), takenFrom.get(i)); }

        List<Group> groups() {
            var groups = new ArrayList<Group>();
            cells.forEach((way, all) -> groups.add(new Group(way, new Cells(all))));
            return groups;
        }
    }

    // --- moving

    /** Sends a mechanism to another distance from home. Nothing has changed unless the result is fine. */
    static Result start(ServerLevel level, Mechanism mechanism, int to, Then then) {
        long time = System.nanoTime();
        int from = mechanism.state().at();
        var gathering = new Gathering(level, mechanism, from, to);
        if (!gathering.frame()) return gathering.problem;
        if (mechanism.state().kept() && !gathering.kept(journal.kept(level.getServer(), mechanism.id()))) return gathering.problem;
        if (gathering.cells.isEmpty()) return new Result("empty", null);
        check = since(time);
        time = System.nanoTime();
        List<Group> groups;
        long id = journal.next();
        boolean done = false;
        // No chunk is saved in between, so on the disk the file is there before the first block is gone.
        try {
            if (!gathering.remove()) return gathering.problem;
            groups = gathering.groups();
            take = since(time);
            time = System.nanoTime();
            journal.write(id, level, mechanism, groups, from, to);
            write = since(time);
            done = true;
        } finally {
            if (!done) gathering.undo();
        }
        time = System.nanoTime();
        if (mechanism.state().kept()) journal.keep(mechanism.id(), List.of());
        journal.departed(level, id, groups, from);
        for (Group group : Group.hidden(groups, from, false)) Swap.neighbours(level, group, from);
        remove = since(time);
        var all = new ArrayList<MovingBlocks>();
        for (Group group : groups) {
            var blocks = new MovingBlocks(MechanismsMod.MOVING_BLOCKS, level);
            Vec3 middle = group.cells().bounds.move(group.shift(from)).getBottomCenter();
            blocks.snapTo(middle.x, middle.y, middle.z, 0, 0);
            blocks.begin(group.cells(), group.way(), Motion.of(from, to, mechanism.plan().speed()), -MovingBlocks.HOLD);
            level.addFreshEntity(blocks);
            all.add(blocks);
        }
        MOVES.add(new Move(id, level, mechanism, groups, all, from, to, then));
        sound(level, all.getFirst(), true);
        return Result.OK;
    }

    static void tick(ServerLevel level) {
        LINGERING.removeIf(blocks -> {
            if (blocks.level() != level) return blocks.isRemoved();
            if (blocks.linger++ < LINGER) return false;
            blocks.discard();
            return true;
        });
        for (Move move : List.copyOf(MOVES)) {
            if (move.level != level) continue;
            boolean stuck = false, done = true;
            for (MovingBlocks blocks : move.blocks) {
                stuck |= blocks.advance();
                done &= blocks.done();
                if (move.mechanism.stairs()) steps(level, blocks);
            }
            if (stuck && move.to != move.from) turnBack(move);
            else if (done) finish(move);
        }
    }

    /** Nobody is hurt: if there is no room for somebody, everything goes back. */
    private static void turnBack(Move move) {
        move.to = move.from;
        // From here on a crash has to end where it came from.
        journal.write(move.id, move.level, move.mechanism, move.groups, move.from, move.from);
        for (MovingBlocks blocks : move.blocks) {
            var motion = Motion.of(blocks.offset(), move.from, move.mechanism.plan().speed());
            blocks.turn(move.from, motion.ticks());
            tell(blocks, new Payloads.Turn(blocks.getId(), move.from, motion.ticks()));
        }
    }

    private static void finish(Move move) {
        MOVES.remove(move);
        for (MovingBlocks blocks : move.blocks) {
            MovingHolder.of(move.level).remove(blocks);
            tell(blocks, new Payloads.Arrive(blocks.getId()));
        }
        long time = System.nanoTime();
        var there = Group.hidden(move.groups, move.to, false);
        for (Group group : there) for (Cells.Cell cell : group.cells().all) Swap.place(move.level, cell, cell.at(group.way(), move.to));
        for (Group group : there) Swap.neighbours(move.level, group, move.to);
        journal.keep(move.mechanism.id(), Group.hidden(move.groups, move.to, true));
        journal.arrived(move.level, move.id, move.groups, move.to);
        place = since(time);
        sound(move.level, move.blocks.getFirst(), false);
        LINGERING.addAll(move.blocks);
        move.then.arrived(move.level, move.groups, move.to, move.to != move.from);
    }

    /** Puts a mechanism somewhere at once, for instance home before it is taken apart. */
    static Result jump(ServerLevel level, Mechanism mechanism, int to, Then then) {
        var result = start(level, mechanism, to, then);
        if (result.ok()) finish(MOVES.getLast());
        return result;
    }

    /** Finishes what a mechanism is doing. */
    static void hurry(int mechanism) { for (Move move : List.copyOf(MOVES)) if (move.mechanism.id() == mechanism) finish(move); }

    private static void tell(MovingBlocks blocks, CustomPacketPayload what) { for (ServerPlayer player : PlayerLookup.tracking(blocks)) ServerPlayNetworking.send(player, what); }

    /** Step after step finds its place. */
    private static void steps(ServerLevel level, MovingBlocks blocks) {
        if ((int) Math.ceil(blocks.offset()) == (int) Math.ceil(blocks.previousOffset())) return;
        Vec3 at = blocks.bounds().getCenter();
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BAMBOO_WOOD_PLACE, SoundSource.BLOCKS, 0.6f, 0.7f + 0.05f * (float) blocks.offset());
    }

    /** Wood on wood and a ring of jade; no engine. */
    private static void sound(ServerLevel level, MovingBlocks blocks, boolean start) {
        Vec3 at = blocks.bounds().getCenter();
        level.playSound(null, at.x, at.y, at.z, start ? SoundEvents.BAMBOO_WOOD_DOOR_OPEN : SoundEvents.BAMBOO_WOOD_DOOR_CLOSE, SoundSource.BLOCKS, 0.7f, 0.6f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.4f, start ? 0.8f : 1.2f);
    }
}
