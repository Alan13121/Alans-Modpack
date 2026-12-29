package dev.alan.mechanism.client;

import dev.alan.mechanism.Payloads;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.chat.Component;

/** The storeys of a lift, the highest on top. */
public final class StoreysScreen extends ScrollScreen {
    private static final int SHOWN = 9;
    private final Payloads.Storeys what;
    private int scroll;

    StoreysScreen(Payloads.Storeys what) {
        super(what.name());
        this.what = what;
    }

    @Override protected void init() {
        List<Payloads.Stop> stops = what.stops().reversed();
        int rows = Math.min(SHOWN, stops.size());
        sheet((width - 170) / 2, 170, rows);
        scroll = Math.clamp(scroll, 0, stops.size() - rows);
        for (int i = scroll; i < scroll + rows; i++) {
            var stop = stops.get(i);
            Component name = stop.name().isEmpty() ? Component.translatable(stop.at() == 0 ? "mechanism.storey.first" : "mechanism.storey", stops.size() - i) : Component.literal(stop.name());
            button(0, i - scroll, inner(), stop.at() == what.at() ? Component.translatable("mechanism.storey.here", name) : name, () -> {
                ClientPlayNetworking.send(new Payloads.GoTo(what.lift(), stop.at()));
                onClose();
            }).chosen(stop.at() == what.at());
        }
    }

    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        change(() -> scroll -= (int) Math.signum(scrollY));
        return true;
    }
}
