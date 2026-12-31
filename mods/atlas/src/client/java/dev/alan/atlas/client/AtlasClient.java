package dev.alan.atlas.client;

import dev.alan.atlas.AtlasMod;
import dev.alan.atlas.AtlasPayloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;

public final class AtlasClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        MapKey.register();
        ClientPlayNetworking.registerGlobalReceiver(AtlasPayloads.Order.TYPE, (payload, context) -> MapActions.order(context.client(), payload.what()));
        ClientPlayNetworking.registerGlobalReceiver(AtlasPayloads.Reveal.TYPE, (payload, context) -> MapActions.reveal(payload));
        ClientPlayNetworking.registerGlobalReceiver(AtlasPayloads.Found.TYPE, (payload, context) -> FoundPlaces.take(payload));
        ClientPlayNetworking.registerGlobalReceiver(AtlasPayloads.Company.TYPE, (payload, context) -> Friends.take(payload));
        ClientPlayNetworking.registerGlobalReceiver(AtlasPayloads.Floors.TYPE, (payload, context) -> MapActions.floors(payload));
        ClientPlayNetworking.registerGlobalReceiver(AtlasPayloads.Seen.TYPE, (payload, context) -> FarView.take(payload));
        ClientPlayNetworking.registerGlobalReceiver(AtlasPayloads.LookOver.TYPE, (payload, context) -> FarView.over());
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            var session = session();
            if (session != null && session.level == level) session.loaded(chunk.getPos().x(), chunk.getPos().z());
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
            var session = MapSession.current();
            if (session != null && session.level == level) session.leaving(chunk);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean left = MapSession.current() != null && client.level == null;
            if (left) MapSession.end();
            var session = session();
            if (session != null && MiniMapHud.enabled) {
                session.tick(client);
                LiveIcons.tick(client);
            }
            FarView.tick(client.level);
            MapKey.tick(client);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> MapSession.end());
        // Below the boss bars and everything else that comes and goes. Spectators have it too: the soul flies ahead without its body.
        HudElementRegistry.attachElementBefore(VanillaHudElements.BOSS_BAR, AtlasMod.id("minimap"), MiniMapHud::extract);
        MiniMapHud.register();
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, AtlasMod.id("marker"), Beams::label);
        LevelRenderEvents.COLLECT_SUBMITS.register(Beams::submit);
    }

    private static MapSession session() { return MapSession.follow(Minecraft.getInstance()); }
}
