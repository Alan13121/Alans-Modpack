package dev.alan.cultivation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** A player's whole cultivation: the path being walked and what was reached on every path. Immutable. */
public record Cultivation(Optional<Identifier> path, Map<Identifier, PathProgress> progress) {
    public static final Cultivation MORTAL = new Cultivation(Optional.empty(), Map.of());
    public static final Codec<Cultivation> CODEC = RecordCodecBuilder.create(i -> i.group(
        Identifier.CODEC.optionalFieldOf("path").forGetter(Cultivation::path),
        Codec.unboundedMap(Identifier.CODEC, PathProgress.CODEC).optionalFieldOf("progress", Map.of()).forGetter(Cultivation::progress)
    ).apply(i, Cultivation::new));
    public static final StreamCodec<ByteBuf, Cultivation> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public Cultivation { progress = Map.copyOf(progress); }

    public PathProgress on(Identifier id) { return progress.getOrDefault(id, PathProgress.START); }

    /** Walks another path. Everything reached on the old one stays saved. */
    public Cultivation walk(Identifier id) { return with(id, on(id)); }

    /** Replaces the progress on a path and makes it the current one. */
    public Cultivation with(Identifier id, PathProgress value) {
        var next = new HashMap<>(progress);
        next.put(id, value);
        return new Cultivation(Optional.of(id), next);
    }
}
