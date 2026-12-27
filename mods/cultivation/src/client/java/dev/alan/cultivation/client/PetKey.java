package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.pet.PetOrder;
import dev.alan.cultivation.pet.Pets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

/** One key for two things: a tap calls the chosen pet or sends it back, holding it opens the list. */
final class PetKey {
    /** Ticks after which it is no tap any more. */
    private static final int HOLD = 8;
    /** Ticks it has been down, 0 when it is not, or -1 once it has done its work and only waits to be let go of. */
    private static int held;
    private PetKey() {}

    static void tick(Minecraft client) {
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

    private static void tap(Minecraft client) {
        if (Pets.roster(client.player).pets().isEmpty()) open(client);
        else ClientPlayNetworking.send(new CultivationPayloads.OrderPet(PetOrder.CALL.ordinal(), Util.NIL_UUID, ""));
    }

    private static void open(Minecraft client) { if (!client.player.isSpectator()) client.gui.setScreen(new PetScreen()); }
}
