package dev.alan.mechanism.test;

import dev.alan.mechanism.Body;
import dev.alan.mechanism.Craft;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Jade;
import dev.alan.mechanism.Look;
import dev.alan.mechanism.Order;
import dev.alan.mechanism.Puppet;
import dev.alan.mechanism.Puppets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;

/** Several puppets with the same job in the same place: they divide it, and when some leave the others do their part. */
public final class CrewGameTest extends BuildTest {
    private static final BlockPos DEPOT = new BlockPos(-3, G + 1, 0);

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("crew_dig")) world(this::dig);
        if (wanted("crew_pace")) world(this::pace);
        if (wanted("crew_mods")) world(this::quests);
        if (wanted("crew_fell")) world(this::fell);
        if (wanted("crew_gather")) world(this::gather);
        if (wanted("crew_carry")) world(this::carry);
        if (wanted("crew_build")) world(this::build);
    }

    private void crew(int many, Craft craft, Jade jade, Order order) {
        server.runOnServer(s -> {
            for (int i = 0; i < many; i++) {
                Puppet puppet = Puppets.make(s.overworld(), new BlockPos(i - 2, G + 1, 2), 0, new Look(Body.WOOD, craft, jade));
                puppet.owner(s.getPlayerList().getPlayers().getFirst());
                puppet.order(order);
            }
        });
        context.waitTicks(2);
    }

    /** One is folded up and one is stopped; what they had goes to the chest or stays with them. */
    private void lose() {
        server.runOnServer(s -> {
            puppets(s).get(0).kill(s.overworld());
            Puppet other = puppets(s).get(1);
            other.order(other.order().withRest(true));
        });
        context.waitTicks(2);
    }

    /** With what is in those that are folded up. */
    private Map<String, Integer> count(BlockPos... boxes) {
        var all = new HashMap<>(all(server, boxes));
        folded(server).forEach((item, count) -> all.merge(item, count, Integer::sum));
        return all;
    }

    private static boolean idle(MinecraftServer s) { return puppets(s).stream().filter(puppet -> !puppet.order().rest()).allMatch(Puppet::done); }

    private void dig() {
        Frame area = frame(-8, G + 1, 5, 7, G + 4, 20);
        run("fill -8 " + (G + 1) + " 5 7 " + (G + 4) + " 20 stone", "setblock " + at(DEPOT) + " barrel");
        crew(5, Craft.DIG, Jade.STAR, order(area, DEPOT));
        // Where each of them has been digging, by the side of the area it stands on.
        Map<UUID, Set<Integer>> strips = new HashMap<>();
        for (int i = 0; i < 40; i++) {
            context.waitTicks(3);
            server.runOnServer(s -> { for (Puppet puppet : puppets(s)) if (puppet.getZ() > 5) strips.computeIfAbsent(puppet.getUUID(), id -> new HashSet<>()).add(puppet.getBlockX() / 4); });
        }
        context.takeScreenshot("crew-dig");
        check(strips.size() == 5, "all five are at it: " + strips);
        check(server.computeOnServer(s -> puppets(s).stream().map(p -> p.blockPosition()).distinct().count()) >= 4, "not all in one place");
        lose();
        until(server, 4000, "the others do the rest", CrewGameTest::idle);
        check(blocks(server, area, state -> !state.isAir()) == 0, "all of it is gone");
        check(count(DEPOT).get("cobblestone") == 1024, "with all 1024 stones: " + count(DEPOT));
    }

    /** Whether the quest book hears of it. */
    private void quests() {
        check(!earned("first_plan") && !earned("ten_at_once"), "neither quest is done, but both are there");
        run("tp @p 0.5 " + (G + 1) + " 0.5 0 0");
        as(server, "mechanism puppet build star bronze");
        until(server, 3000, "the house is finished", s -> puppet(s).done());
        check(earned("first_plan") && !earned("ten_at_once"), "a finished house counts");
        server.runOnServer(s -> puppet(s).discard());
        run("fill -8 " + (G + 1) + " 5 7 " + (G + 4) + " 20 stone", "setblock " + at(DEPOT) + " barrel");
        crew(9, Craft.DIG, Jade.REDSTONE, order(frame(-8, G + 1, 5, 7, G + 4, 20), DEPOT));
        context.waitTicks(210);
        check(!earned("ten_at_once"), "nine are not enough");
        crew(1, Craft.DIG, Jade.REDSTONE, order(frame(-8, G + 1, 5, 7, G + 4, 20), DEPOT));
        until(server, 400, "ten are", s -> earned(s, "ten_at_once"));
    }

    private boolean earned(String quest) { return server.computeOnServer(s -> earned(s, quest)); }
    private static boolean earned(MinecraftServer s, String quest) {
        var advancement = s.getAdvancements().get(net.minecraft.resources.Identifier.fromNamespaceAndPath("guide", "ch9/" + quest));
        if (advancement == null) throw new AssertionError("there is no quest " + quest);
        return s.getPlayerList().getPlayers().getFirst().getAdvancements().getOrStartProgress(advancement).isDone();
    }

    /** Many are faster than one, and by about as much as there are more of them. */
    private void pace() {
        Frame area = frame(-8, G + 1, 5, 7, G + 4, 20);
        long[] dug = new long[2];
        for (int turn = 0; turn < 2; turn++) {
            run("fill -8 " + (G + 1) + " 5 7 " + (G + 4) + " 20 stone", "setblock " + at(DEPOT) + " barrel");
            crew(turn == 0 ? 1 : 5, Craft.DIG, Jade.STAR, order(area, DEPOT));
            context.waitTicks(100);
            long before = blocks(server, area, state -> !state.isAir());
            context.waitTicks(400);
            dug[turn] = before - blocks(server, area, state -> !state.isAir());
            server.runOnServer(s -> { for (Puppet puppet : puppets(s)) puppet.discard(); });
        }
        check(dug[0] > 0 && dug[1] > dug[0] * 3.5, "one digs " + dug[0] + " blocks in 400 ticks, five dig " + dug[1]);
    }

    private void fell() {
        Frame area = frame(-12, G + 1, 5, 12, G + 4, 24), all = frame(-16, G + 1, 2, 16, G + 24, 28);
        run("setblock " + at(DEPOT) + " barrel");
        for (int x = -10; x <= 10; x += 5) for (int z = 7; z <= 22; z += 5) run("place feature minecraft:" + ((x + z) % 2 == 0 ? "oak" : "birch") + " " + x + " " + (G + 1) + " " + z);
        run("place feature minecraft:dark_oak 0 " + (G + 1) + " 28");
        context.waitTicks(10);
        long logs = blocks(server, all, state -> state.is(BlockTags.LOGS));
        crew(4, Craft.FELL, Jade.STAR, order(area, DEPOT));
        until(server, 1500, "some are cut", s -> BlockPos.betweenClosedStream(all.min(), all.max()).filter(pos -> s.overworld().getBlockState(pos).is(BlockTags.LOGS)).count() < logs * 2 / 3);
        context.takeScreenshot("crew-fell");
        lose();
        until(server, 4000, "the others cut the rest", s -> puppets(s).stream().filter(p -> !p.order().rest()).allMatch(p -> p.doing().toString().contains("wait_grow")));
        var now = count(DEPOT);
        long left = blocks(server, area, state -> state.is(BlockTags.LOGS)), standing = blocks(server, all, state -> state.is(BlockTags.LOGS));
        check(left == 0, "no tree is left half cut: " + left);
        check(now.getOrDefault("oak_log", 0) + now.getOrDefault("birch_log", 0) + now.getOrDefault("dark_oak_log", 0) + standing == logs, "all " + logs + " logs are there once: " + now);
        long saplings = blocks(server, area, state -> state.is(BlockTags.SAPLINGS));
        check(saplings >= 16, "and saplings are planted where trees were: " + saplings);
    }

    private void gather() {
        run("fill -10 " + G + " 5 10 " + G + " 22 farmland[moisture=7]", "fill -10 " + (G + 1) + " 5 10 " + (G + 1) + " 22 carrots[age=7]", "setblock " + at(DEPOT) + " barrel");
        Frame area = frame(-10, G + 1, 5, 10, G + 2, 22);
        crew(5, Craft.GATHER, Jade.STAR, order(area, DEPOT));
        until(server, 600, "some is done", s -> BlockPos.betweenClosedStream(area.min(), area.max()).filter(pos -> s.overworld().getBlockState(pos).getBlock() instanceof CropBlock crop && crop.isMaxAge(s.overworld().getBlockState(pos))).count() < 250);
        context.takeScreenshot("crew-gather");
        lose();
        until(server, 4000, "the others do the rest", s -> puppets(s).stream().filter(p -> !p.order().rest()).allMatch(p -> p.doing().toString().contains("wait_ripe")));
        // Those that somebody else was at when they came by have their turn in the next round.
        until(server, 300, "every plant is harvested once and planted again", x -> BlockPos.betweenClosedStream(area.min(), area.max()).filter(pos -> x.overworld().getBlockState(pos).is(Blocks.CARROTS) && x.overworld().getBlockState(pos).getValue(CropBlock.AGE) == 0).count() == 21 * 18);
        int carrots = count(DEPOT).get("carrot");
        check(carrots >= 21 * 18, "with " + carrots + " carrots");
    }

    private void carry() {
        BlockPos from = new BlockPos(-6, G + 1, 12), to = new BlockPos(6, G + 1, 12);
        stock(from, Map.of("bread", 640, "iron_ingot", 512, "oak_log", 576));
        run("setblock " + at(to) + " barrel");
        crew(5, Craft.CARRY, Jade.STAR, Order.NONE.with(Level.OVERWORLD, Optional.empty(), Optional.of(to), Optional.of(from)));
        until(server, 400, "all of them have something", s -> puppets(s).stream().filter(p -> !p.pack().isEmpty()).count() >= 3);
        context.takeScreenshot("crew-carry");
        var sum = Map.of("bread", 640, "iron_ingot", 512, "oak_log", 576);
        check(count(from, to).equals(sum), "nothing is taken twice: " + count(from, to));
        lose();
        until(server, 3000, "the others bring the rest", s -> ((net.minecraft.world.Container) s.overworld().getBlockEntity(from)).isEmpty() && puppets(s).stream().filter(p -> !p.order().rest()).allMatch(p -> p.pack().isEmpty()));
        var now = new HashMap<>(count(from, to));
        now.remove("puppet");
        check(now.equals(sum), "and all of it is there: " + now);
    }

    private void build() {
        run("fill 20 " + (G + 1) + " 4 31 " + (G + 8) + " 15 bricks hollow", "fill 21 " + (G + 1) + " 5 30 " + (G + 1) + " 14 oak_planks");
        Frame house = frame(20, G + 1, 4, 31, G + 8, 15);
        int bricks = (int) blocks(server, house, state -> state.is(Blocks.BRICKS)), planks = (int) blocks(server, house, state -> state.is(Blocks.OAK_PLANKS));
        draw(house, "house");
        BlockPos at = new BlockPos(-6, G + 1, 5);
        stock(DEPOT, Map.of("bricks", bricks, "oak_planks", planks));
        for (int i = 0; i < 6; i++) assign(builder(new BlockPos(i - 1, G + 1, 1), DEPOT, Jade.LAPIS, Body.WOOD), at, 3);
        run("tp @p 0 " + (G + 12) + " -8 0 30");
        Frame there = Frame.of(at, at.offset(11, 7, 11));
        until(server, 900, "half of it is built", s -> BlockPos.betweenClosedStream(there.min(), there.max()).filter(pos -> !s.overworld().getBlockState(pos).isAir()).count() > (bricks + planks) / 2);
        context.takeScreenshot("crew-build");
        check(count(DEPOT).getOrDefault("bricks", 0) + blocks(server, there, state -> state.is(Blocks.BRICKS)) == bricks, "nothing is lost in the middle of it");
        server.runOnServer(s -> {
            puppets(s).get(0).order(Order.NONE);
            Puppet other = puppets(s).get(1);
            other.order(other.order().withRest(true));
        });
        context.waitTicks(100);
        // What the two still had is brought back by hand.
        server.runOnServer(s -> {
            var box = (net.minecraft.world.Container) s.overworld().getBlockEntity(DEPOT);
            for (int i = 0; i < 2; i++) for (var stack : puppets(s).get(i).pack().removeAllItems()) for (int slot = 0; slot < box.getContainerSize() && !stack.isEmpty(); slot++) if (box.getItem(slot).isEmpty()) { box.setItem(slot, stack.copyAndClear()); }
        });
        until(server, 2400, "the other four finish it", s -> puppets(s).stream().filter(p -> p.order().site().isPresent() && !p.order().rest()).allMatch(Puppet::done));
        check(blocks(server, there, state -> state.is(Blocks.BRICKS)) == bricks && blocks(server, there, state -> state.is(Blocks.OAK_PLANKS)) == planks, "it is all there");
        check(count(DEPOT).getOrDefault("bricks", 0) == 0 && count(DEPOT).getOrDefault("oak_planks", 0) == 0, "with exactly what was in the chest: " + count(DEPOT));
    }
}
