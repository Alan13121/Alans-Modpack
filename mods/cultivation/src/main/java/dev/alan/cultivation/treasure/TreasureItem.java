package dev.alan.cultivation.treasure;

import dev.alan.cultivation.array.Arrays;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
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
        if (treasure.graded) setQuality(stack, quality);
        return stack;
    }

    public static void setQuality(ItemStack stack, int quality) {
        stack.set(TreasureContent.QUALITY, quality);
        if (stack.getItem() instanceof TreasureItem item && item.treasure == Treasure.WHIP) stack.set(DataComponents.ATTRIBUTE_MODIFIERS, GodWhip.attributes(quality));
    }

    /** On top of what the weapon and the realm do already. */
    @Override public float getAttackDamageBonus(Entity victim, float damage, DamageSource source) { return treasure == Treasure.WHIP ? damage * (GodWhip.times(victim, source.getWeaponItem()) - 1) : 0; }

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
        var stack = player.getItemInHand(hand);
        return treasure.use(server, quality(stack), Inlay.of(stack)) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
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
            case VASE -> {
                held = new Object[] {JadeVase.RANGE, (int) Treasure.vaseHeal(q)};
                eye = new Object[] {Inlay.number(Treasure.vaseEyeHeal(q))};
            }
            case FAN -> {
                held = new Object[] {(int) Treasure.fanDistance(q)};
                eye = new Object[] {PlantainFan.EVERY / 20, (int) Treasure.fanEyeDistance(q)};
            }
            case BASIN -> {
                held = new Object[] {(int) Treasure.basinRange(q)};
                eye = new Object[] {percent(Treasure.basinChance(q))};
            }
            case WHEELS -> held = eye = new Object[] {percent(Treasure.wheelSpeed(q))};
            case WHIP -> {
                held = new Object[] {(int) Treasure.whipDamage(q)};
                eye = new Object[] {percent(Treasure.whipEyeBonus(q))};
            }
            case RING -> {
                held = new Object[] {(int) Treasure.ringDamage(q), Treasure.ringTargets(q)};
                eye = new Object[] {Treasure.ringEyeTargets(q)};
            }
        }
        lines.accept(Component.translatable(key + ".held", held).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable(key + ".eye", eye).withStyle(ChatFormatting.DARK_AQUA));
        Inlay inlay = Inlay.of(stack);
        if (inlay != null) lines.accept(Component.translatable("cultivation.inlay", inlay.core().getHoverName(), inlay.description()).withColor(inlay.element().color));
        else if (treasure.inlayable()) lines.accept(Component.translatable("cultivation.inlay.none").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static String seconds(int ticks) { return Inlay.number(ticks / 20.0); }
    private static int percent(double share) { return (int) Math.round(share * 100); }
}
