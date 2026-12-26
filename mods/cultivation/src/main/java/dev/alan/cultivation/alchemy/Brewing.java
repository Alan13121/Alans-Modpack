package dev.alan.cultivation.alchemy;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Turning herbs and elements into pills, and materials into cauldrons. */
public final class Brewing {
    /** Realm index from which one set of ingredients makes nine pills. */
    public static final int NINEFOLD_REALM = 7;
    private Brewing() {}

    static boolean alchemist(Player player) { return Cultivations.path(player) == CultivationMod.PILL; }

    /** The best pill a player may try, whatever cauldron and catalyst they use. */
    public static int limit(Player player) { return alchemist(player) ? Grade.MAX : Grade.LAYMAN; }

    public static int count(Player player, Item item) { return count(player, (ItemStack stack) -> stack.is(item)); }

    public static int count(Player player, Predicate<ItemStack> wanted) {
        int count = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) if (wanted.test(inventory.getItem(i))) count += inventory.getItem(i).getCount();
        return count;
    }

    public static void take(ServerPlayer player, Item item, int count) { take(player, (ItemStack stack) -> stack.is(item), count); }

    static void take(ServerPlayer player, Predicate<ItemStack> wanted, int count) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize() && count > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!wanted.test(stack)) continue;
            int part = Math.min(count, stack.getCount());
            stack.shrink(part);
            count -= part;
        }
    }

    private static boolean allowed(Player player, Catalyst catalyst, int grade) {
        return grade <= Math.min(catalyst.limit(), limit(player));
    }

    /** How many brews of this kind the player can pay for, at most {@link BrewOrder#MAX_COUNT}. */
    public static int possible(Player player, Pill pill, Catalyst catalyst, int grade, boolean free) {
        if (!allowed(player, catalyst, grade)) return 0;
        if (free) return BrewOrder.MAX_COUNT;
        return (int) Math.min(BrewOrder.MAX_COUNT, Math.min(count(player, catalyst::matches), ElementStore.total(player).times(catalyst.cost(pill, grade))));
    }

    /** Takes the catalyst and elements for an order. @return false, with nothing taken, when it cannot be paid or is not allowed */
    static boolean pay(ServerPlayer player, BrewOrder order) {
        boolean free = CauldronSkills.creating(player);
        if (order.count() > possible(player, order.pill(), order.catalyst(), order.grade(), free)) return false;
        if (free) return true;
        if (!ElementStore.spend(player, order.cost())) return false;
        take(player, order.catalyst()::matches, order.count());
        if (order.catalyst().herb() == null) Guide.grant(player, "ch7/core_used");
        return true;
    }

    /** A brew came out: hands over the pills and remembers them. @return how many there are */
    static int finish(ServerPlayer player, CauldronType cauldron, Pill pill, int grade, int brews, boolean certain) {
        int each = alchemist(player) && Cultivations.progress(player).realm() >= NINEFOLD_REALM ? 9 : 1, total = 0;
        for (int i = 0; i < brews; i++) total += certain && player.getRandom().nextDouble() < Grade.doubling(cauldron.grade) ? each * 2 : each;
        for (int left = total; left > 0; left -= 64) give(player, PillItem.stack(pill, grade, Math.min(64, left)));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 1f, 0.8f + 0.05f * grade);
        remember(player, pill, grade);
        return total;
    }

    public static void give(ServerPlayer player, ItemStack stack) {
        // The inventory of someone who just died or left is no longer theirs.
        if (player.isAlive() && !player.hasDisconnected()) player.getInventory().add(stack);
        if (!stack.isEmpty()) player.drop(stack, false, Prediction.PREDICTED);
    }

    /** Only alchemists learn from brewing: new kinds at their own grade, or a better grade to rise to. */
    private static void remember(ServerPlayer player, Pill pill, int grade) {
        Guide.grant(player, "ch7/first_pill");
        if (!alchemist(player)) return;
        var before = AlchemyContent.record(player);
        AlchemyContent.update(player, r -> r.brew(pill, grade));
        int own = Cultivations.progress(player).realm() + 1;
        if (grade == own && !before.hasBrewed(pill, grade)) Cultivations.practise(player, 1, 0);
        if (grade > own && grade > before.best())
            player.sendSystemMessage(Component.translatable("cultivation.message.qualified", Grade.name(grade)).withStyle(ChatFormatting.GOLD));
    }

    public static boolean canForge(Player player, CauldronType type) {
        for (var material : type.materials()) if (count(player, material.item()) < material.count()) return false;
        return ElementStore.total(player).covers(type.elements());
    }

    static boolean forge(ServerPlayer player, CauldronType type) {
        if (!canForge(player, type) || !ElementStore.spend(player, type.elements())) return false;
        for (var material : type.materials()) take(player, material.item(), material.count());
        give(player, new ItemStack(AlchemyContent.CAULDRONS.get(type)));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8f, 0.7f);
        if (!AlchemyContent.record(player).forged()) player.sendSystemMessage(Component.translatable("cultivation.message.forged").withStyle(ChatFormatting.GOLD));
        AlchemyContent.update(player, AlchemyRecord::forge);
        Guide.grant(player, "ch7/first_cauldron");
        return true;
    }
}
