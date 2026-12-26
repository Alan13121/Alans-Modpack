package dev.alan.guide.quest;

import dev.alan.guide.GuideMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → client: the player's whole quest progress (about a byte per quest, a few more where something is counted). The vanilla advancement packets leave out everything not yet visible. */
public record QuestSync(QuestProgress progress) implements CustomPacketPayload {
    public static final Type<QuestSync> TYPE = new Type<>(GuideMod.id("quest_sync"));
    public static final StreamCodec<ByteBuf, QuestSync> CODEC = QuestProgress.CODEC.map(QuestSync::new, QuestSync::progress);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
