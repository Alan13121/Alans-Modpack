package dev.alan.mechanism.test;

import dev.alan.lookup.client.RecipeIndex;
import dev.alan.mechanism.Body;
import dev.alan.mechanism.Craft;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Jade;
import dev.alan.mechanism.Look;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Order;
import dev.alan.mechanism.Speed;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeetrootBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The other three jobs, and what comes in the way of all of them. */
public final class PuppetWorkGameTest extends PuppetTest {
    private static final int G = GROUND;
    private static final BlockPos DEPOT = new BlockPos(-3, G + 1, 0), FROM = new BlockPos(6, G + 1, 0);
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("puppet_fell")) world(this::fell);
        if (wanted("puppet_gather")) world(this::gather);
        if (wanted("puppet_carry")) world(this::carry);
        if (wanted("puppet_full")) world(this::full);
        if (wanted("puppet_wet")) world(this::wet);
        if (wanted("puppet_half")) half();
        if (wanted("puppet_command")) world(this::command);
        if (wanted("puppet_safe")) world(this::safe);
        if (wanted("puppet_mods")) world(this::mods);
    }

    private void world(Runnable part) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            prepare(server);
            server.runCommand("gamemode creative @p");
            // What grows is only what the test lets grow.
            server.runCommand("gamerule random_tick_speed 0");
            part.run();
        }
    }

    private void run(String... commands) { for (String command : commands) server.runCommand(command); }

    // --- trees, and a house made of the same wood

    private void fell() {
        Frame area = frame(-9, G + 1, 4, 9, G + 4, 22), house = frame(5, G + 1, 5, 9, G + 5, 9), all = frame(-14, G + 1, 0, 14, G + 24, 27);
        run("fill 5 " + (G + 1) + " 5 9 " + (G + 3) + " 9 oak_log hollow", "fill 5 " + (G + 4) + " 5 9 " + (G + 4) + " 9 oak_leaves[persistent=true]", "setblock 7 " + (G + 1) + " 5 oak_door[half=lower]", "setblock 7 " + (G + 2) + " 5 oak_door[half=upper]",
            // A pillar with leaves on it, as somebody would build a tree.
            "fill -8 " + (G + 1) + " 6 -8 " + (G + 5) + " 6 oak_log", "fill -9 " + (G + 5) + " 5 -7 " + (G + 6) + " 7 oak_leaves[persistent=true]", "setblock -8 " + (G + 5) + " 6 oak_log",
            "place feature minecraft:oak -3 " + (G + 1) + " 10", "place feature minecraft:birch 2 " + (G + 1) + " 12", "place feature minecraft:spruce -4 " + (G + 1) + " 18", "place feature minecraft:dark_oak 3 " + (G + 1) + " 17",
            "setblock " + DEPOT.getX() + " " + DEPOT.getY() + " " + DEPOT.getZ() + " barrel");
        context.waitTicks(20);
        var built = blocksOf(house);
        var pillar = blocksOf(frame(-9, G + 1, 5, -7, G + 6, 7));
        long logs = blocks(server, all, state -> state.is(BlockTags.LOGS)), kept = built.values().stream().filter(state -> state.is(Blocks.OAK_LOG)).count() + 5;
        check(logs > kept + 15, "there are trees: " + (logs - kept) + " logs besides " + kept);
        put(server, Craft.FELL, Jade.EMERALD, order(area, DEPOT));
        server.runOnServer(s -> { for (Item item : List.of(Items.OAK_SAPLING, Items.BIRCH_SAPLING, Items.SPRUCE_SAPLING)) puppet(s).pack().addItem(new ItemStack(item)); puppet(s).pack().addItem(new ItemStack(Items.DARK_OAK_SAPLING, 4)); });
        context.waitTicks(200);
        look(server, 0.5, G + 8, -6, 0, G + 3, 12);
        context.takeScreenshot("puppet-fell");
        until(server, 4000, "it waits for trees to grow", s -> doing(s).equals("mechanism.doing.wait_grow"));
        context.takeScreenshot("puppet-felled");
        check(blocks(server, all, state -> state.is(BlockTags.LOGS)) == kept, "every tree is gone");
        check(blocks(server, all, state -> state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT)) == 0, "and so are their leaves");
        check(blocksOf(house).equals(built) && blocksOf(frame(-9, G + 1, 5, -7, G + 6, 7)).equals(pillar), "the house and the pillar are as they were");
        for (Block sapling : List.of(Blocks.OAK_SAPLING, Blocks.BIRCH_SAPLING, Blocks.SPRUCE_SAPLING)) check(blocks(server, area, state -> state.is(sapling)) == 1, "one new " + sapling);
        check(blocks(server, area, state -> state.is(Blocks.DARK_OAK_SAPLING)) == 4, "four for the great tree");
        var things = all(server, DEPOT);
        check(things.entrySet().stream().filter(e -> e.getKey().endsWith("_log")).mapToInt(Map.Entry::getValue).sum() == logs - kept, "no log is lost: " + things);
        // One that has grown again.
        server.runCommand("setblock -3 " + (G + 1) + " 10 air");
        server.runCommand("place feature minecraft:oak -3 " + (G + 1) + " 10");
        until(server, 1500, "it comes back for a new tree", s -> doing(s).equals("mechanism.doing.fell"));
        until(server, 2000, "and cuts that as well", s -> doing(s).equals("mechanism.doing.wait_grow"));
        check(blocks(server, all, state -> state.is(BlockTags.LOGS)) == kept && blocksOf(house).equals(built), "only that one");
    }

    /** Leaving the world when half a tree is cut, which no longer looks like one. */
    private void half() {
        Frame area = frame(-8, G + 1, 2, 8, G + 4, 18);
        Frame tree = frame(-8, G + 1, 2, 8, G + 20, 18);
        long logs;
        TestWorldSave save;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            save = world.getWorldSave();
            prepare(server);
            run("gamemode creative @p", "gamerule random_tick_speed 0", "place feature minecraft:dark_oak 0 " + (G + 1) + " 9");
            context.waitTicks(10);
            logs = blocks(server, tree, state -> state.is(BlockTags.LOGS));
            put(server, Craft.FELL, Jade.LAPIS, order(area));
            until(server, 1000, "half of it is cut", s -> puppet(s).pack().countItem(Items.DARK_OAK_LOG) >= 12);
        }
        try (TestSingleplayerContext world = save.open()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            check(things(server).get("dark_oak_log") + blocks(server, tree, state -> state.is(BlockTags.LOGS)) == logs, "nothing is lost or there twice");
            until(server, 2000, "it goes on where it was", s -> doing(s).equals("mechanism.doing.wait_grow"));
            check(blocks(server, tree, state -> state.is(BlockTags.LOGS)) == 0 && things(server).get("dark_oak_log") == logs, "with all " + logs + " logs: " + things(server));
        }
    }

    /** What the cheat menu does, and what the game knows of puppets. */
    private void command() {
        for (Craft craft : Craft.values()) {
            home(server);
            as(server, "mechanism puppet " + craft.id() + " star bronze");
            context.waitTicks(5);
            check(server.computeOnServer(s -> puppets(s).size() == 1 && puppet(s).look().equals(new Look(Body.BRONZE, craft, Jade.STAR)) && trouble(s).isEmpty()), "a " + craft.id() + " at work: " + state(server));
            context.waitTicks(craft == Craft.FELL ? 30 : 60);
            context.takeScreenshot("command-" + craft.id());
            if (craft == Craft.GUARD) until(server, 1500, "it has beaten all of them", s -> s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.HUSK, husk -> husk.isAlive()).isEmpty());
            else until(server, 1500, "it does something", s -> !puppet(s).pack().isEmpty() || puppet(s).done() || doing(s).startsWith("mechanism.doing.wait"));
            as(server, "mechanism puppet remove");
            context.waitTicks(3);
            check(server.computeOnServer(s -> puppets(s).isEmpty()) && things(server).getOrDefault("puppet", 0) == 1, "it is an item now");
            // Chests with something in them are never cleared away for the next one.
            run("fill -8 " + (GROUND + 1) + " 1 8 " + (GROUND + 12) + " 16 air strict", "kill @e[type=item]", "kill @e[type=husk]", "clear @p");
            context.waitTicks(2);
        }
        for (String name : List.of("puppet_bench", "warrant")) check(server.computeOnServer(s -> s.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, MechanismsMod.id(name))).isPresent()), "a recipe for the " + name);
    }

    private Map<BlockPos, BlockState> blocksOf(Frame area) {
        return server.computeOnServer(s -> {
            var all = new HashMap<BlockPos, BlockState>();
            for (BlockPos pos : BlockPos.betweenClosed(area.min(), area.max())) all.put(pos.immutable(), s.overworld().getBlockState(pos));
            return all;
        });
    }

    // --- fields

    private void gather() {
        Frame area = frame(-4, G + 1, 4, 4, G + 4, 14);
        run("fill -4 " + G + " 4 4 " + G + " 8 farmland[moisture=7]", "setblock 0 " + G + " 6 water",
            "fill -4 " + (G + 1) + " 4 -1 " + (G + 1) + " 5 wheat[age=7]", "fill -4 " + (G + 1) + " 6 -1 " + (G + 1) + " 6 wheat[age=3]", "fill 1 " + (G + 1) + " 4 4 " + (G + 1) + " 6 carrots[age=7]", "fill -4 " + (G + 1) + " 7 4 " + (G + 1) + " 8 beetroots[age=3]",
            "fill -4 " + G + " 10 -2 " + G + " 10 soul_sand", "fill -4 " + (G + 1) + " 10 -2 " + (G + 1) + " 10 nether_wart[age=3]",
            "setblock 1 " + G + " 10 farmland[moisture=7]", "setblock 2 " + (G + 1) + " 10 melon", "setblock 1 " + (G + 1) + " 10 attached_melon_stem[facing=east]",
            // One that somebody has put there.
            "setblock 4 " + (G + 1) + " 12 pumpkin",
            "setblock -4 " + G + " 13 water", "setblock -3 " + G + " 13 sand", "fill -3 " + (G + 1) + " 13 -3 " + (G + 3) + " 13 sugar_cane", "setblock 0 " + (G + 1) + " 13 sweet_berry_bush[age=3]",
            "setblock " + DEPOT.getX() + " " + DEPOT.getY() + " " + DEPOT.getZ() + " barrel");
        look(server, 0.5, G + 6, 0, 0, G + 1, 8);
        put(server, Craft.GATHER, Jade.LAPIS, order(area, DEPOT));
        context.waitTicks(60);
        context.takeScreenshot("puppet-gather");
        until(server, 2400, "it waits for things to ripen", s -> doing(s).equals("mechanism.doing.wait_ripe"));
        context.takeScreenshot("puppet-gathered");
        check(blocks(server, area, state -> state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 0) == 8 && blocks(server, area, state -> state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 3) == 4, "ripe wheat is sown again, unripe wheat stays");
        check(blocks(server, area, state -> state.is(Blocks.CARROTS) && state.getValue(CropBlock.AGE) == 0) == 12 && blocks(server, area, state -> state.is(Blocks.BEETROOTS) && state.getValue(BeetrootBlock.AGE) == 0) == 18, "and so are carrots and beetroots");
        check(blocks(server, area, state -> state.is(Blocks.NETHER_WART) && state.getValue(NetherWartBlock.AGE) == 0) == 3 && blocks(server, area, state -> state.is(Blocks.MELON)) == 0 && blocks(server, area, state -> state.is(Blocks.PUMPKIN)) == 1, "wart and melon, but not the pumpkin that stands there");
        check(blocks(server, area, state -> state.is(Blocks.SUGAR_CANE)) == 1 && blocks(server, area, state -> state.is(Blocks.SWEET_BERRY_BUSH) && state.getValue(SweetBerryBushBlock.AGE) == 1) == 1, "the foot of the cane and the bush stay");
        check(blocks(server, frame(-4, G, 4, 4, G, 8), state -> state.is(Blocks.FARMLAND)) == 44, "the field is not trampled");
        var things = in(server, DEPOT);
        check(things.getOrDefault("wheat", 0) == 8 && things.getOrDefault("beetroot", 0) == 18 && things.getOrDefault("sugar_cane", 0) == 2 && things.getOrDefault("carrot", 0) >= 12 && things.getOrDefault("melon_slice", 0) >= 3 && things.getOrDefault("nether_wart", 0) >= 3 && things.getOrDefault("sweet_berries", 0) >= 2, "all of it is in the chest: " + things);
        server.runCommand("fill -4 " + (G + 1) + " 4 -1 " + (G + 1) + " 5 wheat[age=7]");
        until(server, 1000, "the next harvest", s -> s.overworld().getBlockEntity(DEPOT) instanceof Container box && box.countItem(Items.WHEAT) == 16);
        // Only what is on the list.
        server.runOnServer(s -> puppet(s).order(puppet(s).order().with(0, Items.CARROT)));
        run("fill -4 " + (G + 1) + " 4 -1 " + (G + 1) + " 5 wheat[age=7]", "fill 1 " + (G + 1) + " 4 4 " + (G + 1) + " 6 carrots[age=7]");
        until(server, 1000, "the carrots", s -> doing(s).equals("mechanism.doing.wait_ripe") && s.overworld().getBlockState(new BlockPos(1, G + 1, 4)).getValue(CropBlock.AGE) == 0);
        check(blocks(server, area, state -> state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 7) == 8, "but not the wheat");
    }

    // --- carrying

    private void carry() {
        run("setblock -3 " + (G + 1) + " 0 chest", "setblock 6 " + (G + 1) + " 0 chest{Items:[{Slot:0b,id:\"minecraft:bread\",count:32},{Slot:3b,id:\"minecraft:iron_ingot\",count:64},{Slot:4b,id:\"minecraft:diamond\",count:9},{Slot:9b,id:\"minecraft:iron_ingot\",count:20}]}");
        var before = all(server, DEPOT, FROM);
        Order order = Order.NONE.with(Level.OVERWORLD, Optional.empty(), Optional.of(DEPOT), Optional.of(FROM)).with(0, Items.BREAD).with(1, Items.IRON_INGOT);
        put(server, Craft.CARRY, Jade.REDSTONE, order);
        until(server, 1200, "what is on the list has gone over", s -> doing(s).equals("mechanism.doing.wait_goods"));
        check(in(server, DEPOT).equals(Map.of("bread", 32, "iron_ingot", 84)) && in(server, FROM).equals(Map.of("diamond", 9)), "and the rest is where it was: " + in(server, DEPOT) + in(server, FROM));
        check(all(server, DEPOT, FROM).equals(before), "nothing is lost or there twice");
        // More than fits, and then room again.
        run("item replace block -3 " + (G + 1) + " 0 container.0 with air");
        for (int i = 0; i < 27; i++) if (i != 5) server.runCommand("item replace block -3 " + (G + 1) + " 0 container." + i + " with stone 64");
        run("item replace block 6 " + (G + 1) + " 0 container.0 with iron_ingot 64", "item replace block 6 " + (G + 1) + " 0 container.1 with iron_ingot 64", "item replace block 6 " + (G + 1) + " 0 container.2 with bread 5");
        run("item replace block -3 " + (G + 1) + " 0 container.5 with air");
        before = all(server, DEPOT, FROM);
        until(server, 1200, "the chest is full, and it says so", s -> trouble(s).equals("mechanism.trouble.full") && puppet(s).stuck());
        check(all(server, DEPOT, FROM).equals(before), "still nothing is lost: " + before);
        look(server, -1.5, G + 2.2, 3.5, -1.5, G + 2, 0.5);
        context.waitTicks(10);
        context.takeScreenshot("puppet-stuck");
        run("item replace block -3 " + (G + 1) + " 0 container.7 with air", "item replace block -3 " + (G + 1) + " 0 container.8 with air");
        until(server, 1200, "with room again it goes on", s -> doing(s).equals("mechanism.doing.wait_goods") && trouble(s).isEmpty());
        var now = all(server, DEPOT, FROM);
        check(now.get("iron_ingot") == 128 && now.get("bread") == 5, "with all of it: " + now);
        clear(server);
        run("setblock -3 " + (G + 1) + " 0 air", "setblock 6 " + (G + 1) + " 0 air", "kill @e[type=item]");

        // After its owner.
        home(server);
        put(server, Craft.CARRY, Jade.REDSTONE, Order.NONE.withFollow(true));
        for (int i = 0; i < 4; i++) run("summon item " + (i * 2 - 3) + " " + (G + 1) + " 5 {Item:{id:\"minecraft:gold_ingot\",count:" + (i + 1) + "}}");
        until(server, 600, "it picks up what lies about", s -> puppet(s).pack().countItem(Items.GOLD_INGOT) == 10);
        run("tp @p 40.5 " + (G + 1) + " 40.5");
        until(server, 400, "and keeps up", s -> puppet(s).distanceTo(s.getPlayerList().getPlayers().getFirst()) < 6);
        // Full: what does not fit stays where it is.
        run("summon item 41 " + (G + 1) + " 43 {Item:{id:\"minecraft:emerald\",count:64}}");
        server.runOnServer(s -> { for (int i = 0; i < 9; i++) if (puppet(s).pack().getItem(i).isEmpty()) puppet(s).pack().setItem(i, new ItemStack(Items.STICK, 64)); });
        until(server, 400, "its pack is full, and it says so", s -> trouble(s).equals("mechanism.trouble.pack_full"));
        check(things(server).get("emerald") == 64 && things(server).get("gold_ingot") == 10, "what does not fit is still there");
    }

    // --- chests that are full or gone, and places that are not loaded

    private void full() {
        run("fill -2 " + (G + 1) + " 6 2 " + (G + 5) + " 10 stone", "setblock -3 " + (G + 1) + " 0 barrel");
        // Nine kinds of things fill the pack, so that it has to deliver soon.
        for (int i = 0; i < 27; i++) server.runCommand("item replace block -3 " + (G + 1) + " 0 container." + i + " with dirt 64");
        server.runCommand("item replace block -3 " + (G + 1) + " 0 container.3 with cobblestone 60");
        Frame area = frame(-2, G + 1, 6, 2, G + 5, 10);
        put(server, Craft.DIG, Jade.DIAMOND, order(area, DEPOT));
        until(server, 2000, "the chest is full, and it says so", s -> trouble(s).equals("mechanism.trouble.full") && puppet(s).stuck());
        check(all(server, DEPOT).get("cobblestone") - 60 + blocks(server, area, state -> state.is(Blocks.STONE)) == 125, "nothing is lost: " + all(server, DEPOT));
        server.runCommand("setblock -3 " + (G + 1) + " 0 air destroy");
        until(server, 400, "the chest is gone, and it says so", s -> trouble(s).equals("mechanism.trouble.no_depot"));
        server.runCommand("setblock -3 " + (G + 1) + " 0 barrel");
        finish(server, 2400);
        var things = all(server, DEPOT);
        check(things.get("cobblestone") == 60 + 125, "with a new chest it finishes: " + things);
        check(!server.computeOnServer(s -> puppet(s).stuck()), "and nothing is in its way");
        clear(server);

        // Far away, where nobody is.
        BlockPos far = new BlockPos(3000, G, 3000);
        put(server, Craft.DIG, Jade.DIAMOND, order(Frame.of(far, far.offset(4, 0, 4))));
        until(server, 200, "it waits for the place to be loaded", s -> trouble(s).equals("mechanism.trouble.unloaded") && puppet(s).stuck());
        context.waitTicks(100);
        check(!server.computeOnServer(s -> s.overworld().isLoaded(far)), "and does not load it");
        server.runOnServer(s -> puppet(s).order(Order.NONE.with(Level.NETHER, Optional.of(area), Optional.empty(), Optional.empty())));
        until(server, 40, "it says that the work is in another world", s -> trouble(s).equals("mechanism.trouble.elsewhere"));
        clear(server);
    }

    // --- water, lava, and only the ores

    private void wet() {
        run("fill 6 " + (G + 1) + " 4 18 " + (G + 9) + " 16 stone",
            "setblock 11 " + (G + 6) + " 9 water", "fill 13 " + (G + 5) + " 11 14 " + (G + 5) + " 11 lava",
            // Next to the area, not in it.
            "setblock 9 " + (G + 4) + " 10 water", "setblock 12 " + (G + 8) + " 8 lava");
        Frame area = frame(10, G + 3, 8, 14, G + 7, 12);
        var before = around(server, area, 2);
        long stones = blocks(server, area, state -> state.is(Blocks.STONE));
        put(server, Craft.DIG, Jade.DIAMOND, order(area));
        finish(server, 6000);
        check(blocks(server, area, state -> !state.isAir()) == 0, "the room is empty and dry");
        var other = new HashMap<BlockPos, String>();
        int[] plugs = {0};
        around(server, area, 2).forEach((pos, now) -> {
            BlockState then = before.get(pos);
            if (now == then || (now.is(Blocks.GRASS_BLOCK) || now.is(Blocks.DIRT)) && (then.is(Blocks.GRASS_BLOCK) || then.is(Blocks.DIRT))) return;
            if (!then.getFluidState().isEmpty() && now.is(Blocks.COBBLESTONE)) plugs[0]++;
            else other.put(pos, then + " -> " + now);
        });
        check(other.isEmpty() && plugs[0] == 2, "outside only the two springs are plugged: " + plugs[0] + " " + other);
        check(things(server).equals(Map.of("cobblestone", (int) stones - 2)), "every stone counts: " + things(server) + " of " + stones);
        clear(server);

        run("fill 6 " + (G + 1) + " 4 18 " + (G + 9) + " 16 stone", "setblock 8 " + (G + 3) + " 6 coal_ore", "setblock 12 " + (G + 5) + " 10 iron_ore", "setblock 16 " + (G + 8) + " 14 deepslate_diamond_ore", "setblock 12 " + (G + 5) + " 11 iron_ore", "setblock 10 " + (G + 2) + " 12 obsidian", "setblock 12 " + (G + 6) + " 10 water");
        Frame rock = frame(6, G + 1, 4, 18, G + 9, 16);
        put(server, Craft.DIG, Jade.DIAMOND, order(rock).withOres(true));
        finish(server, 3000);
        check(blocks(server, rock, state -> state.is(Blocks.COAL_ORE) || state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)) == 0, "every ore is taken");
        long gone = 13 * 13 * 9 - 4 - 2 - blocks(server, rock, state -> state.is(Blocks.STONE));
        check(gone < 24, "and little else: " + gone + " stones");
        var things = things(server);
        check(things.getOrDefault("raw_iron", 0) == 2 && things.getOrDefault("coal", 0) == 1 && things.getOrDefault("diamond", 0) == 1, "it has them: " + things);
        check(things.getOrDefault("cobblestone", 0) + blocks(server, rock, state -> state.is(Blocks.COBBLESTONE)) == gone, "and every stone counts");
        clear(server);

        // What a jade of redstone is too weak for.
        run("setblock 0 " + (G + 1) + " 6 obsidian", "setblock 1 " + (G + 1) + " 6 stone");
        put(server, Craft.DIG, Jade.REDSTONE, order(frame(0, G + 1, 6, 1, G + 1, 6)));
        finish(server, 400);
        check(server.computeOnServer(s -> trouble(s).equals("mechanism.trouble.too_hard") && puppet(s).stuck() && s.overworld().getBlockState(new BlockPos(0, G + 1, 6)).is(Blocks.OBSIDIAN)), "it says that obsidian is too hard");
        clear(server);
        put(server, Craft.DIG, Jade.DIAMOND, order(frame(0, G + 1, 6, 1, G + 1, 6)));
        finish(server, 800);
        check(things(server).equals(Map.of("obsidian", 1)), "with a diamond it is not: " + things(server));
    }

    // --- mechanisms

    /** Digs where a lift goes up and down all the time. */
    private void safe() {
        lift(server, Speed.MEDIUM, 6);
        run("fill -4 " + (G + 1) + " 2 -4 " + (G + 3) + " 10 stone", "fill 4 " + (G + 1) + " 2 4 " + (G + 3) + " 10 stone");
        Frame area = frame(-4, G + 1, 2, 4, G + 9, 10);
        var before = around(server, area, 3);
        put(server, Craft.DIG, Jade.EMERALD, order(area));
        for (int i = 0; i < 14; i++) {
            ask(server);
            context.waitTicks(110);
        }
        rest();
        finish(server, 3000);
        if (blocks(server, area, state -> state.is(Blocks.SOUL_LANTERN)) == 0) {
            go(server);
            rest();
        }
        check(blocks(server, frame(-4, G, 2, 4, G + 12, 10), state -> state.is(Blocks.SOUL_LANTERN)) == 4 && blocks(server, frame(-4, G, 2, 4, G + 12, 10), state -> state.is(Blocks.BAMBOO_FENCE)) == 4 && blocks(server, frame(-4, G, 2, 4, G + 12, 10), state -> state.is(Blocks.EMERALD_BLOCK)) == 1, "the lift is whole");
        check(server.computeOnServer(s -> BlockPos.betweenClosedStream(new BlockPos(-2, G + 1, 4), new BlockPos(2, G + 9, 8)).anyMatch(pos -> s.overworld().getBlockEntity(pos) instanceof Container box && box.countItem(Items.DIAMOND) == 7 && box.countItem(Items.BAMBOO) == 64)), "with everything in its chest");
        check(blocks(server, frame(-4, G + 1, 2, -4, G + 3, 10), state -> !state.isAir()) == 0 && blocks(server, frame(4, G + 1, 2, 4, G + 3, 10), state -> !state.isAir()) == 0, "what does not belong to it is gone");
        check(things(server).getOrDefault("cobblestone", 0) == 54 && !things(server).containsKey("soul_lantern"), "nothing is lost: " + things(server));
        clear(server);
    }

    // --- together with the other mods

    private void mods() {
        if (!FabricLoader.getInstance().isModLoaded("cultivation")) {
            System.out.println("[mechanism-test] skipped: this part needs MECHANISM_WITH_MODS=1");
            return;
        }
        check(Jade.IMMORTAL.known() && Jade.IMMORTAL.grade == 4 && !new ItemStack(Jade.LOW.item()).isEmpty(), "spirit stones are jade");
        var known = server.computeOnServer(s -> BuiltInRegistries.BLOCK.entrySet().stream().filter(e -> e.getKey().identifier().getNamespace().equals("cultivation") && e.getValue() instanceof CropBlock).map(e -> e.getKey().identifier().toString()).sorted().toList());
        check(known.size() >= 3, "herbs: " + known);
        run("fill -4 " + G + " 4 4 " + G + " 8 farmland[moisture=7]");
        for (int i = 0; i < known.size(); i++) for (int z = 5; z < 8; z++) {
            String at = (i - 4) + " " + (G + 1) + " " + z;
            int n = i, line = z;
            server.runOnServer(s -> {
                var crop = (CropBlock) BuiltInRegistries.BLOCK.getValue(Identifier.parse(known.get(n)));
                s.overworld().setBlock(new BlockPos(n - 4, G + 1, line), crop.getStateForAge(crop.getMaxAge()), 3);
            });
        }
        put(server, Craft.GATHER, Jade.MID, order(frame(-4, G + 1, 4, 4, G + 1, 8)));
        until(server, 2000, "the herbs are harvested", s -> doing(s).equals("mechanism.doing.wait_ripe"));
        check(blocks(server, frame(-4, G + 1, 4, 4, G + 1, 8), state -> state.getBlock() instanceof CropBlock crop && crop.getAge(state) == 0) == known.size() * 3, "and planted again; " + things(server));
        context.takeScreenshot("puppet-herbs");
        // Nine parts, ten jades, and how to make a bench.
        context.runOnClient(mc -> RecipeIndex.refreshPluginsForTest());
        long cards = context.computeOnClient(mc -> RecipeIndex.producing(MechanismsMod.PUPPET_ITEM).stream().filter(view -> view.categoryKey().equals("mechanism:puppet")).count());
        check(cards == 19, "cards in Lookup: " + cards);
        check(context.computeOnClient(mc -> RecipeIndex.producing(MechanismsMod.SCROLL_ITEM).size()) == 1, "and one for building scrolls");
        check(context.computeOnClient(mc -> !RecipeIndex.producing(MechanismsMod.BENCH.asItem()).isEmpty() && !RecipeIndex.producing(MechanismsMod.WARRANT).isEmpty()), "and the bench and the warrant");
    }
}
