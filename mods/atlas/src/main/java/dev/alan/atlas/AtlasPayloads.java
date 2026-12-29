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
