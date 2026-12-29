package dev.alan.atlas;

import dev.alan.atlas.api.Companion;
import dev.alan.atlas.map.ChunkSample;
import dev.alan.atlas.map.Place;
import dev.alan.atlas.map.PlaceKind;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/** What client and server say to each other. The map itself needs none of it: on a server without this mod it works all the same. */
public final class AtlasPayloads {
    private AtlasPayloads() {}

    private static final StreamCodec<ByteBuf, ResourceKey<Level>> DIMENSION = ResourceKey.streamCodec(Registries.DIMENSION);

    /** Things done with the map that quests ask for. */
    public enum Deed {
        OPEN_MAP("ch8/open_map"), PLACE_MARKER("ch8/first_marker"), RETURN("ch8/death_point");

        final String quest;
        Deed(String quest) { this.quest = quest; }
    }

    /** Client → server: one of the {@link Deed}s. */
    public record Done(int deed) implements CustomPacketPayload {
        public static final Type<Done> TYPE = new Type<>(AtlasMod.id("done"));
        public static final StreamCodec<ByteBuf, Done> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Done::deed, Done::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client → server: a click on the large map. @param y the floor clicked on, for caves */
    public record Travel(ResourceKey<Level> dimension, int x, int z, Optional<Integer> y) implements CustomPacketPayload {
        public static final Type<Travel> TYPE = new Type<>(AtlasMod.id("travel"));
        public static final StreamCodec<ByteBuf, Travel> CODEC = StreamCodec.composite(DIMENSION, Travel::dimension, ByteBufCodecs.INT, Travel::x, ByteBufCodecs.INT, Travel::z,
            ByteBufCodecs.optional(ByteBufCodecs.INT), Travel::y, Travel::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: from the commands. */
    public record Order(int what) implements CustomPacketPayload {
        public static final int CLEAR = 0, MARKERS = 1, PLACES = 2;
        public static final Type<Order> TYPE = new Type<>(AtlasMod.id("order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Order::what, Order::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static final StreamCodec<ByteBuf, Place> PLACE = StreamCodec.composite(ByteBufCodecs.idMapper(i -> PlaceKind.values()[i], PlaceKind::ordinal), Place::kind,
        ByteBufCodecs.VAR_INT, Place::x, ByteBufCodecs.VAR_INT, Place::y, ByteBufCodecs.VAR_INT, Place::z, Place::new);

    /** Server → client: all the places the player knows in a world. */
    public record Found(ResourceKey<Level> dimension, List<Place> places) implements CustomPacketPayload {
        public static final Type<Found> TYPE = new Type<>(AtlasMod.id("found"));
        public static final StreamCodec<ByteBuf, Found> CODEC = StreamCodec.composite(DIMENSION, Found::dimension, PLACE.apply(ByteBufCodecs.list()), Found::places, Found::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: everybody who is always on the player's map, twice a second. */
    public record Company(ResourceKey<Level> dimension, List<Companion> all) implements CustomPacketPayload {
        public static final Type<Company> TYPE = new Type<>(AtlasMod.id("company"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Company> CODEC = StreamCodec.composite(DIMENSION, Company::dimension, Companion.CODEC.apply(ByteBufCodecs.list()), Company::all, Company::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client → server: the chunk in the middle of what the large map looks at from afar, once a second; none when it has stopped. */
    public record Look(ResourceKey<Level> dimension, Optional<ChunkPos> chunk) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(AtlasMod.id("look"));
        public static final StreamCodec<ByteBuf, Look> CODEC = StreamCodec.composite(DIMENSION, Look::dimension, ByteBufCodecs.optional(ChunkPos.STREAM_CODEC), Look::chunk, Look::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: there is nothing to look at from afar (any more). */
    public record LookOver() implements CustomPacketPayload {
        public static final Type<LookOver> TYPE = new Type<>(AtlasMod.id("look_over"));
        public static final StreamCodec<ByteBuf, LookOver> CODEC = StreamCodec.unit(new LookOver());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: everybody around the chunk one looks at from afar, once a second. */
    public record Seen(ChunkPos middle, List<Companion> all) implements CustomPacketPayload {
        public static final Type<Seen> TYPE = new Type<>(AtlasMod.id("seen"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Seen> CODEC = StreamCodec.composite(ChunkPos.STREAM_CODEC, Seen::middle, Companion.CODEC.apply(ByteBufCodecs.list()), Seen::all, Seen::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: all cave floors of a chunk, see {@link dev.alan.atlas.map.Caves}. */
    public record Floors(ResourceKey<Level> dimension, int x, int z, int[] floors) implements CustomPacketPayload {
        public static final Type<Floors> TYPE = new Type<>(AtlasMod.id("floors"));
        public static final StreamCodec<FriendlyByteBuf, Floors> CODEC = StreamCodec.of((out, value) -> {
            DIMENSION.encode(out, value.dimension);
            out.writeInt(value.x).writeInt(value.z).writeInt(value.floors.length);
            for (int floor : value.floors) out.writeInt(floor);
        }, in -> {
            var dimension = DIMENSION.decode(in);
            int x = in.readInt(), z = in.readInt();
            // No chunk has more floors than blocks, and none that is honest claims to.
            var floors = new int[Math.min(in.readInt(), in.readableBytes() / 4)];
            for (int i = 0; i < floors.length; i++) floors[i] = in.readInt();
            return new Floors(dimension, x, z, floors);
        });
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: a chunk the player has not been to. */
    public record Reveal(ResourceKey<Level> dimension, ChunkSample chunk) implements CustomPacketPayload {
        public static final Type<Reveal> TYPE = new Type<>(AtlasMod.id("reveal"));
        public static final StreamCodec<FriendlyByteBuf, Reveal> CODEC = StreamCodec.of(Reveal::write, Reveal::read);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        private static void write(FriendlyByteBuf out, Reveal reveal) {
            DIMENSION.encode(out, reveal.dimension);
            out.writeInt(reveal.chunk.x()).writeInt(reveal.chunk.z()).writeBytes(reveal.chunk.columns());
            for (short height : reveal.chunk.heights()) out.writeShort(height);
            for (String biome : reveal.chunk.biomes()) out.writeUtf(biome);
        }

        private static Reveal read(FriendlyByteBuf in) {
            var dimension = DIMENSION.decode(in);
            int x = in.readInt(), z = in.readInt();
            var columns = new byte[256];
            in.readBytes(columns);
            var heights = new short[256];
            for (int i = 0; i < 256; i++) heights[i] = in.readShort();
            var biomes = new String[16];
            for (int i = 0; i < 16; i++) biomes[i] = in.readUtf();
            return new Reveal(dimension, new ChunkSample(x, z, columns, heights, biomes));
        }
    }
}
