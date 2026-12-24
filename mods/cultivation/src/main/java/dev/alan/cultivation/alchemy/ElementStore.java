package dev.alan.cultivation.alchemy;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Where a player's elements are: inside the bound cauldron, or else in the dings they carry. */
public final class ElementStore {
    private ElementStore() {}

    public static NativeCauldron nativeCauldron(Player player) { return player.getAttachedOrElse(AlchemyContent.NATIVE, NativeCauldron.NONE); }

    private static List<ItemStack> dings(Player player) {
        var found = new ArrayList<ItemStack>();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i).is(AlchemyContent.DING)) found.add(inventory.getItem(i));
        return found;
    }

    private static Elements inside(ItemStack ding) { return ding.getOrDefault(AlchemyContent.ELEMENTS, Elements.NONE); }

    public static boolean exists(Player player) { return nativeCauldron(player).bound() || !dings(player).isEmpty(); }

    public static Elements total(Player player) {
        Elements total = nativeCauldron(player).elements();
        for (ItemStack ding : dings(player)) total = total.plus(inside(ding));
        return total;
    }

    /** @return false when there is nothing to put them in */
    public static boolean add(ServerPlayer player, Elements gain) {
        var cauldron = nativeCauldron(player);
        if (cauldron.bound()) {
            player.setAttached(AlchemyContent.NATIVE, cauldron.with(cauldron.elements().plus(gain)));
            return true;
        }
        var dings = dings(player);
        if (dings.isEmpty()) return false;
        dings.getFirst().set(AlchemyContent.ELEMENTS, inside(dings.getFirst()).plus(gain));
        return true;
    }

    /** Pays the whole cost or nothing. */
    public static boolean spend(ServerPlayer player, Elements cost) {
        if (!total(player).covers(cost)) return false;
        var cauldron = nativeCauldron(player);
        Elements left = cost, part = cauldron.elements().min(left);
        if (!part.isEmpty()) player.setAttached(AlchemyContent.NATIVE, cauldron.with(cauldron.elements().minus(part)));
        left = left.minus(part);
        for (ItemStack ding : dings(player)) {
            if (left.isEmpty()) break;
            part = inside(ding).min(left);
            ding.set(AlchemyContent.ELEMENTS, inside(ding).minus(part));
            left = left.minus(part);
        }
        return true;
    }

    /** Pours every carried ding into the bound cauldron. @param consume whether the dings themselves become part of it */
    static void meld(ServerPlayer player, boolean consume) {
        Elements poured = Elements.NONE;
        for (ItemStack ding : dings(player)) {
            poured = poured.plus(inside(ding));
            ding.set(AlchemyContent.ELEMENTS, Elements.NONE);
            if (consume) ding.setCount(0);
        }
        add(player, poured);
    }
}
