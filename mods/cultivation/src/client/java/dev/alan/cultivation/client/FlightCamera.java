package dev.alan.cultivation.client;

import dev.alan.cultivation.pet.SpiritPet;
import dev.alan.cultivation.sword.SwordFlight;
import dev.alan.cultivation.treasure.FlyingBoat;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** Riding a sword, a flying boat or a spirit pet is seen from behind. The view can still be changed on the way; getting off brings the old one back. */
final class FlightCamera {
    /** The view from before the flight; null on foot. */
    private static @Nullable CameraType before;
    private FlightCamera() {}

    static void tick(Minecraft client) {
        // A wandering soul looks around with its own eyes while the body hovers.
        boolean flying = client.player != null && !client.player.isSpectator() && (SwordFlight.shown(client.player) || client.player.getVehicle() instanceof FlyingBoat || client.player.getVehicle() instanceof SpiritPet);
        if (flying == (before != null)) return;
        if (flying) {
            before = client.options.getCameraType();
            client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else {
            client.options.setCameraType(before);
            before = null;
        }
    }
}
