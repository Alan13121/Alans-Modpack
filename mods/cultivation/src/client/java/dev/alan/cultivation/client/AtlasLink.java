package dev.alan.cultivation.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/** Optional map: without it there is nowhere to draw caves. */
final class AtlasLink {
    static final boolean LOADED = FabricLoader.getInstance().isModLoaded("atlas");
    private AtlasLink() {}

    static void caves(ClientLevel level, LevelChunk chunk, Vec3 from, double range) { if (LOADED) Loaded.caves(level, chunk, from, range); }

    /** Only touched, and so only loaded, when the map is installed. */
    private static final class Loaded {
        static void caves(ClientLevel level, LevelChunk chunk, Vec3 from, double range) { dev.alan.atlas.client.api.CaveMap.write(level, chunk, from, range); }
    }
}
