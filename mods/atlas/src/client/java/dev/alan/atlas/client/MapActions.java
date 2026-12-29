package dev.alan.atlas.client;

import dev.alan.atlas.AtlasPayloads;
import dev.alan.atlas.map.Caves;
import dev.alan.atlas.map.Marker;
import dev.alan.atlas.map.WorldKind;
import java.util.Optional;
import java.util.OptionalInt;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;

/** What the screens and the server's commands do with the map. */
final class MapActions {
    private MapActions() {}

    static Component state(String key, String value) { return Component.translatable("atlas.setting." + key, Component.translatable("atlas.setting." + key + "." + value)); }
    static Component state(String key, boolean on) { return state(key, on ? "on" : "off"); }

    /** A new marker, with a name to go on with. The colours take turns. */
    static Marker draft(MapWorld world, int x, int y, int z) {
        int number = 1 + (int) world.markers().all().stream().filter(m -> !m.death()).count();
        return Marker.of(Component.translatable("atlas.marker.new", number).getString(), x, y, z, (number - 1) % (Marker.COLORS.length - 1), 0);
    }

    static void place(MapWorld world, Marker marker) {
        boolean fresh = world.markers().all().stream().noneMatch(m -> m.id().equals(marker.id()));
        world.put(marker);
        if (fresh) Deeds.done(AtlasPayloads.Deed.PLACE_MARKER);
    }

    static void markHere(Minecraft client) {
        var session = MapSession.current();
        if (session == null) return;
        var at = client.player.blockPosition();
        var marker = draft(session.world, at.getX(), at.getY(), at.getZ());
        place(session.world, marker);
        client.player.sendOverlayMessage(Component.translatable("atlas.message.marked", marker.name()));
    }

    /** Only decides whether to offer it. The server has the last word. */
    static boolean mayTravel(Minecraft client) {
        return ClientPlayNetworking.canSend(AtlasPayloads.Travel.TYPE) && client.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    static void travel(MapWorld world, int view, int x, int z, OptionalInt floor) {
        Optional<Integer> y = view == Caves.SURFACE ? Optional.empty() : Optional.of(floor.orElse(view));
        ClientPlayNetworking.send(new AtlasPayloads.Travel(world.dimension, x, z, y));
    }

    static void order(Minecraft client, int what) {
        var session = MapSession.current();
        if (session == null) return;
        if (what == AtlasPayloads.Order.CLEAR) {
            FoundPlaces.hideDemo(session.world.dimension);
            session.clear(client);
        }
        if (what == AtlasPayloads.Order.PLACES) FoundPlaces.demo(client);
        if (what == AtlasPayloads.Order.MARKERS) demo(client, session.world);
    }

    /** One of each kind in a circle, near ones and far ones. */
    private static void demo(Minecraft client, MapWorld world) {
        var at = client.player.blockPosition();
        for (int i = 0; i < Marker.ICONS; i++) {
            double angle = 2 * Math.PI * i / Marker.ICONS;
            int away = i % 2 == 0 ? 24 : 150;
            world.put(Marker.of(Component.translatable("atlas.marker.demo", i + 1).getString(), at.getX() + (int) Math.round(away * Math.cos(angle)), at.getY(),
                at.getZ() + (int) Math.round(away * Math.sin(angle)), i, i));
        }
    }

    static void reveal(AtlasPayloads.Reveal reveal) {
        var session = MapSession.current();
        if (session != null && session.world.kind != WorldKind.CAVES && session.world.dimension.equals(reveal.dimension())) session.take(reveal.chunk());
    }

    static void floors(AtlasPayloads.Floors floors) {
        var session = MapSession.current();
        if (session != null && session.world.dimension.equals(floors.dimension())) session.take(floors);
    }
}
