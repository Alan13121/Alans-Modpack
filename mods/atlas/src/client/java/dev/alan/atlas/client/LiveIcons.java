package dev.alan.atlas.client;

import dev.alan.atlas.client.api.MapIcon;
import dev.alan.atlas.map.Sign;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Everything on the map that moves, made anew in every tick: enemies, companions, and what other mods add. The most important is drawn last. */
public final class LiveIcons {
    private static List<MapIcon> all = List.of();
    private LiveIcons() {}

    static void clear() {
        all = List.of();
        Enemies.clear();
        Friends.clear();
    }

    static void tick(Minecraft client) {
        var viewer = client.getCameraEntity();
        Friends.tick();
        if (viewer == null || viewer.level() != client.level || !AtlasConfig.get().map() && !(client.gui.screen() instanceof BigMapScreen)) {
            all = List.of();
            Enemies.clear();
            return;
        }
        var next = new ArrayList<MapIcon>();
        if (AtlasConfig.get().enemies()) {
            Enemies.tick(client.level, viewer);
            Enemies.collect(next::add);
        } else Enemies.clear();
        for (var source : ClientPlugins.get().sources) source.collect(client, next::add);
        if (AtlasConfig.get().companions()) Friends.collect(client.level, next::add);
        // Dots at the bottom.
        next.sort(java.util.Comparator.comparingInt(i -> i.far() ? 2 : i.sign() == Sign.DOT ? 0 : 1));
        all = next;
    }

    /** In the world the player is in. */
    public static List<MapIcon> all() { return all; }
}
