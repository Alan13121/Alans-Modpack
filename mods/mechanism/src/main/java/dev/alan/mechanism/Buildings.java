package dev.alan.mechanism;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;

/** The houses that are being built in every level. */
final class Buildings {
    /** Ticks after which one is forgotten that nobody works on. */
    private static final int FORGOTTEN = 600;
    private static final Map<ServerLevel, Map<Site, Building>> ALL = new WeakHashMap<>();

    private Buildings() {}

    static void clear() { ALL.clear(); }

    static Building at(ServerLevel level, Site site) {
        var all = ALL.computeIfAbsent(level, l -> new HashMap<>());
        var building = all.get(site);
        if (building == null) {
            all.values().removeIf(other -> level.getGameTime() - other.used > FORGOTTEN);
            all.put(site, building = new Building(level, site));
            building.used = level.getGameTime() - 1;
        }
        return building;
    }
}
