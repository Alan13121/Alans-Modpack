package dev.alan.mechanism;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** Puts down a puppet at work, with something to do for it, to try out what they can do. */
final class PuppetCommand {
    private static final int REACH = 48, SIDE = 4, HIGH = 12;

    private PuppetCommand() {}

    /** Hands out a scroll of the little hut, to be tried on some ground. */
    static LiteralArgumentBuilder<CommandSourceStack> scroll() {
        return Commands.literal("scroll").executes(c -> {
            ServerPlayer player = c.getSource().getPlayerOrException();
            var plan = hut();
            Need.give(player, List.of(scroll(Blueprints.add(player.level().getServer(), plan), plan)));
            c.getSource().sendSuccess(() -> Component.translatable("mechanism.scroll.here"), false);
            return 1;
        });
    }

    private static ItemStack scroll(UUID id, Blueprint plan) { return ScrollItem.of(new Scroll(id, Component.translatable("mechanism.scroll.hut").getString(), plan.size, plan.blocks)); }

    static LiteralArgumentBuilder<CommandSourceStack> build() {
        var all = Commands.literal("puppet").then(Commands.literal("remove").executes(PuppetCommand::remove));
        for (Craft craft : Craft.values())
            all.then(Commands.literal(craft.id()).executes(c -> make(c, craft, Jade.REDSTONE, Body.WOOD))
                .then(Commands.argument("jade", StringArgumentType.word()).suggests((c, suggestions) -> SharedSuggestionProvider.suggest(Jade.all().stream().map(Jade::id), suggestions)).executes(c -> make(c, craft, jade(c), Body.WOOD))
                    .then(Commands.argument("body", StringArgumentType.word()).suggests((c, suggestions) -> SharedSuggestionProvider.suggest(Arrays.stream(Body.values()).map(Body::id), suggestions)).executes(c -> make(c, craft, jade(c), body(c))))));
        return all;
    }

    private static Jade jade(CommandContext<CommandSourceStack> c) { return Jade.all().stream().filter(jade -> jade.id().equals(StringArgumentType.getString(c, "jade"))).findFirst().orElse(Jade.REDSTONE); }
    private static Body body(CommandContext<CommandSourceStack> c) { return Arrays.stream(Body.values()).filter(body -> body.id().equals(StringArgumentType.getString(c, "body"))).findFirst().orElse(Body.WOOD); }

