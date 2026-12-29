package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Framed blocks that move, how they do, and where they are now. An id of 0 means that it does not exist yet. */
public record Mechanism(int id, UUID owner, ResourceKey<Level> dimension, Frame frame, Plan plan, Triggers triggers, State state) {
    /**
     * How it moves.
     * @param into whether it may go into solid blocks that touch it
     * @param close seconds until it closes by itself, or 0
     * @param steer whether a lift obeys jumping and sneaking
     * @param turn where stairs begin, see {@link Steps}
     */
    public record Plan(String name, Kind kind, Direction way, int distance, Speed speed, boolean into, int close, boolean steer, int turn) {
        public static final int MOST_DISTANCE = 32, MOST_CLOSE = 60, LONGEST_NAME = 24;
        static final Codec<Plan> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.string(0, LONGEST_NAME).optionalFieldOf("name", "").forGetter(Plan::name),
            Kind.CODEC.fieldOf("kind").forGetter(Plan::kind),
            Direction.CODEC.fieldOf("way").forGetter(Plan::way),
            Codec.intRange(1, MOST_DISTANCE).fieldOf("distance").forGetter(Plan::distance),
            Speed.CODEC.fieldOf("speed").forGetter(Plan::speed),
            Codec.BOOL.optionalFieldOf("into", true).forGetter(Plan::into),
            Codec.intRange(0, MOST_CLOSE).optionalFieldOf("close", 0).forGetter(Plan::close),
            Codec.BOOL.optionalFieldOf("steer", true).forGetter(Plan::steer),
            Codec.intRange(0, Steps.TURNS - 1).optionalFieldOf("turn", 0).forGetter(Plan::turn)
        ).apply(i, Plan::new));

        public Plan(String name, Kind kind, Direction way, int distance, Speed speed, boolean into, int close, boolean steer) { this(name, kind, way, distance, speed, into, close, steer, 0); }

        public Plan withName(String name) { return new Plan(name, kind, way, distance, speed, into, close, steer, turn); }
        public Plan withWay(Direction way) { return new Plan(name, kind, way, distance, speed, into, close, steer, turn); }
        public Plan withDistance(int distance) { return new Plan(name, kind, way, distance, speed, into, close, steer, turn); }
        public Plan withSpeed(Speed speed) { return new Plan(name, kind, way, distance, speed, into, close, steer, turn); }
        public Plan withInto(boolean into) { return new Plan(name, kind, way, distance, speed, into, close, steer, turn); }
        public Plan withClose(int close) { return new Plan(name, kind, way, distance, speed, into, close, steer, turn); }
        public Plan withSteer(boolean steer) { return new Plan(name, kind, way, distance, speed, into, close, steer, turn); }
        public Plan withTurn(int turn) { return new Plan(name, kind, way, distance, speed, into, close, steer, turn); }

        /** What a kind usually looks like in such a frame. */
        public static Plan usual(String name, Kind kind, Frame frame) {
            Direction.Axis wide = frame.size(Direction.Axis.X) >= frame.size(Direction.Axis.Z) ? Direction.Axis.X : Direction.Axis.Z;
            Direction side = Direction.fromAxisAndDirection(wide, Direction.AxisDirection.POSITIVE);
            Direction way = switch (kind) {
                case LIFT -> Direction.UP;
                case SINK, STAIRS -> Direction.DOWN;
                default -> side;
            };
            return new Plan(name, kind, way, full(kind, way, frame), kind == Kind.LIFT ? Speed.FAST : Speed.MEDIUM, kind != Kind.LIFT, kind.door() ? 3 : 0, true);
        }

        /** How far it has to go to be out of the way. */
        public static int full(Kind kind, Direction way, Frame frame) {
            if (kind == Kind.STAIRS) return Steps.usual(frame);
            int size = frame.size(way.getAxis());
            return kind == Kind.LIFT ? 1 : Math.max(1, kind == Kind.SPLIT ? (size + 1) / 2 : size);
        }
    }

    /**
     * Where it is.
     * @param at how far from home, in blocks
     * @param wish how far it should be; it goes as soon as it can
     * @param held whether a lever or plate keeps it open
     * @param out which of its blocks are out there, by where they are at home; only when it is not at home, and not for lifts
     * @param kept whether some of its blocks are inside walls, see {@link Journal}
     */
    public record State(int at, int wish, boolean held, List<BlockPos> out, boolean kept) {
        public static final State HOME = new State(0, 0, false, List.of(), false);
        private static final Codec<List<BlockPos>> PLACES = Codec.LONG_STREAM.xmap(longs -> longs.mapToObj(BlockPos::of).toList(), all -> all.stream().mapToLong(BlockPos::asLong));
        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("at", 0).forGetter(State::at), Codec.INT.optionalFieldOf("wish", 0).forGetter(State::wish), Codec.BOOL.optionalFieldOf("held", false).forGetter(State::held),
            PLACES.optionalFieldOf("out", List.of()).forGetter(State::out), Codec.BOOL.optionalFieldOf("kept", false).forGetter(State::kept)
        ).apply(i, State::new));

        State wishing(int wish) { return new State(at, wish, held, out, kept); }
        State holding(boolean held) { return new State(at, wish, held, out, kept); }
    }

    public static final Codec<Mechanism> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.fieldOf("id").forGetter(Mechanism::id),
        UUIDUtil.CODEC.fieldOf("owner").forGetter(Mechanism::owner),
        ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Mechanism::dimension),
        Frame.CODEC.fieldOf("frame").forGetter(Mechanism::frame),
        Plan.CODEC.fieldOf("plan").forGetter(Mechanism::plan),
        Triggers.CODEC.optionalFieldOf("triggers", Triggers.PLAIN).forGetter(Mechanism::triggers),
        State.CODEC.optionalFieldOf("state", State.HOME).forGetter(Mechanism::state)
    ).apply(i, Mechanism::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Mechanism> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public Mechanism with(State state) { return new Mechanism(id, owner, dimension, frame, plan, triggers, state); }
    /** For the client, which does not need to know every block. */
    Mechanism brief() { return state.out.isEmpty() ? this : with(new State(state.at, state.wish, state.held, List.of(), state.kept)); }

    public boolean lift() { return plan.kind == Kind.LIFT; }
    public boolean stairs() { return plan.kind == Kind.STAIRS; }
    /** A bridge is open when it lies there, everything else when it is gone. */
    public boolean open() { return open(state.at); }
    private boolean open(int at) { return plan.kind == Kind.BRIDGE ? at == 0 : at != 0; }
    public boolean wantsOpen() { return open(state.wish); }
    public int place(boolean open) { return (plan.kind == Kind.BRIDGE) == open ? 0 : plan.distance; }

    /** Which way a block of it goes; the halves of a double door go apart. */
    public Direction way(BlockPos home) {
        if (plan.kind != Kind.SPLIT) return plan.way;
        var axis = plan.way.getAxis();
        boolean far = 2 * (home.get(axis) - frame.min().get(axis)) >= frame.size(axis);
        return Direction.fromAxisAndDirection(axis, far ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
    }

    /** Where a block of stairs stops; 0 for blocks that go all the way, and for the pillar. */
    int step(BlockPos home) { return stairs() ? Steps.of(frame, plan.distance, plan.turn, home) : 0; }
    /** Whether a block stays where it is whatever happens. */
    public boolean stays(BlockPos home) { return stairs() && step(home) == 0; }
    /** How far a block is from home when the whole is this far. */
    public int reach(BlockPos home, int at) { return stairs() ? Math.min(step(home), at) : at; }

    /** Where it is now; for a double door, both halves, and for stairs everything from the first step to the last. */
    public Frame now() { return shifted(state.at); }
    public Frame shifted(int at) {
        if (at == 0 || frame.min().equals(frame.max()) && plan.kind == Kind.SPLIT) return frame;
        if (plan.kind == Kind.SPLIT) {
            var way = Direction.fromAxisAndDirection(plan.way.getAxis(), Direction.AxisDirection.POSITIVE);
            return Frame.of(frame.min().relative(way, -at), frame.max().relative(way, at));
        }
        if (stairs()) return Frame.of(BlockPos.min(frame.min(), frame.min().relative(plan.way, at)), BlockPos.max(frame.max(), frame.max().relative(plan.way, at)));
        return new Frame(frame.min().relative(plan.way, at), frame.max().relative(plan.way, at), frame.skipped());
    }

    /** What is wrong with it whatever the world looks like, or an empty text. */
    public String problem() {
        if (!frame.fits()) return "too_large";
        int count = (int) BlockPos.betweenClosedStream(frame.min(), frame.max()).filter(frame::has).count();
        if (count == 0) return "empty";
        if (!plan.kind.allows(plan.way)) return "way";
        return "";
    }
}
