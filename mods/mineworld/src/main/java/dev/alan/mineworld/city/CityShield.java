package dev.alan.mineworld.city;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Keeps everything else out of the monster cities while the world is generated. A chunk can be decorated after the city next to it is
 * finished, and its pools, spikes and plants reach across the border.
 */
public final class CityShield {
    /** Set while a city piece builds; chunks are decorated on several threads. */
    private static final ThreadLocal<Boolean> BUILDING = ThreadLocal.withInitial(() -> false);

    private CityShield() {}

    static void build(Runnable work) {
        BUILDING.set(true);
        try {
            work.run();
        } finally {
            BUILDING.set(false);
        }
    }

    /** Whether a block about to be generated belongs to a city that is not the one writing it. */
    public static boolean blocks(WorldGenLevel level, BlockPos pos) {
        if (BUILDING.get()) return false;
        var references = level.getChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()), ChunkStatus.STRUCTURE_REFERENCES).getAllReferences();
        if (references.isEmpty()) return false;
        for (var entry : references.entrySet()) {
            if (!(entry.getKey() instanceof CityStructure city)) continue;
            for (long key : entry.getValue()) {
                var chunk = net.minecraft.world.level.ChunkPos.unpack(key);
                StructureStart start = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(city);
                if (start == null || !start.isValid()) continue;
                for (var piece : start.getPieces()) {
                    if (!(piece instanceof CavernPiece cavern)) continue;
                    BlockPos centre = cavern.centre();
                    if (CityLayout.covers(pos.getX() - centre.getX(), pos.getY() - centre.getY(), pos.getZ() - centre.getZ())) return true;
                }
            }
        }
        return false;
    }
}
