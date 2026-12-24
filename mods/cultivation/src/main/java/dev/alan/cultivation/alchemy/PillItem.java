package dev.alan.cultivation.alchemy;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/** One kind of pill in every grade; the grade is a component. */
public final class PillItem extends Item {
    public final Pill pill;

    public PillItem(Pill pill, Properties properties) {
        super(properties);
        this.pill = pill;
    }

    public static int grade(ItemStack stack) { return Math.clamp(stack.getOrDefault(AlchemyContent.GRADE, 1), 1, Grade.MAX); }

    public static ItemStack stack(Pill pill, int grade, int count) {
        var stack = new ItemStack(AlchemyContent.PILLS.get(pill), count);
        stack.set(AlchemyContent.GRADE, grade);
        return stack;
    }

    @Override public Component getName(ItemStack stack) { return Component.translatable("cultivation.pill.name", Grade.name(grade(stack)), super.getName(stack)); }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        Component useless = PillEffects.useless(player, pill, grade(player.getItemInHand(hand)));
        if (useless != null) {
            if (player instanceof net.minecraft.server.level.ServerPlayer server) server.sendOverlayMessage(useless);
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 16; }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.EAT; }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level instanceof ServerLevel server) {
            PillEffects.apply(entity, pill, grade(stack));
            server.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.5f, 1.4f);
        }
        stack.consume(1, entity);
        return stack;
    }
}
