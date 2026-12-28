package dev.alan.cultivation.test;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import dev.alan.cultivation.treasure.Treasure;
import dev.alan.cultivation.treasure.TreasureItem;
import dev.alan.cultivation.spell.Meditation;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.garden.Tea;
import dev.alan.cultivation.garden.SeedSources;
import dev.alan.cultivation.garden.PlantArts;
import dev.alan.cultivation.garden.GardenRecord;
import dev.alan.cultivation.client.TeaSenses;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.alchemy.Herb;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.garden.Garden;
import dev.alan.cultivation.garden.GardenContent;
import dev.alan.cultivation.garden.Plant;
import dev.alan.cultivation.garden.PlantStage;
import dev.alan.cultivation.garden.SpiritRootBlockEntity;
import dev.alan.cultivation.garden.SpiritTree;
import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.ArrayState;
import dev.alan.cultivation.garden.PlantItem;
import dev.alan.cultivation.garden.SpiritLogBlock;
import dev.alan.cultivation.garden.SpiritRootBlock;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.secret.SecretRealms;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Spirit plants. CULTIVATION_PART=garden runs all of it; garden_look, _bamboo, _lotus, _maple, _ginseng, _grow, _move, _far, _load, _arts, _feed, _tea, _jianmu, _tall, _gourd, _vine, _jianmu_load, _maple_load, _cross, _crowded, _travel, _spray, _catch, _listen, _soul, _quiet and _loud one group each, so that they can run at the same time. Every group has a world of its own. */
final class GardenTests {
    private final ClientGameTestContext context;
    private final List<String> failures;
    private TestServerContext server;
    /** The height of the ground in the flat test world: the first free block. */
    private int ground;

    GardenTests(ClientGameTestContext context, List<String> failures) {
        this.context = context;
        this.failures = failures;
    }

    private void check(boolean ok, String what) {
        if (!ok) failures.add(what);
        System.out.println((ok ? "[cultivation] ok: " : "[cultivation] FAILED: ") + what);
    }

    void run(String part) {
        boolean all = part == null || part.equals("garden");
        if (all || part.equals("garden_look")) world(this::look);
        if (all || part.equals("garden_bamboo")) world(() -> kind(Plant.SWORD_BAMBOO));
        if (all || part.equals("garden_lotus")) world(() -> kind(Plant.MOON_LOTUS));
        if (all || part.equals("garden_maple")) world(() -> kind(Plant.EMBER_MAPLE));
        if (all || part.equals("garden_ginseng")) world(() -> kind(Plant.GINSENG_TREE));
        if (all || part.equals("garden_grow")) world(this::grow);
        if (all || part.equals("garden_move")) moving();
        if (all || part.equals("garden_far")) world(this::far);
        if (all || part.equals("garden_arts")) world(this::arts);
        if (all || part.equals("garden_feed")) world(this::feed);
        if (all || part.equals("garden_tea")) world(this::tea);
        if (all || part.equals("garden_jianmu")) world(this::jianmu);
        if (all || part.equals("garden_tall")) world(this::tall);
        if (all || part.equals("garden_gourd")) world(this::gourd);
        if (all || part.equals("garden_vine")) world(this::vine);
        if (all || part.equals("garden_load")) world(() -> load(Plant.TEA_TREE));
        if (all || part.equals("garden_maple_load")) world(() -> load(Plant.EMBER_MAPLE));
        if (all || part.equals("garden_jianmu_load")) world(this::jianmuLoad);
        if (all || part.equals("garden_cross")) world(this::cross);
        if (all || part.equals("garden_crowded")) world(this::crowded);
        if (all || part.equals("garden_travel")) world(this::travel);
        if (all || part.equals("garden_spray")) world(this::spray);
        if (all || part.equals("garden_catch")) catching();
        if (all || part.equals("garden_listen")) world(this::listen);
        if (all || part.equals("garden_soul")) world(this::soul);
        if (all || part.equals("garden_quiet")) world(() -> showy(Plant.FALLING_PEAR, Plant.DUSK_OSMANTHUS, Plant.FIREFLY_LOCUST));
        if (all || part.equals("garden_loud")) world(() -> showy(Plant.JADE_FLUTE_BAMBOO, Plant.FIRECRACKER_BAMBOO, Plant.RAINBOW_BAMBOO));
    }

