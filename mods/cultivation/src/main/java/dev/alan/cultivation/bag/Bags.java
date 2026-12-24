package dev.alan.cultivation.bag;

import dev.alan.cultivation.Guide;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** What can be done with storage bags. */
public final class Bags {
    /** How far a bag draws things in. */
    public static final double REACH = 8;

    private Bags() {}

    /** Everything but other storage bags and boxes or bundles with something inside. */
    public static boolean fits(ItemStack stack) {
        if (stack.getItem() instanceof StorageBagItem) return false;
        var container = stack.get(DataComponents.CONTAINER);
        if (container != null && container.nonEmptyItemCopyStream().findAny().isPresent()) return false;
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        return bundle == null || bundle.isEmpty();
    }

    private static @Nullable UUID id(ItemStack stack) {
        BagMark mark = stack.get(BagContent.MARK);
        return stack.getItem() instanceof StorageBagItem && mark != null ? mark.id() : null;
    }

    static boolean carries(Player player, UUID id) {
        if (id.equals(id(player.containerMenu.getCarried()))) return true;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) if (id.equals(id(inventory.getItem(i)))) return true;
        return false;
    }

    /** The bags this player may use, in the order of the inventory. */
    static List<ItemStack> own(ServerPlayer player) {
        var out = new ArrayList<ItemStack>();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!(stack.getItem() instanceof StorageBagItem)) continue;
            BagMark mark = stack.get(BagContent.MARK);
            if (mark == null || mark.owner().equals(player.getUUID())) out.add(stack);
        }
        return out;
    }

    static BagStore.@Nullable Contents contents(ServerPlayer player, ItemStack bag) {
        UUID id = id(bag);
        return id == null ? null : BagStore.get(player.level().getServer(), id);
    }

    /** Binds a new bag to the player. False when it belongs to someone else. */
    private static boolean claim(ServerPlayer player, ItemStack bag) {
        BagMark mark = bag.get(BagContent.MARK);
        if (mark == null) {
            bag.set(BagContent.MARK, new BagMark(UUID.randomUUID(), player.getUUID(), player.getGameProfile().name()));
            player.level().sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.2, player.getZ(), 30, 0.4, 0.5, 0.4, 0.4);
            Guide.grant(player, "ch7/storage_bag");
            return true;
        }
        if (mark.owner().equals(player.getUUID())) return true;
        player.sendOverlayMessage(Component.translatable("cultivation.bag.not_yours", mark.ownerName()));
        return false;
    }

    static void open(ServerPlayer player, ItemStack bag) {
        if (!(bag.getItem() instanceof StorageBagItem item) || !claim(player, bag)) return;
        var contents = contents(player, bag);
        UUID id = id(bag);
        player.openMenu(new SimpleMenuProvider((window, inventory, p) -> new BagMenu(item.tier, window, inventory, id, contents), bag.getHoverName()));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 0.8f, 0.8f);
    }

    /** The key: opens the first bag, wherever it is carried. */
    public static void openFirst(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        var bags = own(player);
        if (bags.isEmpty()) player.sendOverlayMessage(Component.translatable("cultivation.bag.none"));
        else open(player, bags.getFirst());
    }

    /** Draws in everything lying around. */
    static void collect(ServerPlayer player, ItemStack bag) {
        if (!(bag.getItem() instanceof StorageBagItem item) || !claim(player, bag)) return;
        var contents = contents(player, bag);
        int taken = 0;
        boolean left = false;
        // What has just been dropped still waits to be picked up; drawing it in does not have to.
        for (ItemEntity entity : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(REACH), e -> e.isAlive() && !((Pickup) e).cultivation$notFor(player))) {
            ItemStack stack = entity.getItem().copy();
            if (!fits(stack)) continue;
            int moved = contents.insert(stack, item.tier.size);
            if (!stack.isEmpty()) left = true;
            if (moved == 0) continue;
            taken += moved;
            player.take(entity, moved);
            if (stack.isEmpty()) entity.discard();
            else entity.setItem(stack);
        }
        player.sendOverlayMessage(Component.translatable(left ? "cultivation.bag.full" : taken == 0 ? "cultivation.bag.nothing" : "cultivation.bag.collected", taken));
        if (taken > 0) player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 1f, 1.2f);
    }

    /** Which players an item on the ground is not meant for. Every {@link ItemEntity} is one. */
    public interface Pickup { boolean cultivation$notFor(Player player); }

    /** Before the inventory of a dead player is scattered: bound bags stay with their owner. */
    public static void keep(ServerPlayer player) {
        var kept = new ArrayList<>(player.getAttachedOrElse(BagContent.KEPT, List.of()));
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            BagMark mark = inventory.getItem(i).get(BagContent.MARK);
            if (mark == null || !mark.owner().equals(player.getUUID())) continue;
            kept.add(new ItemStackWithSlot(i, inventory.removeItemNoUpdate(i)));
        }
        if (!kept.isEmpty()) player.setAttached(BagContent.KEPT, List.copyOf(kept));
    }

    /** Back alive: each bag returns to where it was. */
    public static void giveBack(ServerPlayer player) {
        var kept = player.removeAttached(BagContent.KEPT);
        if (kept == null) return;
        Inventory inventory = player.getInventory();
        for (ItemStackWithSlot bag : kept) {
            ItemStack stack = bag.stack().copy();
            if (inventory.getItem(bag.slot()).isEmpty()) inventory.setItem(bag.slot(), stack);
            else dev.alan.cultivation.alchemy.Brewing.give(player, stack);
        }
    }
}
