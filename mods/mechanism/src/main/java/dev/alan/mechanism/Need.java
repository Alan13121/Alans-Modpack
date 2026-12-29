package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.jspecify.annotations.Nullable;

/** Something that a part of a puppet is made of. @param tag any of these, unless there is one certain item */
public record Need(@Nullable TagKey<Item> tag, @Nullable Item item, int count) {
    static Need of(TagKey<Item> tag, int count) { return new Need(tag, null, count); }
    static Need of(ItemLike item, int count) { return new Need(null, item.asItem(), count); }

    /** Only plain things are used up, nothing that has a name or is worn. */
    public boolean fits(ItemStack stack) { return !stack.isEmpty() && (tag == null ? stack.is(item) : stack.is(tag)) && stack.getComponentsPatch().isEmpty(); }

    public int in(Inventory inventory) {
        int count = 0;
        for (ItemStack stack : inventory) if (fits(stack)) count += stack.getCount();
        return count;
    }

    /** What to show for it. */
    public List<ItemStack> shown() {
        return (tag == null ? Stream.of(item) : BuiltInRegistries.ITEM.get(tag).stream().flatMap(HolderSet::stream).map(holder -> holder.value())).map(one -> new ItemStack(one, count)).toList();
    }

    /** Takes all of it out of the inventory, or nothing. @return the very things that were taken, or null */
    static @Nullable List<ItemStack> take(ServerPlayer player, List<Need> needs) {
        var taken = new ArrayList<ItemStack>();
        var inventory = player.getInventory();
        for (Need need : needs) {
            int left = need.count;
            for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
                if (!need.fits(inventory.getItem(slot))) continue;
                ItemStack part = inventory.removeItem(slot, left);
                left -= part.getCount();
                taken.add(part);
            }
            if (left > 0) {
                give(player, taken);
                return null;
            }
        }
        return taken;
    }

    static void give(ServerPlayer player, List<ItemStack> stacks) { for (ItemStack stack : stacks) player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY); }
}
