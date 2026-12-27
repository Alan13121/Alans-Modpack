package dev.alan.cultivation.garden;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A cup of tea: to drink, or to hand to somebody else. */
public final class TeaItem extends Item {
    public final Tea tea;

    public TeaItem(Tea tea, Properties properties) {
        super(properties);
        this.tea = tea;
    }

    @SuppressWarnings("deprecation")
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("cultivation.tea." + tea.getSerializedName()).withStyle(ChatFormatting.AQUA));
        lines.accept(Component.translatable("cultivation.tea.how", Tea.DURATION / 1200).withStyle(ChatFormatting.GRAY));
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 24; }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.DRINK; }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) Teas.drink(entity, tea);
        stack.consume(1, entity);
        return stack;
    }

    @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player guest) || guest.isSpectator()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer host) {
            Teas.drink(guest, tea);
            host.sendOverlayMessage(Component.translatable("cultivation.tea.served", guest.getDisplayName(), stack.getHoverName()));
            if (guest instanceof ServerPlayer other) other.sendOverlayMessage(Component.translatable("cultivation.tea.received", host.getDisplayName(), stack.getHoverName()));
            host.level().playSound(null, guest.getX(), guest.getY(), guest.getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.8f, 1);
            stack.consume(1, host);
        }
        return InteractionResult.SUCCESS;
    }
}
