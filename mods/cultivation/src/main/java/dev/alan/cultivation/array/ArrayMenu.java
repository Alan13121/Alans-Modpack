package dev.alan.cultivation.array;

import dev.alan.cultivation.CultivationPayloads;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The array plate: eye, spirit stones and gathering array. Buttons are numbers: the ordinal of an {@link ArrayType}, or
 * {@link #PLACE} plus the index of a destination.
 */
public final class ArrayMenu extends AbstractContainerMenu {
    public static final int PLACE = 100;
    public static final int WIDTH = 230, HEIGHT = 238, INVENTORY_TOP = 154, SLOT_Y = 60, EYE_X = 12, STONE_X = 84, GATHERING_X = 156;
    /** Energy and progress are sent in thousandths: container data only holds small numbers. */
    public static final int SCALE = 1000;
    private static final int TYPE = 0, STAR = 1, QI = 2, RISE_STAR = 3, RISE = 4, DATA = 5;

    private final @Nullable ArrayBlockEntity array;
    private final ContainerData data;
    /** Client: what the server last said. Server: what the client was last told, so an index means the same on both sides. */
    private List<ArrayTravel.Place> places = List.of();
    private int joined = -1;

    public ArrayMenu(int id, Inventory inventory) { this(id, inventory, null, new SimpleContainer(ArrayBlockEntity.SLOTS), new SimpleContainerData(DATA)); }

    private ArrayMenu(int id, Inventory inventory, @Nullable ArrayBlockEntity array, Container items, ContainerData data) {
        super(ArrayContent.MENU, id);
        this.array = array;
        this.data = data;
        addDataSlots(data);
        addSlot(new Slot(items, ArrayBlockEntity.EYE, EYE_X, SLOT_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return ArrayEye.of(stack) != null; }
            @Override public int getMaxStackSize() { return 1; }
        });
        addSlot(new Slot(items, ArrayBlockEntity.STONES, STONE_X, SLOT_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return ArrayContent.stone(stack) != null; }
        });
        addSlot(new Slot(items, ArrayBlockEntity.GATHERING, GATHERING_X, SLOT_Y) {
            // One that is too weak could not carry the array.
            @Override public boolean mayPlace(ItemStack stack) { return ArrayBlock.gatheringStar(stack) > 0 && ArrayBlock.gatheringStar(stack) >= star(); }
            @Override public int getMaxStackSize() { return 1; }
        });
        addStandardInventorySlots(inventory, 35, INVENTORY_TOP);
    }

    static void open(ServerPlayer player, ArrayBlockEntity array) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ArrayMenu(id, inventory, array, array.items(), new ContainerData() {
            @Override public int get(int index) {
                var state = array.state();
                return switch (index) {
                    case TYPE -> array.type().ordinal();
                    case STAR -> state.star();
                    case QI -> thousandths(state.qi());
                    case RISE_STAR -> state.riseStar();
                    default -> thousandths(state.rise());
                };
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return DATA; }
        }), Component.translatable("block.cultivation.array_plate")));
        if (player.containerMenu instanceof ArrayMenu menu) menu.tellPlaces(player);
    }

    private static int thousandths(int amount) { return amount == 0 ? 0 : Math.max(1, (int) ((long) amount * SCALE / ArrayState.FULL)); }

    // --- what the screen reads

    public ArrayType type() { return ArrayType.byId(data.get(TYPE)); }
    public int star() { return data.get(STAR); }
    public int qi() { return data.get(QI); }
    public int riseStar() { return data.get(RISE_STAR); }
    public int rise() { return data.get(RISE); }
    public boolean permanent() { return star() > 0 && ArrayBlock.gatheringStar(slots.get(ArrayBlockEntity.GATHERING).getItem()) >= star(); }
    /** A gathering array is there, but a better stone has left it behind. */
    public boolean gatheringTooWeak() {
        int stars = ArrayBlock.gatheringStar(slots.get(ArrayBlockEntity.GATHERING).getItem());
        return stars > 0 && stars < star();
    }
    public List<ArrayTravel.Place> places() { return places; }
    /** Index of the destination the array leads to, or -1. */
    public int joined() { return joined; }

    public void setPlaces(List<ArrayTravel.Place> places, int joined) {
        this.places = places;
        this.joined = joined;
    }

    // --- server

    private void tellPlaces(ServerPlayer player) {
        if (array == null) return;
        places = ArrayTravel.destinations(array, player);
        joined = -1;
        for (int i = 0; i < places.size(); i++) if (places.get(i).pos().equals(array.target())) joined = i;
        ServerPlayNetworking.send(player, new CultivationPayloads.ArrayPlaces(containerId, places, joined));
    }

    @Override public boolean clickMenuButton(Player clicker, int id) {
        if (array == null || !(clicker instanceof ServerPlayer player)) return false;
        if (id >= 0 && id < ArrayType.values().length) {
            array.setType(ArrayType.byId(id));
            tellPlaces(player);
            return true;
        }
        int index = id - PLACE;
        if (index < 0 || index >= places.size() || !array.running(ArrayType.TELEPORT)) return false;
        var to = places.get(index).pos();
        ArrayTravel.join(array, to);
        if (array.star() >= ArrayType.CHOOSES && ArrayTravel.onPlate(array, player)) {
            player.closeContainer();
            ArrayTravel.send(array, player, to);
        } else tellPlaces(player);
        return true;
    }

    @Override public boolean stillValid(Player player) { return array == null || !array.isRemoved() && Container.stillValidBlockEntity(array, player); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before = stack.copy();
        if (!moveItemStackTo(stack, index < ArrayBlockEntity.SLOTS ? ArrayBlockEntity.SLOTS : 0, index < ArrayBlockEntity.SLOTS ? slots.size() : ArrayBlockEntity.SLOTS, index < ArrayBlockEntity.SLOTS)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }
}
