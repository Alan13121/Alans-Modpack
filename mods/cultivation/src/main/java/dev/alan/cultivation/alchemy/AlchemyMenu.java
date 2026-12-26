package dev.alan.cultivation.alchemy;

import dev.alan.cultivation.Guide;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * One screen for everything about alchemy: dissolving items, forging cauldrons and, when opened from a cauldron, brewing.
 * Buttons are numbers: {@link BrewOrder} codes, {@link #STOP} plus the needle's place, {@link #FORGE} plus the kind of cauldron.
 */
public final class AlchemyMenu extends AbstractContainerMenu {
    public static final int STOP = 100_000, FORGE = 200_000;
    /** The needle runs from 0 to this. */
    public static final int SCALE = 1000;
    public static final int WIDTH = 248, HEIGHT = 226, INVENTORY_TOP = 142, DISSOLVE_X = 199, DISSOLVE_Y = 156;

    private final Player player;
    private final Predicate<Player> valid;
    private final DataSlot cauldron = DataSlot.standalone(), zone = DataSlot.standalone(), zoneSize = DataSlot.standalone(),
        resultPill = DataSlot.standalone(), resultGrade = DataSlot.standalone(), resultCount = DataSlot.standalone(), missed = DataSlot.standalone(), free = DataSlot.standalone();
    private final SimpleContainer dissolve = new SimpleContainer(1) {
        @Override public void setChanged() {
            super.setChanged();
            if (player instanceof ServerPlayer server && !getItem(0).isEmpty()) {
                ItemStack stack = removeItemNoUpdate(0);
                if (!dissolve(server, stack)) Brewing.give(server, stack);
            }
        }
    };
    /** What is on the fire while the needle runs. */
    private @Nullable BrewOrder pending;

    public AlchemyMenu(int id, Inventory inventory) { this(id, inventory, null, p -> true); }

    private AlchemyMenu(int id, Inventory inventory, @Nullable CauldronType type, Predicate<Player> valid) {
        super(AlchemyContent.MENU, id);
        this.player = inventory.player;
        this.valid = valid;
        for (DataSlot slot : new DataSlot[] {cauldron, zone, zoneSize, resultPill, resultGrade, resultCount, missed, free}) addDataSlot(slot);
        cauldron.set(type == null ? -1 : type.ordinal());
        zone.set(-1);
        addSlot(new Slot(dissolve, 0, DISSOLVE_X, DISSOLVE_Y) {
            @Override public boolean mayPlace(ItemStack stack) { return ElementStore.exists(player) && !ElementValues.of(stack).isEmpty(); }
        });
        addStandardInventorySlots(inventory, 12, INVENTORY_TOP);
        if (player instanceof ServerPlayer server) free.set(CauldronSkills.creating(server) ? 1 : 0);
    }

    /** @param type what to brew in, or null to only store and forge */
    public static void open(ServerPlayer player, @Nullable CauldronType type, Predicate<Player> valid) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new AlchemyMenu(id, inventory, type, valid),
            type == null ? Component.translatable(ElementStore.nativeCauldron(player).bound() ? "cultivation.alchemy.native" : "item.cultivation.five_element_ding")
                : Component.translatable("block.cultivation." + type.key())));
    }

    // --- what the screen reads

    public @Nullable CauldronType cauldron() { return CauldronType.byId(cauldron.get()); }
    public boolean needleRuns() { return zone.get() >= 0; }
    public int zoneStart() { return zone.get(); }
    public int zoneSize() { return zoneSize.get(); }
    public boolean free() { return free.get() != 0; }
    /** The pills of the last brew, or an empty stack; the count may be more than a stack holds. */
    public ItemStack result() { return resultCount.get() == 0 ? ItemStack.EMPTY : PillItem.stack(Pill.values()[resultPill.get()], resultGrade.get(), resultCount.get()); }
    public boolean missed() { return missed.get() != 0; }

    // --- server

    private static boolean dissolve(ServerPlayer player, ItemStack stack) {
        Elements value = ElementValues.of(stack);
        if (value.isEmpty() || !ElementStore.add(player, value.times(stack.getCount()))) return false;
        var rest = stack.getItem().getCraftingRemainder();
        if (rest != null) Brewing.give(player, rest.create().copyWithCount(stack.getCount()));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.25f, 1.6f);
        Guide.grant(player, "ch7/five_element_ding");
        return true;
    }

    @Override public void broadcastChanges() {
        if (player instanceof ServerPlayer server) free.set(CauldronSkills.creating(server) ? 1 : 0);
        super.broadcastChanges();
    }

    @Override public boolean clickMenuButton(Player clicker, int id) {
        if (!(clicker instanceof ServerPlayer server)) return false;
        if (id >= FORGE) {
            CauldronType type = CauldronType.byId(id - FORGE);
            return type != null && Brewing.forge(server, type);
        }
        if (id >= STOP) return stop(server, id - STOP);
        BrewOrder order = BrewOrder.decode(id);
        CauldronType type = cauldron();
        if (order == null || type == null || pending != null) return false;
        double chance = Grade.chance(type.grade, order.grade());
        if (chance < 1) order = new BrewOrder(order.pill(), order.catalyst(), order.grade(), 1);
        if (!Brewing.pay(server, order)) return false;
        if (chance == 1) {
            result(order.pill(), order.grade(), Brewing.finish(server, type, order.pill(), order.grade(), order.count(), true), false);
            return true;
        }
        pending = order;
        resultCount.set(0);
        zoneSize.set(zoneSize(chance));
        zone.set(server.getRandom().nextInt(SCALE - zoneSize.get() + 1));
        return true;
    }

    static int zoneSize(double chance) { return Math.max(1, (int) Math.round(SCALE * chance)); }

    static boolean inside(int needle, int start, int size) { return needle >= start && needle <= start + size; }

    /** Off the mark the pill only drops to the cauldron's own grade; the ingredients are never lost. */
    private boolean stop(ServerPlayer server, int needle) {
        CauldronType type = cauldron();
        if (pending == null || type == null) return false;
        boolean hit = inside(needle, zone.get(), zoneSize.get());
        BrewOrder order = pending;
        pending = null;
        zone.set(-1);
        int grade = hit ? order.grade() : type.grade;
        result(order.pill(), grade, Brewing.finish(server, type, order.pill(), grade, 1, false), !hit);
        return true;
    }

    private void result(Pill pill, int grade, int count, boolean miss) {
        resultPill.set(pill.ordinal());
        resultGrade.set(grade);
        resultCount.set(count);
        missed.set(miss ? 1 : 0);
    }

    @Override public void removed(Player leaver) {
        super.removed(leaver);
        // Walking away from the fire counts as missing.
        if (leaver instanceof ServerPlayer server && pending != null) stop(server, -1);
    }

    @Override public boolean stillValid(Player user) { return user.isAlive() && valid.test(user); }

    /** Shift-click dissolves a whole stack. Tools, armour, enchanted and named things have to be put in by hand. */
    @Override public ItemStack quickMoveStack(Player user, int index) {
        if (index <= 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty() || ElementValues.precious(stack) || ElementValues.of(stack).isEmpty() || !ElementStore.exists(user)) return ItemStack.EMPTY;
        ItemStack taken = stack.copy();
        slot.setByPlayer(ItemStack.EMPTY);
        if (user instanceof ServerPlayer server) dissolve(server, taken);
        return ItemStack.EMPTY;
    }
}
