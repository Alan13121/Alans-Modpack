package dev.alan.cultivation.pet;

import dev.alan.cultivation.beast.InnerCoreItem;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Cores as food for spirit pets, by hand or from the list. */
public final class PetFeeding {
    /** A held button comes back every four ticks. For this long after feeding it still belongs to that. */
    private static final int HELD = 8;
    /** When someone last fed, on the server and on the client. */
    private static final List<Map<UUID, Long>> FED = List.of(new HashMap<>(), new HashMap<>());
    private PetFeeding() {}

    static void clear() { FED.getFirst().clear(); }

    private static Map<UUID, Long> fed(Player player) { return FED.get(player.level().isClientSide() ? 1 : 0); }

    public static void busy(Player player) { fed(player).put(player.getUUID(), player.level().getGameTime()); }

    /** Whether the button that fed a pet has not been let go of since. As long as it is held it neither mounts nor swallows anything. */
    public static boolean still(Player player) {
        Long last = fed(player).get(player.getUUID());
        long now = player.level().getGameTime();
        if (last == null || now < last || now - last >= HELD) return false;
        busy(player);
        return true;
    }

    /** The hand that holds a core: this one, or while the main hand is asked the other one as well. */
    static @Nullable InteractionHand hand(Player player, InteractionHand hand) {
        if (player.getItemInHand(hand).getItem() instanceof InnerCoreItem) return hand;
        return hand == InteractionHand.MAIN_HAND && player.getOffhandItem().getItem() instanceof InnerCoreItem ? InteractionHand.OFF_HAND : null;
    }

    static void feed(ServerPlayer player, SpiritPet body, ItemStack stack) {
        Pets.roster(player).get(body.pet()).ifPresent(pet -> feed(player, pet, List.of(stack), player.isShiftKeyDown()));
    }

    /** From the list: cores of one sort, wherever they are in the bag. @param wanted see {@link PetOrder#FEED} */
    static void feed(ServerPlayer player, Pet pet, String wanted) {
        String[] parts = wanted.split(":");
        if (parts.length < 2) return;
        var stacks = player.getInventory().getNonEquipmentItems().stream()
            .filter(s -> s.getItem() instanceof InnerCoreItem && InnerCoreItem.element(s).getSerializedName().equals(parts[0]) && String.valueOf(InnerCoreItem.grade(s)).equals(parts[1])).toList();
        feed(player, pet, stacks, parts.length > 2);
    }

    /** Never takes a core that would do nothing. */
    private static void feed(ServerPlayer player, Pet pet, List<ItemStack> stacks, boolean all) {
        if (pet.fallen()) {
            player.sendOverlayMessage(Component.translatable("cultivation.pet.recovering", pet.title(), pet.recover()));
            return;
        }
        if (pet.level() >= PetLevel.MAX) {
            player.sendOverlayMessage(Component.translatable("cultivation.pet.full", pet.title()));
            return;
        }
        int eaten = 0, sum = 0;
        Pet later = pet;
        for (ItemStack stack : stacks) {
            int here = 0, worth = PetLevel.core(InnerCoreItem.grade(stack), InnerCoreItem.element(stack) == pet.kind().element);
            for (int left = stack.getCount(); left > 0 && later.level() < PetLevel.MAX && (all || eaten == 0); left--) {
                later = later.gain(worth);
                sum += worth;
                eaten++;
                here++;
            }
            stack.consume(here, player);
        }
        if (eaten == 0) return;
        // First, so that the news of a new level is what stays on the screen.
        player.sendOverlayMessage(Component.translatable("cultivation.pet.fed", pet.title(), eaten, sum));
        Pets.munch(player, pet);
        Pets.gain(player, pet.id(), sum);
    }
}
