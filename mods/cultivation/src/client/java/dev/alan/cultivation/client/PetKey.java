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
    private static final HeldKey KEY = new HeldKey(CultivationClient.PET);
    /** What the server knows about the pet below the player. */
    private static @Nullable SpiritPet ridden;
    private static boolean flying;
    private PetKey() {}

    static void tick(Minecraft client) {
        reins(client);
        var change = KEY.tick(client);
        // A screen that gets in between ends the press as well, but that is no tap.
        if (client.player == null || !client.player.isAlive() || client.gui.screen() != null) return;
        if (change == HeldKey.Change.TAPPED || change == HeldKey.Change.ENDED && KEY.ticks() < HOLD) tap(client);
        else if (change == HeldKey.Change.NONE && KEY.ticks() == HOLD) open(client);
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
