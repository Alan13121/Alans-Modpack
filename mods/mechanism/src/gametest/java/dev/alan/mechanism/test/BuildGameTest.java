package dev.alan.mechanism.test;

import dev.alan.mechanism.Body;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Jade;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.Puppets;
import dev.alan.mechanism.Site;
import dev.alan.mechanism.client.Drawing;
import dev.alan.mechanism.client.PuppetScreen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;

/** From a building to a scroll, and from the scroll to the same building somewhere else. */
public final class BuildGameTest extends BuildTest {
    private static final BlockPos FROM = new BlockPos(4, G + 1, 4);
    private static final Frame SAMPLE = Frame.of(FROM, FROM.offset(6, 3, 6));

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("build_turn")) world(this::turn);
        if (wanted("build_lack")) world(this::lack);
        if (wanted("build_safe")) world(this::safe);
        if (wanted("build_reload")) reload();
        if (wanted("build_look")) world(this::look);
        if (wanted("build_scroll")) world(this::scrolls);
        if (wanted("build_bench")) world(this::bench);
    }

    // --- one of everything that is easy to get wrong

    private static final Map<String, Integer> NEEDS = new TreeMap<>(Map.ofEntries(Map.entry("stone_bricks", 49), Map.entry("oak_stairs", 3), Map.entry("oak_fence", 3), Map.entry("cobblestone_wall", 1), Map.entry("oak_door", 1), Map.entry("red_bed", 1), Map.entry("chest", 2),
        Map.entry("redstone", 2), Map.entry("repeater", 1), Map.entry("comparator", 1), Map.entry("lever", 1), Map.entry("oak_sign", 2), Map.entry("red_banner", 1), Map.entry("stone_brick_slab", 3), Map.entry("candle", 3), Map.entry("cauldron", 1),
        Map.entry("water_bucket", 3), Map.entry("ladder", 1), Map.entry("torch", 2), Map.entry("glass_pane", 2), Map.entry("rail", 2), Map.entry("sand", 1), Map.entry("flower_pot", 1), Map.entry("poppy", 1)));

    private void put(int x, int y, int z, String what) { run("setblock " + (FROM.getX() + x) + " " + (FROM.getY() + y) + " " + (FROM.getZ() + z) + " " + what); }

    private void sample() {
        run("fill " + at(FROM) + " " + at(FROM.offset(6, 0, 6)) + " stone_bricks");
        put(2, 0, 1, "water");
        put(4, 0, 1, "oak_stairs[facing=north,half=top,waterlogged=true]");
        put(0, 1, 0, "oak_stairs[facing=east]");
        put(1, 1, 0, "oak_stairs[facing=south]");
        put(3, 1, 0, "oak_fence");
        put(4, 1, 0, "oak_fence");
        put(3, 1, 1, "oak_fence");
        put(6, 1, 0, "cobblestone_wall");
        put(0, 1, 2, "oak_door[facing=west,half=lower,hinge=right]");
        put(0, 2, 2, "oak_door[facing=west,half=upper,hinge=right]");
        put(2, 1, 2, "red_bed[facing=east,part=foot]");
        put(3, 1, 2, "red_bed[facing=east,part=head]");
        put(5, 1, 2, "chest[facing=south,type=right]{Items:[{Slot:0b,id:\"minecraft:diamond\",count:7}]}");
        put(6, 1, 2, "chest[facing=south,type=left]");
        put(0, 1, 3, "redstone_wire");
        put(1, 1, 3, "redstone_wire");
        put(2, 1, 3, "repeater[facing=west,delay=3]");
        put(3, 1, 3, "comparator[facing=east,mode=subtract]");
        put(5, 1, 3, "lever[face=floor,facing=east]");
        put(0, 1, 4, "oak_sign[rotation=3]{front_text:{messages:[\"one\",\"two\",\"\",\"\"],color:\"red\"},back_text:{messages:[\"behind\",\"\",\"\",\"\"]}}");
        put(1, 1, 4, "red_banner[rotation=5]{patterns:[{pattern:\"minecraft:creeper\",color:\"black\"}]}");
        put(2, 1, 4, "stone_brick_slab[type=double]");
        put(3, 1, 4, "stone_brick_slab[type=top]");
        put(4, 1, 4, "candle[candles=3]");
        put(5, 1, 4, "water_cauldron[level=3]");
        put(0, 1, 5, "stone_bricks");
        put(0, 2, 5, "stone_bricks");
        put(1, 1, 5, "ladder[facing=east]");
        put(1, 2, 5, "wall_torch[facing=east]");
        put(3, 1, 5, "glass_pane");
        put(4, 1, 5, "glass_pane");
        put(5, 1, 5, "rail");
        put(6, 1, 5, "rail");
        put(0, 1, 6, "torch");
        put(0, 2, 6, "oak_wall_sign[facing=south]{front_text:{messages:[{text:\"press\",click_event:{action:\"run_command\",command:\"/say hello\"}},\"\",\"\",\"\"]}}");
        put(3, 1, 6, "sand");
        put(4, 1, 6, "potted_poppy");
        context.waitTicks(10);
    }

    private static final Vec3i SIZE = new Vec3i(7, 4, 7);

    /** What is different from the first one, turned. */
    private String different(Site site) {
        return server.computeOnServer(s -> {
            var other = new ArrayList<String>();
            for (int x = 0; x < 7; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 7; z++) {
                BlockState wanted = s.overworld().getBlockState(FROM.offset(x, y, z)).rotate(site.rotation()), there = s.overworld().getBlockState(site.place(x, y, z));
                if (wanted != there) other.add(x + " " + y + " " + z + ": " + wanted + " but " + there);
            }
            return String.join("\n", other);
        });
    }

    private void turn() {
        sample();
        check(server.computeOnServer(s -> s.overworld().getBlockState(FROM.offset(0, 1, 0)).toString()).contains("oak_stairs"), "there is something to copy");
        draw(SAMPLE, "sample");
        BlockPos[] at = {new BlockPos(-20, G + 1, -16), new BlockPos(-20, G + 1, 8), new BlockPos(18, G + 1, -16), new BlockPos(18, G + 1, 8)};
        var chests = new ArrayList<BlockPos>();
        for (int turn = 0; turn < 4; turn++) {
            BlockPos chest = at[turn].offset(-3, 0, 3);
            chests.add(chest);
            stock(chest, NEEDS);
            assign(builder(chest.offset(0, 0, 2), chest, Jade.STAR, Body.BRONZE), at[turn], turn);
        }
        run("tp @p 0 " + (G + 30) + " -14 0 60");
        context.waitTicks(60);
        context.takeScreenshot("build-turn-middle");
        until(server, 2400, "all four are built", s -> puppets(s).stream().allMatch(puppet -> puppet.done()));
        context.takeScreenshot("build-turn");
        for (int turn = 0; turn < 4; turn++) {
            var site = new Site(new java.util.UUID(0, 0), at[turn], turn, SIZE);
            String different = different(site);
            check(different.isEmpty(), "turned by " + turn + " quarters it is the same: " + different);
            check(in(server, chests.get(turn)).equals(Map.of("bucket", 3)), "and all of the material is in it: " + in(server, chests.get(turn)));
            check(server.computeOnServer(s -> {
                ServerLevel level = s.overworld();
                var sign = (SignBlockEntity) level.getBlockEntity(site.place(0, 1, 4));
                var wall = (SignBlockEntity) level.getBlockEntity(site.place(0, 2, 6));
                var banner = (BannerBlockEntity) level.getBlockEntity(site.place(1, 1, 4));
                var line = wall.getText(SignTextSlot.FRONT).getMessages(false).getFirst();
                return sign.getText(SignTextSlot.FRONT).getMessages(false).get(1).getString().equals("two") && sign.getText(SignTextSlot.BACK).getMessages(false).getFirst().getString().equals("behind") && sign.getText(SignTextSlot.FRONT).getColor() == net.minecraft.world.item.DyeColor.RED
                    && line.getString().equals("press") && line.getStyle().getClickEvent() == null && banner.getPatterns().layers().size() == 1 && ((Container) level.getBlockEntity(site.place(5, 1, 2))).isEmpty();
            }), "words and patterns are there, commands and diamonds are not");
        }
        check(things(server).keySet().equals(java.util.Set.of("plan_scroll")), "nothing lies about: " + things(server));
    }

    // --- not enough, in the way, and impossible

    private static long house(Map<BlockPos, BlockState> all) { return all.values().stream().filter(state -> !state.isAir()).count(); }

    private void lack() {
        // Forty bricks, ten panes, a spawner, a barrier, and a chest with something in it.
        run("fill " + at(FROM) + " " + at(FROM.offset(9, 3, 0)) + " bricks", "fill " + at(FROM.offset(0, 0, 1)) + " " + at(FROM.offset(9, 0, 1)) + " glass_pane", "setblock " + at(FROM.offset(0, 0, 2)) + " spawner{SpawnData:{entity:{id:\"minecraft:zombie\"}}}", "setblock " + at(FROM.offset(1, 0, 2)) + " barrier");
        draw(Frame.of(FROM, FROM.offset(9, 3, 2)), "wall");
        BlockPos at = new BlockPos(-14, G + 1, 4), chest = new BlockPos(-3, G + 1, 1);
        stock(chest, Map.of("bricks", 25));
        run("setblock " + at(at.offset(3, 0, 0)) + " gold_block", "setblock " + at(at.offset(4, 0, 0)) + " short_grass", "setblock " + at(at.offset(5, 0, 0)) + " snow[layers=1]", "setblock " + at(at.offset(6, 1, 0)) + " bricks");
        int puppet = builder(new BlockPos(-3, G + 1, 3), chest, Jade.EMERALD, Body.WOOD);
        assign(puppet, at, 0);
        until(server, 1200, "it runs out", s -> trouble(s).equals("mechanism.trouble.missing"));
        check(blocks(server, Frame.of(at, at.offset(9, 3, 0)), state -> state.is(Blocks.BRICKS)) == 26, "with all 25 bricks in place, and the one that was there");
        server.runOnServer(s -> puppets(s).getFirst().interact(s.getPlayerList().getPlayers().getFirst(), InteractionHand.MAIN_HAND, puppets(s).getFirst().position()));
        run("item replace entity @p weapon.mainhand with air");
        context.waitTicks(3);
        open(puppet);
        context.waitFor(mc -> mc.gui.screen() instanceof PuppetScreen screen && screen.lacks() != null, 60);
        context.waitTicks(15);
        var lacks = context.computeOnClient(mc -> ((PuppetScreen) mc.gui.screen()).lacks());
        var named = new HashMap<String, Integer>();
        for (var lack : lacks.lacks()) named.put(lack.item().toString(), lack.count());
        check(named.equals(Map.of("minecraft:bricks", 13, "minecraft:glass_pane", 10)) && lacks.kinds() == 2, "it says what is missing, and how much: " + named);
        check(lacks.blocked() == 1 && lacks.never().size() == 2, "one in the way, two impossible: " + lacks);
        context.takeScreenshot("build-lack");
        context.setScreen(() -> null);
        // Only some of it: the panes come first, although bricks are still missing.
        fill(chest, Map.of("glass_pane", 10));
        until(server, 800, "it goes on by itself with what there is", s -> trouble(s).equals("mechanism.trouble.missing") && ((Container) s.overworld().getBlockEntity(chest)).isEmpty());
        check(blocks(server, Frame.of(at.offset(0, 0, 1), at.offset(9, 0, 1)), state -> state.is(Blocks.GLASS_PANE)) == 10, "all panes are there");
        fill(chest, Map.of("bricks", 20));
        until(server, 1000, "only what is in the way is left", s -> trouble(s).equals("mechanism.trouble.blocked"));
        check(blocks(server, Frame.of(at, at.offset(9, 3, 0)), state -> state.is(Blocks.BRICKS)) == 39 && server.computeOnServer(s -> s.overworld().getBlockState(at.offset(3, 0, 0)).is(Blocks.GOLD_BLOCK)), "the gold is still there");
        check(blocks(server, Frame.of(at, at.offset(9, 3, 2)), state -> state.is(Blocks.SPAWNER) || state.is(Blocks.BARRIER)) == 0, "no spawner and no barrier");
        run("setblock " + at(at.offset(3, 0, 0)) + " air");
        until(server, 600, "it closes the gap once there is one", s -> puppet(s).done() || trouble(s).isEmpty() && s.overworld().getBlockState(at.offset(3, 0, 0)).is(Blocks.BRICKS));
        until(server, 400, "and is done", s -> puppet(s).done());
        check(all(server, chest).getOrDefault("bricks", 0) == 6, "the bricks that were too many are back: " + all(server, chest));
    }

    private void open(int puppet) {
        server.runOnServer(s -> {
            var player = s.getPlayerList().getPlayers().getFirst();
            var it = s.overworld().getEntity(puppet);
            player.teleportTo(it.getX(), it.getY(), it.getZ() - 1.5);
        });
        context.waitTicks(5);
        context.runOnClient(mc -> mc.gameMode.interact(mc.player, mc.level.getEntity(puppet), new net.minecraft.world.phys.EntityHitResult(mc.level.getEntity(puppet)), InteractionHand.MAIN_HAND));
    }

    // --- whatever happens, nothing gets lost and nothing comes from nowhere

    private void safe() {
        run("fill " + at(FROM) + " " + at(FROM.offset(7, 5, 7)) + " bricks hollow", "setblock " + at(FROM.offset(3, 1, 3)) + " lava", "setblock " + at(FROM.offset(3, 5, 3)) + " glowstone");
        Frame house = Frame.of(FROM, FROM.offset(7, 5, 7));
        long bricks = blocks(server, house, state -> state.is(Blocks.BRICKS));
        draw(house, "box");
        BlockPos at = new BlockPos(-16, G + 1, 4), chest = new BlockPos(-3, G + 1, 1);
        Frame there = Frame.of(at, at.offset(7, 5, 7));
        stock(chest, Map.of("bricks", (int) bricks + 30, "lava_bucket", 1, "glowstone", 1));
        int puppet = builder(new BlockPos(-3, G + 1, 3), chest, Jade.EMERALD, Body.BRONZE);
        assign(puppet, at, 1);
        until(server, 600, "some of it is built", s -> BlockPos.betweenClosedStream(there.min(), there.max()).filter(pos -> s.overworld().getBlockState(pos).is(Blocks.BRICKS)).count() > 30);
        java.util.function.LongSupplier sum = () -> all(server, chest).getOrDefault("bricks", 0) + blocks(server, there, state -> state.is(Blocks.BRICKS));
        check(sum.getAsLong() == bricks + 30, "in the middle of it nothing is missing");
        // Stopped, and the chest full of something else: it keeps what it has.
        server.runOnServer(s -> {
            var it = puppet(s);
            it.order(it.order().withRest(true));
            var box = (Container) s.overworld().getBlockEntity(chest);
            for (int slot = 0; slot < box.getContainerSize(); slot++) if (box.getItem(slot).isEmpty()) box.setItem(slot, new ItemStack(net.minecraft.world.item.Items.DIRT, 64));
        });
        context.waitTicks(40);
        check(sum.getAsLong() == bricks + 30, "stopped with a full chest");
        server.runOnServer(s -> puppet(s).order(puppet(s).order().withRest(false)));
        context.waitTicks(60);
        // Another place in the middle of it, then folded up.
        assign(puppet, at.offset(0, 0, 12), 0);
        context.waitTicks(60);
        Frame second = Frame.of(at.offset(0, 0, 12), at.offset(7, 5, 19));
        check(sum.getAsLong() + blocks(server, second, state -> state.is(Blocks.BRICKS)) == bricks + 30, "given another place");
        server.runOnServer(s -> puppet(s).kill(s.overworld()));
        context.waitTicks(5);
        // What it carried is in the item, or lies there.
        long folded = folded(server).getOrDefault("bricks", 0);
        check(sum.getAsLong() + folded + blocks(server, second, state -> state.is(Blocks.BRICKS)) == bricks + 30, "folded up with " + folded + " bricks");
        check(all(server, chest).getOrDefault("lava_bucket", 0) + blocks(server, there, state -> state.is(Blocks.LAVA) && state.getFluidState().isSource()) + blocks(server, second, state -> state.is(Blocks.LAVA) && state.getFluidState().isSource()) <= 1, "there is only one lava");
        // What a client says is not believed.
        run("kill @e[type=item]");
        int other = builder(new BlockPos(-3, G + 1, 3), chest, Jade.EMERALD, Body.BRONZE);
        assign(other, at.offset(500, 0, 0), 0);
        check(server.computeOnServer(s -> puppet(s).order().site().isEmpty()), "not so far away");
        hold(new ItemStack(net.minecraft.world.item.Items.STICK));
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Build(other, at, 0)));
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Draw(Frame.of(FROM, FROM.offset(200, 3, 3)), "large")));
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Copy()));
        context.waitTicks(20);
        check(server.computeOnServer(s -> puppet(s).order().site().isEmpty()) && !things(server).containsKey("plan_scroll"), "not without a scroll in the hand");
        hold(new ItemStack(MechanismsMod.WARRANT));
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Draw(Frame.of(FROM, FROM.offset(64, 3, 3)), "large")));
        context.waitTicks(20);
        check(!things(server).containsKey("plan_scroll"), "and not larger than 64");
    }

    private void reload() {
        BlockPos at = new BlockPos(-14, G + 1, 4), chest = new BlockPos(-3, G + 1, 1);
        Frame house = Frame.of(FROM, FROM.offset(7, 7, 7)), there = Frame.of(at, at.offset(7, 7, 7));
        TestWorldSave save;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            save = world.getWorldSave();
            prepare(server);
            run("gamemode creative @p", "gamerule random_tick_speed 0", "fill " + at(FROM) + " " + at(FROM.offset(7, 7, 7)) + " bricks");
            draw(house, "cube");
            stock(chest, Map.of("bricks", 512));
            assign(builder(new BlockPos(-3, G + 1, 3), chest, Jade.DIAMOND, Body.WOOD), at, 2);
            until(server, 1200, "half of it is built", s -> BlockPos.betweenClosedStream(there.min(), there.max()).filter(pos -> s.overworld().getBlockState(pos).is(Blocks.BRICKS)).count() > 200);
        }
        try (TestSingleplayerContext world = save.open()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            check(all(server, chest).getOrDefault("bricks", 0) + blocks(server, there, state -> state.is(Blocks.BRICKS)) == 512, "nothing is lost or there twice");
            until(server, 2400, "it goes on by itself", s -> puppet(s).done());
            check(blocks(server, there, state -> state.is(Blocks.BRICKS)) == 512 && all(server, chest).getOrDefault("bricks", 0) == 0, "and all 512 are in place");
        }
    }

    // --- scrolls themselves

    private void scrolls() {
        run("fill " + at(FROM) + " " + at(FROM.offset(2, 2, 2)) + " bricks");
        draw(Frame.of(FROM, FROM.offset(2, 2, 2)), "  first §cname ");
        check(server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getMainHandItem().get(MechanismsMod.SCROLL)).blocks() == 27, "it knows how many blocks it has: " + scroll().get(MechanismsMod.SCROLL));
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Rename("second")));
        context.waitTicks(5);
        check(scroll().get(MechanismsMod.SCROLL).name().equals("second"), "it has another name");
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Copy()));
        context.waitTicks(5);
        check(things(server).get("plan_scroll") == 2, "there are two of them");
        check(server.computeOnServer(s -> {
            try (var files = java.nio.file.Files.list(s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("mechanism").resolve("plans"))) { return files.count(); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        }) == 1, "but only one blueprint is kept");
    }

    // --- what one sees, with real clicks

    private void look() {
        as(server, "mechanism puppet build star bronze");
        context.waitTicks(80);
        context.takeScreenshot("build-hut-middle");
        until(server, 1500, "the hut is built", s -> puppet(s).done());
        context.waitTicks(10);
        look(server, -5.5, G + 6, 1, 0.5, G + 3, 9);
        context.takeScreenshot("build-hut");
        run("clear @p");
        home(server);
        // Draws it with the warrant.
        run("item replace entity @p weapon.mainhand with mechanism:warrant");
        BlockPos middle = new BlockPos(0, G + 1, 8);
        look(server, -7, G + 7, 1, middle.getX() - 3.5, G + 1, middle.getZ() - 3.5);
        run("tp @e[type=mechanism:puppet] 10 " + (G + 1) + " 0");
        context.runOnClient(mc -> dev.alan.mechanism.client.Warrant.frame(Frame.of(middle.offset(-3, 0, -3), middle.offset(3, 5, 3))));
        context.waitTicks(5);
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
        context.getInput().releaseKey(options -> options.keyShift);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof dev.alan.mechanism.client.DrawScreen), "it asks for a name");
        context.getInput().typeChars("Tower");
        context.waitTicks(3);
        context.takeScreenshot("build-draw");
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
        until(server, 100, "there is a scroll", s -> s.getPlayerList().getPlayers().getFirst().getInventory().hasAnyMatching(stack -> stack.is(MechanismsMod.SCROLL_ITEM)));
        ItemStack scroll = scroll();
        run("clear @p");
        hold(scroll);
        look(server, -5, G + 5, -2, -12, G + 1, 8);
        context.waitFor(mc -> Drawing.drawn() && Drawing.blocked() == 0, 200);
        context.waitTicks(5);
        System.out.println("[mechanism-test] preview: " + context.computeOnClient(mc -> Drawing.figures()));
        context.takeScreenshot("build-preview");
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> Drawing.fixed()), "it is in place");
        Site before = context.computeOnClient(mc -> Drawing.site());
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof dev.alan.mechanism.client.PlanScreen), "it can be adjusted");
        context.clickScreenButton("mechanism.scroll.up");
        context.clickScreenButton("mechanism.scroll.turn");
        context.waitTicks(10);
        Site after = context.computeOnClient(mc -> Drawing.site());
        check(after.at().getY() == before.at().getY() + 1 && after.turn() == (before.turn() + 1) % 4, "moved and turned: " + after);
        context.takeScreenshot("build-adjust");
        context.clickScreenButton("gui.done");
        // Into the hut, to see what is in the way.
        context.runOnClient(mc -> Drawing.fix(new Site(after.plan(), middle.offset(-1, 0, -3), 1, after.size())));
        look(server, -7, G + 6, 1, 0.5, G + 2, 8);
        context.waitFor(mc -> Drawing.blocked() > 0, 100);
        context.waitTicks(3);
        context.takeScreenshot("build-blocked");
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(2);
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(3);
        context.getInput().releaseKey(options -> options.keyShift);
        check(context.computeOnClient(mc -> Drawing.site() == null), "and be put away");
    }

    // --- as large as it can be

    private void bench() {
        var ticks = java.util.Collections.synchronizedList(new ArrayList<Double>());
        long[] began = {0};
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.START_SERVER_TICK.register(s -> began[0] = System.nanoTime());
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(s -> ticks.add((System.nanoTime() - began[0]) / 1e6));
        // A tower of 64 x 64 x 64 with 16 storeys, walls and windows.
        for (int y = 0; y < 64; y += 4) {
            int floor = G + 1 + y;
            run("fill 10 " + floor + " 10 73 " + floor + " 73 stone_bricks");
            for (int x = 10; x < 74; x += 9) run("fill " + x + " " + (floor + 1) + " 10 " + x + " " + (floor + 3) + " 73 oak_planks", "fill " + x + " " + (floor + 1) + " 12 " + x + " " + (floor + 2) + " 71 glass_pane");
            run("fill 12 " + (floor + 1) + " 12 17 " + (floor + 1) + " 71 oak_stairs");
        }
        run("tp @p 5 " + (G + 40) + " 5 -45 20");
        context.waitTicks(200);
        measure(ticks, "nothing", 100);
        run("clear @p");
        hold(new ItemStack(MechanismsMod.WARRANT));
        ticks.clear();
        long begin = System.nanoTime();
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Draw(Frame.of(new BlockPos(10, G + 1, 10), new BlockPos(73, G + 64, 73)), "large")));
        until(server, 400, "drawn", s -> s.getPlayerList().getPlayers().getFirst().getInventory().hasAnyMatching(stack -> stack.is(MechanismsMod.SCROLL_ITEM)));
        System.out.println("[mechanism-bench] drawn within " + (System.nanoTime() - begin) / 1000000 + " ms");
        measure(ticks, "drawing 64 x 64 x 64", 0);
        ItemStack scroll = scroll();
        run("clear @p");
        run("tp @p -40 " + (G + 30) + " 5 45 20");
        context.waitTicks(60);
        ticks.clear();
        begin = System.nanoTime();
        hold(scroll);
        BlockPos at = new BlockPos(-90, G + 1, 20);
        context.runOnClient(mc -> Drawing.fix(new Site(scroll.get(MechanismsMod.SCROLL).plan(), at, 1, scroll.get(MechanismsMod.SCROLL).size())));
        long[] last = {System.nanoTime()};
        double[] longest = {0};
        context.waitFor(mc -> {
            longest[0] = Math.max(longest[0], (System.nanoTime() - last[0]) / 1e6);
            last[0] = System.nanoTime();
            return Drawing.drawn() && Drawing.blocked() >= 0;
        }, 1200);
        System.out.println("[mechanism-bench] preview after " + (System.nanoTime() - begin) / 1000000 + " ms: " + context.computeOnClient(mc -> Drawing.figures()) + ", longest client tick " + longest[0] + " ms, now " + context.computeOnClient(mc -> mc.getFps()) + " fps");
        measure(ticks, "server while the preview is made", 0);
        context.waitTicks(20);
        context.takeScreenshot("build-large");
        System.out.println("[mechanism-bench] with the preview " + context.computeOnClient(mc -> mc.getFps()) + " fps");
        BlockPos chest = new BlockPos(-20, G + 1, 20);
        stock(chest, Map.of("stone_bricks", 640, "oak_planks", 320, "glass_pane", 320, "oak_stairs", 128));
        int puppet = builder(chest.offset(0, 0, 2), chest, Jade.STAR, Body.BRONZE);
        ticks.clear();
        assign(puppet, at, 1);
        until(server, 600, "it has begun", s -> doing(s).equals("mechanism.doing.build") && !puppet(s).pack().isEmpty());
        measure(ticks, "beginning to build", 0);
        ticks.clear();
        measure(ticks, "building", 200);
        // Many at the same house.
        for (int i = 1; i < 20; i++) assign(builder(chest.offset(i % 5, 0, 3 + i / 5), chest, Jade.STAR, Body.BRONZE), at, 1);
        ticks.clear();
        measure(ticks, "20 builders", 200);
        context.takeScreenshot("build-large-crew");
    }

    private void measure(List<Double> ticks, String what, int wait) {
        if (wait > 0) {
            ticks.clear();
            context.waitTicks(wait);
        }
        double[] sorted = new ArrayList<>(ticks).stream().mapToDouble(t -> t).sorted().toArray();
        System.out.println(String.format(java.util.Locale.ROOT, "[mechanism-bench] %s: mean %.2f ms, 95%% %.2f, longest %.2f, of %d ticks", what, java.util.Arrays.stream(sorted).average().orElse(0), sorted[sorted.length * 95 / 100], sorted[sorted.length - 1], sorted.length));
    }
}
