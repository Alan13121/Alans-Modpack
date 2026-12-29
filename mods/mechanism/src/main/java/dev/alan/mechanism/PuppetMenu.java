package dev.alan.mechanism;

import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** The pack of a puppet, what it is doing, and what it should do. */
public final class PuppetMenu extends AbstractContainerMenu {
    /** Buttons. Those of the list begin at {@link #LIST}. */
    public static final int REST = 0, ORES = 1, FOLLOW = 2, NO_DEPOT = 3, LIST = 10;
    public static final int WIDTH = 190, PACK_X = 15, LIST_Y = 76, PACK_Y = 97, BAG_Y = 155, HEIGHT = 239;

    /** @param puppet its number @param size of its pack */
    public record Opening(int puppet, int size) {
        static final StreamCodec<RegistryFriendlyByteBuf, Opening> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Opening::puppet, ByteBufCodecs.VAR_INT, Opening::size, Opening::new);
    }

    record Provider(Puppet puppet) implements ExtendedMenuProvider<Opening> {
        @Override public Opening getScreenOpeningData(ServerPlayer player) { return new Opening(puppet.getId(), puppet.pack().getContainerSize()); }
        @Override public Component getDisplayName() { return puppet.getDisplayName(); }
        @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new PuppetMenu(id, inventory, puppet, puppet.pack()); }
    }

    private final @Nullable Puppet puppet;
    private final Container pack;
    private final Player player;
    private Payloads.@Nullable Report last;
    /** Things that are named on the screen of a builder. */
    public static final int MOST_LACKS = 10;
    private Payloads.@Nullable Lacks lacked;
    private int wait;

    PuppetMenu(int id, Inventory inventory, Opening opening) { this(id, inventory, inventory.player.level().getEntity(opening.puppet) instanceof Puppet puppet ? puppet : null, new SimpleContainer(Math.clamp(opening.size, 0, 27))); }

    private PuppetMenu(int id, Inventory inventory, @Nullable Puppet puppet, Container pack) {
        super(MechanismsMod.PUPPET_MENU, id);
        this.puppet = puppet;
        this.pack = pack;
        player = inventory.player;
        for (int i = 0; i < pack.getContainerSize(); i++) addSlot(new Slot(pack, i, PACK_X + i % 9 * 18, PACK_Y + i / 9 * 18) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem().canFitInsideContainerItems(); }
        });
        addStandardInventorySlots(inventory, PACK_X, BAG_Y);
    }

    public @Nullable Puppet puppet() { return puppet; }

    /** Its pack is another one when it has been given another body. */
    @Override public boolean stillValid(Player player) { return puppet != null && !puppet.isRemoved() && (player.level().isClientSide() || puppet.pack() == pack) && puppet.distanceToSqr(player) < Puppets.REACH * Puppets.REACH; }

    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if (puppet == null || !(player instanceof ServerPlayer server)) return;
        lacks(server);
        var report = new Payloads.Report(containerId, puppet.order(), puppet.doing(), puppet.trouble());
        if (report.equals(last)) return;
        last = report;
        ServerPlayNetworking.send(server, report);
    }

    /** What a builder lacks changes all the time, so it is told twice a second at most. */
    private void lacks(ServerPlayer server) {
        if (!(puppet.work() instanceof Builder builder) || builder.building() == null || --wait > 0) return;
        wait = 10;
        var lacks = builder.lacks(containerId, MOST_LACKS);
        if (lacks.equals(lacked)) return;
        lacked = lacks;
        ServerPlayNetworking.send(server, lacks);
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (puppet == null || !(player instanceof ServerPlayer server) || !Puppets.near(server, puppet)) return false;
        Order order = puppet.order();
        if (button >= LIST && button < LIST + Order.MOST_ITEMS) order = order.with(button - LIST, getCarried().isEmpty() ? Items.AIR : getCarried().getItem());
        else switch (button) {
            // What is done is begun again.
            case REST -> order = order.withRest(!order.rest() && !puppet.done());
            case ORES -> order = order.withOres(!order.ores());
            case FOLLOW -> order = order.withFollow(!order.follow());
            case NO_DEPOT -> order = order.withoutDepot();
            default -> { return false; }
        }
        if (order.follow()) puppet.owner(server);
        puppet.order(order);
        Puppets.given(server, puppet);
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        int size = pack.getContainerSize();
        if (index < size ? !moveItemStackTo(stack, size, slots.size(), true) : !moveItemStackTo(stack, 0, size, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }
}
