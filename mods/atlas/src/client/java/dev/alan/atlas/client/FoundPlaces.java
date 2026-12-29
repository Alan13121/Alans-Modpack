package dev.alan.atlas.client;

import dev.alan.atlas.AtlasPayloads;
import dev.alan.atlas.map.Place;
import dev.alan.atlas.map.PlaceKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** The places the server says the player has found. The server keeps them, so nothing is saved here. */
public final class FoundPlaces {
    private static final Map<ResourceKey<Level>, List<Place>> WORLDS = new HashMap<>();
    /** One of each kind, to look at. Gone with the world they were asked for in. */
    private static final Map<ResourceKey<Level>, List<Place>> DEMO = new HashMap<>();
    /** Changes whenever any of this does. */
    private static int version;
    private FoundPlaces() {}

    static void clear() {
        WORLDS.clear();
        DEMO.clear();
        version++;
    }

    static void take(AtlasPayloads.Found found) {
        if (found.places().isEmpty()) WORLDS.remove(found.dimension());
        else WORLDS.put(found.dimension(), found.places());
        version++;
    }

    static int version() { return version; }

    public static List<Place> in(ResourceKey<Level> world) {
        var found = WORLDS.getOrDefault(world, List.of());
        var demo = DEMO.get(world);
        if (demo == null) return found;
        var out = new ArrayList<>(found);
        out.addAll(demo);
        return out;
    }

    static void hideDemo(ResourceKey<Level> world) { if (DEMO.remove(world) != null) version++; }

    /** One of each kind in two circles around the player, and three plants so close together that they become a number. */
    static void demo(Minecraft client) {
        var at = client.player.blockPosition();
        var all = new ArrayList<Place>();
        var kinds = PlaceKind.values();
        for (int i = 0; i < kinds.length; i++) {
            boolean inner = i % 3 == 0;
            double angle = 2 * Math.PI * i / kinds.length;
            int away = inner ? 26 : 48;
            all.add(new Place(kinds[i], at.getX() + (int) Math.round(away * Math.cos(angle)), at.getY(), at.getZ() + (int) Math.round(away * Math.sin(angle))));
        }
        for (int i = 0; i < 3; i++) all.add(new Place(PlaceKind.PLANT, at.getX() + 10 + i, at.getY(), at.getZ() + 10));
        DEMO.put(client.level.dimension(), all);
        version++;
    }
}
