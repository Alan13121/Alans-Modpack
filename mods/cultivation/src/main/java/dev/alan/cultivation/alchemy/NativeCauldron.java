package dev.alan.cultivation.alchemy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The cauldron that is part of its owner: every kind it has devoured, and the elements inside. Immutable. */
public record NativeCauldron(Set<CauldronType> kinds, Elements elements) {
    public static final NativeCauldron NONE = new NativeCauldron(Set.of(), Elements.NONE);
    public static final Codec<NativeCauldron> CODEC = RecordCodecBuilder.create(i -> i.group(
        CauldronType.CODEC.listOf().<Set<CauldronType>>xmap(Set::copyOf, List::copyOf).optionalFieldOf("kinds", Set.of()).forGetter(NativeCauldron::kinds),
        Elements.CODEC.optionalFieldOf("elements", Elements.NONE).forGetter(NativeCauldron::elements)).apply(i, NativeCauldron::new));
    public static final StreamCodec<ByteBuf, NativeCauldron> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public NativeCauldron { kinds = Set.copyOf(kinds); }

    public boolean bound() { return !kinds.isEmpty(); }

    /** Its best kind; this is the grade it brews with. */
    public Optional<CauldronType> best() { return kinds.stream().max(java.util.Comparator.<CauldronType>comparingInt(t -> t.grade).thenComparing(t -> t)); }

    public int grade() { return best().map(t -> t.grade).orElse(0); }

    public NativeCauldron devour(CauldronType type) {
        var next = kinds.isEmpty() ? EnumSet.noneOf(CauldronType.class) : EnumSet.copyOf(kinds);
        next.add(type);
        return new NativeCauldron(next, elements);
    }

    public NativeCauldron with(Elements next) { return new NativeCauldron(kinds, next); }
}
