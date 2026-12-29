package dev.alan.atlas.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;

public final class BlockChanges {
    /** How far below the surface a change still shows: water has a depth, and glass can be seen through. */
    private static final int BELOW = 16;
    private BlockChanges() {}

    public static void at(ClientLevel level, BlockPos pos) {
        var session = MapSession.current();
        if (session == null || session.level != level) return;
        session.caves.changed(pos);
        // Most changes are down in caves.
        if (pos.getY() >= level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) - BELOW) session.changed(pos.getX() >> 4, pos.getZ() >> 4);
    }
}
