package dev.alan.cultivation.beast;

import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.pet.PetFeeding;
import dev.alan.cultivation.spell.Element;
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
import net.minecraft.world.level.Level;

/** The core of a spirit beast; element and grade are components. Swallowed, brewed with or dissolved. */
public final class InnerCoreItem extends Item {
    public InnerCoreItem(Properties properties) { super(properties); }

    public static int grade(ItemStack stack) { return BeastGrade.clamp(stack.getOrDefault(BeastContent.CORE_GRADE, 1)); }
    public static Element element(ItemStack stack) { return stack.getOrDefault(BeastContent.CORE_ELEMENT, Element.METAL); }

    public static ItemStack stack(Element element, int grade, int count) {
        var stack = new ItemStack(BeastContent.CORE, count);
        stack.set(BeastContent.CORE_ELEMENT, element);
        stack.set(BeastContent.CORE_GRADE, BeastGrade.clamp(grade));
        return stack;
    }

    @Override public Component getName(ItemStack stack) {
        return Component.translatable("cultivation.core.name", BeastGrade.name(grade(stack)), Component.translatable(element(stack).translationKey()), super.getName(stack));
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        // The rest of the click that has just fed a pet.
        if (PetFeeding.still(player)) return InteractionResult.FAIL;
        Component useless = CoreEffects.useless(player, element(player.getItemInHand(hand)));
        if (useless != null) {
            if (player instanceof ServerPlayer server) server.sendOverlayMessage(useless);
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 16; }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.EAT; }

    /** One core, or while sneaking as many as still do something. */
    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player)) return stack;
        int before = Cultivations.progress(player).cultivation(), most = player.isShiftKeyDown() ? stack.getCount() : 1, eaten = 0;
        while (eaten < most && CoreEffects.swallow(player, element(stack), grade(stack))) eaten++;
        if (eaten == 0) return stack;
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.5f, 1.2f);
        player.sendOverlayMessage(Component.translatable("cultivation.message.core_swallowed", eaten, Cultivations.progress(player).cultivation() - before));
        stack.consume(eaten, player);
        return stack;
    }
}
