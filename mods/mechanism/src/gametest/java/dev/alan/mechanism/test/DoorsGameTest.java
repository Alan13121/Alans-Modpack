package dev.alan.mechanism.test;

import dev.alan.mechanism.Kind;
import dev.alan.mechanism.Mechanisms;
import dev.alan.mechanism.Speed;
import java.util.List;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

/** Every kind opens and closes: into solid walls, through the air, with chests and torches, and not at all when something is in the way. */
public final class DoorsGameTest extends MechanismTest {
    private static final int Y = GROUND + 1, Z = 6;
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        if (!wanted("doors")) return;
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            prepare(server);
            slide();
            contents();
            split();
            sink();
            bridge();
            secret();
            blocked();
            squeezed();
            shape();
            fixed();
        }
    }

    private void clean() {
        server.runOnServer(s -> { for (var each : List.copyOf(dev.alan.mechanism.MechanismStore.get(s).all())) Mechanisms.remove(s.getPlayerList().getPlayers().getFirst(), each.id()); });
        server.runCommand("fill -20 " + Y + " 3 20 " + (Y + 9) + " 20 air");
        server.runCommand("fill -20 " + (GROUND - 2) + " 3 20 " + GROUND + " 20 stone");
        server.runCommand("kill @e[type=item]");
        context.waitTicks(3);
    }

    private void fill(int x, int y, int z, int toX, int toY, int toZ, String block) { server.runCommand("fill " + x + " " + y + " " + z + " " + toX + " " + toY + " " + toZ + " " + block); }

    private void open(int id, boolean open) {
        server.runOnServer(s -> Mechanisms.want(s.overworld(), id, open, null));
        context.waitTicks(4);
        for (int i = 0; i < 400 && server.computeOnServer(s -> Mechanisms.moving(id)); i++) context.waitTick();
        context.waitTicks(3);
    }

    private int count(Block block) {
        return server.computeOnServer(s -> {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(-20, GROUND - 4, 0, 20, Y + 12, 24)) if (s.overworld().getBlockState(pos).is(block)) count++;
            return count;
        });
    }

    private boolean is(int x, int y, int z, Block block) { return server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(x, y, z)).is(block)); }
    private int lying() { return server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(-20, GROUND - 5, 0, 20, Y + 12, 24)).size()); }
    private static UnaryOperator<dev.alan.mechanism.Triggers> plain() { return UnaryOperator.identity(); }

    private void slide() {
        clean();
        fill(-6, Y, Z, 6, Y + 3, Z, "stone_bricks");
        fill(0, Y, Z, 2, Y + 2, Z, "oak_planks");
        int bricks = count(Blocks.STONE_BRICKS), id = make(server, frame(0, Y, Z, 2, Y + 2, Z), Kind.SLIDE, plan -> plan.withWay(Direction.EAST).withClose(0), plain());
        open(id, true);
        check(count(Blocks.OAK_PLANKS) == 0 && is(1, Y, Z, Blocks.AIR) && get(server, id).state().kept() && get(server, id).open(), "a sliding door goes into a solid wall");
        check(count(Blocks.STONE_BRICKS) == bricks, "and the wall stays whole");
        open(id, false);
        check(count(Blocks.OAK_PLANKS) == 9 && is(0, Y, Z, Blocks.OAK_PLANKS) && !get(server, id).state().kept(), "and comes back out of it");
        // Out of the wall on the other side: half of it can be seen.
        fill(5, Y, Z, 6, Y + 3, Z, "air");
        open(id, true);
        check(count(Blocks.OAK_PLANKS) == 0, "what has gone into a wall stays in it, however thin it is");
        open(id, false);
        check(count(Blocks.OAK_PLANKS) == 9, "and is whole again");
        // Without a wall.
        fill(3, Y, Z, 6, Y + 3, Z, "air");
        open(id, true);
        check(count(Blocks.OAK_PLANKS) == 9 && is(3, Y, Z, Blocks.OAK_PLANKS) && is(0, Y, Z, Blocks.AIR), "with room beside it, it stands there");
        open(id, false);
        check(is(0, Y, Z, Blocks.OAK_PLANKS) && is(3, Y, Z, Blocks.AIR), "and goes back");
    }

    private void contents() {
        clean();
        fill(-6, Y, Z, 6, Y + 3, Z, "stone_bricks");
        fill(0, Y, Z, 2, Y + 2, Z, "oak_planks");
        server.runCommand("setblock 0 " + Y + " " + Z + " chest[facing=north]{Items:[{Slot:3b,id:\"minecraft:diamond\",count:11}]}");
        server.runCommand("setblock 1 " + (Y + 1) + " " + (Z - 1) + " wall_torch[facing=north]");
        server.runCommand("setblock 2 " + (Y + 1) + " " + (Z - 1) + " stone_button[face=wall,facing=north]");
        server.runCommand("setblock 1 " + (Y + 3) + " " + Z + " air");
        server.runCommand("setblock 1 " + (Y + 3) + " " + Z + " red_carpet");
        int id = make(server, frame(0, Y, Z, 2, Y + 2, Z), Kind.SLIDE, plan -> plan.withWay(Direction.EAST).withClose(0), plain());
        for (int i = 0; i < 2; i++) {
            open(id, true);
            check(lying() == 0 && count(Blocks.CHEST) == 0 && count(Blocks.WALL_TORCH) == 0 && count(Blocks.STONE_BUTTON) == 0, "torch, button and chest go along into the wall, nothing drops");
            open(id, false);
            int diamonds = server.computeOnServer(s -> s.overworld().getBlockEntity(new BlockPos(0, Y, Z)) instanceof ChestBlockEntity chest ? chest.getItem(3).getCount() : -1);
            check(diamonds == 11 && is(1, Y + 1, Z - 1, Blocks.WALL_TORCH) && is(2, Y + 1, Z - 1, Blocks.STONE_BUTTON) && is(1, Y + 3, Z, Blocks.CARPET.pick(net.minecraft.world.item.DyeColor.RED)) && lying() == 0, "and all is where it was, with " + diamonds + " diamonds");
        }
    }

    private void split() {
        clean();
        fill(-6, Y, Z, 6, Y + 3, Z, "stone_bricks");
        fill(-1, Y, Z, 0, Y + 2, Z, "oak_planks");
        fill(1, Y, Z, 2, Y + 2, Z, "birch_planks");
        int id = make(server, frame(-1, Y, Z, 2, Y + 2, Z), Kind.SPLIT, plan -> plan.withClose(0), plain());
        open(id, true);
        check(count(Blocks.OAK_PLANKS) + count(Blocks.BIRCH_PLANKS) == 0 && is(-1, Y, Z, Blocks.AIR) && is(2, Y, Z, Blocks.AIR), "a double door goes into the walls at both sides");
        open(id, false);
        check(is(-1, Y, Z, Blocks.OAK_PLANKS) && is(0, Y, Z, Blocks.OAK_PLANKS) && is(1, Y, Z, Blocks.BIRCH_PLANKS) && is(2, Y + 2, Z, Blocks.BIRCH_PLANKS), "and its halves come back each to its own side");
        fill(-6, Y, Z, -2, Y + 3, Z, "air");
        fill(3, Y, Z, 6, Y + 3, Z, "air");
        open(id, true);
        check(is(-3, Y, Z, Blocks.OAK_PLANKS) && is(-2, Y, Z, Blocks.OAK_PLANKS) && is(3, Y, Z, Blocks.BIRCH_PLANKS) && is(4, Y, Z, Blocks.BIRCH_PLANKS), "without walls they stand at both sides");
        open(id, false);
        check(count(Blocks.OAK_PLANKS) == 6 && count(Blocks.BIRCH_PLANKS) == 6, "and close again");
    }

    private void sink() {
        clean();
        fill(0, Y, Z, 2, Y + 2, Z, "oak_planks");
        int stone = count(Blocks.STONE), id = make(server, frame(0, Y, Z, 2, Y + 2, Z), Kind.SINK, plan -> plan.withClose(0), plain());
        open(id, true);
        check(count(Blocks.OAK_PLANKS) == 0 && count(Blocks.STONE) == stone, "a sinking door goes into the solid ground");
        open(id, false);
        check(count(Blocks.OAK_PLANKS) == 9, "and comes up again");
    }

    private void bridge() {
        clean();
        fill(-6, Y + 4, Z, -1, Y + 4, Z + 2, "stone_bricks");
        fill(0, Y + 4, Z, 5, Y + 4, Z + 2, "oak_slab[type=top]");
        fill(6, Y + 4, Z, 9, Y + 4, Z + 2, "stone_bricks");
        int id = make(server, frame(0, Y + 4, Z, 5, Y + 4, Z + 2), Kind.BRIDGE, plan -> plan.withWay(Direction.WEST), plain());
        check(get(server, id).open(), "a bridge that lies there is open");
        open(id, false);
        check(count(Blocks.OAK_SLAB) == 0, "it goes into the wall");
        open(id, true);
        check(count(Blocks.OAK_SLAB) == 18, "and comes out again");
        // Only a thin edge to go into.
        fill(-6, Y + 4, Z, -2, Y + 4, Z + 2, "air");
        open(id, false);
        check(count(Blocks.OAK_SLAB) == 0, "even when there is hardly any wall");
        open(id, true);
        check(count(Blocks.OAK_SLAB) == 18 && lying() == 0, "all of it");
    }

    private void secret() {
        clean();
        fill(-6, Y, Z, 6, Y + 3, Z, "stone_bricks");
        fill(0, Y, Z, 1, Y + 1, Z, "bookshelf");
        int id = make(server, frame(0, Y, Z, 1, Y + 1, Z), Kind.SECRET, plan -> plan.withWay(Direction.EAST).withClose(1), triggers -> triggers.withKnock(1));
        server.runCommand("tp @p 0.5 " + Y + " 3.5 0 20");
        context.waitTicks(10);
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(30);
        check(get(server, id).open() && count(Blocks.BOOKSHELF) == 0, "one knock on the shelves opens the way");
        context.waitTicks(80);
        check(!get(server, id).open() && count(Blocks.BOOKSHELF) == 4, "and it closes after its time");
        server.runCommand("gamemode creative @p");
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        context.getInput().pressKey(options -> options.keyAttack);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(5);
        check(count(Blocks.BOOKSHELF) == 3 && !Mechanisms.moving(id), "sneaking, one breaks it as always");
        server.runCommand("gamemode survival @p");
        home(server);
    }

    private void blocked() {
        clean();
        fill(0, Y, Z, 2, Y + 2, Z, "oak_planks");
        server.runCommand("setblock 5 " + Y + " " + Z + " diamond_block");
        int id = make(server, frame(0, Y, Z, 2, Y + 2, Z), Kind.SLIDE, plan -> plan.withWay(Direction.EAST).withDistance(5).withClose(0), plain());
        open(id, true);
        check(count(Blocks.OAK_PLANKS) == 9 && is(0, Y, Z, Blocks.OAK_PLANKS) && is(5, Y, Z, Blocks.DIAMOND_BLOCK) && get(server, id).state().wish() == 0, "with a block on its way and air in between it does not move");
        server.runCommand("setblock 5 " + Y + " " + Z + " air");
        open(id, true);
        check(is(5, Y, Z, Blocks.OAK_PLANKS), "without it, it does");
        server.runCommand("setblock 1 " + Y + " " + Z + " diamond_block");
        open(id, false);
        check(is(5, Y, Z, Blocks.OAK_PLANKS) && is(1, Y, Z, Blocks.DIAMOND_BLOCK), "and it does not come back through somebody's block");
        server.runCommand("setblock 1 " + Y + " " + Z + " air");
        int solid = make(server, frame(0, Y, Z + 4, 0, Y, Z + 4), Kind.SLIDE, plan -> plan.withWay(Direction.EAST).withInto(false).withClose(0), plain());
        server.runCommand("setblock 0 " + Y + " " + (Z + 4) + " gold_block");
        server.runCommand("setblock 1 " + Y + " " + (Z + 4) + " stone_bricks");
        open(solid, true);
        check(is(0, Y, Z + 4, Blocks.GOLD_BLOCK), "it only goes into walls if it may");
    }

    private void squeezed() {
        clean();
        // Between the door and a wall there is hardly any room.
        fill(-2, Y, Z, -2, Y + 2, Z, "oak_planks");
        fill(1, Y, Z - 1, 1, Y + 2, Z + 1, "obsidian");
        fill(-3, Y, Z - 1, 1, Y + 2, Z - 1, "obsidian");
        fill(-3, Y, Z + 1, 1, Y + 2, Z + 1, "obsidian");
        int id = make(server, frame(-2, Y, Z, -2, Y + 2, Z), Kind.SLIDE, plan -> plan.withWay(Direction.EAST).withDistance(2).withClose(0).withSpeed(Speed.SLOW), plain());
        server.runCommand("tp @p 0.0 " + Y + " " + (Z + 0.5) + " 0 0");
        context.waitTicks(10);
        open(id, true);
        check(is(-2, Y, Z, Blocks.OAK_PLANKS) && count(Blocks.OAK_PLANKS) == 3, "with somebody between door and wall it goes back");
        check(context.computeOnClient(mc -> mc.player.getHealth()) == 20, "and nobody is hurt");
        home(server);
        open(id, true);
        check(is(0, Y, Z, Blocks.OAK_PLANKS), "with nobody there it opens");
    }

    private void shape() {
        clean();
        fill(0, Y, Z, 2, Y + 2, Z, "oak_planks");
        server.runCommand("setblock 1 " + (Y + 1) + " " + Z + " gold_block");
        // The gold in the middle is in the way of what is below it, so that is left out as well.
        int id = make(server, frame(0, Y, Z, 2, Y + 2, Z).flip(new BlockPos(1, Y + 1, Z)).flip(new BlockPos(1, Y, Z)), Kind.SINK, plan -> plan.withWay(Direction.UP).withDistance(4).withClose(0), plain());
        open(id, true);
        check(is(1, Y + 1, Z, Blocks.GOLD_BLOCK) && is(1, Y, Z, Blocks.OAK_PLANKS) && is(1, Y + 6, Z, Blocks.OAK_PLANKS) && is(0, Y, Z, Blocks.AIR) && count(Blocks.OAK_PLANKS) == 8, "blocks that were left out stay");
    }

    private void fixed() {
        clean();
        fill(0, Y, Z, 2, Y + 2, Z, "oak_planks");
        server.runCommand("setblock 1 " + Y + " " + Z + " bedrock");
        int id = make(server, frame(0, Y, Z, 2, Y + 2, Z), Kind.SINK, plan -> plan.withClose(0), plain());
        open(id, true);
        check(is(1, Y, Z, Blocks.BEDROCK) && count(Blocks.OAK_PLANKS) == 8, "bedrock is not moved, and nothing else with it");
    }
}
