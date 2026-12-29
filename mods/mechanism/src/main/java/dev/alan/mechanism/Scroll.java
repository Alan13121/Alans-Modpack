package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.Vec3i;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What is written on a scroll: only which blueprint it is. The blueprint itself is with the world, see {@link Blueprints}. @param blocks how many it takes, only to be shown, like the size */
public record Scroll(UUID plan, String name, Vec3i size, int blocks) {
    public static final Codec<Scroll> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("plan").forGetter(Scroll::plan), Codec.STRING.optionalFieldOf("name", "").forGetter(Scroll::name),
        Vec3i.CODEC.fieldOf("size").forGetter(Scroll::size), Codec.INT.optionalFieldOf("blocks", 0).forGetter(Scroll::blocks)).apply(i, Scroll::new));
    public static final StreamCodec<ByteBuf, Scroll> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Scroll::plan, ByteBufCodecs.STRING_UTF8, Scroll::name, Vec3i.STREAM_CODEC, Scroll::size, ByteBufCodecs.VAR_INT, Scroll::blocks, Scroll::new);

    public Scroll named(String name) { return new Scroll(plan, name, size, blocks); }
}
