package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.Catalyst;
import dev.alan.cultivation.alchemy.Elements;
import dev.alan.cultivation.alchemy.ElementDingItem;
import dev.alan.cultivation.alchemy.Grade;
import dev.alan.cultivation.alchemy.Herb;
import dev.alan.cultivation.array.ArrayBlock;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.bag.BagContent;
import dev.alan.cultivation.bag.StorageBagItem;
import dev.alan.cultivation.pet.PetContent;
import dev.alan.cultivation.alchemy.Pill;
import dev.alan.cultivation.alchemy.PillEffects;
import dev.alan.cultivation.alchemy.PillItem;
import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.beast.CoreEffects;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.sword.NativeSwords;
import dev.alan.cultivation.sword.SwordArts;
import dev.alan.cultivation.treasure.Inlay;
import java.util.List;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The lines under alchemy items. */
final class AlchemyTooltips {
    private AlchemyTooltips() {}

    static void register() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> add(stack, lines));
    }

    private static void add(ItemStack stack, List<Component> lines) {
        if (NativeSwords.devoured(stack) > 0) lines.add(Component.translatable("cultivation.tooltip.native_sword", NativeSwords.devoured(stack)).withStyle(ChatFormatting.AQUA));
        Inlay inlay = Inlay.of(stack);
        if (inlay != null && SwordArts.isSword(stack)) lines.add(Component.translatable("cultivation.inlay", inlay.core().getHoverName(), inlay.description()).withColor(inlay.element().color));
        if (stack.getItem() instanceof dev.alan.cultivation.soul.SoulBannerItem) {
            lines.add(Component.translatable("cultivation.tooltip.soul_banner").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("cultivation.tooltip.soul_banner_use").withStyle(ChatFormatting.DARK_GRAY));
        } else if (stack.is(PetContent.RING)) {
            lines.add(Component.translatable("cultivation.tooltip.spirit_pet_ring").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("cultivation.tooltip.spirit_pet_ring_hold").withStyle(ChatFormatting.DARK_GRAY));
        } else if (stack.getItem() instanceof StorageBagItem bag) {
            var mark = stack.get(BagContent.MARK);
            lines.add(Component.translatable("cultivation.tooltip.bag_size", bag.tier.size).withStyle(ChatFormatting.GRAY));
            lines.add((mark == null ? Component.translatable("cultivation.tooltip.bag_unbound") : Component.translatable("cultivation.tooltip.bag_owner", mark.ownerName())).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("cultivation.tooltip.bag_use", CultivationClient.BAG.getTranslatedKeyMessage()).withStyle(ChatFormatting.DARK_GRAY));
        } else if (stack.getItem() instanceof PillItem item) lines.add(effect(item.pill, PillItem.grade(stack)).withStyle(ChatFormatting.GRAY));
        else if (stack.getItem() instanceof ElementDingItem) {
            Elements inside = stack.getOrDefault(AlchemyContent.ELEMENTS, Elements.NONE);
            lines.add(inside.isEmpty() ? Component.translatable("cultivation.tooltip.ding_empty").withStyle(ChatFormatting.GRAY) : AlchemyScreen.list(inside));
            lines.add(Component.translatable("cultivation.tooltip.ding").withStyle(ChatFormatting.DARK_GRAY));
        } else if (AlchemyContent.typeOf(stack) != null) {
            var type = AlchemyContent.typeOf(stack);
            lines.add(Component.translatable("cultivation.tooltip.cauldron", Grade.name(type.grade)).withStyle(ChatFormatting.GRAY));
            if (type.bindable()) lines.add(Component.translatable("cultivation.tooltip.bindable").withStyle(ChatFormatting.GOLD));
        } else if (ArrayContent.stone(stack) != null) {
            lines.add(Component.translatable("cultivation.array.power", stars(ArrayContent.stone(stack).star())).withStyle(ChatFormatting.GRAY));
            int worth = ArrayContent.stone(stack).cultivation();
            if (worth > 0) lines.add(Component.translatable("cultivation.tooltip.spirit_stone", worth).withStyle(ChatFormatting.DARK_GRAY));
        } else if (ArrayBlock.gatheringStar(stack) > 0) {
            lines.add(Component.translatable("cultivation.array.self").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("cultivation.array.carries", stars(ArrayBlock.gatheringStar(stack))).withStyle(ChatFormatting.DARK_GRAY));
        } else if (stack.is(BeastContent.CORE)) {
            var element = InnerCoreItem.element(stack);
            int grade = InnerCoreItem.grade(stack);
            var player = net.minecraft.client.Minecraft.getInstance().player;
            boolean alchemist = player != null && Cultivations.path(player) == CultivationMod.PILL;
            lines.add(alchemist ? Component.translatable("cultivation.message.core_for_brewing").withStyle(ChatFormatting.GRAY)
                : Component.translatable("cultivation.tooltip.core", CoreEffects.cultivation(grade)).withStyle(ChatFormatting.GRAY));
            Component extra = player == null ? null : CoreEffects.extraLine(player, element, grade);
            if (extra != null) lines.add(extra.copy().withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("cultivation.tooltip.core_brewing", Grade.name(Catalyst.core(element, grade).limit()), Component.translatable(element.translationKey())).withStyle(ChatFormatting.DARK_GRAY));
            lines.add(Component.translatable("cultivation.tooltip.core_inlay", new Inlay(element, grade).description()).withStyle(ChatFormatting.DARK_GRAY));
        } else for (Herb herb : Herb.values()) if (stack.is(AlchemyContent.HERBS.get(herb).asItem())) {
            lines.add(Component.translatable("cultivation.tooltip.herb", Grade.name(herb.limit)).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("cultivation.tooltip." + herb.key()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static Component stars(int star) { return Component.translatable("cultivation.array.star", star); }

    static net.minecraft.network.chat.MutableComponent effect(Pill pill, int grade) {
        String key = pill.translationKey() + ".effect";
        return switch (pill) {
            case QI_GATHERING -> Component.translatable(key, PillEffects.cultivation(grade));
            case REJUVENATION -> Component.translatable(key, PillEffects.healing(grade));
            case VAJRA -> Component.translatable(key, Math.round(PillEffects.hardness(grade) * 100), PillEffects.seconds(grade));
            case SWIFTNESS -> Component.translatable(key, Math.round(PillEffects.SPEED * grade * 100), Math.round(PillEffects.MINING * grade * 100), PillEffects.seconds(grade));
            case TRIBULATION -> Component.translatable(key, Math.round(PillEffects.calming(grade) * 100));
        };
    }
}
