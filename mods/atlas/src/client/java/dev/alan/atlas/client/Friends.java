package dev.alan.atlas.client;

import dev.alan.atlas.AtlasPayloads;
import dev.alan.atlas.api.Companion;
import dev.alan.atlas.client.api.MapIcon;
import dev.alan.atlas.map.Sign;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Those who are always on the map. The server says where they are; those nearby are followed more closely than that. */
public final class Friends {
    /** Ticks from one message to the next. Until then they glide from where they were to where they are. */
    private static final int EVERY = 10;
    private static @Nullable ResourceKey<Level> world;
    private static List<Companion> all = List.of();
    private static Map<String, Vec3> before = Map.of();
    private static int age;
    private Friends() {}

    static void clear() {
        all = List.of();
        before = Map.of();
        world = null;
    }

    static void take(AtlasPayloads.Company company) {
        var last = new HashMap<String, Vec3>();
        if (company.dimension() == world) for (Companion one : all) last.put(key(one), one.at());
        world = company.dimension();
        before = last;
        all = company.all();
        age = 0;
    }

    /** The body somebody has left carries their own id. */
    private static String key(Companion one) { return one.id() + one.sign().name(); }

    static void tick() { age++; }

    static void collect(ClientLevel level, Consumer<MapIcon> out) {
        if (level.dimension() != world) return;
        for (Companion one : all) {
            var near = one.sign() == Sign.BODY ? null : level.getEntity(one.id());
            if (near != null) {
                out.accept(MapIcon.at(near.getX(), near.getZ(), one.sign(), one.color(), one.name()).from(near.xOld, near.zOld).always().who(near.getId()));
                continue;
            }
            var from = before.getOrDefault(key(one), one.at());
            // Whoever is that much further on was not walking.
            if (from.distanceToSqr(one.at()) > 64 * 64) from = one.at();
            var here = from.lerp(one.at(), Math.min(1, (double) age / EVERY));
            var there = from.lerp(one.at(), Math.min(1, Math.max(0, age - 1.0) / EVERY));
            out.accept(MapIcon.at(here.x, here.z, one.sign(), one.color(), one.name()).from(there.x, there.z).always());
        }
    }

    /** For the game tests. */
    public static List<Companion> all() { return all; }
}
