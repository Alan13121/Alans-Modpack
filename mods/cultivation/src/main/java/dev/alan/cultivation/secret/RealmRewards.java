package dev.alan.cultivation.secret;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.alchemy.Brewing;
import dev.alan.cultivation.spell.Element;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** The share of everybody who fought a beast king, straight into their hands. Whoever is dead or gone at that moment gets it when they are back. */
public final class RealmRewards {
    /** What is still to be handed over. Immutable. */
    record Owed(UUID player, Element element, int grade) {
        static final Codec<Owed> CODEC = RecordCodecBuilder.create(i -> i.group(UUIDUtil.CODEC.fieldOf("player").forGetter(Owed::player),
            Element.CODEC.fieldOf("element").forGetter(Owed::element), Codec.INT.fieldOf("grade").forGetter(Owed::grade)).apply(i, Owed::new));
    }

    private RealmRewards() {}

    public static void owe(MinecraftServer server, UUID player, Element element, int grade) { RealmStore.get(server).owe(new Owed(player, element, grade)); }

    static void tick(MinecraftServer server) {
        var store = RealmStore.get(server);
        if (store.owed().isEmpty()) return;
        for (Owed owed : store.owed()) {
            var player = server.getPlayerList().getPlayer(owed.player());
            if (player == null || !player.isAlive() || player.isSpectator()) continue;
            store.settle(owed);
            give(player, owed);
        }
    }

    private static void give(ServerPlayer player, Owed owed) {
        player.sendSystemMessage(Component.translatable("cultivation.secret.reward", SecretRealms.name(owed.element(), owed.grade())).withStyle(ChatFormatting.GOLD));
        for (var stack : RealmLoot.king(player.getRandom(), owed.element(), owed.grade())) {
            player.sendSystemMessage(Component.literal(" · ").append(stack.getDisplayName()).append(" ×" + stack.getCount()));
            Brewing.give(player, stack);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1, 0.8f);
    }
}
