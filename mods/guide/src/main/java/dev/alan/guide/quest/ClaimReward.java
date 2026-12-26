package dev.alan.guide.quest;

import dev.alan.guide.GuideMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: pay out this quest, or every finished one when the id is empty. */
public record ClaimReward(String quest) implements CustomPacketPayload {
    public static final Type<ClaimReward> TYPE = new Type<>(GuideMod.id("claim_reward"));
    public static final StreamCodec<ByteBuf, ClaimReward> CODEC = ByteBufCodecs.stringUtf8(256).map(ClaimReward::new, ClaimReward::quest);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
