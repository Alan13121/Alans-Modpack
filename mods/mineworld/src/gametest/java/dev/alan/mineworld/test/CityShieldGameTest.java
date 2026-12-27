package dev.alan.mineworld.test;

import dev.alan.mineworld.DynamicLevels;
import dev.alan.mineworld.MineWorldData;
import dev.alan.mineworld.city.City;
import dev.alan.mineworld.city.CityLayout;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Generates the first city of a few random mine worlds and looks for blocks in its open space that no city piece puts there: the pools,
 * spikes and plants of the caves around it. {@code MINEWORLD_CITIES} sets how many worlds (3 by default).
 */
public final class CityShieldGameTest implements FabricClientGameTest {
    private static final Set<Block> OWN = Set.of(Blocks.AIR, Blocks.STONE_BRICKS, Blocks.STONE_BRICK_WALL, Blocks.POLISHED_ANDESITE, Blocks.LANTERN,
        Blocks.LADDER, Blocks.GLOWSTONE);

    @Override public void runTest(ClientGameTestContext context) {
        int worlds = Integer.parseInt(System.getenv().getOrDefault("MINEWORLD_CITIES", "3"));
        try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(s -> s.setGenerateStructures(true)).create()) {
            var server = world.getServer();
            server.runCommand("gamerule spawn_mobs false");
            int wrong = 0;
            for (int i = 0; i < worlds; i++) {
                Map<String, Integer> found = server.computeOnServer(s -> foreign(DynamicLevels.ensure(s, MineWorldData.get(s).createWorld())));
                System.out.println("MINEWORLD CITY " + i + ": " + (found.isEmpty() ? "clean" : found));
                if (!found.isEmpty()) wrong++;
            }
            System.out.println("MINEWORLD CITY " + wrong + " of " + worlds + " touched");
            if (wrong > 0) throw new AssertionError(wrong + " cities have blocks of the caves in them");
        }
    }

    private static Map<String, Integer> foreign(ServerLevel level) {
        BlockPos centre = City.FIRST_CENTRE;
        // A chunk is only handed out once everything around it is decorated.
        for (int x = -CityLayout.HALF; x <= CityLayout.HALF + 15; x += 16)
            for (int z = -CityLayout.HALF; z <= CityLayout.HALF + 15; z += 16)
                level.getChunk(centre.getX() + Math.min(x, CityLayout.HALF) >> 4, centre.getZ() + Math.min(z, CityLayout.HALF) >> 4);
        var start = level.structureManager().getStructureWithPieceAt(centre.above(), City.CITIES);
        if (!start.isValid()) throw new AssertionError("no city at " + centre);
        var buildings = start.getPieces().stream().filter(p -> p.getType() == City.BUILDING_PIECE).map(p -> p.getBoundingBox()).toList();
        Map<String, Integer> found = new TreeMap<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -CityLayout.WALL_OUTER; dx <= CityLayout.WALL_OUTER; dx++) {
            for (int dz = -CityLayout.WALL_OUTER; dz <= CityLayout.WALL_OUTER; dz++) {
                for (int y = 0; y <= CityLayout.ceiling(dx, dz); y++) {
                    pos.setWithOffset(centre, dx, y, dz);
                    var state = level.getBlockState(pos);
                    if (OWN.contains(state.getBlock()) || buildings.stream().anyMatch(b -> b.isInside(pos))) continue;
                    found.merge(state.getBlock().getName().getString() + (Math.max(Math.abs(dx), Math.abs(dz)) > 47 ? " (edge)" : ""), 1, Integer::sum);
                }
            }
        }
        return found;
    }
}
