package dev.alan.cultivation.bag;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What a bag remembers once a drop of blood has bound it: which contents are its own, and whose it is. */
public record BagMark(UUID id, UUID owner, String ownerName) {
    public static final Codec<BagMark> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("id").forGetter(BagMark::id),
        UUIDUtil.CODEC.fieldOf("owner").forGetter(BagMark::owner), Codec.STRING.fieldOf("owner_name").forGetter(BagMark::ownerName)).apply(i, BagMark::new));
    public static final StreamCodec<ByteBuf, BagMark> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, BagMark::id,
        UUIDUtil.STREAM_CODEC, BagMark::owner, ByteBufCodecs.STRING_UTF8, BagMark::ownerName, BagMark::new);
}
