package dev.alan.cultivation;

import dev.alan.cultivation.tribulation.Tribulations;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** What the client may ask for. The server decides what, if anything, happens. */
public final class CultivationPayloads {
    private CultivationPayloads() {}

    public record SelectPath(Identifier path) implements CustomPacketPayload {
        public static final Type<SelectPath> TYPE = new Type<>(CultivationMod.id("select_path"));
        static final StreamCodec<ByteBuf, SelectPath> CODEC = Identifier.STREAM_CODEC.map(SelectPath::new, SelectPath::path);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record UseArt(int slot) implements CustomPacketPayload {
        public static final Type<UseArt> TYPE = new Type<>(CultivationMod.id("use_art"));
        static final StreamCodec<ByteBuf, UseArt> CODEC = ByteBufCodecs.VAR_INT.map(UseArt::new, UseArt::slot);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record StartTribulation() implements CustomPacketPayload {
        public static final Type<StartTribulation> TYPE = new Type<>(CultivationMod.id("start_tribulation"));
        static final StreamCodec<ByteBuf, StartTribulation> CODEC = StreamCodec.unit(new StartTribulation());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void register() {
        PayloadTypeRegistry.serverboundPlay().register(SelectPath.TYPE, SelectPath.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(UseArt.TYPE, UseArt.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(StartTribulation.TYPE, StartTribulation.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SelectPath.TYPE, (payload, context) -> Cultivations.select(context.player(), payload.path()));
        ServerPlayNetworking.registerGlobalReceiver(StartTribulation.TYPE, (payload, context) -> Tribulations.start(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(UseArt.TYPE, (payload, context) -> {
            var player = context.player();
            Path path = Cultivations.path(player);
            if (path == null || !player.isAlive() || player.isSpectator()) return;
            if (ShapeshiftLink.transformed(player)) player.sendOverlayMessage(Component.translatable("cultivation.message.human_only"));
            else path.arts().use(player, payload.slot());
        });
    }
}
