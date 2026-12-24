package dev.alan.cultivation.client;

import dev.alan.cultivation.CultivationPayloads;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Realm;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonMove;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** What a demonic cultivator has copied from the other paths. */
public final class DemonWheelScreen extends ListWheelScreen<DemonMove> {
    public DemonWheelScreen() { super(List.of(DemonMove.values())); }

    @Override Component name(DemonMove move) { return Component.translatable(move.translationKey()); }
    @Override Component description(DemonMove move) {
        if (usable(move)) return Component.translatable(move.descriptionKey());
        return move.layer != null ? Component.translatable("cultivation.message.not_learned", name(move), move.layer.need)
            : Component.translatable("cultivation.message.needs_realm", name(move), Component.translatable(Realm.DEMON.get(move.realm).translationKey()));
    }
    @Override int color(DemonMove move) { return move.color; }
    @Override boolean usable(DemonMove move) { return move.learned(Cultivations.progress(minecraft.player)); }
    @Override @Nullable DemonMove current() { return DemonArts.selected(minecraft.player); }
    @Override void choose(DemonMove move) { ClientPlayNetworking.send(new CultivationPayloads.SelectMove(move)); }
}