    private void world(Runnable test) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            prepare();
            int distance = context.computeOnClient(mc -> mc.options.renderDistance().get());
            test.run();
            // The next world would wait forever for the corners of a wide view: the server never sends those.
            context.runOnClient(mc -> mc.options.renderDistance().set(distance));
        }
    }

    private void prepare() {
        for (String command : new String[] {"gamerule spawn_mobs false", "gamerule advance_time false", "gamerule immediate_respawn true", "time set noon", "weather clear", "gamemode creative @p"}) server.runCommand(command);
        ground = server.computeOnServer(s -> s.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0));
        context.waitTicks(5);
    }

    private static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }

    private static SpiritRootBlockEntity root(MinecraftServer s, BlockPos pos) { return (SpiritRootBlockEntity) s.overworld().getBlockEntity(pos); }

    private BlockPos plant(Plant kind, int x, int z, PlantStage stage, long seed) {
        var pos = new BlockPos(x, ground, z);
        if (kind.floats()) server.runOnServer(s -> s.overworld().setBlockAndUpdate(pos.below(), Blocks.WATER.defaultBlockState()));
        server.runOnServer(s -> Garden.plant(s.overworld(), pos, kind, SpiritTree.of(stage, seed), player(s).getUUID()));
        return pos;
    }

    private BlockPos plant(int x, int z, PlantStage stage, long seed) {
        var pos = new BlockPos(x, ground, z);
        server.runOnServer(s -> Garden.plant(s.overworld(), pos, Plant.TEA_TREE, SpiritTree.of(stage, seed), player(s).getUUID()));
        return pos;
    }

    /** Waits until a plant has built everything it can. @return the ticks it took */
    private int settle(BlockPos pos, PlantStage stage) {
        int waited = 0;
        while (waited < 300 && !server.computeOnServer(s -> root(s, pos) != null && root(s, pos).shown() == stage && root(s, pos).settled())) {
            context.waitTicks(2);
            waited += 2;
        }
        return waited;
    }

    private void stand(double x, double y, double z, double toX, double toY, double toZ) {
        double dx = toX - x, dy = toY - y - 1.62, dz = toZ - z;
        server.runCommand("tp @p " + x + " " + y + " " + z + " " + Math.toDegrees(Math.atan2(-dx, dz)) + " " + -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }

    private void picture(String name) {
        context.waitTicks(15);
        context.takeScreenshot("garden-" + name);
    }

    // --- what it looks like

    private void look() {
        server.runCommand("gamemode spectator @p");
        context.runOnClient(mc -> {
            mc.gui.hud.toggle();
            // Tests see so little of the land that a tree in the distance stands in the fog.
            mc.options.renderDistance().set(12);
        });
        int[] far = {3, 4, 10, 20, 34};
        double[] middle = {0.5, 1, 3, 7, 12};
        for (long seed : new long[] {11, 42}) for (PlantStage stage : PlantStage.values()) {
            int i = stage.ordinal();
            if (seed != 11 && i < 2) continue;
            var pos = plant(0, 0, stage, seed);
            stand(far[i] * 0.8, ground + middle[i] * 0.7, far[i] * 0.6, 0.5, ground + middle[i], 0.5);
            int took = settle(pos, stage);
            check(took < 300, stage + " stands after " + took + " ticks with " + server.computeOnServer(s -> root(s, pos).size()) + " blocks");
            picture("tea-" + (i + 1) + "-" + stage.getSerializedName() + "-" + seed);
            if (i >= 3 || seed == 11) {
                server.runCommand("time set midnight");
                picture("tea-" + (i + 1) + "-" + stage.getSerializedName() + "-" + seed + "-night");
                server.runCommand("time set noon");
            }
            if (i == 4) {
                stand(60, ground + 14, 50, 0.5, ground + 11, 0.5);
                picture("tea-far-" + seed);
                stand(6, ground, 7, 0.5, ground + 12, 0.5);
                picture("tea-below-" + seed);
                stand(14, ground + 32, 14, 0.5, ground + 12, 0.5);
                picture("tea-above-" + seed);
                // On the widest branch, from the trunk outwards.
                var spot = server.computeOnServer(s -> branch(s, pos));
                check(spot != null, "there is a branch to stand on");
                if (spot != null) {
                    double out = Math.hypot(spot.x - 0.5, spot.z - 0.5);
                    server.runCommand("gamemode survival @p");
                    stand(spot.x, spot.y, spot.z, spot.x + (spot.x - 0.5) / out * 8, spot.y + 0.4, spot.z + (spot.z - 0.5) / out * 8);
                    picture("tea-on-branch-" + seed);
                    check(server.computeOnServer(s -> player(s).onGround() && Math.abs(player(s).getY() - spot.y) < 0.1), "and it carries");
                    stand(spot.x, spot.y, spot.z, 0.5, spot.y + 3, 0.5);
                    picture("tea-on-branch-back-" + seed);
                    context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
                    for (int turn = 0; turn < 360; turn += 90) {
                        server.runCommand("tp @p " + spot.x + " " + spot.y + " " + spot.z + " " + (turn + 45) + " 15");
                        picture("tea-standing-" + turn + "-" + seed);
                    }
                    context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                    server.runCommand("gamemode spectator @p");
                }
            }
            server.runCommand("setblock 0 " + ground + " 0 air");
            context.waitTicks(40);
            server.runCommand("kill @e[type=item]");
        }
        int x = -44;
        int[] gap = {6, 10, 18, 26, 0};
        for (PlantStage stage : PlantStage.values()) {
            settle(plant(x, 0, stage, 11), stage);
            x += gap[stage.ordinal()];
        }
        stand(-16, ground + 9, 44, -16, ground + 9, 0);
        picture("tea-row");
        context.runOnClient(mc -> mc.gui.hud.toggle());
    }

    /** One of the other four, by day and by night. */
    private void kind(Plant kind) {
        server.runCommand("gamemode spectator @p");
        context.runOnClient(mc -> {
            mc.gui.hud.toggle();
            mc.options.renderDistance().set(12);
        });
        for (int depth = 1; depth <= 3; depth++) server.runCommand("fill -24 " + (ground - depth) + " -24 24 " + (ground - depth) + " 24 grass_block");
        int[] far = {3, 4, 10, 20, 32};
        String name = kind.getSerializedName();
        if (kind.floats()) server.runCommand("fill -24 " + (ground - 1) + " -24 24 " + (ground - 1) + " 24 water");
        for (PlantStage stage : PlantStage.values()) {
            int i = stage.ordinal();
            double[] middle = {0.5, 1, 3, 7, 11};
            var pos = plant(kind, 0, 0, stage, 11);
            stand(far[i] * 0.8, ground + middle[i] * (i < 2 ? 1.6 : 0.8), far[i] * 0.6, 0.5, ground + middle[i], 0.5);
            int took = settle(pos, stage);
            check(took < 300, name + " " + stage + " stands after " + took + " ticks with " + server.computeOnServer(s -> root(s, pos).size()) + " blocks");
            picture(name + "-" + (i + 1));
            if (i >= 3) {
                server.runCommand("time set midnight");
                context.waitTicks(80);
                picture(name + "-" + (i + 1) + "-night");
                if (kind.floats()) check(server.computeOnServer(s -> root(s, pos).open() && root(s, pos).settled()), name + " opens at night");
                if (i == 4) {
                    stand(9, ground + 19, 7, 0.5, ground + 12, 0.5);
                    picture(name + "-above-night");
                }
                server.runCommand("time set noon");
                context.waitTicks(80);
                if (kind.floats()) check(server.computeOnServer(s -> !root(s, pos).open() && root(s, pos).settled()), name + " closes by day");
            }
            if (i == 4) {
                stand(5, ground, 6, 0.5, ground + 8, 0.5);
                picture(name + "-below");
                stand(48, ground + 12, 40, 0.5, ground + 10, 0.5);
                picture(name + "-far");
                if (kind == Plant.GINSENG_TREE) {
                    server.runOnServer(s -> root(s, pos).ripen(8L * kind.period));
                    context.waitTicks(200);
                    var fruit = server.computeOnServer(s -> {
                        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-14, 0, -14), pos.offset(14, 24, 14))) if (s.overworld().getBlockState(at).is(GardenContent.FRUIT_BLOCK)) return at.immutable();
                        return null;
                    });
                    check(fruit != null, "fruit hangs in the tree");
                    if (fruit != null) {
                        stand(fruit.getX() + 2, fruit.getY() - 1.6, fruit.getZ() + 1.6, fruit.getX() + 0.5, fruit.getY() + 0.5, fruit.getZ() + 0.5);
                        picture("fruit");
                    }
                }
            }
            server.runCommand("setblock 0 " + ground + " 0 air");
            context.waitTicks(40);
            check(server.computeOnServer(s -> count(s.overworld(), pos, b -> SpiritLogBlock.grown(b))) == 0, name + " leaves nothing behind");
            server.runCommand("kill @e[type=item]");
        }
        context.runOnClient(mc -> mc.gui.hud.toggle());
    }

    // --- the jianmu

    /** The largest of them take longer. */
    private int settleLong(BlockPos pos, PlantStage stage) {
        int waited = 0;
        while (waited < 900 && !server.computeOnServer(s -> root(s, pos) != null && root(s, pos).shown() == stage && root(s, pos).settled())) {
            context.waitTicks(4);
            waited += 4;
        }
        return waited;
    }

    private static int tallCount(ServerLevel level, BlockPos root) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(root.offset(-31, 0, -31), root.offset(31, 86, 31))) if (SpiritLogBlock.grown(level.getBlockState(pos))) count++;
        return count;
    }

    private void scenery(int distance) {
        server.runCommand("gamemode spectator @p");
        context.runOnClient(mc -> {
            mc.gui.hud.toggle();
            mc.options.renderDistance().set(distance);
        });
        context.waitTicks(40);
    }

    private void jianmu() {
        scenery(16);
        int[] far = {3, 4, 14, 46, 100};
        double[] middle = {0.5, 1, 5, 19, 40};
        for (PlantStage stage : PlantStage.values()) {
            int i = stage.ordinal();
            var pos = plant(Plant.JIANMU, 0, 0, stage, 11);
            stand(far[i] * 0.8, ground + middle[i] * (i < 2 ? 1.6 : 0.8), far[i] * 0.6, 0.5, ground + middle[i], 0.5);
            int took = settleLong(pos, stage);
            check(took < 900, "jianmu " + stage + " stands after " + took + " ticks with " + server.computeOnServer(s -> root(s, pos).size()) + " blocks");
            context.waitTicks(20);
            picture("jianmu-" + (i + 1));
            if (i >= 3) {
                server.runCommand("time set midnight");
                picture("jianmu-" + (i + 1) + "-night");
                server.runCommand("time set noon");
            }
            if (i == 4) {
                stand(9, ground, 11, 0.5, ground + 45, 0.5);
                picture("jianmu-below");
                stand(16, ground + 5, 14, 0, ground + 5, 0);
                picture("jianmu-foot");
                stand(26, ground + 92, 22, 0.5, ground + 70, 0.5);
                picture("jianmu-above");
                server.runCommand("gamemode survival @p");
                int top = ground + 71;
                for (int turn = 0; turn < 360; turn += 90) {
                    server.runCommand("tp @p 0.5 " + top + " 0.5 " + (turn + 20) + " 12");
                    picture("jianmu-top-" + turn);
                }
                check(server.computeOnServer(s -> player(s).onGround() && Math.abs(player(s).getY() - top) < 0.1 && s.overworld().canSeeSky(player(s).blockPosition())), "one stands on its top under the open sky");
                context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
                server.runCommand("tp @p 0.5 " + top + " 0.5 60 20");
                picture("jianmu-top-behind");
                context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                server.runCommand("gamemode spectator @p");
            }
            server.runCommand("setblock 0 " + ground + " 0 air");
            context.waitTicks(i == 4 ? 140 : 50);
            check(server.computeOnServer(s -> tallCount(s.overworld(), pos)) == 0, "jianmu " + stage + " leaves nothing behind");
            server.runCommand("kill @e[type=item]");
        }
        // Another one, and all sizes side by side.
        var other = plant(Plant.JIANMU, 0, 0, PlantStage.ANCIENT, 42);
        stand(80, ground + 32, 60, 0.5, ground + 40, 0.5);
        settleLong(other, PlantStage.ANCIENT);
        picture("jianmu-5-other");
        int x = -58;
        for (PlantStage stage : new PlantStage[] {PlantStage.SEED, PlantStage.SEEDLING, PlantStage.SAPLING}) settleLong(plant(Plant.JIANMU, x += 9, 0, stage, 11), stage);
        settleLong(plant(Plant.JIANMU, 48, 0, PlantStage.GREAT, 11), PlantStage.GREAT);
        settle(plant(Plant.EMBER_MAPLE, 74, 0, PlantStage.ANCIENT, 11), PlantStage.ANCIENT);
        stand(4, ground + 26, 74, 4, ground + 30, 0);
        context.waitTicks(60);
        picture("jianmu-row");
        context.runOnClient(mc -> mc.gui.hud.toggle());
    }

    /** What only something so large runs into: buildings beside its trunk, the top of the world, gaps high up, and moving house. */
    private void tall() {
        scenery(8);
        var pos = new BlockPos(0, ground, 0);
        stand(20, ground + 20, 20, 0.5, ground + 20, 0.5);
        plant(Plant.JIANMU, 0, 0, PlantStage.GREAT, 11);
        settleLong(pos, PlantStage.GREAT);
        // A stair of planks right around the trunk, where the thicker one will be.
        int built = server.computeOnServer(s -> {
            int count = 0;
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 14, -4), pos.offset(4, 24, 4))) {
                if (Math.hypot(at.getX(), at.getZ()) < 2.4 || at.getY() % 2 == 0 || !s.overworld().getBlockState(at).isAir()) continue;
                s.overworld().setBlockAndUpdate(at, Blocks.OAK_PLANKS.defaultBlockState());
                count++;
            }
            return count;
        });
        server.runOnServer(s -> root(s, pos).reach(PlantStage.ANCIENT));
        check(settleLong(pos, PlantStage.ANCIENT) < 900, "it grows on past what is built around its trunk");
        check(server.computeOnServer(s -> { int count = 0; for (BlockPos at : BlockPos.betweenClosed(pos.offset(-4, 14, -4), pos.offset(4, 24, 4))) if (s.overworld().getBlockState(at).is(Blocks.OAK_PLANKS)) count++; return count; }) == built, "all of which is still there (" + built + ")");
        int whole = server.computeOnServer(s -> tallCount(s.overworld(), pos));
        check(whole == server.computeOnServer(s -> root(s, pos).size()), "the root knows every block of it (" + whole + ")");
        // High up, and far out.
        int gaps = server.computeOnServer(s -> {
            int count = 0;
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-30, 60, -30), pos.offset(30, 84, 30))) if (SpiritLogBlock.grown(s.overworld().getBlockState(at)) && at.hashCode() % 7 == 0) {
                s.overworld().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
                count++;
            }
            root(s, pos).mend();
            return count;
        });
        context.waitTicks(25);
        settleLong(pos, PlantStage.ANCIENT);
        check(gaps > 100 && server.computeOnServer(s -> tallCount(s.overworld(), pos)) == whole, "gaps in its crown close (" + gaps + ")");
        // Touching its highest leaves asks the root.
        server.runOnServer(s -> s.overworld().destroyBlock(pos, true));
        context.waitTicks(140);
        check(server.computeOnServer(s -> tallCount(s.overworld(), pos)) == 0, "all of it goes with the root");
        var stack = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(6), e -> e.getItem().getItem() instanceof PlantItem).getFirst().getItem().copy());
        check(stack.getItem() == GardenContent.PACKED.get(Plant.JIANMU) && stack.get(GardenContent.TREE).stage() == PlantStage.ANCIENT, "into one item that remembers its size");
        server.runCommand("kill @e[type=item]");

        // Where the world ends.
        int high = server.computeOnServer(s -> s.overworld().getMaxY()) - 50;
        var shelf = new BlockPos(0, high, 0);
        block(shelf.below(), "minecraft:dirt");
        stand(12, high + 4, 12, 0.5, high, 0.5);
        context.waitTicks(10);
        server.runOnServer(s -> Garden.plant(s.overworld(), shelf, Plant.JIANMU, SpiritTree.of(PlantStage.ANCIENT, 11), player(s).getUUID()));
        settleLong(shelf, PlantStage.GREAT);
        context.waitTicks(30);
        check(server.computeOnServer(s -> root(s, shelf).shown() == PlantStage.GREAT && root(s, shelf).blocked()), "below the top of the world it stops at the size that fits");
        check(server.computeOnServer(s -> root(s, shelf).status().getContents().toString().contains("garden") && root(s, shelf).status().getSiblings().toString().contains("cultivation.garden.low")), "and says why");
        System.out.println("[cultivation] status: " + server.computeOnServer(s -> root(s, shelf).status().getString()));
    }

    private void jianmuLoad() {
        scenery(12);
        stand(40, ground + 40, 40, 0.5, ground + 40, 0.5);
        context.waitTicks(200);
        System.out.printf("[garden] nothing planted: %.2f ms on average, %.2f at worst, %d fps%n", tick(), worst(), frames());
        var pos = new BlockPos(0, ground, 0);
        plant(Plant.JIANMU, 0, 0, PlantStage.ANCIENT, 11);
        double most = 0, mean = 0;
        int waited = 0;
        while (waited < 900 && !server.computeOnServer(s -> root(s, pos).shown() == PlantStage.ANCIENT && root(s, pos).settled())) {
            context.waitTicks(10);
            waited += 10;
            most = Math.max(most, worst());
            mean = Math.max(mean, tick());
        }
        System.out.printf("[garden] one jianmu: %d blocks in %d ticks, at most %.2f ms on average, %.2f at worst%n", server.computeOnServer(s -> root(s, pos).size()), waited, mean, most);
        context.waitTicks(200);
        System.out.printf("[garden] one jianmu that stands: %.2f ms on average, %.2f at worst, %d fps%n", tick(), worst(), frames());
        check(waited < 900 && most < 50, "a jianmu grows without holding up the game (" + most + " ms at worst)");
    }

    // --- the gourd vine

    /** Four by four posts and a lattice of fences on top. @return how many pieces */
    private int pergola(int x, int z) {
        return server.computeOnServer(s -> {
            int count = 0;
            for (int a = 0; a <= 9; a++) for (int b = 0; b <= 9; b++) for (int y = 0; y <= 4; y++) {
                if (y < 4 ? a % 3 != 0 || b % 3 != 0 : a % 3 != 0 && b % 3 != 0) continue;
                s.overworld().setBlockAndUpdate(new BlockPos(x + a, ground + y, z + b), Blocks.OAK_FENCE.defaultBlockState());
                count++;
            }
            // Fences reach for each other.
            for (int a = 0; a <= 9; a++) for (int b = 0; b <= 9; b++) for (int y = 0; y <= 4; y++) {
                var at = new BlockPos(x + a, ground + y, z + b);
                var state = s.overworld().getBlockState(at);
                if (state.is(Blocks.OAK_FENCE)) s.overworld().setBlockAndUpdate(at, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(state, s.overworld(), at));
            }
            return count;
        });
    }

    private int fences() { return server.computeOnServer(s -> { int count = 0; for (BlockPos at : BlockPos.betweenClosed(-20, ground, -20, 20, ground + 10, 20)) if (s.overworld().getBlockState(at).is(Blocks.OAK_FENCE)) count++; return count; }); }
    private int gourds(BlockPos pos) { return server.computeOnServer(s -> count(s.overworld(), pos, b -> b.getBlock() instanceof dev.alan.cultivation.garden.GourdBlock)); }

    /** What it looks like, on a trellis and without one. */
    private void gourd() {
        scenery(12);
        for (boolean trellis : new boolean[] {true, false}) {
            String name = trellis ? "gourd-trellis-" : "gourd-alone-";
            int pieces = trellis ? pergola(1, 0) : 0;
            for (PlantStage stage : PlantStage.values()) {
                int i = stage.ordinal();
                var pos = plant(Plant.GOURD_VINE, 0, 0, stage, 11);
                double[] far = trellis ? new double[] {4, 4, 11, 11, 11} : new double[] {3, 4, 7, 12, 18}, middle = trellis ? new double[] {0.5, 1, 2.5, 2.5, 2.5} : new double[] {0.5, 1, 2.5, 4, 6};
                double x = trellis && i > 1 ? 4.5 : 0.5, z = trellis && i > 1 ? 4.5 : 0.5;
                stand(x - far[i] * 0.75, ground + middle[i] + (trellis && i > 1 ? 4 : middle[i] * 0.4), z - far[i] * 0.75, x, ground + middle[i], z);
                int took = settle(pos, stage);
                check(took < 300, name + stage + " stands after " + took + " ticks with " + server.computeOnServer(s -> root(s, pos).size()) + " blocks");
                server.runOnServer(s -> root(s, pos).ripen(6L * Plant.GOURD_VINE.period));
                context.waitTicks(i < 2 ? 5 : 170);
                picture(name + (i + 1));
                if (i >= 2) check(gourds(pos) == new int[] {1, 3, 6}[i - 2], "gourds hang from it (" + gourds(pos) + ")");
                if (i == 4) {
                    if (trellis) stand(3, ground, 2.5, 7.5, ground + 2.8, 7.5); else stand(5, ground, -5, 0.5, ground + 6, 0.5);
                    picture(name + "under");
                    server.runCommand("time set midnight");
                    picture(name + "under-night");
                    stand(x - far[i] * 0.75, ground + middle[i] + 4, z - far[i] * 0.75, x, ground + middle[i], z);
                    picture(name + "night");
                    server.runCommand("time set noon");
                    var fruit = server.computeOnServer(s -> {
                        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-12, 0, -12), pos.offset(12, 14, 12))) if (s.overworld().getBlockState(at).getBlock() instanceof dev.alan.cultivation.garden.GourdBlock) return at.immutable();
                        return pos;
                    });
                    stand(fruit.getX() - 1.2, fruit.getY() - 1.6, fruit.getZ() - 1, fruit.getX() + 0.5, fruit.getY() + 0.4, fruit.getZ() + 0.5);
                    picture(name + "fruit");
                }
                server.runCommand("setblock 0 " + ground + " 0 air");
                context.waitTicks(40);
                check(server.computeOnServer(s -> count(s.overworld(), pos, SpiritLogBlock::grown)) == 0 && (!trellis || fences() == pieces), "nothing of it is left, and all of the trellis (" + pieces + ")");
                server.runCommand("kill @e[type=item]");
            }
            if (trellis) server.runCommand("fill 0 " + ground + " -1 11 " + (ground + 6) + " 10 air");
        }
        context.runOnClient(mc -> mc.gui.hud.toggle());
    }

    /** A trellis that is put up, enlarged and taken away while the vine is there. */
    private void vine() {
        scenery(8);
        stand(-8, ground + 6, -8, 4, ground + 2, 4);
        var pos = plant(Plant.GOURD_VINE, 0, 0, PlantStage.ANCIENT, 11);
        settle(pos, PlantStage.ANCIENT);
        int alone = server.computeOnServer(s -> root(s, pos).size());
        server.runOnServer(s -> root(s, pos).ripen(6L * Plant.GOURD_VINE.period));
        context.waitTicks(150);
        check(gourds(pos) == 6, "six gourds without a trellis (" + gourds(pos) + ")");
        // Two posts that carry a chain, away from what it has grown.
        server.runOnServer(s -> {
            for (int y = 0; y < 4; y++) for (int x : new int[] {-2, -9}) s.overworld().setBlockAndUpdate(pos.offset(x, y, 0), Blocks.COBBLESTONE_WALL.defaultBlockState());
            for (int x = -9; x <= -2; x++) s.overworld().setBlockAndUpdate(pos.offset(x, 4, 0), Blocks.IRON_CHAIN.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
        });
        context.waitTicks(240);
        settle(pos, PlantStage.ANCIENT);
        int[] far = server.computeOnServer(s -> new int[] {root(s, pos).size(), (int) BlockPos.betweenClosedStream(pos.offset(-10, 0, -1), pos.offset(-7, 6, 1)).filter(at -> SpiritLogBlock.grown(s.overworld().getBlockState(at))).count(), (int) BlockPos.betweenClosedStream(pos.offset(-9, 0, 0), pos.offset(-2, 4, 0)).filter(at -> s.overworld().getBlockState(at).is(Blocks.IRON_CHAIN) || s.overworld().getBlockState(at).is(Blocks.COBBLESTONE_WALL)).count()});
        check(far[0] < alone && far[1] > 0, "it finds a trellis that is put up later and climbs to its end (" + alone + " blocks before, " + far[0] + " after, " + far[1] + " at the far post)");
        check(far[2] == 16, "every piece of which stays where it is (" + far[2] + ")");
        context.takeScreenshot("garden-gourd-chain");
        // Only the trellis, not the gourds under it.
        for (String piece : new String[] {"cobblestone_wall", "iron_chain"}) server.runCommand("fill -9 " + ground + " 0 -2 " + (ground + 4) + " 0 air replace " + piece);
        context.waitTicks(260);
        settle(pos, PlantStage.ANCIENT);
        context.waitTicks(150);
        System.out.println("[garden] vine: " + server.computeOnServer(s -> root(s, pos).size() + " of " + alone + ", harvest " + root(s, pos).harvest() + ", settled " + root(s, pos).settled()) + ", " + gourds(pos) + " hang");
        check(server.computeOnServer(s -> root(s, pos).size()) == alone && gourds(pos) == 6, "without it the vine stands on its own again, with all of its gourds (" + gourds(pos) + ")");
        check(server.computeOnServer(s -> count(s.overworld(), pos, SpiritLogBlock::grown)) == alone + 6, "and nothing floats in the air");
    }

    /** The place on wood with the most wood around it, well away from the trunk and with room to stand. */
    private static Vec3 branch(MinecraftServer s, BlockPos root) {
        var level = s.overworld();
        var log = GardenContent.PARTS.get(Plant.TEA_TREE).log();
        Vec3 best = null;
        int most = 0;
        for (BlockPos pos : BlockPos.betweenClosed(root.offset(-12, 5, -12), root.offset(12, 18, 12))) {
            double out = Math.hypot(pos.getX() - root.getX(), pos.getZ() - root.getZ());
            if (out < 3.5 || !level.getBlockState(pos).is(log) || !level.getBlockState(pos.above()).isAir() || !level.getBlockState(pos.above(2)).isAir()) continue;
            int around = 0;
            for (BlockPos next : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) if (level.getBlockState(next).is(log)) around++;
            if (around <= most) continue;
            // Not in the middle of leaves.
            int open = 0;
            for (BlockPos next : BlockPos.betweenClosed(pos.offset(-3, 1, -3), pos.offset(3, 2, 3))) if (level.getBlockState(next).isAir()) open++;
            if (open < 70) continue;
            most = around;
            best = Vec3.atBottomCenterOf(pos.above());
        }
        return best;
    }

    // --- growing

    /** How many blocks around a place some root has grown. */
    private static int grown(ServerLevel level, BlockPos root) { return count(level, root, SpiritLogBlock::grown); }

    private static int count(ServerLevel level, BlockPos root, Predicate<BlockState> what) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(root.offset(-19, 0, -19), root.offset(19, 28, 19))) if (what.test(level.getBlockState(pos))) count++;
        return count;
    }

    private void block(BlockPos pos, String block) { server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + block); }

    private void use(BlockPos on, ItemStack stack) {
        server.runOnServer(s -> {
            var player = player(s);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            player.gameMode.useItemOn(player, player.level(), stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(on.above()), Direction.UP, on, false));
        });
        context.waitTicks(2);
    }

    private void grow() {
        server.runCommand("gamemode survival @p");
        stand(4.5, ground, 0.5, 0.5, ground, 0.5);
        context.waitTicks(5);
        // The seed in a hand.
        var here = new BlockPos(0, ground, 0);
        block(new BlockPos(2, ground - 1, 0), "minecraft:sand");
        use(new BlockPos(2, ground - 1, 0), new ItemStack(GardenContent.SEEDS.get(Plant.TEA_TREE), 2));
        check(server.computeOnServer(s -> s.overworld().getBlockState(here.east(2)).isAir() && player(s).getMainHandItem().getCount() == 2), "sand takes no seed");
        use(here.below(), new ItemStack(GardenContent.SEEDS.get(Plant.TEA_TREE), 2));
        check(server.computeOnServer(s -> root(s, here) != null && player(s).getMainHandItem().getCount() == 1 && player(s).getUUID().equals(root(s, here).planter())), "a seed on soil becomes a root");
        server.runCommand("clear @p");
        check(server.computeOnServer(s -> !Garden.plant(s.getLevel(SecretRealms.DIMENSION), new BlockPos(0, 100, 0), Plant.TEA_TREE, SpiritTree.of(PlantStage.SEED, 1), null)), "nothing can be planted in a secret realm");

        // Time, plain and hurried.
        long[] before = server.computeOnServer(s -> new long[] {root(s, here).growth().grown(), s.overworld().getGameTime()});
        context.waitTicks(100);
        long[] after = server.computeOnServer(s -> new long[] {root(s, here).growth().grown(), s.overworld().getGameTime()});
        check(after[0] - before[0] == after[1] - before[1], "a plant grows by one tick each tick (" + (after[0] - before[0]) + " in " + (after[1] - before[1]) + ")");
        var array = here.offset(6, 0, 6);
        block(array, "cultivation:gathering_array_3");
        context.waitTicks(3);
        server.runOnServer(s -> ((ArrayBlockEntity) s.overworld().getBlockEntity(array)).setState(new ArrayState(3, ArrayState.FULL, 0, 0)));
        context.waitTicks(45);
        check(server.computeOnServer(s -> root(s, here).growth().speed()) == 2.5, "a gathering array of three stars makes it two and a half times as fast");
        System.out.println("[cultivation] status: " + server.computeOnServer(s -> root(s, here).status().getString()));
        block(array, "minecraft:air");
        context.waitTicks(25);
        check(server.computeOnServer(s -> root(s, here).growth().speed()) == 1, "and only while it is there");

        // One stage after the other, with a house, a tree house and a player in the way.
        server.runCommand("execute as @p run cultivation garden grow");
        check(settle(here, PlantStage.SEEDLING) < 300, "the command makes it a seedling");
        block(here.above(4), "minecraft:stone");
        server.runOnServer(s -> { for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) s.overworld().setBlockAndUpdate(here.offset(x, 3, z), Blocks.STONE.defaultBlockState()); });
        server.runCommand("execute as @p run cultivation garden grow");
        context.waitTicks(40);
        check(server.computeOnServer(s -> root(s, here).shown() == PlantStage.SEEDLING && root(s, here).blocked() && grown(s.overworld(), here) == 0), "under a roof it stays small");
        System.out.println("[cultivation] status: " + server.computeOnServer(s -> root(s, here).status().getString()));
        server.runOnServer(s -> { for (int x = -3; x <= 3; x++) for (int y = 3; y <= 4; y++) for (int z = -3; z <= 3; z++) s.overworld().setBlockAndUpdate(here.offset(x, y, z), Blocks.AIR.defaultBlockState()); });
        check(settle(here, PlantStage.SAPLING) < 300 && !server.computeOnServer(s -> root(s, here).blocked()), "and goes on once the roof is gone");
        server.runCommand("execute as @p run cultivation garden grow");
        check(settle(here, PlantStage.GREAT) < 300, "a great tree");

        var leaves = GardenContent.PARTS.get(Plant.TEA_TREE).leaves().defaultBlockState();
        var log = GardenContent.PARTS.get(Plant.TEA_TREE).log().defaultBlockState();
        // Slabs of the tree's own wood and leaves, put there by a player, all through where the crown will be.
        int built = server.computeOnServer(s -> {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(here.offset(4, 6, 4), here.offset(9, 14, 9))) {
                if (!s.overworld().getBlockState(pos).isAir()) continue;
                s.overworld().setBlockAndUpdate(pos, pos.getY() % 3 == 0 ? Blocks.OAK_PLANKS.defaultBlockState() : pos.getY() % 3 == 1 ? leaves : log);
                count++;
            }
            return count;
        });
        // Where wood is about to grow: a player and a ring of pigs that do not walk.
        stand(1.5, ground, 1.5, 9, ground + 2, 9);
        var pigs = new net.minecraft.world.phys.AABB(here).inflate(12);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (Math.max(Math.abs(x), Math.abs(z)) >= 2)
            server.runCommand("summon pig " + (x + 0.5) + " " + ground + " " + (z + 0.5) + " {NoAI:1b,Tags:[\"x" + (x + 3) + "z" + (z + 3) + "\"]}");
        context.waitTicks(5);
        // Those that were put into wood right away do not count.
        int[] herd = server.computeOnServer(s -> {
            for (var pig : s.overworld().getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, pigs)) if (!s.overworld().noCollision(pig)) pig.discard();
            return new int[] {s.overworld().getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, pigs).size()};
        });
        var stood = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, pigs).stream().collect(java.util.stream.Collectors.toMap(net.minecraft.world.entity.Entity::getUUID, net.minecraft.world.entity.Entity::position)));
        server.runCommand("execute as @p run cultivation garden grow");
        check(settle(here, PlantStage.ANCIENT) < 300, "an ancient tree beside a building");
        Predicate<BlockState> foreign = state -> state.is(Blocks.OAK_PLANKS) || state == leaves || state == log;
        check(server.computeOnServer(s -> count(s.overworld(), here, foreign)) == built, "every block of the building is still there, those of tea wood as well (" + built + ")");
        check(server.computeOnServer(s -> grown(s.overworld(), here) == root(s, here).size()), "the root knows all of its blocks (" + server.computeOnServer(s -> root(s, here).size()) + ")");
        check(server.computeOnServer(s -> player(s).isAlive() && s.overworld().noCollision(player(s))), "nobody is stuck in the trunk (" + server.computeOnServer(s -> player(s).position()) + ")");

        int[] flock = server.computeOnServer(s -> {
            var level = s.overworld();
            var all = level.getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, pigs);
            return new int[] {all.size(), (int) all.stream().filter(p -> level.noCollision(p)).count(), (int) all.stream().filter(p -> p.position().distanceTo(stood.get(p.getUUID())) > 0.5).count()};
        });
        check(flock[0] == herd[0] && flock[1] == herd[0] && flock[2] > 0, "wood moves aside whoever stands there (" + herd[0] + " pigs, " + flock[0] + " alive, " + flock[1] + " free, " + flock[2] + " moved)");
        server.runCommand("kill @e[type=pig]");

        // Withering, gaps, blasts and pistons.
        int whole = server.computeOnServer(s -> grown(s.overworld(), here));
        server.runCommand("gamerule random_tick_speed 1000");
        context.waitTicks(60);
        server.runCommand("gamerule random_tick_speed 3");
        check(server.computeOnServer(s -> grown(s.overworld(), here)) == whole, "no leaf withers");
        var taken = server.computeOnServer(s -> {
            var out = new java.util.ArrayList<BlockPos>();
            for (BlockPos pos : BlockPos.betweenClosed(here.offset(-12, 3, -12), here.offset(12, 24, 12))) if (SpiritLogBlock.grown(s.overworld().getBlockState(pos)) && pos.hashCode() % 9 == 0) out.add(pos.immutable());
            for (BlockPos pos : out) s.overworld().destroyBlock(pos, true, player(s));
            // Two of the gaps are used by the player, one of them with a leaf of the same kind.
            s.overworld().setBlockAndUpdate(out.get(0), Blocks.GLOWSTONE.defaultBlockState());
            s.overworld().setBlockAndUpdate(out.get(1), leaves);
            return out;
        });
        check(server.computeOnServer(s -> !s.overworld().getEntitiesOfClass(ItemEntity.class, player(s).getBoundingBox().inflate(40), e -> e.getItem().is(GardenContent.PARTS.get(Plant.TEA_TREE).leaves().asItem())).isEmpty()), "broken leaves can be picked up");
        server.runOnServer(s -> root(s, here).mend());
        context.waitTicks(25);
        settle(here, PlantStage.ANCIENT);
        check(server.computeOnServer(s -> grown(s.overworld(), here)) == whole - 2, taken.size() + " gaps close again, except two");
        check(server.computeOnServer(s -> s.overworld().getBlockState(taken.get(0)).is(Blocks.GLOWSTONE) && s.overworld().getBlockState(taken.get(1)) == leaves), "which the player has filled");
        server.runCommand("gamemode creative @p");
        server.runOnServer(s -> s.overworld().explode(null, 0.5, ground + 1.5, 2.5, 6, net.minecraft.world.level.Level.ExplosionInteraction.TNT));
        context.waitTicks(5);
        check(server.computeOnServer(s -> root(s, here) != null && grown(s.overworld(), here) < whole - 2), "a blast tears a hole but leaves the root");
        server.runOnServer(s -> root(s, here).mend());
        context.waitTicks(25);
        settle(here, PlantStage.ANCIENT);
        check(server.computeOnServer(s -> grown(s.overworld(), here)) == whole - 2, "which closes as well (" + server.computeOnServer(s -> grown(s.overworld(), here)) + ")");
        var wood = server.computeOnServer(s -> {
            for (BlockPos pos : BlockPos.betweenClosed(here.offset(-10, 0, -10), here.offset(10, 0, 10)))
                if (SpiritLogBlock.grown(s.overworld().getBlockState(pos)) && s.overworld().getBlockState(pos.west()).isAir() && s.overworld().getBlockState(pos.west(2)).isAir()) return pos.immutable();
            return null;
        });
        block(wood.west(), "minecraft:piston[facing=east]");
        block(wood.west(2), "minecraft:redstone_block");
        context.waitTicks(10);
        check(server.computeOnServer(s -> SpiritLogBlock.grown(s.overworld().getBlockState(wood)) && !s.overworld().getBlockState(wood.west()).getValue(net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED)), "no piston moves its wood");
    }

    // --- digging up, moving, saving

    private void moving() {
        TestWorldSave save;
        var here = new BlockPos[1];
        int whole;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            prepare();
            digging();
            // Closed while it is still being built.
            here[0] = plant(0, 40, PlantStage.ANCIENT, 77);
            stand(8.5, ground, 52.5, 0.5, ground + 8, 40.5);
            for (int i = 0; i < 60 && server.computeOnServer(s -> root(s, here[0]).size()) < 300; i++) context.waitTick();
            int size = server.computeOnServer(s -> root(s, here[0]).size());
            check(size >= 300 && size < 1400, "half a tree when the world is closed (" + size + ")");
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            check(settle(here[0], PlantStage.ANCIENT) < 300, "it goes on after opening the world again");
            whole = server.computeOnServer(s -> grown(s.overworld(), here[0]));
            check(whole == server.computeOnServer(s -> root(s, here[0]).size()) && whole > 1400, "and is whole (" + whole + ")");
            // The same tree in another place has just as many blocks.
            var twin = plant(60, 40, PlantStage.ANCIENT, 77);
            stand(68.5, ground, 52.5, 60.5, ground + 8, 40.5);
            settle(twin, PlantStage.ANCIENT);
            check(server.computeOnServer(s -> grown(s.overworld(), twin)) == whole, "as whole as one that was never interrupted");
            // A command takes the root without a word.
            block(twin, "minecraft:air");
            context.waitTicks(40);
            check(server.computeOnServer(s -> grown(s.overworld(), twin)) == 0, "a root removed by command takes its tree along");
        }
    }

    private void digging() {
        var here = new BlockPos(0, ground, 0);
        server.runOnServer(s -> Garden.plant(s.overworld(), here, Plant.TEA_TREE, new SpiritTree(PlantStage.ANCIENT.from, 123 * 24000L + 50, 5), player(s).getUUID()));
        settle(here, PlantStage.ANCIENT);
        int size = server.computeOnServer(s -> root(s, here).size());
        // A tree house.
        int planks = server.computeOnServer(s -> {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(here.offset(3, 4, -6), here.offset(8, 20, 6))) if (s.overworld().getBlockState(pos).isAir()) {
                if (pos.getY() % 4 != 0) continue;
                s.overworld().setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
                count++;
            }
            return count;
        });
        server.runCommand("gamemode survival @p");
        server.runCommand("give @p minecraft:diamond_shovel");
        // From the side on which the root is bare.
        var side = server.computeOnServer(s -> {
            for (Direction d : Direction.Plane.HORIZONTAL) if (s.overworld().getBlockState(here.relative(d)).isAir()) return d;
            return Direction.UP;
        });
        check(side != Direction.UP, "one side of the root is bare");
        stand(0.5 + side.getStepX() * 2.2, ground, 0.5 + side.getStepZ() * 2.2, 0.5, ground + 0.5, 0.5);
        context.waitTicks(10);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(100);
        check(server.computeOnServer(s -> root(s, here) != null && root(s, here).size() == size), "digging without a pause only asks");
        context.takeScreenshot("garden-dig-asks");
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(15);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(25);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(30);
        check(server.computeOnServer(s -> s.overworld().getBlockState(here).isAir()), "the second go digs it up");
        check(server.computeOnServer(s -> grown(s.overworld(), here)) == 0, "nothing of the tree is left");
        check(server.computeOnServer(s -> count(s.overworld(), here, b -> b.is(Blocks.OAK_PLANKS))) == planks, "the tree house is");
        server.runCommand("tp @e[type=item] @p");
        context.waitTicks(15);
        var stack = server.computeOnServer(s -> {
            var found = new java.util.ArrayList<ItemStack>();
            for (int i = 0; i < player(s).getInventory().getContainerSize(); i++) if (player(s).getInventory().getItem(i).getItem() instanceof PlantItem) found.add(player(s).getInventory().getItem(i).copy());
            check(found.size() == 1, "there is one packed tree (" + found + ")");
            return found.isEmpty() ? ItemStack.EMPTY : found.getFirst();
        });
        var tree = stack.get(GardenContent.TREE);
        check(tree != null && tree.stage() == PlantStage.ANCIENT && tree.days() == 123 && tree.seed() == 5, "which remembers its stage and age (" + tree + ")");
        System.out.println("[cultivation] name: " + server.computeOnServer(s -> stack.getHoverName().getString()));
        server.runCommand("clear @p");
        var there = new BlockPos(-40, ground, 0);
        stand(-32.5, ground, 8.5, -39.5, ground + 8, 0.5);
        context.waitTicks(20);
        use(there.below(), stack);
        int took = settle(there, PlantStage.ANCIENT);
        check(took < 200 && server.computeOnServer(s -> root(s, there).size() == size && root(s, there).growth().days() == 123), "planted elsewhere it is back to what it was within " + took + " ticks");
        // Creative players are asked as well.
        server.runCommand("gamemode creative @p");
        server.runOnServer(s -> player(s).gameMode.destroyBlock(there));
        check(server.computeOnServer(s -> root(s, there)) != null, "a creative player is asked first");
        server.runOnServer(s -> Garden.near(s.overworld(), Vec3.atCenterOf(there), 1).getFirst().getLevel().destroyBlock(there, true));
        context.waitTicks(30);
        check(server.computeOnServer(s -> grown(s.overworld(), there) == 0 && s.overworld().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(there).inflate(4), e -> e.getItem().getItem() instanceof PlantItem).size() == 1), "however the root goes, it leaves one packed tree");
        server.runCommand("kill @e[type=item]");
    }

    // --- chunks that are not loaded, and the grotto

    private static boolean ready(ServerLevel level, int x, int z) {
        var chunk = level.getChunkSource().getChunkNow(x, z);
        return chunk != null && chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING);
    }

    private void far() {
        server.runCommand("gamemode spectator @p");
        // The last chunk in which blocks still tick; the tree stands at its far edge.
        int last = server.computeOnServer(s -> { int x = 1; while (ready(s.overworld(), x + 1, 0)) x++; return x; });
        var edge = plant(last * 16 + 14, 8, PlantStage.ANCIENT, 9);
        context.waitTicks(120);
        int part = server.computeOnServer(s -> root(s, edge).size());
        check(part > 100 && !server.computeOnServer(s -> root(s, edge).settled()), "at the edge of the loaded land a tree grows as far as it can (" + part + ")");
        check(!server.computeOnServer(s -> ready(s.overworld(), last + 1, 0)), "without loading the next chunk");
        stand(last * 16 + 14.5, ground + 30, 20, last * 16 + 14.5, ground + 10, 8);
        context.waitTicks(30);
        check(settle(edge, PlantStage.ANCIENT) < 300, "it goes on when somebody comes closer");
        int whole = server.computeOnServer(s -> grown(s.overworld(), edge));
        var twin = plant(last * 16 + 14, 60, PlantStage.ANCIENT, 9);
        stand(last * 16 + 14.5, ground + 30, 40, last * 16 + 14.5, ground + 10, 60);
        settle(twin, PlantStage.ANCIENT);
        check(server.computeOnServer(s -> grown(s.overworld(), twin)) == whole, "and nothing is missing (" + whole + ")");

        // Gone while part of it is out of reach.
        stand(0.5, ground + 5, 0.5, 20, ground, 0.5);
        context.waitTicks(60);
        boolean apart = server.computeOnServer(s -> ready(s.overworld(), last, 0) && !ready(s.overworld(), last + 1, 0));
        check(apart, "only one half of the tree is loaded again");
        server.runOnServer(s -> s.overworld().destroyBlock(edge, true));
        context.waitTicks(40);
        stand(last * 16 + 14.5, ground + 30, 20, last * 16 + 14.5, ground + 10, 8);
        context.waitTicks(80);
        check(server.computeOnServer(s -> grown(s.overworld(), edge)) == 0, "a tree dug up at the edge leaves nothing behind, not even beyond it");

        // Growing while nobody is there.
        var alone = plant(0, 0, PlantStage.SEED, 3);
        stand(0.5, ground + 5, 8, 0.5, ground, 0.5);
        context.waitTicks(30);
        long[] left = server.computeOnServer(s -> new long[] {root(s, alone).growth().grown(), s.overworld().getGameTime()});
        server.runCommand("tp @p 3000 " + (ground + 30) + " 0");
        context.waitTicks(150);
        check(!server.computeOnServer(s -> ready(s.overworld(), 0, 0)), "nobody is near the seed");
        stand(0.5, ground + 5, 8, 0.5, ground, 0.5);
        context.waitTicks(40);
        long[] back = server.computeOnServer(s -> new long[] {root(s, alone).growth().grown(), s.overworld().getGameTime()});
        check(back[0] - left[0] == back[1] - left[1] && back[1] - left[1] > 150, "the time away counts in full (" + (back[0] - left[0]) + " of " + (back[1] - left[1]) + ")");

        // The grotto.
        server.runCommand("execute as @p run cultivation path cultivation:sword");
        server.runCommand("execute as @p run cultivation realm 1");
        server.runCommand("gamemode creative @p");
        server.runCommand("execute as @p run cultivation grotto");
        context.waitTicks(40);
        var rim = new BlockPos(13, 97, 0);
        var home = server.computeOnServer(s -> {
            var level = s.getLevel(Grottos.DIMENSION);
            Garden.plant(level, rim, Plant.TEA_TREE, SpiritTree.of(PlantStage.ANCIENT, 9), null);
            return Grottos.in(player(s).level());
        });
        context.waitTicks(150);
        int[] seen = server.computeOnServer(s -> sides(s.getLevel(Grottos.DIMENSION), rim));
        check(home && seen[0] > 700 && seen[1] == 0, "in the grotto a tree keeps within the border (" + seen[0] + ", beyond it " + seen[1] + ")");
        check(server.computeOnServer(s -> ((SpiritRootBlockEntity) s.getLevel(Grottos.DIMENSION).getBlockEntity(rim)).growth().speed()) == 3, "and would grow three times as fast");
        server.runCommand("execute as @p run cultivation realm 2");
        context.waitTicks(100);
        server.runOnServer(s -> ((SpiritRootBlockEntity) s.getLevel(Grottos.DIMENSION).getBlockEntity(rim)).mend());
        context.waitTicks(120);
        seen = server.computeOnServer(s -> sides(s.getLevel(Grottos.DIMENSION), rim));
        check(seen[1] > 0, "on a larger island it fills out (" + seen[0] + " + " + seen[1] + ")");
    }

    /** Blocks of a tree inside and outside of the border of the first island. */
    private static int[] sides(ServerLevel level, BlockPos root) {
        int in = 0, out = 0;
        for (BlockPos pos : BlockPos.betweenClosed(root.offset(-19, 0, -19), root.offset(19, 28, 19))) if (SpiritLogBlock.grown(level.getBlockState(pos))) { if (pos.getX() < 24) in++; else out++; }
        return new int[] {in, out};
    }

    // --- how much work it is

    private double tick() { return server.computeOnServer(s -> s.getAverageTickTimeNanos()) / 1_000_000.0; }
    /** Over three seconds or so. */
    private int frames() {
        int sum = 0;
        for (int i = 0; i < 5; i++) {
            context.waitTicks(20);
            sum += context.computeOnClient(mc -> mc.getFps());
        }
        return sum / 5;
    }

    private double worst() { return server.computeOnServer(s -> { long most = 0; for (long t : s.getTickTimesNanos()) most = Math.max(most, t); return most; }) / 1_000_000.0; }

    private void load(Plant kind) {
        server.runCommand("gamemode spectator @p");
        // All of the land they stand on, however far this computer lets the player see.
        server.runCommand("forceload add -144 -130 130 30");
        context.runOnClient(mc -> mc.options.renderDistance().set(16));
        stand(0.5, ground + 50, 90, 0.5, ground, -40);
        context.waitTicks(300);
        double before = tick();
        System.out.println("[garden] frames per second with nothing in sight: " + frames());
        System.out.printf("[garden] nothing planted: %.2f ms on average, %.2f at worst%n", before, worst());
        plant(kind, -120, 0, PlantStage.ANCIENT, 1);
        context.waitTicks(100);
        System.out.printf("[garden] one ancient tree while it is built: %.2f ms on average, %.2f at worst%n", tick(), worst());
        for (int i = 1; i < 50; i++) plant(kind, (i % 10 - 5) * 24, -(i / 10) * 24, PlantStage.ANCIENT, i);
        context.waitTicks(3);
        int there = server.computeOnServer(s -> Garden.near(s.overworld(), new Vec3(0, ground, 0), 400).size());
        check(there == 50, "fifty roots are there (" + there + ")");
        double most = 0;
        int waited = 0;
        while (waited < 900 && !server.computeOnServer(s -> Garden.near(s.overworld(), new Vec3(0, ground, 0), 400).stream().allMatch(SpiritRootBlockEntity::settled))) {
            context.waitTicks(20);
            waited += 20;
            most = Math.max(most, worst());
        }
        int blocks = server.computeOnServer(s -> Garden.near(s.overworld(), new Vec3(0, ground, 0), 400).stream().mapToInt(SpiritRootBlockEntity::size).sum());
        System.out.printf("[garden] fifty at once: %d blocks in %d ticks, %.2f ms on average, %.2f at worst%n", blocks, waited, tick(), most);
        check(waited < 900 && blocks > 50000, "fifty ancient trees stand after " + waited + " ticks");
        context.takeScreenshot("garden-fifty-" + kind.getSerializedName());
        context.waitTicks(220);
        double after = tick();
        System.out.printf("[garden] fifty that stand: %.2f ms on average, %.2f at worst, %d fps%n", after, worst(), frames());
        // The same shapes made of vanilla blocks, to compare with.
        server.runOnServer(s -> {
            var parts = GardenContent.PARTS.get(kind);
            for (BlockPos pos : BlockPos.betweenClosed(-142, ground, -118, 118, ground + 28, 20)) {
                var state = s.overworld().getBlockState(pos);
                if (!SpiritLogBlock.grown(state)) continue;
                s.overworld().setBlock(pos, (state.is(parts.log()) ? Blocks.OAK_LOG : Blocks.OAK_LEAVES).defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
            }
        });
        context.waitTicks(200);
        System.out.println("[garden] frames per second with the same trees of oak: " + frames());
        check(after < before + 3, "fifty ancient trees cost next to nothing once they stand");
    }

    // --- crossing

    /** Lets this much time go by at once. */
    private void skip(long ticks) {
        server.runOnServer(s -> ((net.minecraft.world.level.storage.ServerLevelData) s.overworld().getLevelData()).setGameTime(s.overworld().getGameTime() + ticks));
        context.waitTicks(130);
    }

    /** Roots of this kind around the middle of the test ground. */
    private List<BlockPos> found(Plant kind) { return server.computeOnServer(s -> Garden.near(s.overworld(), new Vec3(0, ground, 0), 60).stream().filter(r -> r.plant() == kind).map(r -> r.getBlockPos()).toList()); }
    private String status(BlockPos pos) { return server.computeOnServer(s -> root(s, pos).status().getString()); }
    private GardenRecord record() { return server.computeOnServer(s -> player(s).getAttachedOrElse(GardenContent.RECORD, GardenRecord.NONE)); }

    private void cross() {
        server.runCommand("gamemode survival @p");
        stand(5.5, ground, -4.5, 5.5, ground + 1, 0.5);
        var tea = plant(Plant.TEA_TREE, 0, 0, PlantStage.GREAT, 11);
        var ginseng = plant(Plant.GINSENG_TREE, 11, 0, PlantStage.GREAT, 12);
        var sapling = plant(Plant.EMBER_MAPLE, 0, 9, PlantStage.SAPLING, 13);
        var same = plant(Plant.TEA_TREE, -11, 0, PlantStage.GREAT, 14);
        for (var pos : List.of(tea, ginseng, same)) settle(pos, PlantStage.GREAT);
        context.waitTicks(25);
        check(status(tea).contains("5 min") && status(ginseng).contains("5 min"), "both of a pair tell when there will be a seedling (" + status(tea) + ")");
        check(!status(same).contains("5 min") && !status(sapling).contains("5 min"), "two of a kind are no pair, nor is a young one");
        skip(5500);
        check(found(Plant.JIANMU).isEmpty(), "nothing before five minutes are over");
        skip(500);
        var child = found(Plant.JIANMU);
        check(child.size() == 1, "a jianmu comes up between tea and ginseng (" + child + ")");
        if (!child.isEmpty()) {
            var pos = child.getFirst();
            check(Math.abs(pos.getX() - 5) <= 3 && Math.abs(pos.getZ()) <= 3 && server.computeOnServer(s -> root(s, pos).growth().stage() == PlantStage.SEEDLING && player(s).getUUID().equals(root(s, pos).planter())), "a seedling halfway, of whoever planted them");
            context.waitTicks(30);
            picture("cross-seedling");
        }
        check(record().bred().equals(List.of(Plant.JIANMU)), "which goes into the almanac (" + record() + ")");
        skip(7000);
        check(found(Plant.JIANMU).size() == 1, "once is enough");

        // A third one: tea and maple have not had any yet.
        server.runOnServer(s -> root(s, sapling).reach(PlantStage.GREAT));
        settle(sapling, PlantStage.GREAT);
        context.waitTicks(25);
        check(status(tea).contains("min"), "a plant that has grown up joins in (" + status(tea) + ")");
        skip(6000);
        check(found(Plant.DUSK_OSMANTHUS).size() == 1, "tea and maple have a dusk osmanthus");
        // The almanac forgets it: that pair comes first, though the ginseng is as good.
        server.runOnServer(s -> player(s).setAttached(GardenContent.RECORD, new GardenRecord(List.of(Plant.TEA_TREE), List.of(), List.of(Plant.JIANMU))));
        long before = server.computeOnServer(s -> root(s, tea).growth().grown());
        stand(2.5, ground, -2.5, 0.5, ground, 0.5);
        use(tea, new ItemStack(ArrayContent.STONES.get(SpiritStone.LOW), 2));
        check(server.computeOnServer(s -> player(s).getMainHandItem().getCount() == 1 && root(s, tea).growth().grown() >= before + 5 * 1200), "a stone asks for another, and still feeds a great one");
        skip(6000);
        check(found(Plant.DUSK_OSMANTHUS).size() == 2 && found(Plant.JIANMU).size() == 1, "what is missing in the almanac comes first");
        use(tea, new ItemStack(ArrayContent.STONES.get(SpiritStone.IMMORTAL), 1));
        check(server.computeOnServer(s -> player(s).getMainHandItem().getCount() == 1), "immortal stones are not taken");
        // Ancient ones take a stone as long as there is somebody to pair with.
        server.runOnServer(s -> root(s, ginseng).reach(PlantStage.ANCIENT));
        settle(ginseng, PlantStage.ANCIENT);
        use(ginseng, new ItemStack(ArrayContent.STONES.get(SpiritStone.LOW), 2));
        check(server.computeOnServer(s -> player(s).getMainHandItem().getCount() == 1), "an ancient plant takes a stone for another seedling");
        use(ginseng, new ItemStack(ArrayContent.STONES.get(SpiritStone.LOW), 2));
        int pairs = server.computeOnServer(s -> player(s).getMainHandItem().getCount());
        use(ginseng, new ItemStack(ArrayContent.STONES.get(SpiritStone.LOW), 2));
        use(ginseng, new ItemStack(ArrayContent.STONES.get(SpiritStone.LOW), 2));
        check(server.computeOnServer(s -> player(s).getMainHandItem().getCount() == 2), "but no more than there are pairs (" + pairs + ")");
        server.runOnServer(s -> root(s, same).reach(PlantStage.ANCIENT));
        settle(same, PlantStage.ANCIENT);
        use(same, new ItemStack(ArrayContent.STONES.get(SpiritStone.LOW), 2));
        check(server.computeOnServer(s -> player(s).getMainHandItem().getCount() == 2), "an ancient plant without a partner takes none");

        // The almanac.
        server.runCommand("clear @p");
        stand(2.2, ground, -1.6, 0.5, ground + 0.4, 0.5);
        context.waitTicks(10);
        context.getInput().holdKey(o -> o.keyShift);
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        context.getInput().releaseKey(o -> o.keyShift);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof dev.alan.cultivation.client.AlmanacScreen), "sneaking with an empty hand opens the almanac");
        picture("almanac");
        context.runOnClient(mc -> mc.gui.setScreen(null));
        server.runOnServer(s -> player(s).setAttached(GardenContent.RECORD, new GardenRecord(Plant.WILD, List.of(), dev.alan.cultivation.garden.Crossing.ALL.stream().map(dev.alan.cultivation.garden.Crossing::result).toList())));
        context.waitTicks(5);
        context.setScreen(dev.alan.cultivation.client.AlmanacScreen::new);
        picture("almanac-full");
        context.setScreen(() -> null);
    }

    private void crowded() {
        server.runCommand("gamemode creative @p");
        stand(5.5, ground + 3, -8.5, 5.5, ground + 1, 0.5);
        var lotus = plant(Plant.MOON_LOTUS, 0, 0, PlantStage.GREAT, 11);
        var ginseng = plant(Plant.GINSENG_TREE, 10, 0, PlantStage.GREAT, 12);
        // Land all around, but no water for a lotus.
        settle(lotus, PlantStage.GREAT);
        settle(ginseng, PlantStage.GREAT);
        context.waitTicks(25);
        skip(6000);
        check(found(Plant.SOUL_LOTUS).isEmpty() && status(lotus).contains("No free water") && status(ginseng).contains("No free water"), "without water between them they say so (" + status(ginseng) + ")");
        server.runCommand("fill 3 " + (ground - 1) + " -3 7 " + (ground - 1) + " 3 water");
        context.waitTicks(130);
        check(found(Plant.SOUL_LOTUS).size() == 1, "and go on as soon as there is");
        check(!status(lotus).contains("No free"), "without a complaint (" + status(lotus) + ")");
        remove(lotus);
        for (var pos : found(Plant.SOUL_LOTUS)) remove(pos);
        server.runCommand("fill -6 " + (ground - 1) + " -8 14 " + (ground - 1) + " 8 stone");
        server.runCommand("setblock 10 " + (ground - 1) + " 0 grass_block");
        var tea = plant(Plant.TEA_TREE, 0, 0, PlantStage.GREAT, 11);
        settle(tea, PlantStage.GREAT);
        context.waitTicks(25);
        skip(6000);
        check(found(Plant.JIANMU).isEmpty() && status(tea).contains("No free soil"), "nor on stone (" + status(tea) + ")");
        server.runCommand("setblock 5 " + (ground - 1) + " 1 grass_block");
        context.waitTicks(130);
        check(found(Plant.JIANMU).equals(List.of(new BlockPos(5, ground, 1))), "the one free place is found (" + found(Plant.JIANMU) + ")");
    }

    // --- up and down the jianmu

    private Vec3 at() { return server.computeOnServer(s -> player(s).position()); }
    private void touch(BlockPos pos) {
        server.runOnServer(s -> player(s).gameMode.useItemOn(player(s), player(s).level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
        context.waitTicks(10);
    }

    /** The wood or the leaves under the feet. */
    private BlockPos below() { return server.computeOnServer(s -> player(s).getOnPos()); }

    private void travel() {
        server.runCommand("gamemode survival @p");
        stand(-6.5, ground, 0.5, 0.5, ground, 0.5);
        var one = plant(Plant.JIANMU, 0, 0, PlantStage.GREAT, 11);
        settleLong(one, PlantStage.GREAT);
        context.waitTicks(25);
        server.runCommand("clear @p");
        int deck = 34;
        touch(one);
        check(Math.abs(at().y - ground - deck) < 3 && server.computeOnServer(s -> player(s).onGround()), "the root carries one to the top (" + at() + ")");
        picture("jianmu-ride-top");
        touch(below());
        check(Math.abs(at().y - ground) < 6 && Math.hypot(at().x, at().z) < 14, "and the top back down (" + at() + ")");

        // Another one, so far away that nobody keeps it loaded.
        server.runCommand("forceload add 1960 -40 2040 40");
        context.waitTicks(40);
        var two = plant(Plant.JIANMU, 2000, 0, PlantStage.GREAT, 12);
        int took = settleLong(two, PlantStage.GREAT);
        check(took < 900, "another stands in the distance");
        context.waitTicks(25);
        server.runCommand("forceload remove all");
        for (int i = 0; i < 40 && server.computeOnServer(s -> s.overworld().isLoaded(two)); i++) context.waitTicks(20);
        check(server.computeOnServer(s -> !s.overworld().isLoaded(two)), "and is not loaded any more");
        check(server.computeOnServer(s -> dev.alan.cultivation.garden.JianmuTravel.others(player(s), one)).stream().map(p -> p.pos()).toList().equals(List.of(two)), "but not forgotten");
        touch(one);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof dev.alan.cultivation.client.JianmuScreen), "with two of them there is a list");
        picture("jianmu-list");
        context.clickScreenButton("cultivation.jianmu.up");
        context.waitTicks(10);
        check(Math.abs(at().y - ground - deck) < 3 && Math.abs(at().x) < 10, "its own top is on the list (" + at() + ")");
        server.runOnServer(s -> dev.alan.cultivation.garden.JianmuTravel.choose(player(s), one, true, two));
        context.waitTicks(20);
        check(Math.abs(at().x - 2000) < 10 && Math.abs(at().y - ground - deck) < 3 && server.computeOnServer(s -> player(s).onGround()), "from top to top (" + at() + ")");
        picture("jianmu-ride-far");
        server.runOnServer(s -> dev.alan.cultivation.garden.JianmuTravel.choose(player(s), one, true, one));
        context.waitTicks(5);
        check(at().x > 1900, "nobody travels from a tree they are not at");
        server.runOnServer(s -> dev.alan.cultivation.garden.JianmuTravel.choose(player(s), two, true, two));
        context.waitTicks(10);
        server.runOnServer(s -> dev.alan.cultivation.garden.JianmuTravel.choose(player(s), two, false, one));
        context.waitTicks(20);
        check(Math.abs(at().x) < 14 && Math.abs(at().y - ground) < 6, "from root to root (" + at() + ")");

        // The other one is taken away while nobody looks, then the first.
        stand(2000.5, ground + 60, 30.5, 2000.5, ground, 0.5);
        context.waitTicks(40);
        block(two, "air");
        context.waitTicks(40);
        stand(-6.5, ground, 0.5, 0.5, ground, 0.5);
        context.waitTicks(40);
        check(server.computeOnServer(s -> dev.alan.cultivation.garden.JianmuTravel.others(player(s), one)).isEmpty(), "one that is gone is off the list");

        // No room at the root: every spot around it is walled up.
        touch(one);
        check(at().y > ground + 20, "up once more");
        server.runCommand("fill -12 " + ground + " -12 12 " + (ground + 6) + " 12 stone replace air");
        touch(below());
        check(at().y > ground + 20 || server.computeOnServer(s -> player(s).level().noCollision(player(s))), "nobody ends up in a wall (" + at() + ")");

        // The grotto: one's own island and that of somebody else.
        server.runCommand("execute as @p run cultivation path cultivation:sword");
        server.runCommand("execute as @p run cultivation realm 4");
        server.runCommand("gamemode creative @p");
        server.runCommand("execute as @p run cultivation grotto");
        context.waitTicks(60);
        var home = new BlockPos(9, 97, 9);
        server.runOnServer(s -> {
            var level = s.getLevel(Grottos.DIMENSION);
            level.setBlockAndUpdate(home.below(), Blocks.GRASS_BLOCK.defaultBlockState());
            Garden.plant(level, home, Plant.JIANMU, SpiritTree.of(PlantStage.GREAT, 9), null);
        });
        context.waitTicks(300);
        check(server.computeOnServer(s -> s.getLevel(Grottos.DIMENSION).getBlockEntity(home) instanceof SpiritRootBlockEntity root && root.shown() == PlantStage.GREAT), "a jianmu grows on an island");
        var from = new BlockPos(0, 97, 0);
        check(server.computeOnServer(s -> dev.alan.cultivation.garden.JianmuTravel.others(player(s), from).stream().map(p -> p.pos()).toList().equals(List.of(home))), "its owner can go there");
        check(server.computeOnServer(s -> dev.alan.cultivation.garden.JianmuTravel.others(net.fabricmc.fabric.api.entity.FakePlayer.get(s.getLevel(Grottos.DIMENSION)), from).isEmpty()), "and nobody else");
    }

    // --- gourds

    private static ItemStack gourd(dev.alan.cultivation.garden.Gourd gourd) { return new ItemStack(GardenContent.GOURD_ITEMS.get(gourd)); }
    private int fill() { return server.computeOnServer(s -> dev.alan.cultivation.garden.GourdItem.fill(player(s).getMainHandItem())); }
    private void hold(ItemStack stack) {
        server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, stack));
        context.waitTicks(5);
    }

    private void spray() {
        server.runCommand("gamemode survival @p");
        // Picking them.
        var vine = plant(Plant.GOURD_VINE, 0, 20, PlantStage.ANCIENT, 11);
        settle(vine, PlantStage.ANCIENT);
        server.runOnServer(s -> root(s, vine).ripen(6L * Plant.GOURD_VINE.period));
        context.waitTicks(170);
        int hang = gourds(vine);
        for (BlockPos pos : server.computeOnServer(s -> BlockPos.betweenClosedStream(vine.offset(-12, 0, -12), vine.offset(12, 14, 12)).map(BlockPos::immutable).filter(p -> s.overworld().getBlockState(p).getBlock() instanceof dev.alan.cultivation.garden.GourdBlock).toList())) {
            stand(pos.getX() + 0.5, pos.getY() - 1, pos.getZ() + 2.5, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            touch(pos);
        }
        int[] got = server.computeOnServer(s -> java.util.Arrays.stream(dev.alan.cultivation.garden.Gourd.values()).mapToInt(g -> player(s).getInventory().countItem(GardenContent.GOURD_ITEMS.get(g))).toArray());
        check(hang == 6 && got[0] == 2 && got[1] == 2 && got[2] == 2, "six gourds are picked, two of each (" + java.util.Arrays.toString(got) + ")");
        context.waitTicks(150);
        check(gourds(vine) == 0, "and do not grow back at once (" + gourds(vine) + ")");
        remove(vine);
        server.runCommand("clear @p");

        // Fire.
        String still = ",NoAI:1b,PersistenceRequired:1b";
        stand(0.5, ground, 0.5, 6.5, ground + 1, 0.5);
        server.runCommand("fill 7 " + ground + " -3 7 " + (ground + 4) + " 3 oak_planks");
        server.runCommand("setblock 3 " + ground + " 2 oak_leaves[persistent=true]");
        server.runCommand("summon husk 5.5 " + ground + " 0.5 {Tags:[husk]" + still + ",attributes:[{id:\"minecraft:max_health\",base:500}],Health:500f}");
        server.runCommand("summon villager 5.5 " + ground + " 1.7 {Tags:[villager]" + still + "}");
        server.runCommand("summon cow 5.5 " + ground + " -0.9 {Tags:[cow]" + still + "}");
        server.runCommand("summon husk 9.5 " + ground + " 0.5 {Tags:[behind]" + still + "}");
        hold(gourd(dev.alan.cultivation.garden.Gourd.FIRE));
        float villager = health("villager"), behind = health("behind");
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(12);
        context.takeScreenshot("garden-gourd-fire");
        context.waitTicks(28);
        float first = 500 - health("husk");
        int left = fill();
        context.waitTicks(120);
        check(first > 30 && fill() == 0 && left > 50 && left < 90, "it burns enemies (" + first + ") and runs empty (" + left + ", then " + fill() + ")");
        float then = health("husk");
        context.waitTicks(40);
        float weak = then - health("husk");
        check(weak > 5 && weak < first * 0.7, "an empty one still burns, but less (" + weak + ")");
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        check(health("villager") == villager && health("behind") == behind, "neither friends nor what is behind a wall");
        check(server.computeOnServer(s -> BlockPos.betweenClosedStream(-4, ground - 1, -6, 12, ground + 6, 6).noneMatch(p -> s.overworld().getBlockState(p).is(Blocks.FIRE)) && s.overworld().getBlockState(new BlockPos(3, ground, 2)).is(Blocks.OAK_LEAVES)), "and no house is set on fire");
        context.waitTicks(100);
        int back = fill();
        check(back > 15 && back < 40, "it fills up again by itself (" + back + ")");

        // Water.
        server.runCommand("kill @e[type=!player]");
        server.runCommand("fill 7 " + ground + " -3 7 " + (ground + 4) + " 3 air");
        server.runCommand("summon husk 4.5 " + ground + " 0.5 {Tags:[husk],PersistenceRequired:1b,attributes:[{id:\"minecraft:max_health\",base:500},{id:\"minecraft:movement_speed\",base:0}],Health:500f}");
        server.runCommand("summon blaze 4.5 " + ground + " 1.7 {Tags:[blaze]" + still + ",attributes:[{id:\"minecraft:max_health\",base:500}],Health:500f}");
        server.runCommand("setblock 5 " + (ground - 1) + " -1 netherrack");
        server.runCommand("setblock 5 " + ground + " -1 fire");
        server.runCommand("setblock 4 " + ground + " -1 torch");
        server.runOnServer(s -> player(s).igniteForSeconds(8));
        hold(gourd(dev.alan.cultivation.garden.Gourd.WATER));
        double from = server.computeOnServer(s -> husk(s).getX());
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(12);
        context.takeScreenshot("garden-gourd-water");
        context.waitTicks(28);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        double to = server.computeOnServer(s -> husk(s).getX());
        check(to > from + 1, "water pushes enemies away (" + from + " to " + to + ")");
        check(500 - health("blaze") > 2 * (500 - health("husk")) && health("husk") < 500, "and hurts what burns the most (" + (500 - health("blaze")) + ", " + (500 - health("husk")) + ")");
        check(server.computeOnServer(s -> !s.overworld().getBlockState(new BlockPos(5, ground, -1)).is(Blocks.FIRE) && s.overworld().getBlockState(new BlockPos(4, ground, -1)).is(Blocks.TORCH) && !player(s).isOnFire()), "it puts out fires and washes nothing away");
        server.runCommand("kill @e[type=!player]");
    }

    private static LivingEntity husk(MinecraftServer s) {
        for (var entity : s.overworld().getAllEntities()) if (entity instanceof net.minecraft.world.entity.monster.zombie.Husk husk && husk.isAlive()) return husk;
        return null;
    }

    private boolean catches(String tag) {
        server.runOnServer(s -> {
            for (var entity : List.copyOf(com.google.common.collect.Lists.newArrayList(s.overworld().getAllEntities()))) if (entity.entityTags().contains(tag) && entity instanceof LivingEntity living) player(s).getMainHandItem().interactLivingEntity(player(s), living, InteractionHand.MAIN_HAND);
        });
        context.waitTicks(2);
        return server.computeOnServer(s -> player(s).getMainHandItem().has(GardenContent.CAUGHT));
    }

    private void release(int x, int z) {
        server.runOnServer(s -> {
            var stack = player(s).getMainHandItem();
            player(s).gameMode.useItemOn(player(s), player(s).level(), stack, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(x + 0.5, ground, z + 0.5), Direction.UP, new BlockPos(x, ground - 1, z), false));
        });
        context.waitTicks(3);
    }

    private int husks() { return server.computeOnServer(s -> {
        int count = 0;
        for (var entity : s.overworld().getAllEntities()) if (entity instanceof net.minecraft.world.entity.monster.zombie.Husk husk && husk.isAlive()) count++;
        return count;
    }); }

    private void catching() {
        TestWorldSave save;
        var copy = new ItemStack[1];
        var id = new java.util.UUID[1];
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            prepare();
            server.runCommand("gamemode survival @p");
            server.runCommand("difficulty normal");
            stand(0.5, ground, 0.5, 4.5, ground + 1, 0.5);
            String still = ",NoAI:1b,PersistenceRequired:1b";
            server.runCommand("summon husk 3.5 " + ground + " 0.5 {Tags:[husk],CustomName:\"Old Bones\"" + still + ",Health:7f,equipment:{mainhand:{id:\"minecraft:diamond_sword\",count:1}}}");
            id[0] = server.computeOnServer(s -> husk(s).getUUID());
            hold(gourd(dev.alan.cultivation.garden.Gourd.CATCHING));
            check(catches("husk") && husks() == 0, "a husk goes into the gourd");
            check(server.computeOnServer(s -> player(s).getMainHandItem().getHoverName().getString()).contains("Old Bones"), "whose name says who is inside");
            copy[0] = server.computeOnServer(s -> player(s).getMainHandItem().copy());
            release(3, 0);
            check(server.computeOnServer(s -> {
                var husk = husk(s);
                return husk != null && husk.getUUID().equals(id[0]) && husk.getHealth() == 7 && husk.getCustomName().getString().equals("Old Bones") && husk.getMainHandItem().is(net.minecraft.world.item.Items.DIAMOND_SWORD);
            }), "the very same one comes out: name, health and sword");
            check(server.computeOnServer(s -> !player(s).getMainHandItem().has(GardenContent.CAUGHT)), "and leaves the gourd empty");
            hold(copy[0].copy());
            release(5, 2);
            check(husks() == 1 && server.computeOnServer(s -> !player(s).getMainHandItem().has(GardenContent.CAUGHT)), "a copy of the gourd holds nothing any more (" + husks() + ")");

            // Who stays outside.
            server.runCommand("summon wither 0 " + (ground + 10) + " 12 {Tags:[boss]" + still + "}");
            server.runCommand("summon villager 3 " + ground + " 6 {Tags:[villager]" + still + "}");
            server.runCommand("summon wolf 3 " + ground + " 8 {Tags:[wolf]" + still + "}");
            server.runOnServer(s -> { for (var e : s.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.animal.wolf.Wolf wolf) wolf.tame(player(s)); });
            server.runCommand("execute as @p run cultivation beast flame_fox 1");
            server.runOnServer(s -> { for (var e : s.overworld().getAllEntities()) if (e instanceof dev.alan.cultivation.beast.Beast) e.addTag("beast"); });
            hold(gourd(dev.alan.cultivation.garden.Gourd.CATCHING));
            for (String who : new String[] {"boss", "wolf", "beast"}) check(!catches(who), "no " + who + " goes into a gourd");
            check(server.computeOnServer(s -> dev.alan.cultivation.garden.GourdItem.refuses(player(s))) != null, "nor does a player");
            check(catches("villager"), "a villager does");
            // Not in peace, and not into a wall.
            server.runCommand("kill @e[type=!player,type=!husk]");
            hold(gourd(dev.alan.cultivation.garden.Gourd.CATCHING));
            check(catches("husk"), "in again");
            server.runCommand("fill 2 " + ground + " -2 8 " + (ground + 3) + " 4 stone");
            release(4, 1);
            check(husks() == 0 && server.computeOnServer(s -> player(s).getMainHandItem().has(GardenContent.CAUGHT)), "it does not come out into a wall, and is not lost");
            server.runCommand("fill 2 " + ground + " -2 8 " + (ground + 3) + " 4 air");
            server.runCommand("difficulty peaceful");
            release(4, 1);
            check(husks() == 0 && server.computeOnServer(s -> player(s).getMainHandItem().has(GardenContent.CAUGHT)), "nor in peace");
            server.runCommand("difficulty normal");
            copy[0] = server.computeOnServer(s -> player(s).getMainHandItem().copy());
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            check(server.computeOnServer(s -> player(s).getMainHandItem().has(GardenContent.CAUGHT)), "it is still inside after opening the world again");
            // The copy first, then the gourd itself.
            var own = server.computeOnServer(s -> player(s).getMainHandItem().copy());
            hold(copy[0].copy());
            release(4, 1);
            check(husks() == 1 && server.computeOnServer(s -> husk(s).getUUID().equals(id[0]) && husk(s).getHealth() == 7), "it comes out of whichever is opened first");
            hold(own);
            release(6, 3);
            check(husks() == 1, "and only once (" + husks() + ")");
        }
    }

    // --- the bamboo that listens, the lotus that nurses

    private final java.util.concurrent.atomic.AtomicInteger notes = new java.util.concurrent.atomic.AtomicInteger();
    private void ears(String sound) {
        notes.set(0);
        context.runOnClient(mc -> mc.getSoundManager().addListener((instance, events, range) -> { if (instance.getIdentifier().getPath().equals(sound)) notes.incrementAndGet(); }));
    }

    private int glowing() { return context.computeOnClient(mc -> {
        int count = 0;
        for (var entity : mc.level.entitiesForRendering()) if (dev.alan.cultivation.client.BambooHearing.color(entity) != 0) count++;
        return count;
    }); }

    private void listen() {
        server.runCommand("gamemode creative @p");
        ears("block.note_block.chime");
        var pos = plant(Plant.LISTENING_BAMBOO, 0, 0, PlantStage.ANCIENT, 11);
        stand(8.5, ground, 0.5, 26.5, ground + 1, 0.5);
        settle(pos, PlantStage.ANCIENT);
        String still = ",NoAI:1b,PersistenceRequired:1b";
        server.runCommand("summon cow 12 " + ground + " 3 {Tags:[cow]" + still + "}");
        server.runCommand("summon husk 44 " + ground + " 0 {Tags:[far]" + still + "}");
        context.waitTicks(60);
        check(notes.get() == 0 && glowing() == 0, "neither a cow nor somebody far away is announced (" + notes.get() + ")");
        server.runCommand("summon husk 26 " + ground + " 0 {Tags:[near]" + still + "}");
        context.waitTicks(60);
        check(notes.get() == 5 && glowing() == 1, "an enemy sets it chiming and shines (" + notes.get() + " notes, " + glowing() + " outlined)");
        picture("listening");
        server.runCommand("summon husk 24 " + ground + " 4 {Tags:[near]" + still + "}");
        context.waitTicks(60);
        check(notes.get() == 5 && glowing() == 2, "the next one shines as well, without another peal so soon (" + notes.get() + ")");
        context.waitTicks(260);
        check(notes.get() == 5, "nor does it go on about those it knows (" + notes.get() + ")");
        server.runCommand("summon husk 22 " + ground + " -4 {Tags:[near]" + still + "}");
        context.waitTicks(60);
        check(notes.get() == 10, "later somebody new is announced again (" + notes.get() + ")");
        stand(0.5, ground, 60.5, 0.5, ground, 0.5);
        context.waitTicks(80);
        check(glowing() == 0, "from far away nothing is to be seen (" + glowing() + ")");
        server.runCommand("kill @e[type=!player]");
    }

    private dev.alan.cultivation.pet.Pet pet() { return server.computeOnServer(s -> PetTests.favourite(s)); }
    private void order(dev.alan.cultivation.pet.PetOrder order) {
        server.runOnServer(s -> dev.alan.cultivation.pet.Pets.order(player(s), order, PetTests.favourite(s).id(), ""));
        context.waitTicks(3);
    }

    /** Health regained in five seconds of rest. */
    private float rested() {
        server.runOnServer(s -> player(s).setAttached(dev.alan.cultivation.pet.PetContent.ROSTER, dev.alan.cultivation.pet.Pets.roster(player(s)).update(PetTests.favourite(s).id(), p -> p.withHealth(20))));
        context.waitTicks(100);
        return pet().health() - 20;
    }

    private void soul() {
        server.runCommand("gamemode survival @p");
        server.runCommand("effect give @p resistance infinite 4 true");
        server.runOnServer(s -> dev.alan.cultivation.pet.Pets.add(player(s), dev.alan.cultivation.beast.BeastKind.MOUNTAIN_BEAR, 45, 10000));
        stand(60.5, ground, 0.5, 0.5, ground, 0.5);
        context.waitTicks(5);
        float plain = rested();
        var lotus = plant(Plant.SOUL_LOTUS, 0, 0, PlantStage.ANCIENT, 11);
        stand(8.5, ground, 0.5, 0.5, ground + 4, 0.5);
        settle(lotus, PlantStage.ANCIENT);
        check(server.computeOnServer(s -> PlantArts.nursing(player(s))) == 1, "a towering soul lotus nurses fully");
        float nursed = rested();
        check(plain > 0 && Math.abs(nursed / plain - 3) < 0.7, "pets that are not out recover three times as fast (" + plain + ", " + nursed + ")");
        var down = pet().id();
        order(dev.alan.cultivation.pet.PetOrder.CALL);
        check(server.computeOnServer(s -> dev.alan.cultivation.pet.Pets.body(player(s)) != null), "it is out");
        server.runOnServer(s -> dev.alan.cultivation.pet.Pets.body(player(s)).hurtServer(s.overworld(), s.overworld().damageSources().magic(), 100000));
        context.waitTicks(30);
        check(!pet().fallen() && server.computeOnServer(s -> dev.alan.cultivation.pet.Pets.body(player(s)) != null && down.equals(dev.alan.cultivation.pet.Pets.out(player(s)))) && pet().health() == pet().maxHealth(), "one that falls is back within a moment (" + pet() + ")");
        picture("soul-lotus");
        stand(60.5, ground, 0.5, 0.5, ground, 0.5);
        context.waitTicks(40);
        server.runOnServer(s -> dev.alan.cultivation.pet.Pets.body(player(s)).hurtServer(s.overworld(), s.overworld().damageSources().magic(), 100000));
        context.waitTicks(60);
        check(pet().fallen(), "far from the lotus it takes as long as ever");
        stand(8.5, ground, 0.5, 0.5, ground, 0.5);
        context.waitTicks(30);
        check(!pet().fallen(), "whoever carries it to the lotus has it on its feet at once");
    }

    // --- those that are there to be looked at

    private void showy(Plant... kinds) {
        scenery(12);
        for (Plant kind : kinds) {
            String name = kind.getSerializedName();
            for (int depth = 1; depth <= 3; depth++) server.runCommand("fill -24 " + (ground - depth) + " -24 24 " + (ground - depth) + " 24 grass_block");
            // Somebody who would notice a rocket that hurts, and a hut that would burn.
            server.runCommand("summon villager 4 " + ground + " 4 {Tags:[villager],NoAI:1b,PersistenceRequired:1b}");
            float whole = health("villager");
            if (kind == Plant.JADE_FLUTE_BAMBOO) ears("block.note_block.flute");
            stand(26, ground + 9, 20, 0.5, ground + 11, 0.5);
            var pos = plant(kind, 0, 0, PlantStage.ANCIENT, 11);
            int took = settle(pos, PlantStage.ANCIENT);
            check(took < 300, name + " stands after " + took + " ticks with " + server.computeOnServer(s -> root(s, pos).size()) + " blocks");
            context.waitTicks(60);
            picture(name + "-day");
            stand(6, ground, 7, 0.5, ground + 8, 0.5);
            context.waitTicks(40);
            picture(name + "-below");
            if (kind == Plant.RAINBOW_BAMBOO) for (int i = 1; i <= 3; i++) {
                context.waitTicks(120);
                picture(name + "-later-" + i);
            }
            if (kind == Plant.JADE_FLUTE_BAMBOO) {
                check(notes.get() == 0, "it plays for nobody in particular (" + notes.get() + ")");
                server.runCommand("gamemode creative @p");
                context.waitTicks(140);
                int tune = notes.get();
                check(tune == 22, "a guest is greeted with a tune (" + tune + " notes)");
                context.waitTicks(160);
                check(notes.get() == tune, "once, however long they stay (" + notes.get() + ")");
                stand(30, ground, 0.5, 0.5, ground + 4, 0.5);
                context.waitTicks(40);
                stand(5, ground, 0.5, 0.5, ground + 4, 0.5);
                context.waitTicks(140);
                check(notes.get() == 2 * tune, "and again when they come back (" + notes.get() + ")");
                server.runCommand("gamemode spectator @p");
            }
            stand(26, ground + 9, 20, 0.5, ground + 11, 0.5);
            server.runCommand("time set 13500");
            context.waitTicks(kind == Plant.FIRECRACKER_BAMBOO ? 30 : 100);
            if (kind == Plant.FIRECRACKER_BAMBOO) {
                stand(34, ground + 10, 28, 0.5, ground + 26, 0.5);
                int rockets = 0;
                for (int i = 0; i < 20; i++) {
                    int now = server.computeOnServer(s -> {
                        int count = 0;
                        for (var e : s.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.projectile.FireworkRocketEntity) count++;
                        return count;
                    });
                    rockets = Math.max(rockets, now);
                    if (i == 5 || i == 9 || i == 13) context.takeScreenshot("garden-" + name + "-night-" + i);
                    context.waitTicks(6);
                }
                check(rockets > 0, "rockets go up at nightfall (" + rockets + ")");
                context.waitTicks(200);
                check(server.computeOnServer(s -> s.overworld().getEntitiesOfClass(net.minecraft.world.entity.projectile.FireworkRocketEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(100)).isEmpty()), "and there is an end to it");
                // Right beside somebody.
                server.runOnServer(s -> {
                    var villager = s.overworld().getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, new net.minecraft.world.phys.AABB(pos).inflate(12)).getFirst();
                    for (boolean harmless : new boolean[] {true}) {
                        var stack = new ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET);
                        stack.set(net.minecraft.core.component.DataComponents.FIREWORKS, new net.minecraft.world.item.component.Fireworks(0, List.of(net.minecraft.world.item.component.FireworkExplosion.DEFAULT)));
                        var rocket = new net.minecraft.world.entity.projectile.FireworkRocketEntity(s.overworld(), villager.getX(), villager.getY() + 0.5, villager.getZ(), stack);
                        rocket.addTag("cultivation.harmless");
                        s.overworld().addFreshEntity(rocket);
                    }
                });
                context.waitTicks(60);
            } else picture(name + "-night");
            stand(6, ground, 7, 0.5, ground + 8, 0.5);
            context.waitTicks(40);
            picture(name + "-below-night");
            check(health("villager") == whole, name + " hurts nobody");
            check(server.computeOnServer(s -> BlockPos.betweenClosedStream(-20, ground - 1, -20, 20, ground + 30, 20).noneMatch(p -> s.overworld().getBlockState(p).is(Blocks.FIRE))), "and sets nothing on fire");
            server.runCommand("time set noon");
            remove(pos);
            server.runCommand("kill @e[type=!player]");
            context.waitTicks(30);
        }
        context.runOnClient(mc -> mc.gui.hud.toggle());
    }

    // --- what they do

    private void remove(BlockPos pos) {
        block(pos, "air");
        context.waitTicks(40);
        server.runCommand("kill @e[type=item]");
    }

    private float health(String type) { return server.computeOnServer(s -> {
        for (var entity : s.overworld().getAllEntities()) if (entity instanceof LivingEntity living && !(entity instanceof ServerPlayer) && entity.entityTags().contains(type)) return living.isAlive() ? living.getHealth() : 0f;
        return 0f;
    }); }

    private void arts() {
        // Meditation.
        server.runCommand("execute as @p run cultivation path cultivation:spell");
        var tea = plant(Plant.TEA_TREE, 0, 0, PlantStage.ANCIENT, 11);
        settle(tea, PlantStage.ANCIENT);
        stand(5.5, ground, 5.5, 0.5, ground + 2, 0.5);
        context.waitTicks(3);
        check(server.computeOnServer(s -> PlantArts.meditation(player(s))) == 2, "a towering tea tree doubles meditation");
        double beside = meditated();
        stand(13.5, ground, 0.5, 0.5, ground + 2, 0.5);
        context.waitTicks(3);
        check(server.computeOnServer(s -> PlantArts.meditation(player(s))) == 1, "thirteen blocks away it does nothing");
        double apart = meditated();
        check(apart > 0 && Math.abs(beside / apart - 2) < 0.35, "which shows in the cultivation gained (" + beside + " to " + apart + ")");
        var small = plant(Plant.TEA_TREE, 20, 0, PlantStage.SAPLING, 11);
        settle(small, PlantStage.SAPLING);
        check(Math.abs(server.computeOnServer(s -> PlantArts.meditation(player(s))) - 1.3) < 1e-6, "a young one is worth three tenths");
        stand(10.5, ground, 0.5, 0.5, ground + 2, 0.5);
        context.waitTicks(3);
        check(server.computeOnServer(s -> PlantArts.meditation(player(s))) == 2, "between two of them only the better one counts");
        remove(tea);
        remove(small);

        // Blades: the planter is somebody who is not there.
        var bamboo = new BlockPos(0, ground, 0);
        server.runOnServer(s -> Garden.plant(s.overworld(), bamboo, Plant.SWORD_BAMBOO, SpiritTree.of(PlantStage.ANCIENT, 11), new java.util.UUID(1, 2)));
        settle(bamboo, PlantStage.ANCIENT);
        stand(20.5, ground, 0.5, 0.5, ground + 4, 0.5);
        String still = ",NoAI:1b,PersistenceRequired:1b";
        server.runCommand("summon iron_golem 9 " + ground + " 1 {Tags:[golem]" + still + "}");
        server.runCommand("summon villager 9 " + ground + " 3 {Tags:[villager]" + still + "}");
        server.runCommand("summon cow 9 " + ground + " -1 {Tags:[cow]" + still + "}");
        server.runCommand("summon enderman 9 " + ground + " -3 {Tags:[neutral]" + still + "}");
        server.runCommand("summon wolf 9 " + ground + " -5 {Tags:[wolf]" + still + "}");
        server.runOnServer(s -> { for (var e : s.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.animal.wolf.Wolf wolf) wolf.tame(player(s)); });
        float golem = health("golem"), villager = health("villager"), cow = health("cow"), neutral = health("neutral"), wolf = health("wolf");
        server.runCommand("summon ravager 10 " + ground + " 0 {Tags:[ravager]" + still + ",attributes:[{id:\"minecraft:max_health\",base:500}],Health:500f}");
        // Under the ground, out of sight.
        server.runCommand("fill 4 " + (ground - 3) + " 4 6 " + (ground - 1) + " 6 stone");
        server.runCommand("fill 5 " + (ground - 3) + " 5 5 " + (ground - 2) + " 5 air");
        server.runCommand("summon husk 5.5 " + (ground - 3) + " 5.5 {Tags:[buried]" + still + "}");
        context.waitTicks(10);
        float buried = health("buried");
        float before = health("ravager");
        context.waitTicks(100);
        float lost = before - health("ravager");
        check(lost >= 40 && lost <= 60, "blades take 10 a second, without anybody online who planted it (" + lost + " in five seconds)");
        picture("blades");
        check(health("golem") == golem && health("villager") == villager && health("cow") == cow && health("neutral") == neutral && health("wolf") == wolf, "golems, villagers, cattle, endermen in peace and pets are left alone");
        check(buried > 0 && health("buried") == buried, "and so is what cannot be seen");
        server.runCommand("tp @e[tag=ravager] 18.5 " + ground + " 0.5");
        context.waitTicks(25);
        float far = health("ravager");
        context.waitTicks(40);
        check(health("ravager") == far, "nor does anything happen eighteen blocks away");
        server.runCommand("kill @e[type=!player]");
        remove(bamboo);

        // Healing.
        var first = plant(Plant.MOON_LOTUS, 0, 0, PlantStage.ANCIENT, 11);
        var second = plant(Plant.MOON_LOTUS, 0, 26, PlantStage.GREAT, 12);
        settle(first, PlantStage.ANCIENT);
        settle(second, PlantStage.GREAT);
        server.runCommand("gamerule natural_health_regeneration false");
        server.runCommand("gamemode survival @p");
        server.runCommand("effect clear @p");
        stand(9.5, ground, 0.5, 0.5, ground + 4, 0.5);
        server.runCommand("summon wolf 8 " + ground + " 3 {Tags:[wolf]" + still + "}");
        server.runOnServer(s -> {
            for (var e : s.overworld().getAllEntities()) if (e instanceof net.minecraft.world.entity.animal.wolf.Wolf pet) { pet.tame(player(s)); pet.setHealth(4); }
            player(s).setHealth(2);
            player(s).addEffect(new MobEffectInstance(MobEffects.POISON, 2000));
            player(s).addEffect(new MobEffectInstance(MobEffects.SPEED, 2000));
        });
        context.waitTicks(100);
        float healed = server.computeOnServer(s -> player(s).getHealth());
        check(healed >= 9 && healed <= 13, "a lotus heals two a second (" + healed + " after five)");
        check(server.computeOnServer(s -> !player(s).hasEffect(MobEffects.POISON) && player(s).hasEffect(MobEffects.SPEED)), "takes what harms and leaves what helps");
        check(health("wolf") > 8, "pets as well (" + health("wolf") + ")");
        stand(7.5, ground, 13.5, 0.5, ground + 4, 0.5);
        server.runOnServer(s -> player(s).setHealth(2));
        context.waitTicks(100);
        healed = server.computeOnServer(s -> player(s).getHealth());
        check(healed >= 2 && healed <= 13, "two of them do not add up (" + healed + ")");
        server.runCommand("kill @e[type=!player]");
        remove(first);
        remove(second);

        // Peace.
        var maple = plant(Plant.EMBER_MAPLE, 0, 0, PlantStage.ANCIENT, 11);
        settle(maple, PlantStage.ANCIENT);
        check(server.computeOnServer(s -> {
            var zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.NATURAL);
            var cattle = net.minecraft.world.entity.EntityTypes.COW.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.NATURAL);
            zombie.setPos(20, ground, 5);
            cattle.setPos(20, ground, 5);
            boolean barred = PlantArts.barsSpawning(zombie), welcome = !PlantArts.barsSpawning(cattle);
            zombie.setPos(26, ground, 0);
            return barred && welcome && !PlantArts.barsSpawning(zombie);
        }), "no monster appears within 24 blocks of a maple; cattle do");
        server.runCommand("effect clear @p");
        stand(4.5, ground, 4.5, 0.5, ground + 8, 0.5);
        context.waitTicks(50);
        check(!server.computeOnServer(s -> player(s).hasEffect(MobEffects.FIRE_RESISTANCE)), "one has to stay a while under it");
        context.waitTicks(80);
        check(server.computeOnServer(s -> player(s).hasEffect(MobEffects.FIRE_RESISTANCE) && player(s).getEffect(MobEffects.FIRE_RESISTANCE).getDuration() > 11000), "and then resists fire for ten minutes");
        picture("under-maple");
        remove(maple);

        // Fruit.
        var ginseng = plant(Plant.GINSENG_TREE, 0, 0, PlantStage.ANCIENT, 11);
        settle(ginseng, PlantStage.ANCIENT);
        server.runOnServer(s -> root(s, ginseng).ripen(20L * Plant.GINSENG_TREE.period));
        context.waitTicks(200);
        var hanging = fruit(ginseng);
        check(hanging.size() == 8 && server.computeOnServer(s -> root(s, ginseng).harvest().stock()) == 8, "eight fruits hang in the tree, never more (" + hanging.size() + ")");
        server.runCommand("clear @p");
        var low = hanging.stream().min(java.util.Comparator.comparingInt(BlockPos::getY)).orElseThrow();
        check(low.getY() - ground <= 5, "the lowest within reach from the ground (" + (low.getY() - ground) + ")");
        stand(low.getX() + 1.5, ground, low.getZ() + 0.5, low.getX() + 0.5, low.getY(), low.getZ() + 0.5);
        use(low, ItemStack.EMPTY);
        check(carried(GardenContent.FRUIT) == 1, "a hand picks one");
        var next = hanging.stream().filter(p -> !p.equals(low)).findFirst().orElseThrow();
        server.runOnServer(s -> player(s).gameMode.destroyBlock(next));
        context.waitTicks(5);
        check(carried(GardenContent.FRUIT) == 1 && server.computeOnServer(s -> s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.ITEM, e -> e.getItem().is(GardenContent.FRUIT)).isEmpty() && s.overworld().getBlockState(next).isAir()), "one that is knocked off is gone");
        context.waitTicks(40);
        check(fruit(ginseng).size() == 6 && server.computeOnServer(s -> root(s, ginseng).harvest().stock()) == 6, "the tree knows that both are gone");
        remove(ginseng);
        check(fruit(ginseng).isEmpty(), "and takes the rest with it when it falls");
        server.runCommand("effect clear @p");
        server.runOnServer(s -> {
            player(s).setHealth(3);
            player(s).getFoodData().setFoodLevel(6);
            new ItemStack(GardenContent.FRUIT).finishUsingItem(s.overworld(), player(s));
        });
        context.waitTicks(3);
        check(server.computeOnServer(s -> player(s).getHealth() == player(s).getMaxHealth() && player(s).getAbsorptionAmount() == 20), "a fruit restores all health and adds a shield of 20 ("
            + server.computeOnServer(s -> player(s).getHealth() + ", " + player(s).getAbsorptionAmount() + ", food " + player(s).getFoodData().getFoodLevel()) + ")");
        server.runCommand("effect clear @p");
    }

    private int carried(net.minecraft.world.item.Item item) { return server.computeOnServer(s -> player(s).getInventory().countItem(item)); }

    private List<BlockPos> fruit(BlockPos root) {
        return server.computeOnServer(s -> {
            var all = new java.util.ArrayList<BlockPos>();
            for (BlockPos pos : BlockPos.betweenClosed(root.offset(-20, 0, -20), root.offset(20, 30, 20))) if (s.overworld().getBlockState(pos).is(GardenContent.FRUIT_BLOCK)) all.add(pos.immutable());
            return all;
        });
    }

    /** What five seconds of meditation bring. */
    private double meditated() {
        server.runOnServer(s -> Meditation.toggle(player(s)));
        context.waitTicks(10);
        int before = server.computeOnServer(s -> Cultivations.progress(player(s)).cultivation());
        context.waitTicks(200);
        int after = server.computeOnServer(s -> Cultivations.progress(player(s)).cultivation());
        server.runOnServer(s -> Meditation.toggle(player(s)));
        context.waitTicks(5);
        return after - before;
    }

    // --- feeding, picking, finding

    private void feed() {
        var pos = plant(Plant.MOON_LOTUS, 0, 0, PlantStage.SEED, 11);
        stand(3.5, ground, 0.5, 0.5, ground, 0.5);
        context.waitTicks(5);
        long before = server.computeOnServer(s -> root(s, pos).growth().grown());
        use(pos, new ItemStack(ArrayContent.STONES.get(SpiritStone.LOW), 2));
        long gained = server.computeOnServer(s -> root(s, pos).growth().grown()) - before;
        check(gained >= 6000 && gained < 6100 && carried(ArrayContent.STONES.get(SpiritStone.LOW)) + server.computeOnServer(s -> player(s).isCreative() ? 0 : 1) >= 1, "a low stone is worth five minutes (" + gained + ")");
        use(pos, new ItemStack(ArrayContent.STONES.get(SpiritStone.IMMORTAL)));
        check(server.computeOnServer(s -> root(s, pos).growth().grown()) - before < 6200, "an immortal stone is refused");
        server.runOnServer(s -> {
            var vase = TreasureItem.stack(Treasure.VASE, 1);
            player(s).setItemInHand(InteractionHand.MAIN_HAND, vase);
            player(s).gameMode.useItem(player(s), player(s).level(), vase, InteractionHand.MAIN_HAND);
        });
        context.waitTicks(2);
        gained = server.computeOnServer(s -> root(s, pos).growth().grown()) - before;
        check(gained >= 7200 && gained < 7400, "the vase gives another minute (" + gained + ")");
        server.runCommand("gamemode survival @p");
        use(pos, InnerCoreItem.stack(Element.FIRE, 5, 1));
        check(server.computeOnServer(s -> root(s, pos).growth().stage()) == PlantStage.SEEDLING && carried(BeastContent.CORE) == 0, "a core of another element lifts it one stage and is used up");
        use(pos, InnerCoreItem.stack(Element.WATER, 1, 1));
        check(server.computeOnServer(s -> root(s, pos).growth().stage()) == PlantStage.GREAT, "one of its own two");
        use(pos, InnerCoreItem.stack(Element.WATER, 1, 1));
        check(server.computeOnServer(s -> root(s, pos).growth().stage()) == PlantStage.ANCIENT, "until it towers");
        settle(pos, PlantStage.ANCIENT);
        server.runCommand("clear @p");
        use(pos, new ItemStack(ArrayContent.STONES.get(SpiritStone.LOW)));
        check(carried(ArrayContent.STONES.get(SpiritStone.LOW)) == 1, "and then it takes no more");
        server.runCommand("clear @p");
        context.waitTicks(25);

        // Dew.
        server.runOnServer(s -> root(s, pos).ripen(Plant.MOON_LOTUS.period));
        context.waitTicks(30);
        check(server.computeOnServer(s -> root(s, pos).harvest().stock()) == 0, "no dew falls by day");
        server.runCommand("time set midnight");
        context.waitTicks(90);
        check(server.computeOnServer(s -> root(s, pos).harvest().stock()) == 4, "but at night");
        use(pos, ItemStack.EMPTY);
        check(carried(GardenContent.DEW) == 4 && server.computeOnServer(s -> root(s, pos).harvest().stock()) == 0, "one touch gathers all of it");
        check(server.computeOnServer(s -> {
            var root = root(s, pos);
            root.ripen(Plant.MOON_LOTUS.period);
            var copy = (SpiritRootBlockEntity) net.minecraft.world.level.block.entity.BlockEntity.loadStatic(root.getBlockPos(), root.getBlockState(), root.saveWithFullMetadata(s.registryAccess()), s.registryAccess());
            return copy != null && copy.harvest().equals(root.harvest()) && copy.open() == root.open() && copy.open() && copy.growth().at(root.growth().seen()).equals(root.growth());
        }), "saving keeps the harvest and the open flower");
        server.runCommand("time set noon");
        remove(pos);
        server.runCommand("clear @p");

        var tea = plant(Plant.TEA_TREE, 0, 0, PlantStage.ANCIENT, 11);
        settle(tea, PlantStage.ANCIENT);
        server.runOnServer(s -> root(s, tea).ripen(100L * Plant.TEA_TREE.period));
        context.waitTicks(25);
        // Any part of it will do.
        use(tea.above(), ItemStack.EMPTY);
        check(carried(GardenContent.TEA_LEAF) == 32, "a tea tree keeps 32 leaves for whoever comes back (" + carried(GardenContent.TEA_LEAF) + ")");
        server.runOnServer(s -> root(s, tea).ripen(Plant.TEA_TREE.period));
        context.waitTicks(25);
        server.runOnServer(s -> s.overworld().destroyBlock(tea, false));
        context.waitTicks(5);
        check(server.computeOnServer(s -> s.overworld().getEntities(net.minecraft.world.entity.EntityTypes.ITEM, e -> e.getItem().is(GardenContent.TEA_LEAF)).stream().mapToInt(e -> e.getItem().getCount()).sum()) == 4, "what was ripe drops when it is dug up");
        context.waitTicks(40);
        server.runCommand("kill @e[type=item]");

        // Where they can be planted.
        server.runCommand("setblock 5 " + (ground - 1) + " 0 grass_block");
        String[] why = server.computeOnServer(s -> {
            var level = s.overworld();
            return new String[] {String.valueOf(GardenContent.SEEDS.get(Plant.MOON_LOTUS).useOn(new net.minecraft.world.item.context.UseOnContext(level, player(s), InteractionHand.MAIN_HAND, new ItemStack(GardenContent.SEEDS.get(Plant.MOON_LOTUS)),
                new BlockHitResult(Vec3.atCenterOf(new BlockPos(5, ground - 1, 0)), Direction.UP, new BlockPos(5, ground - 1, 0), false)))), String.valueOf(level.getBlockState(new BlockPos(5, ground, 0)).isAir())};
        });
        check(why[1].equals("true"), "a lotus does not grow on land (" + why[0] + ")");
        server.runCommand("setblock 5 " + (ground - 1) + " 0 water");
        stand(3.5, ground, 0.5, 5.5, ground - 0.2, 0.5);
        server.runCommand("item replace entity @p weapon.mainhand with cultivation:moon_lotus_seed");
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(server.computeOnServer(s -> root(s, new BlockPos(5, ground, 0)) != null && root(s, new BlockPos(5, ground, 0)).plant() == Plant.MOON_LOTUS) && carried(GardenContent.SEEDS.get(Plant.MOON_LOTUS)) == 0, "it is put on the water with a click");

        // Seeds.
        check(server.computeOnServer(s -> {
            var level = s.overworld();
            int fish = 0, beast = 0;
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, new ItemStack(net.minecraft.world.item.Items.FISHING_ROD)).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.FISHING);
            var table = s.reloadableRegistries().getLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.FISHING);
            for (int i = 0; i < 5000; i++) for (var stack : table.getRandomItems(params)) if (stack.is(GardenContent.SEEDS.get(Plant.MOON_LOTUS))) fish++;
            var chest = new net.minecraft.world.level.storage.loot.LootParams.Builder(level).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO).create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            int fortress = 0;
            var bridge = s.reloadableRegistries().getLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.NETHER_BRIDGE);
            for (int i = 0; i < 2000; i++) for (var stack : bridge.getRandomItems(chest)) if (stack.is(GardenContent.SEEDS.get(Plant.EMBER_MAPLE))) fortress++;
            for (int i = 0; i < 2000; i++) if (SeedSources.fromBeast(dev.alan.cultivation.beast.BeastKind.FLAME_FOX, 5, level.getRandom()).is(GardenContent.SEEDS.get(Plant.EMBER_MAPLE))) beast++;
            System.out.println("[garden] seeds: " + fish + " of 5000 catches, " + fortress + " of 2000 chests, " + beast + " of 2000 foxes");
            return fish > 60 && fish < 145 && fortress > 230 && fortress < 375 && beast > 600 && beast < 800;
        }), "seeds are fished, found and won as often as they should be");
    }

    // --- tea

    private boolean has(Tea tea) { return server.computeOnServer(s -> tea.works(player(s))); }
    private void drink(Tea tea) {
        server.runOnServer(s -> new ItemStack(GardenContent.TEAS.get(tea)).finishUsingItem(s.overworld(), player(s)));
        context.waitTicks(3);
    }

    private void tea() {
        // Every recipe, and only with water in the bottle.
        for (Tea tea : Tea.values()) {
            var extra = switch (tea) {
                case CLEAR -> new ItemStack(GardenContent.DEW);
                case SIGHT -> new ItemStack(AlchemyContent.HERBS.get(Herb.SPIRIT_GRASS));
                case LIGHT -> new ItemStack(net.minecraft.world.item.Items.FEATHER);
                case INSIGHT -> new ItemStack(ArrayContent.STONES.get(SpiritStone.HIGH));
                case DRUNKEN -> new ItemStack(net.minecraft.world.item.Items.HONEY_BOTTLE);
            };
            check(server.computeOnServer(s -> {
                var leaf = new ItemStack(GardenContent.TEA_LEAF);
                var made = craft(s, List.of(leaf, leaf, net.minecraft.world.item.alchemy.PotionContents.createItemStack(net.minecraft.world.item.Items.POTION, net.minecraft.world.item.alchemy.Potions.WATER), extra));
                var wrong = craft(s, List.of(leaf, leaf, net.minecraft.world.item.alchemy.PotionContents.createItemStack(net.minecraft.world.item.Items.POTION, net.minecraft.world.item.alchemy.Potions.HEALING), extra));
                return made.is(GardenContent.TEAS.get(tea)) && made.getCount() == 3 && wrong.isEmpty();
            }), "three cups of " + tea.key());
        }

        // Drunk like any other drink.
        server.runCommand("gamemode survival @p");
        server.runCommand("item replace entity @p weapon.mainhand with cultivation:clear_tea 2");
        context.waitTicks(5);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(32);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        check(has(Tea.CLEAR), "a cup is drunk by holding the button");
        server.runCommand("clear @p");
        server.runCommand("effect give @p poison 60");
        server.runCommand("effect give @p speed 60");
        context.waitTicks(3);
        check(server.computeOnServer(s -> !player(s).hasEffect(MobEffects.POISON) && player(s).hasEffect(MobEffects.SPEED)), "with clear heart tea poison does not take hold, speed does");
        for (Tea tea : Tea.values()) {
            drink(tea);
            int works = 0;
            for (Tea other : Tea.values()) if (has(other)) works++;
            check(works == 1 && has(tea), "after " + tea.key() + " there is only that one");
        }
        check(server.computeOnServer(s -> player(s).getAttachedOrElse(GardenContent.RECORD, GardenRecord.NONE).teas().size()) == 5, "all five have been tasted");
        server.runCommand("effect give @p poison 5");
        context.waitTicks(3);
        check(server.computeOnServer(s -> player(s).hasEffect(MobEffects.POISON)), "poison works again without it");
        drink(Tea.CLEAR);
        check(!server.computeOnServer(s -> player(s).hasEffect(MobEffects.POISON)), "and is gone with a sip");

        // Insight.
        server.runCommand("execute as @p run cultivation path cultivation:spell");
        drink(Tea.INSIGHT);
        check(practised(60) == 90, "insight tea makes 90 out of 60 (" + practised(60) + ")");
        check(Math.abs(practised(1) - 1.5) <= 0.5, "and something out of single points");
        drink(Tea.CLEAR);
        check(practised(60) == 60, "nothing without it");

        // Light.
        server.runCommand("gamemode survival @p");
        drink(Tea.LIGHT);
        check(Math.abs(server.computeOnServer(s -> player(s).getAttributeValue(Attributes.STEP_HEIGHT)) - 2) < 0.01, "two blocks are one step");
        server.runCommand("fill -4 " + (ground - 3) + " 4 4 " + (ground - 1) + " 16 water");
        stand(0.5, ground + 0.2, 6.5, 0.5, ground + 1, 20);
        context.waitTicks(15);
        double height = server.computeOnServer(s -> player(s).getY());
        context.getInput().holdKeyFor(options -> options.keyUp, 20);
        check(Math.abs(height - ground) < 0.35 && Math.abs(server.computeOnServer(s -> player(s).getY()) - ground) < 0.35 && server.computeOnServer(s -> player(s).getZ()) > 8, "water carries (" + (height - ground) + ", " + server.computeOnServer(s -> player(s).position()) + ")");
        picture("on-water");
        context.getInput().holdKeyFor(options -> options.keyShift, 25);
        check(server.computeOnServer(s -> player(s).getY()) < ground - 0.5, "until one sneaks (" + (server.computeOnServer(s -> player(s).getY()) - ground) + ")");
        server.runCommand("fill -4 " + (ground - 3) + " 4 4 " + (ground - 1) + " 16 grass_block");
        server.runCommand("fill -2 " + ground + " 10 2 " + (ground + 1) + " 12 stone");
        stand(0.5, ground, 7.5, 0.5, ground + 1.6, 20);
        context.waitTicks(5);
        context.getInput().holdKeyFor(options -> options.keyUp, 14);
        check(server.computeOnServer(s -> player(s).getY()) - ground > 1.9, "and a wall of two blocks is a stair (" + (server.computeOnServer(s -> player(s).getY()) - ground) + ")");
        server.runCommand("fill -2 " + ground + " 10 2 " + (ground + 1) + " 12 air");

        // Sight.
        server.runCommand("effect clear @p");
        stand(0.5, ground, 0.5, 0.5, ground + 1.6, 20);
        server.runCommand("fill -6 " + ground + " 6 6 " + (ground + 5) + " 6 stone");
        server.runCommand("setblock -2 " + ground + " 10 chest");
        server.runCommand("setblock 0 " + ground + " 10 barrel");
        server.runCommand("setblock 3 " + (ground + 1) + " 10 cultivation:mid_grade_spirit_stone_ore");
        server.runCommand("setblock 0 " + ground + " 27 chest");
        server.runCommand("summon cultivation:flame_fox 5 " + ground + " 12 {NoAI:1b,PersistenceRequired:1b}");
        context.waitTicks(15);
        check(context.computeOnClient(mc -> TeaSenses.chests().isEmpty() && TeaSenses.ores().isEmpty()), "without the tea a wall is a wall");
        picture("sight-without");
        drink(Tea.SIGHT);
        context.waitTicks(15);
        check(context.computeOnClient(mc -> TeaSenses.chests().size() == 2 && TeaSenses.ores().size() == 1), "with it two chests and one ore show (" + context.computeOnClient(mc -> TeaSenses.chests() + " " + TeaSenses.ores()) + ")");
        check(context.computeOnClient(mc -> {
            for (var entity : mc.level.entitiesForRendering()) if (entity instanceof dev.alan.cultivation.beast.Beast beast) return dev.alan.cultivation.client.SoulSight.color(beast) != 0;
            return false;
        }), "and so does the beast");
        picture("sight-with");
        server.runCommand("kill @e[type=!player]");
        server.runCommand("fill -6 " + ground + " 6 6 " + (ground + 5) + " 27 air");

        // Drunken: next to the size another art has given.
        var other = dev.alan.cultivation.CultivationMod.id("test_size");
        server.runCommand("effect clear @p");
        double plain = server.computeOnServer(s -> player(s).getAttributeValue(Attributes.SCALE));
        server.runOnServer(s -> player(s).getAttribute(Attributes.SCALE).addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(other, 1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE)));
        drink(Tea.DRUNKEN);
        context.waitTicks(20);
        double size = server.computeOnServer(s -> player(s).getAttributeValue(Attributes.SCALE));
        check(Math.abs(size / (plain + 1) - 1) > 0.2, "drunken tea makes a giant larger or smaller as well (" + size + ")");
        context.waitTicks(40);
        int flowers = flowers();
        check(flowers > 0, "flowers in the footsteps: " + flowers);
        context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        picture("drunken");
        context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        drink(Tea.CLEAR);
        check(server.computeOnServer(s -> player(s).getAttributeValue(Attributes.SCALE)) == plain + 1, "afterwards the giant is a giant again");
        server.runOnServer(s -> player(s).getAttribute(Attributes.SCALE).removeModifier(other));
        check(server.computeOnServer(s -> player(s).getAttributeValue(Attributes.SCALE)) == plain, "and then as tall as before");
        context.waitTicks(215);
        check(flowers() == 0, "the flowers are gone");

        // For a guest.
        check(server.computeOnServer(s -> {
            var guest = net.fabricmc.fabric.api.entity.FakePlayer.get(s.overworld());
            var cup = new ItemStack(GardenContent.TEAS.get(Tea.LIGHT), 2);
            cup.interactLivingEntity(player(s), guest, InteractionHand.MAIN_HAND);
            return Tea.LIGHT.works(guest) && !Tea.LIGHT.works(player(s)) && cup.getCount() == 1;
        }), "a cup can be served to somebody else");
        server.runCommand("effect clear @p");
    }

    private int flowers() { return server.computeOnServer(s -> {
        int all = 0;
        for (BlockPos pos : BlockPos.betweenClosed(player(s).blockPosition().offset(-8, -3, -8), player(s).blockPosition().offset(8, 3, 8))) if (s.overworld().getBlockState(pos).is(net.minecraft.tags.BlockTags.FLOWERS)) all++;
        return all;
    }); }

    private int practised(int amount) {
        return server.computeOnServer(s -> {
            Cultivations.update(player(s), p -> dev.alan.cultivation.PathProgress.START);
            Cultivations.practise(player(s), amount, 0);
            return Cultivations.progress(player(s)).cultivation();
        });
    }

    private static ItemStack craft(MinecraftServer s, List<ItemStack> things) {
        var input = net.minecraft.world.item.crafting.CraftingInput.of(2, 2, things);
        return s.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, s.overworld()).map(r -> r.value().assemble(input)).orElse(ItemStack.EMPTY);
    }
}
