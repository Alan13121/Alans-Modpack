package dev.alan.cultivation.bag;

import java.util.UUID;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** A bag with all its places as real slots. Which of them can be seen, and where, is up to the screen: it scrolls and searches by itself. */
public final class BagMenu extends AbstractContainerMenu {
    public static final int SORT = 0, REFILL = 1;
    public static final int COLUMNS = 9, LEFT = 8, TOP = 34, WIDTH = 190;

    public final BagTier tier;
    private final @Nullable UUID id;
    private final Container contents;
    private final DataSlot refill = DataSlot.standalone();

    /** A place in the bag. Hidden ones cannot be hovered or clicked. */
    public static final class BagSlot extends Slot {
        /** Only the screen changes this. */
        public boolean shown = true;

        BagSlot(Container container, int index, int x, int y) { super(container, index, x, y); }

        @Override public boolean mayPlace(ItemStack stack) { return Bags.fits(stack); }
        @Override public boolean isActive() { return shown; }
    }

    BagMenu(BagTier tier, int window, Inventory inventory) { this(tier, window, inventory, null, new SimpleContainer(tier.size)); }

    BagMenu(BagTier tier, int window, Inventory inventory, @Nullable UUID id, Container contents) {
        super(BagContent.MENUS.get(tier), window);
        this.tier = tier;
        this.id = id;
        this.contents = contents;
        for (int i = 0; i < tier.size; i++) addSlot(new BagSlot(contents, i, LEFT + i % COLUMNS * 18, TOP + i / COLUMNS * 18));
        addStandardInventorySlots(inventory, LEFT, inventoryTop(tier));
        addDataSlot(refill);
        if (contents instanceof BagStore.Contents bag) refill.set(bag.refills() ? 1 : 0);
    }

    /** Rows that can be seen at once. */
    public static int rows(BagTier tier) { return Math.min(6, tier.size / COLUMNS); }
    public static int inventoryTop(BagTier tier) { return TOP + rows(tier) * 18 + 12; }
    public static int height(BagTier tier) { return inventoryTop(tier) + 82; }

    public boolean refills() { return refill.get() != 0; }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (!(contents instanceof BagStore.Contents bag)) return false;
        switch (button) {
            case SORT -> bag.sort(tier.size);
            case REFILL -> {
                bag.setRefill(!bag.refills());
                refill.set(bag.refills() ? 1 : 0);
            }
            default -> { return false; }
        }
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        if (index < tier.size ? !moveItemStackTo(stack, tier.size, slots.size(), true) : !Bags.fits(stack) || !moveItemStackTo(stack, 0, tier.size, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    /** Only while the bag is on its owner. */
    @Override public boolean stillValid(Player player) { return id == null || Bags.carries(player, id); }
}
