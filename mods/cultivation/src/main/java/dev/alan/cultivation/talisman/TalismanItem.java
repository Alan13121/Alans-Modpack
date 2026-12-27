package dev.alan.cultivation.talisman;

import dev.alan.cultivation.pet.PetFeeding;
import dev.alan.cultivation.treasure.TreasureContent;
import dev.alan.cultivation.treasure.TreasureItem;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A drawn sheet. Its quality is the same component treasures use. */
public final class TalismanItem extends Item {
    /** As long as anyone could hold a button. */
    private static final int HOLD = 72000;
    public final Talisman talisman;

    public TalismanItem(Talisman talisman, Properties properties) {
        super(properties);
        this.talisman = talisman;
    }

    public static ItemStack stack(Talisman talisman, int quality, int count) {
        var stack = new ItemStack(TalismanContent.ITEMS.get(talisman), count);
        stack.set(TreasureContent.QUALITY, quality);
        return stack;
    }

    /** What it does at this quality. */
    public static Component effect(Talisman talisman, int quality) { return Component.translatable(talisman.translationKey() + ".effect", amount(talisman, quality)); }

    /** The same from the lowest to the highest quality. */
    public static Component effect(Talisman talisman) {
        int low = amount(talisman, 1), high = amount(talisman, Tracing.MAX_QUALITY);
        return low == high ? effect(talisman, 1) : Component.translatable(talisman.translationKey() + ".effect", low + "-" + high);
    }

    private static int amount(Talisman talisman, int quality) { return talisman.element() ? (int) talisman.damage(quality, 0, 1) : talisman == Talisman.PASSAGE ? (int) Passages.RANGE : talisman.seconds(quality); }

    /** Where it sticks. */
    public static Component place(Talisman talisman) { return Component.translatable("cultivation.talisman.sticks", Component.translatable(TalismanArts.place(talisman))); }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isSpectator()) return InteractionResult.PASS;
        // While the button that threw one is held, it neither mounts a pet nor swallows anything once the hand is empty.
        PetFeeding.busy(player);
        var stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer server)) {
            // One leaves the hand at once; only the rest can gather for a volley.
            if (talisman.five() && (stack.getCount() > 1 || player.hasInfiniteMaterials())) player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        boolean used = TalismanArts.use(server, stack, talisman, TreasureItem.quality(stack));
        if (talisman.five() && !stack.isEmpty()) player.startUsingItem(hand);
        return used ? InteractionResult.SUCCESS_SERVER : InteractionResult.CONSUME;
    }

    // --- holding the button

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return talisman.five() ? HOLD : 0; }

    @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) { if (user instanceof ServerPlayer player) Volley.hold(player, stack, talisman, HOLD - left); }

    @Override public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int left) {
        if (user instanceof ServerPlayer player) Volley.release(player, stack, talisman, HOLD - left);
        return true;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(effect(talisman, TreasureItem.quality(stack)).copy().withStyle(ChatFormatting.GRAY));
        lines.accept(place(talisman).copy().withStyle(ChatFormatting.DARK_AQUA));
        if (talisman.five()) lines.accept(Component.translatable("cultivation.talisman.volley.hint", Volley.MOST).withStyle(ChatFormatting.DARK_AQUA));
        if (talisman.self()) lines.accept(Component.translatable("cultivation.talisman.self").withStyle(ChatFormatting.DARK_AQUA));
    }

    @Override public Component getName(ItemStack stack) {
        var quality = TreasureItem.qualityName(TreasureItem.quality(stack));
        return Component.translatable("cultivation.treasure.name", quality, super.getName(stack)).withStyle(quality.getStyle());
    }
}
