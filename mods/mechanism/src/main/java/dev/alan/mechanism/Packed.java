package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** A puppet that has been folded up. @param used places of its pack that are taken, only to be shown @param data what the puppet knows and has; empty for one that is new. Not to be changed */
public record Packed(Look look, int used, CompoundTag data) {
    public static final Packed PLAIN = fresh(Look.PLAIN);
    public static final Codec<Packed> CODEC = RecordCodecBuilder.create(i -> i.group(Look.CODEC.fieldOf("look").forGetter(Packed::look), Codec.INT.optionalFieldOf("used", 0).forGetter(Packed::used),
        CompoundTag.CODEC.optionalFieldOf("data", new CompoundTag()).forGetter(Packed::data)).apply(i, Packed::new));
    /** All of it goes to the client, because in creative mode the client sends it back. */
    public static final StreamCodec<RegistryFriendlyByteBuf, Packed> STREAM_CODEC = StreamCodec.composite(Look.STREAM_CODEC, Packed::look, ByteBufCodecs.VAR_INT, Packed::used, ByteBufCodecs.TRUSTED_COMPOUND_TAG, Packed::data, Packed::new);

    public static Packed fresh(Look look) { return new Packed(look, 0, new CompoundTag()); }
}
