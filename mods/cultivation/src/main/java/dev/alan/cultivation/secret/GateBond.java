package dev.alan.cultivation.secret;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.spell.Element;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The realm a gate core in someone's hands belongs to, and what one can tell about it by looking at the core. Immutable. */
public record GateBond(int realm, Element element, int grade) {
    public static final Codec<GateBond> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("realm").forGetter(GateBond::realm),
        Element.CODEC.fieldOf("element").forGetter(GateBond::element), Codec.intRange(1, 5).fieldOf("grade").forGetter(GateBond::grade)).apply(i, GateBond::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, GateBond> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);
}
