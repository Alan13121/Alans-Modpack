package dev.alan.cultivation.spell;

import dev.alan.cultivation.array.ArrayContent;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/** Drawing on the spirit stones in one's hands while meditating, one stone every two seconds. */
public final class StoneMeditation {
    private static final int SECONDS = 2;

    private StoneMeditation() {}

    /** The stack to draw on now, or an empty one. Call it once a second. */
    public static ItemStack ready(ServerPlayer player) {
        if (!(player.getVehicle() instanceof SeatEntity seat)) return ItemStack.EMPTY;
        int seconds = seat.tickCount / 20;
        if (seconds == 0 || seconds % SECONDS != 0) return ItemStack.EMPTY;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (worth(stack) > 0) return stack;
        }
        return ItemStack.EMPTY;
    }

    public static int worth(ItemStack stack) {
        var stone = ArrayContent.stone(stack);
        return stone == null ? 0 : stone.cultivation();
    }

    /** Uses up one stone and returns its name. */
    public static Component consume(ServerPlayer player, ItemStack stack) {
        Component name = stack.getHoverName();
        player.level().sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(stack)),
            player.getX(), player.getY() + 0.9, player.getZ(), 10, 0.25, 0.2, 0.25, 0.04);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.6f, 1.3f);
        stack.consume(1, player);
        return name;
    }
}
