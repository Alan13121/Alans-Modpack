package dev.alan.logistics;

import com.mojang.brigadier.CommandDispatcher;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Operator command, mostly for testing: /logistics demo builds a small working warehouse in front of the player. It never replaces a block. */
final class DemoCommand {
    private static final int HALF = 3, DEPTH = 2, HEIGHT = 2, AHEAD = 3;
    private static final String CHANNEL = "Demo";
    private static final long ENERGY = 1000;
    /** Four stacks of each: more than the barrels hold, so the storage cell gets some too. */
    private static final int STACKS = 4;
    private static final List<Item> STOCK = List.of(Items.COBBLESTONE, Items.STONE, Items.DIRT, Items.OAK_LOG, Items.OAK_PLANKS, Items.STICK, Items.COAL,
        Items.IRON_INGOT, Items.COPPER_INGOT, Items.GOLD_INGOT, Items.REDSTONE, Items.LAPIS_LAZULI, Items.DIAMOND, Items.EMERALD, Items.QUARTZ, Items.GLASS,
        Items.OBSIDIAN, Items.ENDER_PEARL, Items.WHEAT, Items.BREAD, Items.STRING, Items.LEATHER, Items.PAPER, Items.BLAZE_ROD);

    private DemoCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("logistics").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("demo").executes(c -> {
                var player = c.getSource().getPlayerOrException();
                if (!build(player)) {
                    c.getSource().sendFailure(Component.translatable("logistics.command.demo_blocked"));
                    return 0;
                }
                c.getSource().sendSuccess(() -> Component.translatable("logistics.command.demo_done", CHANNEL), false);
                return 1;
            })));
    }

    private static boolean build(ServerPlayer player) {
        ServerLevel level = player.level();
        Direction ahead = player.getDirection(), right = ahead.getClockWise();
        BlockPos origin = player.blockPosition().relative(ahead, AHEAD);
        // x counts to the right, z away from the player.
        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        BlockState[] front = {LogisticsMod.AUTOCRAFTER.defaultBlockState(), LogisticsMod.STORAGE_INTERFACE.defaultBlockState(),
            LogisticsMod.CRAFTING_TERMINAL.defaultBlockState().setValue(TerminalBlock.FACING, ahead.getOpposite()), LogisticsMod.CONTROLLER.defaultBlockState(),
            LogisticsMod.TERMINAL.defaultBlockState().setValue(TerminalBlock.FACING, ahead.getOpposite()), LogisticsMod.CHANNEL_BLOCK.defaultBlockState(),
            LogisticsMod.COAL_GENERATOR.defaultBlockState()};
        for (int x = -HALF; x <= HALF; x++) plan.put(origin.relative(right, x), front[x + HALF]);
        BlockPos back = origin.relative(ahead);
        for (int x = -1; x <= 1; x++) plan.put(back.relative(right, x), Blocks.BARREL.defaultBlockState());
        plan.put(back.relative(right, 2), LogisticsMod.CELLS.getLast().defaultBlockState());
        plan.put(origin.above(), LogisticsMod.ANTENNA.defaultBlockState());

        for (int x = -HALF; x <= HALF; x++) for (int z = 0; z < DEPTH; z++) for (int y = 0; y < HEIGHT; y++) {
            var state = level.getBlockState(origin.relative(right, x).relative(ahead, z).above(y));
            if (!state.canBeReplaced() || !state.getFluidState().isEmpty()) return false;
        }
        plan.forEach(level::setBlockAndUpdate);

        if (level.getBlockEntity(origin) instanceof ControllerBlockEntity controller) controller.setOwner(player.getUUID());
        int channel = channel(player);
        if (level.getBlockEntity(origin.relative(right, 2)) instanceof ChannelBlockEntity block) {
            block.setChannel(channel);
            block.give(ENERGY);
        }
        if (level.getBlockEntity(origin.relative(right, HALF)) instanceof CoalGeneratorBlockEntity generator) generator.slot().setItem(0, new ItemStack(Items.COAL, 64));
        // Keeps 64 torches in stock.
        if (level.getBlockEntity(origin.relative(right, -HALF)) instanceof AutoCrafterBlockEntity crafter) {
            crafter.pattern().setItem(0, new ItemStack(Items.COAL));
            crafter.pattern().setItem(AutoCrafterBlockEntity.GRID, new ItemStack(Items.STICK));
        }
        Network network = Network.scan(level, origin);
        ItemStack wireless = new ItemStack(LogisticsMod.WIRELESS_TERMINAL), card = new ItemStack(LogisticsMod.CHANNEL_CARD);
        wireless.set(LogisticsMod.CHANNEL, channel);
        card.set(LogisticsMod.CHANNEL, channel);
        network.insert(wireless);
        network.insert(card);
        for (Item item : STOCK) for (int i = 0; i < STACKS; i++) network.insert(new ItemStack(item, item.getDefaultMaxStackSize()));
        return true;
    }

    /** The player's demo channel, made on first use: every demo warehouse shares it. */
    private static int channel(ServerPlayer player) {
        var registry = ChannelRegistry.get(player.level().getServer());
        for (ChannelInfo info : registry.visibleTo(player.getUUID(), true, List.of()))
            if (info.owner().equals(player.getUUID()) && info.name().equals(CHANNEL)) return info.id();
        return registry.create(CHANNEL, player.getUUID(), player.getGameProfile().name(), false).id();
    }
}
