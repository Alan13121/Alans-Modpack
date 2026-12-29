package dev.alan.mechanism;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A house with one of everything, to try out what mechanisms can do. */
public final class Demo {
    /** Half its width, its depth, and how high the two storeys and the roof are. */
    private static final int SIDE = 8, DEEP = 16, UPPER = 6, ROOF = 11, BASE = -2;

    private final ServerLevel level;
    private final UUID owner;
    /** The middle of the threshold. */
    private final BlockPos door;
    private final Direction ahead, right;

    private Demo(ServerLevel level, UUID owner, BlockPos door, Direction ahead) {
        this.level = level;
        this.owner = owner;
        this.door = door;
        this.ahead = ahead;
        right = ahead.getClockWise();
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(MechanismsMod.MOD_ID).requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.literal("demo").executes(Demo::run)).then(PuppetCommand.build()).then(PuppetCommand.scroll()));
    }

    private static int run(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        var demo = new Demo(player.level(), player.getUUID(), player.blockPosition().below().relative(player.getDirection(), 4), player.getDirection());
        String problem = demo.build();
        if (!problem.isEmpty()) {
            c.getSource().sendFailure(Component.translatable("mechanism.demo." + problem));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.translatable("mechanism.demo.built"), false);
        return 1;
    }

    /** @param x to the right @param z away from whoever looks at the door */
    private BlockPos at(int x, int y, int z) { return door.relative(right, x).above(y).relative(ahead, z); }
    private void put(int x, int y, int z, BlockState state) { level.setBlock(at(x, y, z), state, Block.UPDATE_ALL); }
    private void put(int x, int y, int z, Block block) { put(x, y, z, block.defaultBlockState()); }
    /** Quickly and without anything dropping; what hung on the old house goes with it. */
    private void clear(int x, int y, int z, int toX, int toY, int toZ) {
        for (BlockPos pos : BlockPos.betweenClosed(at(x, y, z), at(toX, toY, toZ))) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
    }
    private void fill(int x, int y, int z, int toX, int toY, int toZ, Block block) { for (BlockPos pos : BlockPos.betweenClosed(at(x, y, z), at(toX, toY, toZ))) level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL); }

    private String build() {
        Frame all = Frame.of(at(-SIDE - 1, BASE, -1), at(SIDE + 1, ROOF + 1, DEEP + 1));
        if (level.isOutsideBuildHeight(all.min()) || level.isOutsideBuildHeight(all.max())) return "height";
        for (BlockPos pos : BlockPos.betweenClosed(all.min(), all.max())) {
            if (!level.isLoaded(pos)) return "unloaded";
            // Nobody should lose their things to a demonstration; what an earlier one had in it does not count.
            if (level.getBlockEntity(pos) instanceof Container inside && !inside.isEmpty() && !(inside instanceof ChestBlockEntity chest && title().equals(chest.getCustomName()))) return "chest";
        }
        var store = Mechanisms.store(level);
        for (Mechanism old : store.in(level.dimension())) {
            if (!old.frame().meets(all) && !old.now().meets(all)) continue;
            if (Mechanisms.moving(old.id())) return "moving";
        }
        for (Mechanism old : store.in(level.dimension())) if (old.frame().meets(all) || old.now().meets(all)) Mechanisms.forget(level, old.id());

        house();
        int front = make(Frame.of(at(-2, 1, 0), at(1, 3, 0)), Kind.SPLIT, right, 2, Triggers.PLAIN.withNear(3));
        int lift = make(Frame.of(at(4, 0, 10), at(6, 0, 12)), Kind.LIFT, Direction.UP, 1, Triggers.PLAIN);
        int secret = make(Frame.of(at(-6, 1, 11), at(-5, 2, 11)), Kind.SECRET, right, 2, Triggers.PLAIN.withKnock(1));
        int sink = make(Frame.of(at(-SIDE, 1, 4), at(-SIDE, 3, 6)), Kind.SINK, Direction.DOWN, 3, Triggers.PLAIN);
        int bridge = make(Frame.of(at(-2, UPPER, 5), at(1, UPPER, 7)), Kind.BRIDGE, right.getOpposite(), 4, Triggers.PLAIN);
        int stairs = make(Frame.of(at(-6, UPPER, 7), at(-4, UPPER, 9)), Kind.STAIRS, Direction.DOWN, UPPER - 1, Triggers.PLAIN);
        switches(front, secret, sink, bridge, stairs);
        sign(1, "mechanism.demo.lower", List.of());
        sign(UPPER + 1, "mechanism.demo.upper", List.of());
        Signals.refresh(level);
        Lifts.arrived(level, store.get(lift));
        return "";
    }

    private int make(Frame frame, Kind kind, Direction way, int distance, Triggers triggers) {
        return Mechanisms.make(level, owner, frame, Mechanism.Plan.usual("", kind, frame).withWay(way).withDistance(distance), triggers);
    }

    private void house() {
        clear(-SIDE - 1, 1, -1, SIDE + 1, ROOF + 1, DEEP + 1);
        fill(-SIDE, BASE, 0, SIDE, -1, DEEP, Blocks.STONE_BRICKS);
        fill(-SIDE, 0, 0, SIDE, 0, DEEP, Blocks.SPRUCE_PLANKS);
        fill(-SIDE, UPPER, 0, SIDE, UPPER, DEEP, Blocks.SPRUCE_PLANKS);
        fill(-SIDE, ROOF, 0, SIDE, ROOF, DEEP, Blocks.DARK_OAK_PLANKS);
        for (int y = 1; y < ROOF; y++) {
            if (y == UPPER) continue;
            for (int i = -SIDE; i <= SIDE; i++) for (int wall = 0; wall <= DEEP; wall += DEEP) put(i, y, wall, i % SIDE == 0 || Math.abs(i) == 3 ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.CALCITE);
            for (int z = 0; z <= DEEP; z++) for (int side = -SIDE; side <= SIDE; side += 2 * SIDE) put(side, y, z, z % (DEEP / 2) == 0 ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.CALCITE);
        }
        // Windows let one see from outside what happens within.
        for (int floor = 0; floor <= UPPER; floor += UPPER) {
            for (int side : new int[] {-1, 1}) fill(side * 6 - 1, floor + 2, 0, side * 6, floor + 3, 0, Blocks.GLASS);
            fill(SIDE, floor + 2, 3, SIDE, floor + 3, 6, Blocks.GLASS);
        }
        for (int[] spot : new int[][] {{4, 3}, {-4, 3}, {4, 8}, {-4, 8}, {2, 14}, {-5, 13}, {-1, 11}}) for (int ceiling : new int[] {UPPER, ROOF}) if (ceiling == ROOF || (spot[0] > 1 || spot[0] < -2) && !(spot[0] == -4 && spot[1] == 8)) put(spot[0], ceiling - 1, spot[1], Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

        // The door in two halves.
        fill(-2, 1, 0, 1, 3, 0, Blocks.DARK_OAK_PLANKS);
        fill(-1, 1, 0, 0, 3, 0, Blocks.BAMBOO_MOSAIC);
        // The door that sinks.
        fill(-SIDE, 1, 4, -SIDE, 3, 6, Blocks.BAMBOO_MOSAIC);
        // The platform and the way up.
        fill(4, UPPER, 10, 6, UPPER, 12, Blocks.AIR);
        fill(4, 0, 10, 6, 0, 12, Blocks.DARK_OAK_PLANKS);
        put(5, 0, 11, Blocks.EMERALD_BLOCK);
        // The floor that becomes stairs.
        fill(-6, UPPER, 7, -4, UPPER, 9, Blocks.DARK_OAK_PLANKS);
        put(-5, UPPER, 8, Blocks.STRIPPED_DARK_OAK_WOOD);
        // The little room behind the shelves.
        fill(-SIDE + 1, 1, 11, -3, UPPER - 1, 11, Blocks.SPRUCE_PLANKS);
        fill(-3, 1, 11, -3, UPPER - 1, DEEP - 1, Blocks.SPRUCE_PLANKS);
        fill(-6, 1, 11, -5, 3, 11, Blocks.BOOKSHELF);
        put(-5, 1, 14, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, ahead.getOpposite()));
        if (level.getBlockEntity(at(-5, 1, 14)) instanceof ChestBlockEntity chest) {
            var named = new ItemStack(Items.CHEST);
            named.set(DataComponents.CUSTOM_NAME, title());
            chest.applyComponentsFromItemStack(named);
            chest.setItem(11, new ItemStack(MechanismsMod.RULER));
            chest.setItem(12, new ItemStack(MechanismsMod.BUTTON, 8));
            chest.setItem(13, new ItemStack(MechanismsMod.PLATE, 8));
            chest.setItem(14, new ItemStack(MechanismsMod.LEVER, 8));
            chest.setItem(15, new ItemStack(MechanismsMod.FLOOR_SIGN, 8));
        }
        // The gap upstairs and the bridge over it.
        fill(-2, UPPER, 1, 1, UPPER, DEEP - 1, Blocks.AIR);
        fill(-2, UPPER, 5, 1, UPPER, 7, Blocks.BAMBOO_MOSAIC);
    }

    private static Component title() { return Component.translatable("mechanism.demo.chest_name"); }

    private void switches(int front, int secret, int sink, int bridge, int stairs) {
        // Dark wood in a pale wall, so that one finds them.
        hidden(-SIDE, 2, 7, MechanismsMod.BUTTON, Blocks.STRIPPED_DARK_OAK_WOOD, Sequence.NONE, sink);
        hidden(SIDE, UPPER + 2, 8, MechanismsMod.LEVER, Blocks.STRIPPED_DARK_OAK_WOOD, Sequence.NONE, bridge);
        hidden(-SIDE, UPPER + 2, 8, MechanismsMod.BUTTON, Blocks.STRIPPED_DARK_OAK_WOOD, Sequence.NONE, stairs);
        hidden(-SIDE, 2, 9, MechanismsMod.BUTTON, Blocks.STRIPPED_DARK_OAK_WOOD, Sequence.NONE, stairs);
        hidden(0, 0, 8, MechanismsMod.PLATE, Blocks.BAMBOO_MOSAIC, Sequence.NONE, sink);
        BlockPos middle = at(0, 1, 8);
        var steps = List.of(new Step(Step.Act.SOUND, 0, 1, middle), new Step(Step.Act.OPEN, front, 0, BlockPos.ZERO), new Step(Step.Act.WAIT, 0, 20, BlockPos.ZERO), new Step(Step.Act.OPEN, sink, 0, BlockPos.ZERO),
            new Step(Step.Act.WAIT, 0, 20, BlockPos.ZERO), new Step(Step.Act.OPEN, secret, 0, BlockPos.ZERO), new Step(Step.Act.WAIT, 0, 20, BlockPos.ZERO), new Step(Step.Act.OPEN, stairs, 0, BlockPos.ZERO), new Step(Step.Act.WAIT, 0, 20, BlockPos.ZERO), new Step(Step.Act.CLOSE, bridge, 0, BlockPos.ZERO), new Step(Step.Act.SOUND, 0, 2, middle));
        hidden(2, 2, DEEP, MechanismsMod.BUTTON, Blocks.EMERALD_BLOCK, new Sequence(steps, 1, true));
    }

    private void hidden(int x, int y, int z, SwitchBlock block, Block look, Sequence sequence, int... links) {
        put(x, y, z, block);
        if (!(level.getBlockEntity(at(x, y, z)) instanceof SwitchBlockEntity entity)) return;
        entity.look(look.defaultBlockState());
        entity.sequence(sequence);
        for (int link : links) entity.link(link);
    }

    private void sign(int y, String name, List<Integer> doors) {
        put(SIDE - 1, y + 1, 11, MechanismsMod.FLOOR_SIGN.defaultBlockState().setValue(FloorSignBlock.FACING, right.getOpposite()));
        if (!(level.getBlockEntity(at(SIDE - 1, y + 1, 11)) instanceof FloorSignBlockEntity sign)) return;
        sign.set(Component.translatable(name).getString(), door.getY() + y - 1);
        for (int id : doors) sign.link(id);
    }
}
