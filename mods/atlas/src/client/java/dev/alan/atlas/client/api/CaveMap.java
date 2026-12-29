package dev.alan.atlas.client.api;

import dev.alan.atlas.client.MapSession;
import dev.alan.atlas.map.CaveChunk;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/** For those who can see through rock: puts caves on the map that the player has found no way to. They stay there, like those one has walked through. */
public final class CaveMap {
    private CaveMap() {}

    /** All caves of a loaded chunk that are no further than this from a place. The blocks are copied now, everything else happens in the background. */
    public static void write(ClientLevel level, LevelChunk chunk, Vec3 from, double range) {
        var session = MapSession.current();
        if (session == null || !session.shows(level)) return;
        var copy = new CaveChunk.Copy(chunk, (int) Math.floor(from.y - range), (int) Math.ceil(from.y + range), session.underSky());
        session.write(copy, (x, y, z) -> from.distanceToSqr(x + 0.5, y + 1, z + 0.5) <= range * range);
    }
}
