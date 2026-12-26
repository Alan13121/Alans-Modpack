package dev.alan.cultivation.treasure;

import dev.alan.cultivation.Guide;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.beast.BeastContent;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The refining forge. {@link #START} takes the materials and lights the fire, {@link #BLOW} plus 0 to 3 is one blow of the
 * hammer and how well it landed. Whoever leaves early gets what the blows so far were worth. With a treasure and an inner core
 * {@link #START} sets the core into the treasure instead, without stone or hammer.
 */
public final class ForgeMenu extends AbstractContainerMenu {
    public static final int START = 0, BLOW = 10;
    public static final int WIDTH = 230, HEIGHT = 238, INVENTORY_TOP = 154, SLOT_Y = 20;
    public static final int MAIN = 0, SIDE = 1, STONE = 2, RESULT = 3, SLOTS = 4;
    public static final int[] SLOT_X = {12, 34, 56, 94};
    /** The treasure on the anvil plus one, 0 when there is none; blows so far; their points; stars of the stone. */
    private static final int WORK = 0, BLOWS = 1, POINTS = 2, STAR = 3, DATA = 4;

    private final Container items = new SimpleContainer(SLOTS);
    private final ContainerData data = new SimpleContainerData(DATA);
    private final ContainerLevelAccess access;
    /** Server: the treasure being hammered again, or a new one of the lowest quality. */
    private ItemStack blank = ItemStack.EMPTY;

    public ForgeMenu(int id, Inventory inventory) { this(id, inventory, ContainerLevelAccess.NULL); }

    ForgeMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(TreasureContent.MENU, id);
        this.access = access;
        addDataSlots(data);
        addSlot(new Slot(items, MAIN, SLOT_X[MAIN], SLOT_Y) { @Override public boolean mayPlace(ItemStack stack) { return Treasure.byMain(stack) != null || TreasureItem.reforgeable(stack) || stack.getItem() instanceof TreasureItem && item(SIDE).is(BeastContent.CORE); } });
        addSlot(new Slot(items, SIDE, SLOT_X[SIDE], SLOT_Y) {
            @Override public boolean mayPlace(ItemStack stack) {
                for (Treasure treasure : Treasure.values()) if (stack.is(treasure.side)) return true;
                return stack.is(BeastContent.CORE);
            }
        });
        addSlot(new Slot(items, STONE, SLOT_X[STONE], SLOT_Y) { @Override public boolean mayPlace(ItemStack stack) { return ArrayContent.stone(stack) != null; } });
        addSlot(new Slot(items, RESULT, SLOT_X[RESULT], SLOT_Y) { @Override public boolean mayPlace(ItemStack stack) { return false; } });
        addStandardInventorySlots(inventory, 35, INVENTORY_TOP);
    }

    // --- what the screen reads

    public @Nullable Treasure work() { return data.get(WORK) == 0 ? null : Treasure.values()[data.get(WORK) - 1]; }
    public int blows() { return data.get(BLOWS); }
    public int points() { return data.get(POINTS); }
    /** Stars of the stone in the fire. */
    public int star() { return data.get(STAR); }
    public ItemStack item(int slot) { return slots.get(slot).getItem(); }
    public boolean reforging() { return TreasureItem.reforgeable(item(MAIN)); }

    /** The treasure that has a core lying beside it, whether or not it can take one; otherwise null. */
    public @Nullable Treasure inlaying() { return item(MAIN).getItem() instanceof TreasureItem old && item(SIDE).is(BeastContent.CORE) ? old.treasure : null; }

    /** What the materials would become, or null. The stone is not looked at. */
    public @Nullable Treasure plan() { return item(MAIN).getItem() instanceof TreasureItem old && old.treasure.graded ? old.treasure : Treasure.of(item(MAIN), item(SIDE)); }

    public boolean ready() {
        if (inlaying() != null) return work() == null && inlaying().inlayable() && item(RESULT).isEmpty();
        Treasure plan = plan();
        SpiritStone stone = ArrayContent.stone(item(STONE));
        return work() == null && plan != null && stone != null && item(RESULT).isEmpty() && (plan.graded || stone == SpiritStone.LOW);
    }

    // --- server

    @Override public boolean clickMenuButton(Player player, int id) {
        if (player.level().isClientSide()) return false;
        if (id == START) return inlaying() != null ? inlay(player) : start();
        int points = id - BLOW;
        if (work() == null || points < Forging.MISSED || points > Forging.PERFECT) return false;
        data.set(BLOWS, blows() + 1);
        data.set(POINTS, points() + points);
        clang(points);
        if (blows() >= Forging.BLOWS) finish();
        return true;
    }

    private boolean start() {
        if (!ready()) return false;
        Treasure plan = plan();
        int star = ArrayContent.stone(item(STONE)).star();
        boolean again = reforging();
        blank = again ? item(MAIN).copyWithCount(1) : TreasureItem.stack(plan, 1);
        items.removeItem(MAIN, 1);
        items.removeItem(STONE, 1);
        if (!again) items.removeItem(SIDE, plan.sideCount);
        data.set(BLOWS, 0);
        data.set(POINTS, 0);
        data.set(STAR, star);
        sound(SoundEvents.FIRECHARGE_USE, 0.8f, 0.7f);
        if (plan.graded) data.set(WORK, plan.ordinal() + 1);
        // Nothing about it could turn out better or worse.
        else {
            items.setItem(RESULT, blank);
            blank = ItemStack.EMPTY;
            clang(Forging.PERFECT);
        }
        return true;
    }

    /** Sets one core into the treasure. The old one goes back to the player. */
    private boolean inlay(Player player) {
        if (!ready()) return false;
        ItemStack treasure = items.removeItem(MAIN, 1);
        Inlay before = Inlay.of(treasure), now = Inlay.ofCore(items.removeItem(SIDE, 1));
        treasure.set(TreasureContent.INLAY, now);
        items.setItem(RESULT, treasure);
        if (before != null) player.getInventory().placeItemBackInInventory(before.core(), Prediction.SERVER_ONLY);
        sound(SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 1.2f);
        sound(SoundEvents.SMITHING_TABLE_USE, 0.6f, 1.3f);
        access.execute((level, pos) -> {
            if (level instanceof ServerLevel server) server.sendParticles(new DustParticleOptions(now.element().color, 1.3f), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 20, 0.25, 0.15, 0.25, 0);
        });
        if (player instanceof ServerPlayer server) Guide.grant(server, "ch7/core_inlaid");
        return true;
    }

    private void finish() {
        int quality = Forging.quality(star(), points());
        // Hammering a treasure again never spoils it.
        if (quality > TreasureItem.quality(blank)) TreasureItem.setQuality(blank, quality);
        items.setItem(RESULT, blank);
        blank = ItemStack.EMPTY;
        data.set(WORK, 0);
        sound(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.4f);
    }

    private void clang(int points) {
        if (points == Forging.MISSED) sound(SoundEvents.FIRE_EXTINGUISH, 0.3f, 1.6f);
        else sound(SoundEvents.ANVIL_PLACE, 0.5f, 0.8f + 0.3f * points);
        access.execute((level, pos) -> {
            if (points > 0 && level instanceof ServerLevel server) server.sendParticles(points == Forging.PERFECT ? ParticleTypes.LAVA : ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 4 * points, 0.15, 0.05, 0.15, 0.2);
        });
    }

    private void sound(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) { access.execute((level, pos) -> level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, pitch)); }

    @Override public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> {
            if (work() != null) finish();
            clearContainer(player, items);
        });
    }

    @Override public boolean stillValid(Player player) { return stillValid(access, player, TreasureContent.FORGE); }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before = stack.copy();
        if (!(index < SLOTS ? moveItemStackTo(stack, SLOTS, slots.size(), true) : moveItemStackTo(stack, 0, RESULT, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }
}
