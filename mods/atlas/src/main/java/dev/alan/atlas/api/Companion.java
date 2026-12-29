package dev.alan.atlas.api;

import dev.alan.atlas.map.Sign;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/** Somebody the map always shows. @param id the entity's, so that the map can follow it closely while it is near */
public record Companion(UUID id, Component name, Vec3 at, Sign sign, int color) {
    public static final StreamCodec<RegistryFriendlyByteBuf, Companion> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Companion::id, ComponentSerialization.TRUSTED_STREAM_CODEC, Companion::name,
        Vec3.STREAM_CODEC, Companion::at, ByteBufCodecs.idMapper(i -> Sign.values()[i], Sign::ordinal), Companion::sign, ByteBufCodecs.INT, Companion::color, Companion::new);
}
