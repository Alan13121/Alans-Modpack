package dev.alan.cultivation.client;

import dev.alan.cultivation.sword.SwordFlight;
import dev.alan.cultivation.treasure.FlyingBoat;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

/** Riding a sword or a flying boat is seen from behind. The view can still be changed in the air; landing brings the old one back. */
final class FlightCamera {
    /** The view from before the flight; null on the ground. */
    private static @Nullable CameraType before;
    private FlightCamera() {}

    static void tick(Minecraft client) {
        // A wandering soul looks around with its own eyes while the body hovers.
        boolean flying = client.player != null && !client.player.isSpectator() && (SwordFlight.shown(client.player) || client.player.getVehicle() instanceof FlyingBoat);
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
