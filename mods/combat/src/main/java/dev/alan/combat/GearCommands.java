package dev.alan.combat;

import com.mojang.brigadier.CommandDispatcher;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Operator commands, mostly for testing: /combat trinkets wears every trinket, /combat gear gives armor and a bow with every upgrade they can hold. */
final class GearCommands {
    private record Upgrade(Item material, int count) {}

    private static final List<Item> ARMOR = List.of(Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS);
    /** Ten levels a piece; from the seventh on every level takes two. */
    private static final List<Upgrade> ORES = List.of(new Upgrade(Items.DIAMOND, 4), new Upgrade(Items.IRON_INGOT, 2), new Upgrade(Items.EMERALD, 8));
    /** Eight levels. */
    private static final List<Upgrade> BOW = List.of(new Upgrade(Items.REDSTONE, 3), new Upgrade(Items.ENDER_PEARL, 1), new Upgrade(Items.BLAZE_POWDER, 2), new Upgrade(Items.GUNPOWDER, 2));

    private GearCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("combat").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("trinkets").executes(c -> {
                wearAll(c.getSource().getPlayerOrException());
                c.getSource().sendSuccess(() -> Component.translatable("combat.command.trinkets", Trinkets.total()), false);
                return Trinkets.total();
            }))
            .then(Commands.literal("gear").executes(c -> {
                gear(c.getSource().getPlayerOrException());
                c.getSource().sendSuccess(() -> Component.translatable("combat.command.gear"), false);
                return 1;
            })));
    }

    /** Fills every slot, handing out the bags it takes to have that many. What was worn is part of "every trinket", so nothing is lost. */
    private static void wearAll(ServerPlayer player) {
        int bags = Trinkets.total() - Trinkets.BASE_SLOTS - Trinkets.bags(player);
        if (bags > 0) give(player, new ItemStack(CombatMod.TRINKET_BAG, bags));
        player.setAttached(CombatMod.SLOTS, new TrinketSlots(Trinkets.all().stream().map(t -> BuiltInRegistries.ITEM.getKey(t.item()).toString()).toList()));
        Trinkets.refresh(player);
    }

    private static void gear(ServerPlayer player) {
        for (Item piece : ARMOR) {
            ItemStack stack = new ItemStack(piece);
            for (Upgrade ore : ORES) stack = ArmorUpgrades.plan(stack, new ItemStack(ore.material, ore.count)).stack();
            EquipmentSlot slot = ArmorUpgrades.armorSlot(stack);
            if (player.getItemBySlot(slot).isEmpty()) player.setItemSlot(slot, stack);
            else give(player, stack);
        }
        ItemStack bow = new ItemStack(Items.BOW);
        for (Upgrade material : BOW) bow = BowUpgrades.plan(bow, new ItemStack(material.material, material.count)).stack();
        give(player, bow);
        give(player, new ItemStack(Items.ARROW, 64));
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.spawnAtLocation(player.level(), stack);
    }
}
