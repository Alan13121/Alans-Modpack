package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.function.Function;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The three parts a puppet is made of. */
public record Look(Body body, Craft craft, Jade jade) {
    public static final Look PLAIN = new Look(Body.WOOD, Craft.DIG, Jade.REDSTONE);

    /** By name, so that the order may change. */
    static <T extends Enum<T>> Codec<T> named(Class<T> type, Function<T, String> id) {
        return Codec.STRING.comapFlatMap(name -> {
            for (T one : type.getEnumConstants()) if (id.apply(one).equals(name)) return DataResult.success(one);
            return DataResult.error(() -> "unknown " + name);
        }, id);
    }

    public static final Codec<Look> CODEC = RecordCodecBuilder.create(i -> i.group(named(Body.class, Body::id).optionalFieldOf("body", Body.WOOD).forGetter(Look::body),
        named(Craft.class, Craft::id).optionalFieldOf("craft", Craft.DIG).forGetter(Look::craft),
        named(Jade.class, Jade::id).optionalFieldOf("jade", Jade.REDSTONE).forGetter(Look::jade)).apply(i, Look::new));
    public static final StreamCodec<ByteBuf, Look> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(Look::unpack, Look::packed);

    public int packed() { return (jade.ordinal() << 4 | craft.ordinal()) << 4 | body.ordinal(); }
    public static Look unpack(int packed) {
        return new Look(one(Body.values(), packed & 15), one(Craft.values(), packed >> 4 & 15), one(Jade.values(), packed >> 8 & 15));
    }
    private static <T> T one(T[] all, int index) { return all[index < all.length ? index : 0]; }

    public Look with(Body body) { return new Look(body, craft, jade); }
    public Look with(Craft craft) { return new Look(body, craft, jade); }
    public Look with(Jade jade) { return new Look(body, craft, jade); }
}
