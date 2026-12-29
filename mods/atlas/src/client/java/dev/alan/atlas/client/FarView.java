package dev.alan.atlas.client;

import dev.alan.atlas.AtlasPayloads;
import dev.alan.atlas.FarSight;
import dev.alan.atlas.api.Companion;
import dev.alan.atlas.client.api.MapIcon;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** The part of the large map that is looked at from afar. Lasts as long as the screen is open. */
public final class FarView {
    private static final int EVERY = 20;
    private static @Nullable ChunkPos middle;
    private static ResourceKey<Level> world;
    private static List<Companion> seen = List.of();
    private static int age;
    private FarView() {}

    static void begin(ResourceKey<Level> dimension, ChunkPos chunk) {
        middle = chunk;
        world = dimension;
        seen = List.of();
        age = 0;
        say(Optional.of(chunk));
    }

    static void end() {
        if (middle == null) return;
        if (ClientPlayNetworking.canSend(AtlasPayloads.Look.TYPE)) say(Optional.empty());
        over();
    }

    /** The server has nothing more to show. */
    static void over() {
        middle = null;
        seen = List.of();
    }

    private static void say(Optional<ChunkPos> chunk) { ClientPlayNetworking.send(new AtlasPayloads.Look(world, chunk)); }

    static void tick(@Nullable ClientLevel level) {
        if (middle == null) return;
        if (level == null || level.dimension() != world) over();
        else if (++age % EVERY == 0) say(Optional.of(middle));
    }

    static void take(AtlasPayloads.Seen all) { if (all.middle().equals(middle)) seen = all.all(); }

    static boolean open() { return middle != null; }
    /** In blocks: west, north, east, south. */
    static int[] frame() {
        return new int[] {middle.x() - FarSight.REACH << 4, middle.z() - FarSight.REACH << 4, middle.x() + FarSight.REACH + 1 << 4, middle.z() + FarSight.REACH + 1 << 4};
    }

    /** Everybody there, besides those the map shows anyway. */
    static List<MapIcon> with(ClientLevel level, List<MapIcon> icons) {
        if (seen.isEmpty()) return icons;
        var all = new ArrayList<>(icons);
        for (Companion one : seen) {
            var near = level.getEntity(one.id());
            all.add(MapIcon.at(one.at().x, one.at().z, one.sign(), one.color(), one.name()).note(one.name()).who(near == null ? -1 : near.getId()));
        }
        return LiveIcons.unique(all);
    }

    /** For the game tests. */
    public static List<Companion> seen() { return seen; }
}
