package dev.alan.cultivation.bag;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Fills up a hand from the storage bags when it has used up what it held.
 * Only using something up counts, so everything that uses items is watched, rather than the hand: throwing away or putting away must not bring more.
 */
public final class Refill {
    private record Due(ServerPlayer player, int slot, ItemStack used) {}
    private static final List<Due> DUE = new ArrayList<>();

    private Refill() {}

    private static int slot(ServerPlayer player, InteractionHand hand) { return hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND; }

    /** Runs something that may use up what is in the hand. */
    public static <T> T watch(ServerPlayer player, InteractionHand hand, Supplier<T> use) {
        ItemStack before = player.getItemInHand(hand).copy();
        int slot = slot(player, hand);
        T result = use.get();
        if (!before.isEmpty() && player.getInventory().getItem(slot).isEmpty() && !worn(player, before)) DUE.add(new Due(player, slot, before));
        return result;
    }

    /** Armour put on by using it has not been used up. */
    private static boolean worn(ServerPlayer player, ItemStack stack) {
        var equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && ItemStack.isSameItemSameComponents(player.getItemBySlot(equippable.slot()), stack);
    }

    public static void broken(ServerPlayer player, InteractionHand hand, ItemStack tool) { DUE.add(new Due(player, slot(player, hand), tool.copy())); }

    /** At the end of the tick, when whatever used the item is done with the hand. */
    static void tick() {
        if (DUE.isEmpty()) return;
        var due = List.copyOf(DUE);
        DUE.clear();
        for (Due d : due) if (d.player.isAlive() && !d.player.hasDisconnected() && d.player.getInventory().getItem(d.slot).isEmpty()) fill(d);
    }

    static void clear() { DUE.clear(); }

    /** A tool may be replaced by any of its kind; everything else has to be the very same. */
    static Predicate<ItemStack> like(ItemStack used) {
        return used.isDamageableItem() ? s -> s.is(used.getItem()) : s -> ItemStack.isSameItemSameComponents(s, used);
    }

    private static void fill(Due due) {
        ServerPlayer player = due.player;
        var wanted = like(due.used);
        ItemStack found = ItemStack.EMPTY;
        int left = 0;
        for (ItemStack bag : Bags.own(player)) {
            var contents = Bags.contents(player, bag);
            if (contents == null || !contents.refills()) continue;
            int size = ((StorageBagItem) bag.getItem()).tier.size;
            if (found.isEmpty()) found = contents.take(wanted, size);
            left += contents.count(wanted, size);
        }
        if (found.isEmpty()) return;
        player.getInventory().setItem(due.slot, found);
        // The client has already emptied the hand by itself; one item in place of one item would look unchanged to the server.
        player.connection.send(player.getInventory().createInventoryUpdatePacket(due.slot));
        player.sendOverlayMessage(Component.translatable("cultivation.bag.refilled", found.getHoverName(), String.format("%,d", left)));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.PLAYERS, 0.5f, 1.3f);
    }
}
