package dev.alan.mechanism.test;

import dev.alan.mechanism.Body;
import dev.alan.mechanism.Craft;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Jade;
import dev.alan.mechanism.Look;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Order;
import dev.alan.mechanism.Puppet;
import dev.alan.mechanism.PuppetMenu;
import dev.alan.mechanism.Puppets;
import dev.alan.mechanism.client.BenchScreen;
import dev.alan.mechanism.client.PuppetScreen;
import dev.alan.mechanism.client.Warrant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What a player does with puppets: putting them together, other parts, orders, folding them up; and what they look like while at it. */
public final class PuppetCareGameTest extends PuppetTest {
    private static final int G = GROUND, Y = G + 1;
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("puppet_parts")) world(this::parts);
        if (wanted("puppet_fold")) world(this::fold);
        if (wanted("puppet_orders")) world(this::orders);
        if (wanted("puppet_kinds")) world(this::kinds);
    }

    private void world(Runnable part) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            prepare(server);
            part.run();
        }
    }

    private void run(String... commands) { for (String command : commands) server.runCommand(command); }
    private Map<String, Integer> held() {
        return server.computeOnServer(s -> {
            var all = new HashMap<String, Integer>();
            for (ItemStack stack : player(s).getInventory()) add(all, stack);
            return all;
        });
    }
    private static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().getFirst(); }
    private boolean showing(Class<?> screen) { return context.computeOnClient(mc -> screen.isInstance(mc.gui.screen())); }
    private void use() {
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(6);
    }
    private void sneaking(Runnable what) {
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        what.run();
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(3);
    }
    /** Looks at the puppet from close by; it stands still. */
    private void facing() {
        double[] at = server.computeOnServer(s -> new double[] {puppet(s).getX(), puppet(s).getY(), puppet(s).getZ()});
        look(server, at[0], at[1], at[2] - 2, at[0], at[1] + 0.8, at[2]);
    }
    private void close() {
        context.runOnClient(mc -> mc.player.closeContainer());
        context.runOnClient(mc -> mc.gui.setScreen(null));
        context.waitTicks(3);
    }

    // --- parts

    private void parts() {
        run("setblock 0 " + Y + " 3 mechanism:puppet_bench[facing=north,part=right]", "setblock 1 " + Y + " 3 mechanism:puppet_bench[facing=north,part=left]",
            "give @p oak_planks 5", "give @p birch_planks 5", "give @p iron_ingot 6", "give @p stick 4", "give @p redstone 1", "give @p bamboo 20", "give @p copper_ingot 10", "give @p diamond 1");
        var before = held();
        look(server, 0.5, Y, 0.5, 0.5, Y + 0.6, 3);
        use();
        check(showing(BenchScreen.class), "the bench opens");
        context.takeScreenshot("screen-bench");
        context.clickScreenButton("mechanism.bench.make");
        context.waitTicks(5);
        check(server.computeOnServer(s -> puppets(s).size()) == 1 && server.computeOnServer(s -> puppet(s).look().equals(Look.PLAIN)), "there is a puppet");
        var now = held();
        check(now.getOrDefault("oak_planks", 0) + now.getOrDefault("birch_planks", 0) == 2 && !now.containsKey("redstone"), "it has cost planks and redstone: " + now);
        String cost = server.computeOnServer(s -> Craft.DIG.needs().toString());
        check(now.get("copper_ingot") == 7 && now.get("stick") == 2 && now.get("iron_ingot") == 6, "and what a digger needs, " + cost);

        // Too little for a second one: nothing at all is taken.
        String no = server.computeOnServer(s -> String.valueOf(Puppets.assemble(player(s), new BlockPos(0, Y, 3), Look.PLAIN)));
        check(no.contains("lacking") && held().equals(now), "a second one lacks material, and then nothing is taken: " + held());

        // Other parts, through both screens.
        facing();
        context.runOnClient(mc -> mc.gui.setScreen(null));
        use();
        check(showing(PuppetScreen.class), "a click on it opens its sheet");
        context.waitTicks(5);
        context.takeScreenshot("screen-puppet");
        context.clickScreenButton("mechanism.puppet.change");
        context.waitTicks(3);
        check(showing(BenchScreen.class), "from there one gets to its parts");
        context.runOnClient(mc -> ((BenchScreen) mc.gui.screen()).choose(new Look(Body.BAMBOO, Craft.CARRY, Jade.REDSTONE)));
        context.waitTicks(2);
        context.takeScreenshot("screen-parts");
        // The threads for a carrier are lacking.
        check(!server.computeOnServer(s -> puppet(s).look().craft() == Craft.CARRY), "nothing without material");
        run("give @p string 4");
        context.waitTicks(3);
        context.runOnClient(mc -> ((BenchScreen) mc.gui.screen()).choose(new Look(Body.BAMBOO, Craft.CARRY, Jade.DIAMOND)));
        context.waitTicks(2);
        context.clickScreenButton("mechanism.bench.change");
        context.waitTicks(5);
        check(server.computeOnServer(s -> puppet(s).look().equals(new Look(Body.BAMBOO, Craft.CARRY, Jade.DIAMOND)) && puppet(s).pack().getContainerSize() == 18), "it has other parts and a larger pack");
        check(context.computeOnClient(mc -> { for (var e : mc.level.entitiesForRendering()) if (e instanceof Puppet p) return p.look().craft() == Craft.CARRY; return false; }), "and looks like it");
        now = held();
        check(now.getOrDefault("oak_planks", 0) == 5 && now.getOrDefault("birch_planks", 0) == 5 && now.get("redstone") == 1 && now.get("iron_ingot") == 6 && now.get("stick") == 4 && !now.containsKey("diamond"), "the very same old parts are back: " + now);

        // A smaller body: what no longer fits is not lost.
        server.runOnServer(s -> { for (int i = 0; i < 18; i++) puppet(s).pack().setItem(i, new ItemStack(Items.GOLD_INGOT, 64)); });
        server.runOnServer(s -> check(Puppets.change(player(s), puppet(s), new Look(Body.WOOD, Craft.DIG, Jade.REDSTONE)) == null, "back to wood"));
        context.waitTicks(3);
        var all = things(server);
        check(server.computeOnServer(s -> puppet(s).pack().countItem(Items.GOLD_INGOT)) == 9 * 64 && all.get("gold_ingot") == 18 * 64, "half of its things are with the player now: " + all);
        check(all.get("diamond") == 1 && all.get("string") == 4 && all.get("bamboo") == 20, "and all that it was made of");

        // Creative mode costs nothing and gives nothing back; and what survival has paid comes back even so.
        run("gamemode creative @p");
        before = things(server);
        server.runOnServer(s -> check(Puppets.change(player(s), puppet(s), new Look(Body.WOOD, Craft.DIG, Jade.STAR)) == null, "a star for nothing"));
        server.runOnServer(s -> check(Puppets.change(player(s), puppet(s), new Look(Body.WOOD, Craft.DIG, Jade.LAPIS)) == null, "and another"));
        context.waitTicks(3);
        var after = things(server);
        check(!after.containsKey("nether_star") && after.getOrDefault("redstone", 0) == before.getOrDefault("redstone", 0) + 1, "no star comes of it, only the redstone: " + after);
        run("gamemode survival @p");
        context.waitTicks(3);
        server.runOnServer(s -> check(Puppets.change(player(s), puppet(s), new Look(Body.WOOD, Craft.DIG, Jade.REDSTONE)) == null, "for good"));
        context.waitTicks(3);
        check(!things(server).containsKey("lapis_lazuli"), "what was free gives nothing in survival mode either");
    }

    // --- folding up

    private void fold() {
        run("fill -2 " + Y + " 8 2 " + (Y + 2) + " 12 stone");
        Frame area = frame(-2, Y, 8, 2, Y + 2, 12);
        put(server, Craft.DIG, Jade.EMERALD, order(area));
        until(server, 1000, "it has begun", s -> puppet(s).pack().countItem(Items.COBBLESTONE) >= 12);
        for (int round = 0; round < 3; round++) {
            var before = things(server);
            long left = blocks(server, area, state -> state.is(Blocks.STONE));
            int carried = server.computeOnServer(s -> puppet(s).pack().countItem(Items.COBBLESTONE));
            // It walks about, so the click itself is tested further down.
            server.runOnServer(s -> {
                var player = player(s);
                player.setShiftKeyDown(true);
                puppet(s).interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
                player.setShiftKeyDown(false);
            });
            context.waitTicks(3);
            check(server.computeOnServer(s -> puppets(s).isEmpty()) && held().getOrDefault("puppet", 0) == 1, "folded up, there is one item: " + held());
            check(things(server).getOrDefault("cobblestone", 0) == before.get("cobblestone") - carried, "its things are inside");
            server.runOnServer(s -> {
                var player = player(s);
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(MechanismsMod.PUPPET_ITEM)) {
                    var item = player.getInventory().removeItemNoUpdate(i);
                    player.getInventory().setItem(8, player.getInventory().removeItemNoUpdate(player.getInventory().getSelectedSlot()));
                    player.setItemInHand(InteractionHand.MAIN_HAND, item);
                }
            });
            context.waitTicks(2);
            look(server, 0.5, Y, 0.5, 1.5, Y, 3);
            use();
            check(server.computeOnServer(s -> puppets(s).size()) == 1 && !held().containsKey("puppet"), "put down, there is one puppet and no item");
            check(server.computeOnServer(s -> puppet(s).look().equals(new Look(Body.WOOD, Craft.DIG, Jade.EMERALD)) && puppet(s).order().equals(order(area))), "with its parts and its order");
            var after = things(server);
            check(after.get("cobblestone") + blocks(server, area, state -> state.is(Blocks.STONE)) == before.get("cobblestone") + left, "and its things: " + after);
            context.waitTicks(100);
        }
        finish(server, 4000);
        check(things(server).equals(Map.of("cobblestone", 75)), "in the end there are all 75: " + things(server));

        // By hand, and in creative mode.
        run("clear @p", "kill @e[type=item]", "gamemode creative @p");
        context.waitTicks(3);
        server.runOnServer(s -> puppet(s).pack().setItem(0, new ItemStack(Items.DIAMOND, 5)));
        facing();
        sneaking(this::use);
        check(server.computeOnServer(s -> puppets(s).isEmpty()) && held().equals(Map.of("puppet", 1)), "sneaking, a click folds it up: " + held());
        context.takeScreenshot("puppet-item");
        run("tp @p 0.5 " + Y + " -4.5 180 40");
        context.waitTicks(5);
        use();
        context.waitTicks(5);
        check(server.computeOnServer(s -> puppets(s).size()) == 1 && held().isEmpty() && things(server).equals(Map.of("diamond", 5)), "and it is not there twice in creative mode: " + things(server));
        run("kill @e[type=mechanism:puppet]");
        context.waitTicks(3);
        check(things(server).equals(Map.of("puppet", 1)), "even a command leaves the item: " + things(server));
    }

    // --- the warrant

    private void orders() {
        run("setblock -3 " + Y + " 4 chest", "setblock -4 " + Y + " 7 barrel{Items:[{Slot:0b,id:\"minecraft:apple\",count:3}]}", "fill 1 " + Y + " 8 3 " + (Y + 1) + " 9 stone", "give @p mechanism:warrant");
        server.runOnServer(s -> {
            Puppet puppet = Puppets.make(s.overworld(), new BlockPos(3, Y, 2), 180, Look.PLAIN);
            puppet.settle(new BlockPos(3, Y, 2));
        });
        context.waitTicks(10);
        aim(-2.5, Y + 0.5, 4.2);
        use();
        check(context.computeOnClient(mc -> new BlockPos(-3, Y, 4).equals(Warrant.depot()) && mc.gui.screen() == null), "a click on a chest makes it the one to deliver to");
        aim(-3.5, Y + 0.5, 7.2);
        sneaking(this::use);
        check(context.computeOnClient(mc -> new BlockPos(-4, Y, 7).equals(Warrant.from())), "sneaking, the one to take from");
        aim(1.5, Y + 0.5, 8);
        use();
        aim(3.5, Y + 1.5, 8);
        use();
        check(Frame.of(new BlockPos(1, Y, 8), new BlockPos(3, Y + 1, 8)).equals(context.computeOnClient(mc -> Warrant.area())), "two corners make an area: " + context.computeOnClient(mc -> Warrant.area()));
        context.takeScreenshot("warrant");
        // From above, the side that is seen is pulled up.
        run("setblock 2 " + (Y + 3) + " 4 glass");
        look(server, 2.5, Y + 4, 4.5, 2.5, Y + 2, 8.5);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(3);
        look(server, 2.5, Y + 4, 4.5, 2.5, Y + 3, 8.5);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> Warrant.area().max().getY()) == Y + 2, "pulled up by one, to " + context.computeOnClient(mc -> Warrant.area()));
        run("setblock 2 " + (Y + 3) + " 4 air");
        Frame area = context.computeOnClient(mc -> Warrant.area());
        facing();
        use();
        check(server.computeOnServer(s -> puppet(s).order().area().equals(Optional.of(area)) && puppet(s).order().depot().equals(Optional.of(new BlockPos(-3, Y, 4))) && puppet(s).order().from().equals(Optional.of(new BlockPos(-4, Y, 7)))), "a click on a puppet gives it to that puppet");
        finish(server, 1200);
        check(in(server, new BlockPos(-3, Y, 4)).equals(Map.of("cobblestone", 6)), "and it has worked: " + all(server, new BlockPos(-3, Y, 4)));

        // The sheet with the list.
        run("give @p apple 2");
        server.runOnServer(s -> Puppets.change(asCreative(s), puppet(s), Look.PLAIN.with(Craft.CARRY)));
        context.waitTicks(20);
        sneakingLeft();
        facing();
        use();
        check(showing(PuppetScreen.class), "with nothing to give, a click opens the sheet");
        context.waitTicks(5);
        server.runOnServer(s -> {
            var menu = player(s).containerMenu;
            menu.setCarried(new ItemStack(Items.APPLE));
            menu.clickMenuButton(player(s), PuppetMenu.LIST);
            menu.setCarried(ItemStack.EMPTY);
        });
        context.waitTicks(5);
        check(server.computeOnServer(s -> puppet(s).order().only().equals(List.of(Items.APPLE))), "the list");
        check(context.computeOnClient(mc -> ((PuppetScreen) mc.gui.screen()).report().order().only().equals(List.of(Items.APPLE))), "and the player sees it");
        context.takeScreenshot("screen-carrier");
        context.clickScreenButton("mechanism.puppet.stop");
        context.waitTicks(5);
        check(server.computeOnServer(s -> puppet(s).order().rest()), "it rests");
        context.clickScreenButton("mechanism.puppet.start");
        context.waitTicks(5);
        check(!server.computeOnServer(s -> puppet(s).order().rest()), "and works again");
        context.clickScreenButton("mechanism.puppet.show");
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.gui.screen() == null && area.equals(Warrant.area())), "its area is shown");

        // Too large, and somebody else's reach.
        server.runOnServer(s -> {
            Order before = puppet(s).order();
            check(Puppets.assign(player(s), puppet(s), Optional.of(frame(0, Y, 0, 64, Y, 0)), Optional.empty(), Optional.empty()) != null && puppet(s).order().equals(before), "65 blocks are too many");
            check(Puppets.assign(player(s), puppet(s), Optional.empty(), Optional.of(new BlockPos(0, Y, 0)), Optional.empty()) != null && puppet(s).order().equals(before), "and air is no chest");
            player(s).teleportTo(40, Y, 40);
            check(Puppets.assign(player(s), puppet(s), Optional.of(area), Optional.empty(), Optional.empty()) != null, "nor from far away");
        });
    }

    /** The player, who pays nothing for the moment. */
    private static ServerPlayer asCreative(MinecraftServer s) {
        var player = player(s);
        player.setGameMode(GameType.CREATIVE);
        player.teleportTo(puppet(s).getX(), puppet(s).getY(), puppet(s).getZ() - 2);
        return player;
    }

    private void aim(double x, double y, double z) { look(server, 0.5, Y, 4.5, x, y, z); }

    private void sneakingLeft() {
        look(server, 0.5, Y, 0.5, 0.5, Y + 1.6, -20);
        sneaking(() -> {
            context.getInput().pressKey(options -> options.keyAttack);
            context.waitTicks(3);
        });
        check(context.computeOnClient(mc -> Warrant.area() == null && Warrant.depot() == null), "sneaking, a left click forgets all of it");
    }

    // --- pictures

    private void kinds() {
        run("gamerule send_command_feedback false", "gamemode spectator @p", "fill -7 " + G + " 2 7 " + G + " 12 spruce_planks", "fill -7 " + Y + " 9 7 " + (Y + 4) + " 9 calcite");
        Body[] bodies = Body.values();
        Jade[] jades = {Jade.REDSTONE, Jade.LAPIS, Jade.EMERALD, Jade.STAR, Jade.DIAMOND, Jade.REDSTONE};
        server.runOnServer(s -> {
            for (Craft craft : Craft.values()) Puppets.make(s.overworld(), new BlockPos(5 - craft.ordinal() * 2, Y, 6), 180, new Look(bodies[craft.ordinal() % 3], craft, jades[craft.ordinal()]));
        });
        shot("kinds", 0.5, Y - 0.4, 0.8, 0.5, Y + 0.9, 6.5, 30);
        shot("kinds-right", 4.2, Y - 0.6, 3.9, 3.6, Y + 0.8, 6.5, 5);
        shot("kinds-left", -3.2, Y - 0.6, 3.9, -2.6, Y + 0.8, 6.5, 5);
        run("execute as @e[type=mechanism:puppet] run rotate @s 30 0");
        shot("kinds-back", 0.5, Y - 0.2, 2.8, 0.5, Y + 0.8, 6.5, 20);
    }

    private void shot(String name, double x, double y, double z, double atX, double atY, double atZ, int wait) {
        look(server, x, y, z, atX, atY, atZ);
        context.waitTicks(wait);
        context.takeScreenshot(name);
    }
}
