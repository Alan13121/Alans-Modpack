package dev.alan.mechanism;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Puts down a puppet at work, with something to do for it, to try out the four jobs. */
final class PuppetCommand {
    private static final int REACH = 48, SIDE = 4, HIGH = 12;

    private PuppetCommand() {}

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
        }
        Puppet puppet = Puppets.make(level, home, way.toYRot(), new Look(body, craft, jade));
        if (puppet == null) return fail(c, Component.translatable("mechanism.puppet.no_room"));
        puppet.owner(player);
        puppet.order(order);
        c.getSource().sendSuccess(() -> Component.translatable("mechanism.puppet.made", Puppets.name(craft)), false);
        return 1;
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
