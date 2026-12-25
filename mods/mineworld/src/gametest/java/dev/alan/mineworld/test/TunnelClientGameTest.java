package dev.alan.mineworld.test;

import dev.alan.mineworld.DynamicLevels;
import dev.alan.mineworld.MineWorldData;
import dev.alan.mineworld.city.City;
import dev.alan.mineworld.city.CityLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The way from the spawn room into the first city stays open, whatever the rock around it is made of. Nine in a hundred mine worlds had water, a
 * plant or a spike in it, so one world is prepared with all of them along the way. {@code MINEWORLD_TUNNELS=100} checks that many random
 * worlds as well (about ten seconds each).
 */
public final class TunnelClientGameTest implements FabricClientGameTest {
    private static final int FLOOR = DynamicLevels.FLOOR;
    /** The last z of the way: the inner side of the gate. */
    private static final int GATE_END = City.FIRST_CENTRE.getZ() - CityLayout.WALL_INNER;

    @Override public void runTest(ClientGameTestContext context) {
        int random = Integer.parseInt(System.getenv().getOrDefault("MINEWORLD_TUNNELS", "0"));
        try (TestSingleplayerContext world = context.worldBuilder().adjustSettings(s -> s.setGenerateStructures(true)).create()) {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode spectator @p");
            List<String> wrong = new ArrayList<>();
            for (int i = 0; i <= random; i++) {
                String found = check(context, server, i == 0);
                System.out.println("MINEWORLD TUNNEL " + (i == 0 ? "prepared" : "random " + i) + ": " + (found.isEmpty() ? "clean" : found));
                if (!found.isEmpty()) wrong.add(found);
            }
            System.out.println("MINEWORLD TUNNEL " + wrong.size() + " of " + (random + 1) + " blocked");
            if (!wrong.isEmpty()) throw new AssertionError(wrong.size() + " tunnels are blocked, the first: " + wrong.getFirst());
        }
    }

    /** Has the server dig the tunnel of a new world, then gives water time to run and plants time to grow. @return what is in the way */
    private static String check(ClientGameTestContext context, TestServerContext server, boolean prepared) {
        String id = server.computeOnServer(s -> {
            String created = MineWorldData.get(s).createWorld();
            ServerLevel level = DynamicLevels.ensure(s, created);
            if (prepared) prepare(level);
            // In the middle, so that the whole way is ticking.
            s.getPlayerList().getPlayers().get(0).teleportTo(level, 0.5, FLOOR + 1, 45.5, java.util.Set.of(), 0, 0, false);
            return created;
        });
        int waited = 0;
        while (!server.computeOnServer(s -> MineWorldData.get(s).world(id).tunnelNext() == MineWorldData.WorldInfo.TUNNEL_FINISHED)) {
            if (waited >= 600) return "not dug after " + waited + " ticks";
            context.waitTicks(5);
            waited += 5;
        }
        context.waitTicks(60);
        server.runCommand("gamerule random_tick_speed 1000");
        context.waitTicks(40);
        server.runCommand("gamerule random_tick_speed 3");
        return server.computeOnServer(s -> blocked(s.getLevel(DynamicLevels.key(id))));
    }

    /** Everything that was found in a tunnel, around the way before it is dug. */
    private static void prepare(ServerLevel level) {
        BlockState vines = Blocks.CAVE_VINES.defaultBlockState();
        BlockState wetSpike = Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true)
            .setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN);
        // A pool, wet dripstone, growing vines, growing amethyst and loose sand, eight slices of each.
        fill(level, 3, 10, 17, 0, 5, Blocks.WATER.defaultBlockState());
        fill(level, 3, 20, 27, 0, 5, Blocks.WATER.defaultBlockState());
        fill(level, 2, 20, 27, 0, 4, wetSpike);
        fill(level, 2, 30, 37, 0, 4, vines);
        fill(level, 2, 40, 47, 0, 4, Blocks.BUDDING_AMETHYST.defaultBlockState());
        fill(level, 2, 50, 57, 0, 6, Blocks.SAND.defaultBlockState());
        // The rock around the tunnel's mouth is a pool, and a pool and spikes reach into the gate passage and the gate.
        int end = DynamicLevels.tunnelEnd();
        fill(level, CityLayout.GATE_HALF, end - 3, end, 0, CityLayout.GATE_HEIGHT, Blocks.WATER.defaultBlockState());
        fill(level, CityLayout.GATE_HALF + 1, end + 2, end + 5, 0, 2, Blocks.WATER.defaultBlockState());
        fill(level, CityLayout.GATE_HALF, end + 6, end + 7, CityLayout.GATE_HEIGHT, CityLayout.GATE_HEIGHT, Blocks.POINTED_DRIPSTONE.defaultBlockState());
        fill(level, 2, GATE_END - 1, GATE_END - 1, 1, 1, Blocks.WATER.defaultBlockState());
    }

    private static void fill(ServerLevel level, int half, int fromZ, int toZ, int fromY, int toY, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(-half, FLOOR + fromY, fromZ, half, FLOOR + toY, toZ))
            level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** The blocks in the open part of the tunnel, the passage and the gate, and the water that runs there, if any; empty when the way is open. */
    private static String blocked(ServerLevel level) {
        Map<String, List<String>> found = new TreeMap<>();
        for (int z = DynamicLevels.TUNNEL_START; z <= GATE_END; z++) {
            boolean passage = z > DynamicLevels.tunnelEnd();
            int half = passage ? CityLayout.GATE_HALF : 1, height = passage ? CityLayout.GATE_HEIGHT : 3;
            for (BlockPos pos : BlockPos.betweenClosed(-half, FLOOR + 1, z, half, FLOOR + height, z)) add(found, level, pos);
        }
        if (found.keySet().stream().anyMatch(k -> k.contains("water")))
            for (BlockPos pos : BlockPos.betweenClosed(-10, FLOOR, 1, 10, FLOOR + 8, GATE_END + 10))
                if (level.getFluidState(pos).isSource()) found.computeIfAbsent("source", k -> new ArrayList<>()).add(pos.toShortString());
        StringBuilder text = new StringBuilder();
        found.forEach((block, places) -> text.append(places.size()).append(' ').append(block).append(" at ").append(places.subList(0, Math.min(6, places.size()))).append("; "));
        return text.toString();
    }

    private static void add(Map<String, List<String>> found, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.isAir()) found.computeIfAbsent(state.toString(), k -> new ArrayList<>()).add(pos.toShortString());
    }
}
