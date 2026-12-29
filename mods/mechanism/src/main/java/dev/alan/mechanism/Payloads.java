package dev.alan.mechanism;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What the server and the client tell each other. */
public final class Payloads {
    private Payloads() {}

    /** These blocks are on their way. Sent before the real ones disappear. */
    public record Begin(int entity, Cells cells, Direction direction, Motion motion, int elapsed) implements CustomPacketPayload {
        public static final Type<Begin> TYPE = new Type<>(MechanismsMod.id("begin"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Begin> CODEC = StreamCodec.of((out, value) -> {
            out.writeVarInt(value.entity);
            value.cells.write(out);
            Direction.STREAM_CODEC.encode(out, value.direction);
            out.writeDouble(value.motion.from()).writeDouble(value.motion.to()).writeInt(value.motion.ticks()).writeInt(value.elapsed);
        }, in -> new Begin(in.readVarInt(), Cells.read(in), Direction.STREAM_CODEC.decode(in), new Motion(in.readDouble(), in.readDouble(), in.readInt()), in.readInt()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** They go somewhere else from where they are. */
    public record Turn(int entity, double to, int ticks) implements CustomPacketPayload {
        public static final Type<Turn> TYPE = new Type<>(MechanismsMod.id("turn"));
        public static final StreamCodec<ByteBuf, Turn> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Turn::entity, ByteBufCodecs.DOUBLE, Turn::to, ByteBufCodecs.VAR_INT, Turn::ticks, Turn::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** They are there. Sent before the real ones appear. */
    public record Arrive(int entity) implements CustomPacketPayload {
        public static final Type<Arrive> TYPE = new Type<>(MechanismsMod.id("arrive"));
        public static final StreamCodec<ByteBuf, Arrive> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Arrive::entity, Arrive::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // --- the ruler and what it shows

    /** @param at how far from home the platform stands there */
    public record Stop(String name, int at) {
        static final StreamCodec<ByteBuf, Stop> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Stop::name, ByteBufCodecs.VAR_INT, Stop::at, Stop::new);
    }

    /** The mechanisms around a player, whenever they change. */
    public record Near(List<Mechanism> all) implements CustomPacketPayload {
        public static final Type<Near> TYPE = new Type<>(MechanismsMod.id("near"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Near> CODEC = StreamCodec.composite(Mechanism.STREAM_CODEC.apply(ByteBufCodecs.list()), Near::all, Near::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Show the storeys of a lift. */
    public record Storeys(int lift, Component name, List<Stop> stops, int at) implements CustomPacketPayload {
        public static final Type<Storeys> TYPE = new Type<>(MechanismsMod.id("storeys"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Storeys> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Storeys::lift,
            ComponentSerialization.STREAM_CODEC, Storeys::name,
            Stop.CODEC.apply(ByteBufCodecs.list()), Storeys::stops,
            ByteBufCodecs.VAR_INT, Storeys::at, Storeys::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Show what is written on a storey sign. */
    public record EditSign(BlockPos pos, String name, int floor) implements CustomPacketPayload {
        public static final Type<EditSign> TYPE = new Type<>(MechanismsMod.id("edit_sign"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EditSign> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, EditSign::pos,
            ByteBufCodecs.STRING_UTF8, EditSign::name,
            ByteBufCodecs.VAR_INT, EditSign::floor, EditSign::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Make this mechanism, or change it. */
    public record Save(Mechanism mechanism) implements CustomPacketPayload {
        public static final Type<Save> TYPE = new Type<>(MechanismsMod.id("save"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Save> CODEC = StreamCodec.composite(Mechanism.STREAM_CODEC, Save::mechanism, Save::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Whether what the ruler asked for has been done, so that it can forget its frame. */
    public record Answer(boolean ok) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(MechanismsMod.id("answer"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Answer> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Answer::ok, Answer::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Take it apart. */
    public record Remove(int mechanism) implements CustomPacketPayload {
        public static final Type<Remove> TYPE = new Type<>(MechanismsMod.id("remove"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Remove> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Remove::mechanism, Remove::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Let it move once. */
    public record Try(int mechanism) implements CustomPacketPayload {
        public static final Type<Try> TYPE = new Type<>(MechanismsMod.id("try"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Try> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Try::mechanism, Try::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Connect a switch or storey sign with a mechanism, or take the connection away. */
    public record Link(BlockPos from, int mechanism) implements CustomPacketPayload {
        public static final Type<Link> TYPE = new Type<>(MechanismsMod.id("link"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Link> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Link::from,
            ByteBufCodecs.VAR_INT, Link::mechanism, Link::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** What a switch does, and whether it should lose its disguise. */
    public record Write(BlockPos pos, Sequence sequence, boolean plain) implements CustomPacketPayload {
        public static final Type<Write> TYPE = new Type<>(MechanismsMod.id("write"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Write> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Write::pos,
            ByteBufCodecs.fromCodecWithRegistries(Sequence.CODEC), Write::sequence,
            ByteBufCodecs.BOOL, Write::plain, Write::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** What a storey sign says. */
    public record SaveSign(BlockPos pos, String name, int floor) implements CustomPacketPayload {
        public static final Type<SaveSign> TYPE = new Type<>(MechanismsMod.id("save_sign"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SaveSign> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, SaveSign::pos,
            ByteBufCodecs.STRING_UTF8, SaveSign::name,
            ByteBufCodecs.VAR_INT, SaveSign::floor, SaveSign::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Take me to this storey. */
    public record GoTo(int lift, int at) implements CustomPacketPayload {
        public static final Type<GoTo> TYPE = new Type<>(MechanismsMod.id("go_to"));
        public static final StreamCodec<RegistryFriendlyByteBuf, GoTo> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, GoTo::lift,
            ByteBufCodecs.VAR_INT, GoTo::at, GoTo::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    // --- puppets

    /** Show what can be made at a bench. */
    public record OpenBench(BlockPos pos) implements CustomPacketPayload {
        public static final Type<OpenBench> TYPE = new Type<>(MechanismsMod.id("open_bench"));
        public static final StreamCodec<ByteBuf, OpenBench> CODEC = BlockPos.STREAM_CODEC.map(OpenBench::new, OpenBench::pos);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** What a puppet has been told, what it is doing, and why it cannot; to whoever has its screen open. */
    public record Report(int menu, Order order, Component doing, Component trouble) implements CustomPacketPayload {
        public static final Type<Report> TYPE = new Type<>(MechanismsMod.id("report"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Report> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Report::menu, Order.STREAM_CODEC, Report::order,
            ComponentSerialization.STREAM_CODEC, Report::doing, ComponentSerialization.STREAM_CODEC, Report::trouble, Report::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Make a puppet at this bench. */
    public record Assemble(BlockPos bench, Look look) implements CustomPacketPayload {
        public static final Type<Assemble> TYPE = new Type<>(MechanismsMod.id("assemble"));
        public static final StreamCodec<ByteBuf, Assemble> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Assemble::bench, Look.STREAM_CODEC, Assemble::look, Assemble::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Give this puppet other parts. */
    public record Change(int puppet, Look look) implements CustomPacketPayload {
        public static final Type<Change> TYPE = new Type<>(MechanismsMod.id("change"));
        public static final StreamCodec<ByteBuf, Change> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Change::puppet, Look.STREAM_CODEC, Change::look, Change::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Tell this puppet where to work. What is missing stays as it was. */
    public record Assign(int puppet, Optional<Frame> area, Optional<BlockPos> depot, Optional<BlockPos> from) implements CustomPacketPayload {
        public static final Type<Assign> TYPE = new Type<>(MechanismsMod.id("assign"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Assign> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Assign::puppet,
            ByteBufCodecs.optional(ByteBufCodecs.fromCodecWithRegistries(Frame.CODEC)), Assign::area, ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Assign::depot, ByteBufCodecs.optional(BlockPos.STREAM_CODEC), Assign::from, Assign::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void register() {
        var toClient = PayloadTypeRegistry.clientboundPlay();
        toClient.registerLarge(Begin.TYPE, Begin.CODEC, 8 << 20);
        toClient.register(Turn.TYPE, Turn.CODEC);
        toClient.register(Arrive.TYPE, Arrive.CODEC);
        toClient.registerLarge(Near.TYPE, Near.CODEC, 8 << 20);
        toClient.register(Storeys.TYPE, Storeys.CODEC);
        toClient.register(EditSign.TYPE, EditSign.CODEC);
        toClient.register(Answer.TYPE, Answer.CODEC);
        toClient.register(OpenBench.TYPE, OpenBench.CODEC);
        toClient.register(Report.TYPE, Report.CODEC);
        var toServer = PayloadTypeRegistry.serverboundPlay();
        toServer.register(Save.TYPE, Save.CODEC);
        toServer.register(Remove.TYPE, Remove.CODEC);
        toServer.register(Try.TYPE, Try.CODEC);
        toServer.register(Link.TYPE, Link.CODEC);
        toServer.register(Write.TYPE, Write.CODEC);
        toServer.register(SaveSign.TYPE, SaveSign.CODEC);
        toServer.register(GoTo.TYPE, GoTo.CODEC);
        toServer.register(Assemble.TYPE, Assemble.CODEC);
        toServer.register(Change.TYPE, Change.CODEC);
        toServer.register(Assign.TYPE, Assign.CODEC);
    }
}
