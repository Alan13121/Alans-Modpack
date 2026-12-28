package dev.alan.cultivation.sword;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.treasure.Inlay;
import java.util.Objects;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The native sword in one slot, a sword for it to devour in the second, its inner core in the third. Whatever happens in the first slot happens to the sword in the body, and the core is a part of that sword: the third slot only shows it. */
public final class NativeSwordMenu extends AbstractContainerMenu {
    public static final MenuType<NativeSwordMenu> TYPE = Registry.register(BuiltInRegistries.MENU, CultivationMod.id("native_sword"), new MenuType<>(NativeSwordMenu::new, FeatureFlagSet.of()));
    /** Buttons. A sword with a name or enchantments is only devoured by {@link #SURE}. */
    public static final int DEVOUR = 0, SURE = 1, GUARD = 2;
    public static final int NATIVE = 0, FOOD = 1, CORE = 2, SLOTS = 3;
    public static final int WIDTH = 256, HEIGHT = 236, SLOT_X = 12, CORE_X = 228, NATIVE_Y = 22, FOOD_Y = 44, INVENTORY_TOP = 154;

    private final Container kept, food = new SimpleContainer(1), core = new SimpleContainer(1) {
        @Override public void setChanged() {
            super.setChanged();
            set();
        }
    };
    private final Player player;
    /** One of the first and the third slot is being brought in line with the other. */
    private boolean linking;

    private NativeSwordMenu(int id, Inventory inventory) { this(id, inventory, new Kept(ItemStack.EMPTY)); }

    /** On the server. */
    NativeSwordMenu(int id, ServerPlayer player) {
        this(id, player.getInventory(), new Kept(NativeSwords.sword(player).copy()) {
            @Override void store() { NativeSwords.keep(player, getItem(0)); }
        });
    }

    /** Where the first slot looks. */
    private static class Kept extends SimpleContainer {
        Runnable changed = () -> {};
        Kept(ItemStack sword) { super(sword); }
        void store() {}
        @Override public void setChanged() {
            super.setChanged();
            store();
            changed.run();
        }
    }

    private NativeSwordMenu(int id, Inventory inventory, Kept kept) {
        super(TYPE, id);
        this.kept = kept;
        player = inventory.player;
        show();
        kept.changed = this::show;
        addSlot(new SwordSlot(kept, NATIVE_Y));
        addSlot(new SwordSlot(food, FOOD_Y));
        addSlot(new CoreSlot());
        addStandardInventorySlots(inventory, 48, INVENTORY_TOP);
    }

    /** Takes one sword, and only from someone who walks the sword path. Anyone may take it out again. */
    private final class SwordSlot extends Slot {
        SwordSlot(Container container, int y) { super(container, 0, SLOT_X, y); }
        @Override public boolean mayPlace(ItemStack stack) { return SwordArts.isSword(stack) && usable(); }
        @Override public int getMaxStackSize() { return 1; }
    }

    private final class CoreSlot extends Slot {
        CoreSlot() { super(core, 0, CORE_X, NATIVE_Y); }
        @Override public boolean mayPlace(ItemStack stack) { return stack.is(BeastContent.CORE) && usable() && !sword().isEmpty(); }
        @Override public int getMaxStackSize() { return 1; }
    }

    /** The sword is another one: the third slot shows what is in it. */
    private void show() {
        if (linking) return;
        linking = true;
        Inlay inlay = Inlay.of(sword());
        core.setItem(0, inlay == null ? ItemStack.EMPTY : inlay.core());
        linking = false;
    }

    /** The core is another one, or gone: so it is in the sword. */
    private void set() {
        if (linking || sword().isEmpty()) return;
        Inlay now = core.getItem(0).isEmpty() ? null : Inlay.ofCore(core.getItem(0));
        if (Objects.equals(now, Inlay.of(sword()))) return;
        linking = true;
        kept.setItem(0, NativeSwords.inlaid(sword(), now));
        linking = false;
        if (now != null && player instanceof ServerPlayer server) server.level().playSound(null, server.getX(), server.getY(), server.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 1.2f);
    }

    // --- both sides

    public boolean usable() { return Cultivations.path(player) == CultivationMod.SWORD; }
    public ItemStack sword() { return kept.getItem(0); }
    public ItemStack core() { return core.getItem(0); }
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
        // Only the sword is eaten.
        Inlay left = Inlay.of(food());
        food.setItem(0, ItemStack.EMPTY);
        kept.setItem(0, fed);
        if (left != null) server.getInventory().placeItemBackInInventory(left.core(), Prediction.SERVER_ONLY);
        NativeSwords.devoured(server, fed);
        return true;
    }

    @Override public void removed(Player leaving) {
        super.removed(leaving);
        if (player instanceof ServerPlayer) clearContainer(leaving, food);
    }

    @Override public boolean stillValid(Player viewer) { return viewer == player && viewer.isAlive(); }

    /** One of these goes into the sword, the core that was in there back to the player. */
    private void swap(ServerPlayer server, ItemStack cores) {
        ItemStack old = core().copy();
        core.setItem(0, cores.split(1));
        server.getInventory().placeItemBackInInventory(old, Prediction.SERVER_ONLY);
    }

    private boolean swaps(ItemStack cores) { return !core().isEmpty() && slots.get(CORE).mayPlace(cores) && !ItemStack.isSameItemSameComponents(cores, core()); }

    /** With more than one core in the hand the game would do nothing. */
    @Override public void clicked(int slot, int button, ContainerInput input, Player clicker) {
        if (slot == CORE && input == ContainerInput.PICKUP && getCarried().getCount() > 1 && swaps(getCarried())) {
            if (clicker instanceof ServerPlayer server) swap(server, getCarried());
        } else super.clicked(slot, button, input, clicker);
    }

    @Override public ItemStack quickMoveStack(Player mover, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (index >= SLOTS && swaps(stack)) {
            if (mover instanceof ServerPlayer server) {
                swap(server, stack);
                slot.setChanged();
            }
            // Once: the rest of the stack stays where it is.
            return ItemStack.EMPTY;
        }
        ItemStack before = stack.copy();
        if (!(index < SLOTS ? moveItemStackTo(stack, SLOTS, slots.size(), true) : moveItemStackTo(stack, 0, SLOTS, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }
}
