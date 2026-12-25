package dev.alan.mineworld;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.alan.mineworld.city.City;
import dev.alan.mineworld.city.Wanted;
import java.util.Comparator;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import org.jspecify.annotations.Nullable;

/**
 * Operator commands, mostly for testing: /mineworld new|enter|leave|city|ancient_city|biome|wanted. Everything but new uses the mine world the
 * player is in, else the newest one, else a new one. Not for command blocks: a new world must not be added while the levels are ticking.
 */
final class MineCommands {
    /** Where searches start when the player is not in the world yet: away from the first city and its tunnel. */
    private static final BlockPos SEARCH = new BlockPos(200, 40, -200);
    /** Chunk regions to look through for a structure and blocks to look through for a biome; what /locate uses. */
    private static final int STRUCTURE_RADIUS = 100, BIOME_RADIUS = 6400;
    /** How far from the centre of the ancient city to look for a place to stand; its floor is 31 below. */
    private static final int CITY_RADIUS = 48;

    private MineCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mineworld").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("new").executes(c -> {
                var player = c.getSource().getPlayerOrException();
                return enter(c.getSource(), player, MineWorldData.get(c.getSource().getServer()).createWorld());
            }))
            .then(Commands.literal("enter").executes(c -> enter(c.getSource(), c.getSource().getPlayerOrException(), null))
                .then(Commands.argument("world", StringArgumentType.word())
                    .suggests((c, builder) -> SharedSuggestionProvider.suggest(MineWorldData.get(c.getSource().getServer()).worldIds(), builder))
                    .executes(c -> enter(c.getSource(), c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "world")))))
            .then(Commands.literal("leave").executes(c -> {
                var player = c.getSource().getPlayerOrException();
                String world = DynamicLevels.worldId(player.level());
                if (world == null) throw fail("not_inside");
                MineTravel.leave(c.getSource().getServer(), player, world);
                return 1;
            }))
            .then(Commands.literal("city").executes(c -> city(c.getSource(), c.getSource().getPlayerOrException())))
            .then(Commands.literal("ancient_city").executes(c -> ancientCity(c.getSource(), c.getSource().getPlayerOrException())))
            .then(Commands.literal("biome").then(Commands.argument("biome", StringArgumentType.word())
                .suggests((c, builder) -> SharedSuggestionProvider.suggest(MineWorldMod.CAVE_BIOMES.keySet().stream().map(k -> k.identifier().getPath()), builder))
                .executes(c -> biome(c.getSource(), c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "biome")))))
            .then(Commands.literal("wanted").then(Commands.argument("tier", StringArgumentType.word())
                .suggests((c, builder) -> SharedSuggestionProvider.suggest(new String[]{"c", "b", "a"}, builder))
                .executes(c -> wanted(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "tier"))))));
    }

    private static CommandSyntaxException fail(String key) {
        return new SimpleCommandExceptionType(Component.translatable("mineworld.command." + key)).create();
    }

    /** The mine world to use, with its start room built. */
    private static ServerLevel world(CommandSourceStack source, ServerPlayer player, @Nullable String wanted) throws CommandSyntaxException {
        MineWorldData data = MineWorldData.get(source.getServer());
        String id = wanted != null ? wanted : DynamicLevels.worldId(player.level());
        // Ids are "w1", "w2", ...: the longest and then highest one is the newest.
        if (id == null) id = data.worldIds().stream().max(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder())).orElse(null);
        if (id == null) id = data.createWorld();
        ServerLevel level = DynamicLevels.ensure(source.getServer(), id);
        if (level == null) throw fail("no_world");
        return level;
    }

    /** Moves the player; the return blocks of that world lead back to where they were when they come from outside. */
    private static int go(CommandSourceStack source, ServerPlayer player, ServerLevel level, BlockPos feet, Component name) {
        if (DynamicLevels.worldId(player.level()) == null)
            MineWorldData.get(source.getServer()).setOrigin(DynamicLevels.worldId(level), GlobalPos.of(player.level().dimension(), player.blockPosition().below()));
        player.stopRiding();
        MineTravel.arrive(player, level, feet);
        source.sendSuccess(() -> Component.translatable("mineworld.command.arrived", name), false);
        return 1;
    }

    private static int enter(CommandSourceStack source, ServerPlayer player, @Nullable String wanted) throws CommandSyntaxException {
        ServerLevel level = world(source, player, wanted);
        return go(source, player, level, DynamicLevels.ARRIVAL, Component.literal(String.valueOf(DynamicLevels.worldId(level))));
    }

    private static int city(CommandSourceStack source, ServerPlayer player) throws CommandSyntaxException {
        ServerLevel level = world(source, player, null);
        BlockPos centre = City.FIRST_CENTRE.above();
        level.getChunk(centre);
        if (!City.contains(level, centre)) throw fail("not_found");
        return go(source, player, level, spot(level, centre, 12, null), Component.translatable("mineworld.command.city"));
    }

    private static int ancientCity(CommandSourceStack source, ServerPlayer player) throws CommandSyntaxException {
        ServerLevel level = world(source, player, null);
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.ANCIENT_CITY);
        BlockPos found = level.findNearestMapStructure(HolderSet.direct(structure), level == player.level() ? player.blockPosition() : SEARCH, STRUCTURE_RADIUS, false);
        if (found == null) throw fail("not_found");
        // The city itself, not its cavern: caverns generated before 2026-12-26 can be empty.
        // What is found is the corner of the chunk the city is centred on. Its streets can be well below the centre.
        BlockPos centre = new BlockPos(found.getX() + 8, AncientCavern.CITY_Y + 1, found.getZ() + 8);
        return go(source, player, level, spot(level, centre, CITY_RADIUS, null), Component.translatable("mineworld.command.ancient_city"));
    }

    private static int biome(CommandSourceStack source, ServerPlayer player, String name) throws CommandSyntaxException {
        ServerLevel level = world(source, player, null);
        var key = ResourceKey.create(Registries.BIOME, MineWorldMod.id(name));
        if (!MineWorldMod.CAVE_BIOMES.containsKey(key)) throw fail("not_found");
        var found = level.findClosestBiome3d(b -> b.is(key), level == player.level() ? player.blockPosition().atY(SEARCH.getY()) : SEARCH, BIOME_RADIUS, 32, 64);
        if (found == null) throw fail("not_found");
        BlockPos feet = nearest(level, found.getFirst(), 20, key);
        if (feet == null) {
            // Solid rock all around: make a pocket to stand in. The search is coarse, so next to a border the block it names can belong to the neighbour.
            feet = found.getFirst();
            for (BlockPos pos : BlockPos.withinManhattan(feet, 12)) if (level.getBiome(pos).is(key)) {
                feet = pos.immutable();
                break;
            }
            for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, 0, -1), feet.offset(1, 2, 1))) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, -1, 1))) level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }
        return go(source, player, level, feet, Component.translatable("biome.mineworld." + name));
    }

    /** Eight blocks ahead, or as near to that as there is room. */
    private static int wanted(ServerPlayer player, String name) throws CommandSyntaxException {
        Wanted.Tier tier;
        try {
            tier = Wanted.Tier.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            throw fail("not_found");
        }
        ServerLevel level = player.level();
        if (level.getDifficulty() == Difficulty.PEACEFUL) throw fail("peaceful");
        var ahead = player.position().add(net.minecraft.world.phys.Vec3.directionFromRotation(0, player.getYRot()).scale(8));
        Wanted.spawn(level, spot(level, BlockPos.containing(ahead), 10, null), tier);
        return 1;
    }

    private static BlockPos spot(ServerLevel level, BlockPos around, int radius, @Nullable ResourceKey<Biome> biome) throws CommandSyntaxException {
        BlockPos spot = nearest(level, around, radius, biome);
        if (spot == null) throw fail("no_spot");
        return spot;
    }

    /** The nearest place to stand, optionally inside one biome; loads the chunks it looks at. */
    private static @Nullable BlockPos nearest(ServerLevel level, BlockPos around, int radius, @Nullable ResourceKey<Biome> biome) {
        for (BlockPos pos : BlockPos.withinManhattan(around, radius))
            if (Wanted.fits(level, pos) && (biome == null || level.getBiome(pos).is(biome))) return pos.immutable();
        return null;
    }
}
