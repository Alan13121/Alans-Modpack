package dev.alan.cultivation.treasure;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A treasure in the hand. Its quality, where it has one, is a component. */
public final class TreasureItem extends Item {
    private static final ChatFormatting[] COLORS = {ChatFormatting.WHITE, ChatFormatting.GREEN, ChatFormatting.AQUA, ChatFormatting.LIGHT_PURPLE, ChatFormatting.GOLD};
    public final Treasure treasure;

    public TreasureItem(Treasure treasure, Properties properties) {
        super(properties);
        this.treasure = treasure;
    }

    public static int quality(ItemStack stack) { return Math.clamp(stack.getOrDefault(TreasureContent.QUALITY, 1), 1, Treasure.MAX_QUALITY); }

    /** A treasure that can be hammered again. */
    public static boolean reforgeable(ItemStack stack) { return stack.getItem() instanceof TreasureItem item && item.treasure.graded; }

    public static ItemStack stack(Treasure treasure, int quality) {
        var stack = new ItemStack(TreasureContent.ITEMS.get(treasure));
        if (treasure.graded) stack.set(TreasureContent.QUALITY, quality);
        return stack;
    }

    public static Component qualityName(int quality) { return Component.translatable("cultivation.quality." + quality).withStyle(COLORS[Math.clamp(quality, 1, COLORS.length) - 1]); }

    @Override public Component getName(ItemStack stack) {
        if (!treasure.graded) return super.getName(stack);
        int quality = quality(stack);
        return Component.translatable("cultivation.treasure.name", Component.translatable("cultivation.quality." + quality), super.getName(stack)).withStyle(COLORS[quality - 1]);
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isSpectator()) return InteractionResult.PASS;
        // Swings only when something happened, which only the server knows.
        if (!(player instanceof ServerPlayer server)) return InteractionResult.CONSUME;
        return treasure.use(server, quality(player.getItemInHand(hand))) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        int q = quality(stack);
        String key = "cultivation.treasure." + treasure.key;
        Object[] held = {}, eye = {};
        switch (treasure) {
            case BELL -> {
                held = new Object[] {(int) Treasure.bellRange(q), seconds(Treasure.bellStun(q))};
                eye = new Object[] {SoulBell.EVERY / 20, seconds(Treasure.bellStun(q))};
            }
            case SEAL -> {
                held = new Object[] {(int) Treasure.sealDamage(q), Treasure.sealRadius(q)};
                eye = new Object[] {SealEntity.EVERY / 20, (int) Treasure.sealEyeDamage(q)};
            }
            case BOAT -> {}
        }
        lines.accept(Component.translatable(key + ".held", held).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable(key + ".eye", eye).withStyle(ChatFormatting.DARK_AQUA));
    }

    private static String seconds(int ticks) { return ticks % 20 == 0 ? String.valueOf(ticks / 20) : String.valueOf(ticks / 20.0); }
}
