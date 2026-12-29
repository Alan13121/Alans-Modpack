package dev.alan.atlas.client;

import dev.alan.atlas.AtlasPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Tells the server what quests ask for, if it wants to know. */
final class Deeds {
    private Deeds() {}
    static void done(AtlasPayloads.Deed deed) {
        if (ClientPlayNetworking.canSend(AtlasPayloads.Done.TYPE)) ClientPlayNetworking.send(new AtlasPayloads.Done(deed.ordinal()));
    }
}