    private static int make(CommandContext<CommandSourceStack> c, Craft craft, Jade jade, Body body) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        ServerLevel level = player.level();
        Direction way = player.getDirection();
        BlockPos middle = player.blockPosition().relative(way, SIDE + 4);
        Frame all = Frame.of(middle.offset(-SIDE - 1, -2, -SIDE - 1), middle.offset(SIDE + 1, HIGH, SIDE + 1));
        if (level.isOutsideBuildHeight(all.min()) || level.isOutsideBuildHeight(all.max())) return fail(c, Component.translatable("mechanism.demo.height"));
        for (BlockPos pos : BlockPos.betweenClosed(all.min(), all.max())) {
            if (!level.isLoaded(pos)) return fail(c, Component.translatable("mechanism.demo.unloaded"));
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && Keep.kept(level, pos, state) && !state.is(Blocks.BEDROCK) && !(level.getBlockEntity(pos) instanceof Container box && box.isEmpty())) return fail(c, Component.translatable("mechanism.puppet.taken"));
        }
        BlockPos home = Footing.best(level, player.blockPosition().offset(-3, -3, -3), player.blockPosition().offset(3, 3, 3), pos -> all.inside(pos) || pos.equals(player.blockPosition()) ? Double.POSITIVE_INFINITY : pos.distSqr(player.blockPosition().relative(way)));
        if (home == null) return fail(c, Component.translatable("mechanism.puppet.no_room"));
        // Clean ground, whatever has been there.
        for (BlockPos pos : BlockPos.betweenClosed(all.min(), all.max())) set(level, pos, pos.getY() < middle.getY() ? pos.getY() == middle.getY() - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState());
        Order order = Order.NONE.with(level.dimension(), Optional.of(Frame.of(middle.offset(-SIDE, craft == Craft.GATHER ? -1 : 0, -SIDE), middle.offset(SIDE, craft == Craft.DIG ? 2 : HIGH, SIDE))), Optional.empty(), Optional.empty());
        switch (craft) {
            case DIG -> {
                Block[] ores = {Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE};
                for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-2, 0, -2), middle.offset(2, 2, 2))) set(level, pos, (level.getRandom().nextInt(5) == 0 ? ores[level.getRandom().nextInt(ores.length)] : Blocks.STONE).defaultBlockState());
                set(level, middle.above(), Blocks.WATER.defaultBlockState());
            }
            case FELL -> {
                var trees = level.registryAccess().lookupOrThrow(Registries.FEATURE);
                trees.getOrThrow(TreeFeatures.OAK).value().place(level, level.getChunkSource().getGenerator(), level.getRandom(), middle.offset(-2, 0, -2));
                trees.getOrThrow(TreeFeatures.BIRCH).value().place(level, level.getChunkSource().getGenerator(), level.getRandom(), middle.offset(2, 0, 2));
            }
            case GATHER -> {
                Block[] crops = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES};
                for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, -1, -3), middle.offset(3, -1, 3))) set(level, pos, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
                set(level, middle.below(), Blocks.WATER.defaultBlockState());
                for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-3, 0, -3), middle.offset(3, 0, 3))) if (!pos.equals(middle)) {
                    var crop = (CropBlock) crops[Math.floorMod(pos.getX(), 3)];
                    set(level, pos, crop.getStateForAge(crop.getMaxAge()));
                }
            }
            case CARRY -> {
                BlockPos from = middle.relative(way.getClockWise(), 3), to = middle.relative(way.getCounterClockWise(), 3);
                for (BlockPos pos : new BlockPos[] {from, to}) set(level, pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, way.getOpposite()));
                if (level.getBlockEntity(from) instanceof Container box) {
                    box.setItem(0, new ItemStack(Items.BREAD, 32));
                    box.setItem(1, new ItemStack(Items.IRON_INGOT, 64));
                    box.setItem(2, new ItemStack(Items.OAK_LOG, 64));
                }
                order = Order.NONE.with(level.dimension(), Optional.empty(), Optional.of(to), Optional.of(from));
            }
            case BUILD -> {
                var plan = hut();
                UUID id = Blueprints.add(level.getServer(), plan);
                // The door towards whoever asked for it.
                var site = new Site(id, middle, Math.floorMod(way.get2DDataValue() - Direction.NORTH.get2DDataValue(), 4), plan.size);
                site = site.moved(middle.offset(-site.wide() / 2, 0, -site.deep() / 2));
                BlockPos chest = middle.relative(way.getClockWise(), SIDE + 1).relative(way.getOpposite(), SIDE);
                set(level, chest, Blocks.BARREL.defaultBlockState());
                var needs = new LinkedHashMap<Item, Integer>();
                for (int i = 0; i < plan.cells(); i++) for (var part : Materials.cost(plan.state(i))) needs.merge(part.item(), part.count(), Integer::sum);
                if (level.getBlockEntity(chest) instanceof Container box) {
                    int slot = 0;
                    for (var need : needs.entrySet()) for (int left = need.getValue(); left > 0 && slot < box.getContainerSize(); slot++) {
                        int count = Math.min(left, need.getKey().getDefaultMaxStackSize());
                        box.setItem(slot, new ItemStack(need.getKey(), count));
                        left -= count;
                    }
                }
                Need.give(player, List.of(scroll(id, plan)));
                order = Order.NONE.with(level.dimension(), Optional.empty(), Optional.of(chest), Optional.empty()).withSite(level.dimension(), site);
            }
            case GUARD -> {
                for (int i = -1; i <= 1; i++) if (EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND) instanceof Husk husk) {
                    husk.snapTo(Vec3.atBottomCenterOf(middle.relative(way, SIDE).relative(way.getClockWise(), 2 * i)), way.getOpposite().toYRot(), 0);
                    husk.setPersistenceRequired();
                    level.addFreshEntity(husk);
                }
            }
        }
        Puppet puppet = Puppets.make(level, home, way.toYRot(), new Look(body, craft, jade));
        if (puppet == null) return fail(c, Component.translatable("mechanism.puppet.no_room"));
        puppet.owner(player);
        puppet.order(order);
        c.getSource().sendSuccess(() -> Component.translatable("mechanism.puppet.made", Puppets.name(craft)), false);
        return 1;
    }

    /** A little house with everything that has to be got right: a door, stairs, half blocks, water and torches. */
    private static Blueprint hut() {
        var size = new Vec3i(7, 6, 7);
        var sketch = new Blueprint.Sketch(size);
        while (!sketch.full()) {
            BlockPos pos = sketch.next();
            sketch.add(hut(pos.getX() - 3, pos.getY(), pos.getZ() - 3), null);
        }
        return sketch.finish();
    }

    private static BlockState hut(int x, int y, int z) {
        int far = Math.max(Math.abs(x), Math.abs(z)), near = Math.min(Math.abs(x), Math.abs(z));
        boolean corner = Math.abs(x) == 2 && Math.abs(z) == 2;
        if (y == 0) return far == 3 ? Blocks.STONE_BRICK_SLAB.defaultBlockState() : x == 1 && z == 1 ? Blocks.WATER.defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState();
        // North is where one comes in.
        Direction out = Math.abs(x) >= Math.abs(z) ? x > 0 ? Direction.EAST : Direction.WEST : z > 0 ? Direction.SOUTH : Direction.NORTH;
        if (y <= 3 && far == 2) {
            if (corner) return Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
            if (x == 0 && z == -2 && y < 3) return Blocks.SPRUCE_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH).setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, y == 1 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
            if (y == 2 && near == 0) return Blocks.GLASS_PANE.defaultBlockState().setValue(x == 0 ? BlockStateProperties.EAST : BlockStateProperties.NORTH, true).setValue(x == 0 ? BlockStateProperties.WEST : BlockStateProperties.SOUTH, true);
            return Blocks.BAMBOO_PLANKS.defaultBlockState();
        }
        if (y == 3 && z == -3 && Math.abs(x) == 1) return Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        if (y == 4 && far == 3 || y == 5 && far == 2) return near == far ? Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState() : Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, out.getOpposite());
        if (y == 4 && far == 2 || y == 5) return Blocks.DEEPSLATE_TILES.defaultBlockState();
        if (y == 1 && x == -1 && z == 1) return Blocks.LANTERN.defaultBlockState();
        return Blocks.AIR.defaultBlockState();
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        if (!level.getBlockState(pos).is(Blocks.BEDROCK)) level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
    }

    private static int fail(CommandContext<CommandSourceStack> c, Component why) {
        c.getSource().sendFailure(why);
        return 0;
    }

    private static int remove(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        var all = player.level().getEntitiesOfClass(Puppet.class, player.getBoundingBox().inflate(REACH));
        for (Puppet puppet : all) puppet.dismiss(player.level());
        c.getSource().sendSuccess(() -> Component.translatable("mechanism.puppet.removed", all.size()), false);
        return all.size();
    }
}
