package dev.alan.cultivation.sword;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The native sword in one slot, a sword for it to devour in the other. Whatever happens in the first slot happens to the sword in the body. */
public final class NativeSwordMenu extends AbstractContainerMenu {
    public static final MenuType<NativeSwordMenu> TYPE = Registry.register(BuiltInRegistries.MENU, CultivationMod.id("native_sword"), new MenuType<>(NativeSwordMenu::new, FeatureFlagSet.of()));
    /** Buttons. A sword with a name or enchantments is only devoured by {@link #SURE}. */
    public static final int DEVOUR = 0, SURE = 1, GUARD = 2;
    public static final int NATIVE = 0, FOOD = 1, SLOTS = 2;
    public static final int WIDTH = 230, HEIGHT = 236, SLOT_X = 12, NATIVE_Y = 22, FOOD_Y = 44, INVENTORY_TOP = 154;

    private final Container kept, food = new SimpleContainer(1);
    private final Player player;

    private NativeSwordMenu(int id, Inventory inventory) { this(id, inventory, new SimpleContainer(1)); }

    /** On the server. */
    NativeSwordMenu(int id, ServerPlayer player) {
        this(id, player.getInventory(), new SimpleContainer(NativeSwords.sword(player).copy()) {
            @Override public void setChanged() {
                super.setChanged();
                NativeSwords.keep(player, getItem(0));
            }
        });
    }

    private NativeSwordMenu(int id, Inventory inventory, Container kept) {
        super(TYPE, id);
        this.kept = kept;
        player = inventory.player;
        addSlot(new SwordSlot(kept, NATIVE_Y));
        addSlot(new SwordSlot(food, FOOD_Y));
        addStandardInventorySlots(inventory, 35, INVENTORY_TOP);
    }

    /** Takes one sword, and only from someone who walks the sword path. Anyone may take it out again. */
    private final class SwordSlot extends Slot {
        SwordSlot(Container container, int y) { super(container, 0, SLOT_X, y); }
        @Override public boolean mayPlace(ItemStack stack) { return SwordArts.isSword(stack) && usable(); }
        @Override public int getMaxStackSize() { return 1; }
    }

    // --- both sides

    public boolean usable() { return Cultivations.path(player) == CultivationMod.SWORD; }
    public ItemStack sword() { return kept.getItem(0); }
    public ItemStack food() { return food.getItem(0); }
    public boolean hungry() { return usable() && !sword().isEmpty() && !food().isEmpty(); }

    // --- server

    @Override public boolean clickMenuButton(Player clicker, int id) {
        if (!(player instanceof ServerPlayer server)) return false;
        if (id == GUARD) {
            NativeSwords.toggleGuard(server);
            return true;
        }
        if (id != DEVOUR && id != SURE || !hungry() || id == DEVOUR && NativeSwords.precious(food())) return false;
        ItemStack fed = NativeSwords.devour(sword(), food());
        food.setItem(0, ItemStack.EMPTY);
        kept.setItem(0, fed);
        NativeSwords.devoured(server);
        return true;
    }

    @Override public void removed(Player leaving) {
        super.removed(leaving);
        if (player instanceof ServerPlayer) clearContainer(leaving, food);
    }

    @Override public boolean stillValid(Player viewer) { return viewer == player && viewer.isAlive(); }

    @Override public ItemStack quickMoveStack(Player mover, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before = stack.copy();
        if (!(index < SLOTS ? moveItemStackTo(stack, SLOTS, slots.size(), true) : moveItemStackTo(stack, 0, SLOTS, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }
}
