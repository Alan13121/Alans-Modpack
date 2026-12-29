package dev.alan.mechanism;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A drawing of a building. What one does with it is done on the client, see Drawing there. */
public final class ScrollItem extends Item {
    public ScrollItem(Properties properties) { super(properties); }

    public static ItemStack of(Scroll scroll) {
        var stack = new ItemStack(MechanismsMod.SCROLL_ITEM);
        stack.set(MechanismsMod.SCROLL, scroll);
        return stack;
    }

    @Override public Component getName(ItemStack stack) {
        var scroll = stack.get(MechanismsMod.SCROLL);
        return scroll == null || scroll.name().isEmpty() ? super.getName(stack) : Component.translatable("mechanism.scroll.named", scroll.name());
    }

    @Override @SuppressWarnings("deprecation") public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        var scroll = stack.get(MechanismsMod.SCROLL);
        if (scroll == null) {
            lines.accept(Component.translatable("mechanism.scroll.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        lines.accept(Component.translatable("mechanism.scroll.size", scroll.size().getX(), scroll.size().getY(), scroll.size().getZ(), scroll.blocks()).withStyle(ChatFormatting.GRAY));
    }
}
