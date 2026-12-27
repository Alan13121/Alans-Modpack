package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.pet.PetOrder;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.pet.SpiritPet;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/** One key for two things: a tap calls the chosen pet or sends it back, holding it opens the list. Also passes on what the reins of a pet say. */
final class PetKey {
    /** Ticks after which it is no tap any more. */
    private static final int HOLD = 8;
    /** Ticks it has been down, 0 when it is not, or -1 once it has done its work and only waits to be let go of. */
    private static int held;
    /** What the server knows about the pet below the player. */
    private static @Nullable SpiritPet ridden;
    private static boolean flying;
    private PetKey() {}

    static void tick(Minecraft client) {
        reins(client);
        boolean pressed = false;
        while (CultivationClient.PET.consumeClick()) pressed = true;
        if (client.player == null || client.gui.screen() != null) {
            // Closing a screen with the key still down is no new press.
            held = CultivationClient.PET.isDown() ? -1 : 0;
            return;
        }
        if (!CultivationClient.PET.isDown()) {
            // Also a press that began and ended between two ticks.
            if (held > 0 || held == 0 && pressed) tap(client);
            held = 0;
        } else if (held > 0 || held == 0 && pressed) {
            if (++held < HOLD) return;
            held = -1;
            open(client);
        }
    }

    /** Tells the server when the ridden pet takes off or stops flying, which is decided here. */
    private static void reins(Minecraft client) {
        if (client.player == null || !(client.player.getVehicle() instanceof SpiritPet pet)) {
            ridden = null;
            return;
        }
        if (ridden != pet) {
            ridden = pet;
            flying = false;
        }
        var id = Pets.out(client.player);
        if (flying == pet.flying() || id == null) return;
        flying = pet.flying();
        ClientPlayNetworking.send(new CultivationPayloads.OrderPet((flying ? PetOrder.TAKE_OFF : PetOrder.LAND).ordinal(), id, ""));
    }

    private static void tap(Minecraft client) {
        if (Pets.roster(client.player).pets().isEmpty()) open(client);
        else ClientPlayNetworking.send(new CultivationPayloads.OrderPet(PetOrder.CALL.ordinal(), Util.NIL_UUID, ""));
    }

    private static void open(Minecraft client) { if (!client.player.isSpectator()) client.gui.setScreen(new PetScreen()); }
}
