package dev.alan.cultivation.sense;

import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What a nascent soul knows of an enemy. @param you whether it is after the player who is told @param target the name of whoever else it is after, if there is one to be seen */
public record Foe(int id, float health, float most, boolean you, Optional<Component> target) {
    public static final StreamCodec<RegistryFriendlyByteBuf, Foe> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Foe::id, ByteBufCodecs.FLOAT, Foe::health, ByteBufCodecs.FLOAT, Foe::most,
        ByteBufCodecs.BOOL, Foe::you, ByteBufCodecs.optional(ComponentSerialization.TRUSTED_STREAM_CODEC), Foe::target, Foe::new);

    public Component line() {
        var life = Component.literal((int) Math.ceil(health) + "/" + (int) Math.ceil(most));
        return you ? Component.translatable("cultivation.sense.after_you", life) : target.<Component>map(who -> Component.translatable("cultivation.sense.after", life, who)).orElse(life);
    }
}
