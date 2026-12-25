package dev.alan.mineworld.test;

import dev.alan.mineworld.DynamicLevels;
import dev.alan.mineworld.MineWorldData;
import dev.alan.mineworld.MineWorldMod;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Every ancient city has its cavern and every cavern has its city, and the search behind /locate and /mineworld ancient_city knows them all, in
 * a dozen mine worlds with random seeds: whether they agree depends on the seed, so one world proves nothing. Only structure starts are generated,
 * never whole chunks, which keeps it to seconds.
 */
public final class AncientCityClientGameTest implements FabricClientGameTest {
    private static final int WORLDS = 12;
    /** Placement cells (24x24 chunks, one possible start each) checked in every direction from the spawn room. */
    private static final int CELLS = 10;

    @Override public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(s -> s.setGenerateStructures(true)).create()) {
            long started = System.nanoTime();
            int cities = 0;
            List<String> wrong = new ArrayList<>();
            // One world per server task, so the server keeps ticking in between.
            for (int i = 0; i < WORLDS; i++) cities += world.getServer().computeOnServer(s -> checkWorld(s, wrong));
            System.out.println("MINEWORLD CITIES AND CAVERNS " + cities + " cities in " + WORLDS + " worlds, " + wrong.size() + " wrong, "
                + (System.nanoTime() - started) / 1_000_000 + " ms");
            wrong.forEach(w -> System.out.println("MINEWORLD CITIES AND CAVERNS wrong: " + w));
            check(wrong.isEmpty(), wrong.size() + " sites where the ancient city, its cavern and the search disagree, the first: " + (wrong.isEmpty() ? "" : wrong.getFirst()));
            check(cities >= WORLDS, "enough ancient cities to tell: " + cities);
        }
    }

    /**
     * Generates the starts of both structures at every site around the origin, then has the server generate the chunks of the nearest of each.
     * Asks StructureManager.checkStructurePresence, which /locate is built on, about every site too: it rolled the city's rotation with the seed of
     * the save, not of the mine world, so near a border it gave other answers than the generator. @return how many cities there are
     */
    private static int checkWorld(MinecraftServer server, List<String> wrong) {
        ServerLevel level = DynamicLevels.create(server, MineWorldData.get(server).createWorld());
        Holder<Structure> city = structure(level, BuiltinStructures.ANCIENT_CITY);
        Holder<Structure> cavern = structure(level, ResourceKey.create(Registries.STRUCTURE, MineWorldMod.id("ancient_cavern")));
        var state = level.getChunkSource().getGeneratorState();
        var sampler = state.randomState().createClimateSampler(SamplerContext.builder().enableCaches().build());
        String where = "seed " + state.getLevelSeed();
        var cityPlacement = (RandomSpreadStructurePlacement) state.getPlacementsForStructure(city).getFirst();
        var cavernPlacement = (RandomSpreadStructurePlacement) state.getPlacementsForStructure(cavern).getFirst();

        List<ChunkPos> cities = new ArrayList<>(), caverns = new ArrayList<>();
        for (int x = -CELLS; x <= CELLS; x++) for (int z = -CELLS; z <= CELLS; z++) {
            int cx = x * cityPlacement.spacing(), cz = z * cityPlacement.spacing();
            ChunkPos site = cityPlacement.getPotentialStructureChunk(state.getLevelSeed(), cx, cz);
            ChunkPos cavernSite = cavernPlacement.getPotentialStructureChunk(state.getLevelSeed(), cx, cz);
            StructureStart cityStart = generate(level, city, site, sampler), cavernStart = generate(level, cavern, cavernSite, sampler);
            if (cityStart.isValid()) cities.add(site);
            if (cavernStart.isValid()) caverns.add(cavernSite);
            if (!site.equals(cavernSite) || !matches(cityStart, cavernStart))
                wrong.add(where + ": city at " + site + "=" + cityStart.isValid() + ", cavern at " + cavernSite + "=" + cavernStart.isValid());
            boolean located = level.structureManager().checkStructurePresence(site, city.value(), cityPlacement, false) != StructureCheckResult.START_NOT_PRESENT;
            if (located != cityStart.isValid()) wrong.add(where + ": city at " + site + "=" + cityStart.isValid() + ", but the search says " + located);
        }

        // The nearest of each once more, from chunks the server generated itself.
        for (List<ChunkPos> found : List.of(caverns, cities)) {
            String what = "nearest " + (found == caverns ? "cavern" : "city");
            ChunkPos nearest = found.stream().min(Comparator.comparingLong(c -> (long) c.x() * c.x() + (long) c.z() * c.z())).orElse(null);
            if (nearest == null) {
                wrong.add(where + ": no " + what);
                continue;
            }
            var chunk = level.getChunk(nearest.x(), nearest.z(), ChunkStatus.STRUCTURE_STARTS);
            StructureStart cityStart = chunk.getStartForStructure(city.value()), cavernStart = chunk.getStartForStructure(cavern.value());
            if (cityStart == null || !cityStart.isValid() || cavernStart == null || !matches(cityStart, cavernStart))
                wrong.add(where + ": " + what + " at " + nearest + ", generated city=" + (cityStart != null && cityStart.isValid()) + " cavern=" + (cavernStart != null && cavernStart.isValid()));
        }
        return cities.size();
    }

    /** What the chunk generator does for a structure at one of its sites, without keeping the chunk. */
    private static StructureStart generate(ServerLevel level, Holder<Structure> structure, ChunkPos site, Climate.Sampler sampler) {
        var generator = level.getChunkSource().getGenerator();
        var state = level.getChunkSource().getGeneratorState();
        return structure.value().generate(structure, level.dimension(), level.registryAccess(), generator, generator.getBiomeSource(), sampler,
            state.randomState(), level.getStructureTemplateManager(), state.getLevelSeed(), site, 0, level, structure.value().biomes()::contains);
    }

    /** Both or neither, and the middle of the city inside the cavern. */
    private static boolean matches(StructureStart city, StructureStart cavern) {
        return city.isValid() == cavern.isValid() && (!city.isValid() || cavern.getBoundingBox().isInside(city.getBoundingBox().getCenter()));
    }

    private static Holder<Structure> structure(ServerLevel level, ResourceKey<Structure> key) {
        return level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(key);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
