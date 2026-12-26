package dev.alan.cultivation.secret;

import dev.alan.cultivation.spell.Element;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** The gate: what lies behind it, and a grade to open it with. A button is the grade to open; {@link #AGAIN} plus the grade replaces the realm there is. */
public final class GateMenu extends AbstractContainerMenu {
    public static final int AGAIN = 10;
    private static final int GRADE = 0, ELEMENT = 1, TRIAL = 2, KING = 3, PASSED = 4, PROGRESS = 5, INSIDE = 6, DATA = 7;

    private final @Nullable GateCoreBlockEntity core;
    private final ContainerData data;

    public GateMenu(int id, Inventory inventory) { this(id, null, new SimpleContainerData(DATA)); }

    private GateMenu(int id, @Nullable GateCoreBlockEntity core, ContainerData data) {
        super(SecretContent.MENU, id);
        this.core = core;
        this.data = data;
        addDataSlots(data);
    }

    static void open(ServerPlayer player, GateCoreBlockEntity core) {
        var server = player.level().getServer();
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new GateMenu(id, core, new ContainerData() {
            @Override public int get(int index) {
                var realm = SecretRealms.realm(server, core.realm());
                if (realm == null) return 0;
                return switch (index) {
                    case GRADE -> realm.grade();
                    case ELEMENT -> realm.element().ordinal();
                    case TRIAL -> realm.trial().ordinal();
                    case KING -> realm.kingDead() ? 1 : 0;
                    case PASSED -> realm.passed() ? 1 : 0;
                    case PROGRESS -> (int) (SecretRealms.progress(server, realm) * 100);
                    default -> SecretRealms.inside(server, realm.index()).size();
                };
            }
            @Override public void set(int index, int value) {}
            @Override public int getCount() { return DATA; }
        }), Component.translatable("cultivation.gate.title")));
    }

    // --- what the screen reads

    /** The grade of the realm behind the gate, or 0 when it has never been opened. */
    public int grade() { return data.get(GRADE); }
    public Element element() { return Element.values()[data.get(ELEMENT)]; }
    public Trial trial() { return Trial.values()[data.get(TRIAL)]; }
    public boolean kingDead() { return data.get(KING) != 0; }
    public boolean passed() { return data.get(PASSED) != 0; }
    /** How much of the realm has taken shape, in percent. */
    public int progress() { return data.get(PROGRESS); }
    public int inside() { return data.get(INSIDE); }

    // --- server

    @Override public boolean clickMenuButton(Player clicker, int id) {
        if (core == null || !(clicker instanceof ServerPlayer player)) return false;
        boolean again = id > AGAIN;
        int grade = again ? id - AGAIN : id;
        // The first opening and every later one have their own buttons, so that a late click cannot wipe out a realm.
        if (grade < 1 || grade > 5 || again != (SecretRealms.realm(player.level().getServer(), core.realm()) != null)) return false;
        return SecretRealms.open(player, core, grade, null, null);
    }

    @Override public boolean stillValid(Player player) { return core == null || !core.isRemoved() && Container.stillValidBlockEntity(core, player); }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
