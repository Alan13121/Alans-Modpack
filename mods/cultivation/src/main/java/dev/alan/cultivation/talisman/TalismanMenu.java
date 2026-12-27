package dev.alan.cultivation.talisman;

import dev.alan.cultivation.Guide;
import dev.alan.cultivation.beast.InnerCoreItem;
import java.util.ArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The talisman desk. It has no slots: supplies come straight out of the inventory and the sheets go back there.
 * The client judges the drawing and says only which quality came of it, see {@link #drawn}; {@link #make} repeats the best one so far.
 */
public final class TalismanMenu extends AbstractContainerMenu {
    private static final int DRAWN = 0, MAKE = 1000, PER_KIND = 10;
    private final ContainerLevelAccess access;
    private final Player owner;

    public TalismanMenu(int id, Inventory inventory) { this(id, inventory, ContainerLevelAccess.NULL); }

    TalismanMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(TalismanContent.MENU, id);
        this.access = access;
        owner = inventory.player;
    }

    /** Button for a finished drawing. @param quality 1 to 5 */
    public static int drawn(Talisman talisman, int quality) { return DRAWN + talisman.ordinal() * PER_KIND + quality; }
    /** Button for making some without drawing. @param batches 1 to {@link Talisman#MAX_BATCHES} */
    public static int make(Talisman talisman, int batches) { return MAKE + talisman.ordinal() * PER_KIND + batches; }

    /** How many batches the player can pay for. */
    public static int affordable(Player player, Talisman talisman) {
        return player.hasInfiniteMaterials() ? Talisman.MAX_BATCHES
            : Talisman.batches(count(player, Items.PAPER), count(player, Items.CINNABAR), count(player, Items.REDSTONE), talisman.materials().stream().mapToInt(item -> count(player, item)).toArray());
    }

    public static int count(Player player, Item item) {
        int sum = 0;
        for (ItemStack stack : player.getInventory()) if (stack.is(item)) sum += stack.getCount();
        return sum;
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (player.level().isClientSide() || id < 0) return false;
        boolean make = id >= MAKE;
        int rest = id - (make ? MAKE : DRAWN), kind = rest / PER_KIND, value = rest % PER_KIND;
        if (kind >= Talisman.values().length) return false;
        Talisman talisman = Talisman.values()[kind];
        TalismanBook book = player.getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY);
        if (make) return book.quality(talisman) > 0 && value >= 1 && value <= Talisman.MAX_BATCHES && produce(player, talisman, book.quality(talisman), value);
        if (value < 1 || value > Tracing.MAX_QUALITY) return false;
        // A worse drawing never spoils what the hand already knows.
        TalismanBook now = book.drawn(talisman, value);
        if (!produce(player, talisman, now.quality(talisman), 1)) return false;
        if (now != book) player.setAttached(TalismanContent.BOOK, now);
        if (player instanceof ServerPlayer artist) {
            Guide.grant(artist, "ch7/first_talisman");
            if (value == Tracing.MAX_QUALITY) Guide.grant(artist, "ch7/immortal_talisman");
        }
        return true;
    }

    private boolean produce(Player player, Talisman talisman, int quality, int batches) {
        if (affordable(player, talisman) < batches) return false;
        if (!player.hasInfiniteMaterials()) {
            take(player, Items.PAPER, batches * Talisman.PAPER);
            for (Item item : talisman.materials()) take(player, item, batches);
            int cinnabar = Math.min(batches, count(player, Items.CINNABAR));
            take(player, Items.CINNABAR, cinnabar);
            take(player, Items.REDSTONE, (batches - cinnabar) * Talisman.REDSTONE);
        }
        player.getInventory().placeItemBackInInventory(TalismanItem.stack(talisman, quality, batches * Talisman.SHEETS), Prediction.SERVER_ONLY);
        access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, 1));
        return true;
    }

    /** Of inner cores the lowest grade goes first. */
    private static void take(Player player, Item item, int count) {
        var stacks = new ArrayList<ItemStack>();
        for (ItemStack stack : player.getInventory()) if (stack.is(item)) stacks.add(stack);
        int[] taken = Talisman.take(stacks.stream().mapToInt(ItemStack::getCount).toArray(), stacks.stream().mapToInt(s -> s.getItem() instanceof InnerCoreItem ? InnerCoreItem.grade(s) : 0).toArray(), count);
        for (int i = 0; i < taken.length; i++) stacks.get(i).shrink(taken[i]);
        player.getInventory().setChanged();
    }

    /** Without slots of its own nothing would tell the client what became of the inventory. */
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        owner.inventoryMenu.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) { return stillValid(access, player, TalismanContent.DESK); }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
