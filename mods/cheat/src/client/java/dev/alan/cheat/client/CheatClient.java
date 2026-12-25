package dev.alan.cheat.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cheat.CheatMod;
import dev.alan.cheat.Payloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;

public final class CheatClient implements ClientModInitializer {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(CheatMod.id("main"));
    public static final KeyMapping OPEN = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.cheat.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_F8, CATEGORY));

    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN.consumeClick()) if (client.player != null && ClientPlayNetworking.canSend(Payloads.Request.TYPE)) ClientPlayNetworking.send(new Payloads.Request());
        });
        // The server answers with the entries that exist there, or tells the player that they may not cheat.
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Open.TYPE, (payload, context) -> {
            if (context.client().gui.screen() == null) context.client().gui.setScreen(new CheatScreen(payload.tabs()));
        });
    }
}
