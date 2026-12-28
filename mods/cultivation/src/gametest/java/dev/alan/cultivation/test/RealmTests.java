package dev.alan.cultivation.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.CauldronSkills;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.KingRules;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.client.CultivationClient;
import dev.alan.cultivation.client.GateScreen;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.secret.GalleryRules;
import dev.alan.cultivation.secret.GateCoreBlock;
import dev.alan.cultivation.secret.GateCoreBlockEntity;
import dev.alan.cultivation.secret.Isle;
import dev.alan.cultivation.secret.RealmTerrain;
import dev.alan.cultivation.secret.SecretContent;
import dev.alan.cultivation.secret.SecretRealm;
import dev.alan.cultivation.secret.SecretRealms;
import dev.alan.cultivation.secret.Trial;
import dev.alan.cultivation.soul.SoulKind;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The secret realms: their gates, islands, trials and kings. */
final class RealmTests {
    private final ClientGameTestContext context;
    private final List<String> failures;
    private TestServerContext server;
    /** The step under the doorway of the gate; its core is four blocks above. */
    private static final BlockPos BASE = new BlockPos(0, 120, -6), CORE = BASE.above(4);

    RealmTests(ClientGameTestContext context, List<String> failures) {
        this.context = context;
        this.failures = failures;
    }

    private void check(boolean ok, String what) {
        if (!ok) failures.add(what);
        System.out.println((ok ? "[cultivation] ok: " : "[cultivation] FAILED: ") + what);
    }

    private static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }

    void run() {
        TestWorldSave save;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            for (String command : new String[] {"gamerule spawn_mobs false", "gamerule advance_time false", "gamerule immediate_respawn true", "gamerule natural_health_regeneration false",
                "time set noon", "weather clear", "gamemode survival @p", "setworldspawn 0 120 8", "fill -24 119 -24 24 119 24 minecraft:grass_block"}) server.runCommand(command);
            home();
            raising();
            opening();
            staying();
            away();
            dying();
            moving();
            king();
            crowd();
            seeds();
            gallery();
            thunder();
            stele();
            slip();
            bodies();
            open(Element.WATER, 2, Trial.STELE);
            enter();
            tp(world(r -> r.terrain().throne).above(3), 0, 0);
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            check(inRealm() && server.computeOnServer(s -> player(s).position().distanceTo(Vec3.atBottomCenterOf(realm(s).world(realm(s).terrain().throne)))) < 12, "whoever logs out in a realm is still there afterwards");
            context.waitTicks(20);
            check(beasts(b -> b.isKing() ? 1 : 0) == 1, "and there is one king, not two");
            // As if somebody else had opened the gate again in the meantime.
            server.runOnServer(s -> {
                var core = core(s);
                var player = player(s);
                SecretRealms.renew(s, core, 5, Element.EARTH, 1, Trial.GALLERY);
                SecretRealms.joined(player);
            });
            context.waitTicks(5);
            check(!inRealm() && at().distanceTo(Vec3.atCenterOf(BASE)) < 8, "whose realm was replaced meanwhile wakes up beside the gate (" + at() + ")");
            built();
            landscapes();
        }
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).create()) {
            server = world.getServer();
            nature();
        }
    }

    // --- shorthands

    private void home() { overworld(new Vec3(0.5, 120, 2.5), 180, 0); }

    private void overworld(Vec3 at, float yaw, float pitch) {
        server.runCommand("execute in minecraft:overworld run tp @p " + at.x + " " + at.y + " " + at.z + " " + yaw + " " + pitch);
        context.waitTicks(10);
    }

    /** Inside the realm that is being tested. */
    private void tp(BlockPos at, float yaw, float pitch) { tp(Vec3.atBottomCenterOf(at), yaw, pitch); }
    private void tp(Vec3 at, float yaw, float pitch) {
        server.runCommand("execute in cultivation:secret_realm run tp @p " + at.x + " " + at.y + " " + at.z + " " + yaw + " " + pitch);
        context.waitTicks(3);
    }

    private static GateCoreBlockEntity core(MinecraftServer s) { return (GateCoreBlockEntity) s.overworld().getBlockEntity(CORE); }
    private static SecretRealm realm(MinecraftServer s) { return SecretRealms.realm(s, 0); }
    private static ServerLevel land(MinecraftServer s) { return s.getLevel(SecretRealms.DIMENSION); }
    private boolean inRealm() { return server.computeOnServer(s -> SecretRealms.in(player(s).level())); }
    private Vec3 at() { return server.computeOnServer(s -> player(s).position()); }
    private float health() { return server.computeOnServer(s -> player(s).getHealth()); }
    private void set(String what) { server.runCommand("execute as @p at @s run cultivation " + what); }
    private BlockPos world(Function<SecretRealm, BlockPos> place) { return server.computeOnServer(s -> realm(s).world(place.apply(realm(s)))); }

    private int beasts(ToIntFunction<Beast> count) {
        return server.computeOnServer(s -> {
            int sum = 0;
            for (var entity : land(s).getAllEntities()) if (entity instanceof Beast beast && beast.isAlive()) sum += count.applyAsInt(beast);
            return sum;
        });
    }

    private int carried(net.minecraft.world.item.Item item) { return server.computeOnServer(s -> player(s).getInventory().countItem(item)); }

    /** Waits until the realm behind the gate is ready. */
    private void built() {
        int waited = 0;
        while (!server.computeOnServer(s -> realm(s).built()) && waited++ < 200) context.waitTicks(2);
        check(waited < 200, "the realm takes shape");
    }

    /** Puts the player on a new spirit pet, or takes all of them away. */
    private void pet(boolean ride) {
        server.runOnServer(s -> {
            var player = player(s);
            Pets.stow(player);
            player.setAttached(dev.alan.cultivation.pet.PetContent.ROSTER, dev.alan.cultivation.pet.PetRoster.EMPTY);
            if (!ride) return;
            Pets.add(player, BeastKind.GOLDREND_WOLF, 1, 30);
            Pets.order(player, dev.alan.cultivation.pet.PetOrder.CALL, null, "");
            player.startRiding(Pets.body(player));
        });
        context.waitTicks(5);
    }

    private boolean petted() { return server.computeOnServer(s -> Pets.body(player(s)) != null); }

    private void open(Element element, int grade, Trial trial) {
        server.runOnServer(s -> SecretRealms.renew(s, core(s), 7 + element.ordinal(), element, grade, trial));
        built();
    }

    private void enter() {
        overworld(Vec3.atBottomCenterOf(BASE.above()), 180, 0);
        context.waitTicks(10);
        check(inRealm(), "the vortex leads into the realm");
    }

    private void leave() {
        tp(world(r -> r.terrain().gate).above(), 0, 0);
        context.waitTicks(15);
        check(!inRealm() && at().distanceTo(Vec3.atCenterOf(BASE)) < 8, "the gate inside leads back beside the one outside (" + at() + ")");
    }

    private void click(BlockPos pos) {
        server.runOnServer(s -> {
            var player = player(s);
            player.gameMode.useItemOn(player, player.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
        });
        context.waitTicks(4);
    }

    private void button(String key) {
        context.runOnClient(mc -> {
            for (var child : mc.gui.screen().children()) if (child instanceof Button button && button.active && button.getMessage().getString().equals(net.minecraft.network.chat.Component.translatable(key, dev.alan.cultivation.beast.BeastGrade.name(3)).getString()))
                button.onPress(new net.minecraft.client.input.MouseButtonEvent(0, 0, new net.minecraft.client.input.MouseButtonInfo(0, 0)));
        });
        context.waitTicks(3);
    }

    // --- the gate

    private void raising() {
        server.runCommand("item replace entity @p weapon.mainhand with cultivation:gate_core");
        server.runCommand("setblock 1 124 -6 minecraft:stone");
        overworld(new Vec3(0.5, 120, -4.5), 180, 50);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(1, 124, -6)).is(Blocks.STONE) && SecretRealms.nearestCore(s.overworld(), BASE, 12) == null) && carried(SecretContent.CORE_ITEM) == 1,
            "no gate where there is no room for it, and nothing is lost");
        server.runCommand("setblock 1 124 -6 minecraft:air");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        var where = server.computeOnServer(s -> { var core = SecretRealms.nearestCore(s.overworld(), BASE, 12); return core == null ? null : core.getBlockPos(); });
        check(CORE.equals(where), "the core raises a gate where it is placed (" + where + ")");
        check(carried(SecretContent.CORE_ITEM) == 0, "and is used up");
        check(server.computeOnServer(s -> s.overworld().getBlockState(BASE.offset(-2, 1, 0)).isSolid() && s.overworld().getBlockState(BASE.above()).isAir() && !core(s).getBlockState().getValue(GateCoreBlock.OPEN)), "with an empty doorway");
        server.runCommand("time set midnight");
        overworld(new Vec3(5.5, 121, 5.5), 155, -8);
        context.waitTicks(20);
        context.takeScreenshot("realm-gate-closed-night");
        server.runCommand("time set noon");
        overworld(new Vec3(0.5, 120, -2.5), 180, -45);
    }

    private void opening() {
        click(CORE);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof GateScreen), "the core opens its screen");
        context.takeScreenshot("realm-gate-screen-unopened");
        button("cultivation.gate.grade.3");
        button("cultivation.gate.open");
        built();
        context.waitTicks(5);
        check(server.computeOnServer(s -> realm(s) != null && realm(s).grade() == 3 && core(s).getBlockState().getValue(GateCoreBlock.OPEN) && core(s).getBlockState().getValue(GateCoreBlock.GRADE) == 3
            && core(s).getBlockState().getValue(GateCoreBlock.ELEMENT) == realm(s).element() && s.overworld().getBlockState(BASE.above()).is(SecretContent.VORTEX)), "it opens a realm of the chosen grade");
        long seed = server.computeOnServer(s -> realm(s).seed());
        context.takeScreenshot("realm-gate-screen-open");
        button("cultivation.gate.again");
        check(server.computeOnServer(s -> realm(s).seed()) == seed, "opening it again asks first");
        context.takeScreenshot("realm-gate-screen-warning");
        button("cultivation.gate.sure");
        check(server.computeOnServer(s -> realm(s).seed() != seed && realm(s).index() == 0 && realm(s).age() == 2), "and then replaces the realm");
        context.setScreen(() -> null);
        built();
        open(Element.METAL, 3, Trial.THUNDER);
        for (String time : new String[] {"noon", "midnight"}) {
            server.runCommand("time set " + time);
            overworld(new Vec3(5.5, 121, 5.5), 155, -8);
            context.waitTicks(20);
            context.takeScreenshot("realm-gate-open-" + time);
        }
        server.runCommand("time set noon");
    }

    private void staying() {
        set("path cultivation:sword");
        set("realm 1");
        enter();
        check(at().distanceTo(Vec3.atBottomCenterOf(world(r -> r.terrain().arrival))) < 1.5, "one arrives at its entrance (" + at() + ")");
        int count = beasts(b -> b.isKing() ? 0 : 1);
        int lairs = server.computeOnServer(s -> realm(s).terrain().lairs.size());
        check(count == lairs && count >= 8, "a beast in every lair (" + count + " of " + lairs + ")");
        check(beasts(b -> b.grade() == 3 && (b.isKing() || b.isPersistenceRequired()) ? 1 : 0) == beasts(b -> 1), "all of the same grade, and none of them leaves");
        int own = beasts(b -> !b.isKing() && b.kind() == BeastKind.of(Element.METAL) ? 1 : 0);
        check(own * 2 > count, "most of them of its element (" + own + ")");
        set("progress 5000");
        check(!server.computeOnServer(s -> Tribulations.start(player(s))), "no tribulation in there");
        long seed = server.computeOnServer(s -> realm(s).seed());
        check(!server.computeOnServer(s -> SecretRealms.open(player(s), core(s), 1, null, null)) && server.computeOnServer(s -> realm(s).seed()) == seed, "nobody replaces it while someone is inside");
        check(!server.computeOnServer(s -> PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(s.overworld(), player(s), CORE, core(s).getBlockState(), core(s))), "or takes the gate away");
        // Things wait.
        var ground = world(r -> r.terrain().arrival);
        server.runCommand("execute in cultivation:secret_realm run summon minecraft:item " + (ground.getX() + 4) + " " + ground.getY() + " " + ground.getZ() + " {Item:{id:\"minecraft:diamond\",count:1},Age:5995s,PickupDelay:1000s}");
        server.runCommand("execute in cultivation:secret_realm run summon minecraft:item " + ground.getX() + " 38 " + ground.getZ() + " {Item:{id:\"minecraft:emerald\",count:1},PickupDelay:32767s}");
        context.waitTicks(20);
        check(lying(Items.DIAMOND) == 1, "nothing on the ground is thrown away");
        check(server.computeOnServer(s -> land(s).getEntities(EntityTypes.ITEM, e -> e.getItem().is(Items.EMERALD) && e.getY() > SecretRealms.ABYSS && e.fireImmune()).size()) == 1, "what falls into the void lands at the entrance, and nothing burns");
        float before = health();
        tp(new Vec3(ground.getX() + 60, 50, ground.getZ() + 60), 0, 0);
        context.waitTicks(40);
        check(inRealm() && at().distanceTo(Vec3.atBottomCenterOf(ground)) < 2 && health() == before, "and so does whoever falls, unhurt (" + at() + ")");
        server.runCommand("execute in cultivation:secret_realm run kill @e[type=minecraft:item]");
    }

    /** Walks over to everything of a kind that lies around. */
    private void collect(net.minecraft.world.item.Item what) {
        for (int i = 0; i < 12; i++) {
            context.waitTicks(10);
            if (!server.computeOnServer(s -> {
                var item = player(s).level().getEntities(EntityTypes.ITEM, e -> e.getItem().is(what)).stream().findFirst().orElse(null);
                if (item != null) player(s).teleportTo(item.getX(), item.getY(), item.getZ());
                return item != null;
            })) return;
        }
    }

    private int lying(net.minecraft.world.item.Item item) { return server.computeOnServer(s -> land(s).getEntities(EntityTypes.ITEM, e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum()); }

    /** To the grotto and back, and what happens when the realm changes in between. */
    private void away() {
        var spot = at().add(1, 0, 1);
        tp(spot, 0, 0);
        grotto();
        check(server.computeOnServer(s -> Grottos.in(player(s).level())), "the grotto can be reached from a realm");
        check(server.computeOnServer(s -> SecretRealms.inside(s, 0).isEmpty()), "and whoever is there is not in the realm");
        grotto();
        check(inRealm() && at().distanceTo(spot) < 1.2, "the way back ends where it began (" + at() + ")");
        grotto();
        open(Element.WOOD, 3, Trial.STELE);
        grotto();
        check(!inRealm() && server.computeOnServer(s -> player(s).level() == s.overworld()) && at().distanceTo(Vec3.atCenterOf(BASE)) < 8, "unless the realm is another by then: beside the gate (" + at() + ")");
        server.computeOnServer(s -> {
            check(!Grottos.reachable(player(s), net.minecraft.core.GlobalPos.of(SecretRealms.DIMENSION, BlockPos.ZERO)), "no array leads into a realm");
            return 0;
        });
    }

    private void grotto() {
        context.waitTicks(10);
        context.getInput().pressKey(CultivationClient.GROTTO);
        context.waitTicks(20);
    }

    private void dying() {
        enter();
        server.runCommand("clear @p");
        server.runCommand("give @p minecraft:diamond 5");
        server.runCommand("kill @p");
        context.waitTicks(30);
        check(!inRealm(), "death leads out");
        // Nobody is there now, so nothing of it is loaded.
        enter();
        context.waitTicks(20);
        int there = lying(Items.DIAMOND) + carried(Items.DIAMOND);
        check(there == 5, "what one carried stays there (" + there + ")");
        collect(Items.DIAMOND);
        check(carried(Items.DIAMOND) == 5, "and can be fetched (" + carried(Items.DIAMOND) + ")");
        leave();
    }

    private void moving() {
        server.runCommand("clear @p");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:stick");
        check(server.computeOnServer(s -> core(s).getBlockState().getDestroyProgress(player(s), s.overworld(), CORE)) == 0, "only a pickaxe takes the core");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:iron_pickaxe");
        long seed = server.computeOnServer(s -> realm(s).seed());
        server.runOnServer(s -> player(s).gameMode.destroyBlock(CORE));
        context.waitTicks(4);
        int left = server.computeOnServer(s -> {
            int blocks = 0;
            for (var pos : BlockPos.betweenClosed(BASE.offset(-7, 0, -3), BASE.offset(7, 8, 3))) if (!s.overworld().getBlockState(pos).isAir()) blocks++;
            return blocks;
        });
        check(left == 0, "the whole gate goes with its core (" + left + ")");
        collect(SecretContent.CORE_ITEM);
        check(carried(SecretContent.CORE_ITEM) == 1 && carried(Items.VINE) == 0, "into one item");
        // Put up again facing another way, by hand; then back to where the tests want it.
        for (var place : new Vec3[] {new Vec3(12.5, 120, 10.5), new Vec3(0.5, 120, -4.5)}) {
            server.runOnServer(s -> {
                var inventory = player(s).getInventory();
                for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i).is(SecretContent.CORE_ITEM)) {
                    var stack = inventory.removeItemNoUpdate(i);
                    inventory.setItem(inventory.getSelectedSlot(), stack);
                }
            });
            boolean back = place.x < 1;
            overworld(place, back ? 180 : 90, 50);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(5);
            if (back) break;
            var core = server.computeOnServer(s -> SecretRealms.nearestCore(s.overworld(), player(s).blockPosition(), 12).getBlockPos());
            check(server.computeOnServer(s -> s.overworld().getBlockState(core.below(2)).is(SecretContent.VORTEX)), "placed elsewhere it is open at once");
            overworld(Vec3.atBottomCenterOf(core.below(3)), 90, 0);
            context.waitTicks(10);
            check(inRealm() && server.computeOnServer(s -> realm(s).seed()) == seed, "and leads into the same realm");
            tp(world(r -> r.terrain().gate).above(), 0, 0);
            context.waitTicks(15);
            check(!inRealm() && at().distanceTo(Vec3.atCenterOf(core)) < 8, "which leads out at the new place");
            server.runCommand("item replace entity @p weapon.mainhand with minecraft:iron_pickaxe");
            server.runOnServer(s -> player(s).gameMode.destroyBlock(core));
            collect(SecretContent.CORE_ITEM);
        }
        check(server.computeOnServer(s -> s.overworld().getBlockState(CORE).is(SecretContent.GATE_CORE)), "the gate stands where it stood");
        server.runCommand("clear @p");
    }

    // --- the king

    private Beast king(MinecraftServer s) {
        for (var entity : land(s).getAllEntities()) if (entity instanceof Beast beast && beast.isKing() && beast.isAlive()) return beast;
        return null;
    }

    private int bars() {
        return context.computeOnClient(mc -> {
            try {
                var field = net.minecraft.client.gui.components.BossHealthOverlay.class.getDeclaredField("events");
                field.setAccessible(true);
                return ((java.util.Map<?, ?>) field.get(mc.gui.hud.getBossOverlay())).size();
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    private void king() {
        open(Element.FIRE, 3, Trial.STELE);
        enter();
        server.runCommand("effect give @p minecraft:resistance infinite 4 true");
        var throne = world(r -> r.terrain().throne);
        tp(throne.offset(9, 0, 9), 135, 0);
        context.waitTicks(20);
        check(server.computeOnServer(s -> king(s) != null && king(s).kind() == BeastKind.FLAME_FOX && king(s).grade() == 3 && king(s).getMaxHealth() == 300), "the king of a grade three realm has 300 health");
        check(bars() == 1, "and a bar over it");
        check(server.computeOnServer(s -> SoulKind.boss(king(s)) && !CauldronSkills.capturable(king(s))), "it counts as a boss and cannot be captured");
        check(beasts(b -> !b.isKing() && SoulKind.boss(b) ? 1 : 0) == 0, "other beasts are no bosses");
        context.takeScreenshot("realm-king");
        server.runOnServer(s -> king(s).hurtServer(land(s), land(s).damageSources().playerAttack(player(s)), 5000));
        float left = server.computeOnServer(s -> king(s).getHealth());
        check(left == 285, "one blow takes no more than a twentieth (" + left + ")");
        server.runOnServer(s -> king(s).setHealth(140));
        context.waitTicks(5);
        check(server.computeOnServer(s -> king(s).king().enraged()), "below half its health it is enraged");
        context.takeScreenshot("realm-king-enraged");
        tp(world(r -> r.terrain().arrival), 0, 0);
        context.waitTicks(60);
        check(bars() == 0 && server.computeOnServer(s -> king(s).getHealth() == 300 && !king(s).king().enraged() && king(s).position().distanceTo(Vec3.atBottomCenterOf(throne)) < 6), "left alone it recovers on its throne");
        tp(throne.offset(9, 0, 9), 135, 0);
        server.runCommand("clear @p");
        context.waitTicks(10);
        slay();
        check(server.computeOnServer(s -> realm(s).kingDead()), "it can be slain");
        context.waitTicks(30);
        var core = BeastContent.CORE;
        check(carried(core) == 3 && lying(core) == 0, "three cores go straight to the player, and none to the ground (" + carried(core) + ", " + lying(core) + ")");
        check(carried(ArrayContent.STONES.get(SpiritStone.ofStar(3))) == 4, "with four spirit stones");
        check(bars() == 0, "the bar is gone");
        tp(world(r -> r.terrain().gate).above(), 0, 0);
        context.waitTicks(15);
        enter();
        tp(throne.offset(9, 0, 9), 135, 0);
        context.waitTicks(20);
        check(server.computeOnServer(s -> king(s) == null), "it stays dead until the gate is opened anew");
        leave();
    }

    private void slay() {
        for (int i = 0; i < 60 && server.computeOnServer(s -> king(s) != null); i++) {
            server.runOnServer(s -> {
                king(s).damageCooldownTime = 0;
                king(s).hurtServer(land(s), land(s).damageSources().playerAttack(player(s)), 5000);
            });
            context.waitTicks(1);
        }
    }

    /** Somebody who is not really there helps, and gets a share all the same. */
    private void crowd() {
        for (int grade : new int[] {2, 5}) {
            open(Element.EARTH, grade, Trial.STELE);
            enter();
            server.runCommand("clear @p");
            var throne = world(r -> r.terrain().throne);
            tp(throne.offset(9, 0, 9), 135, 0);
            context.waitTicks(20);
            float alone = server.computeOnServer(s -> king(s).getMaxHealth());
            server.runOnServer(s -> {
                var friend = FakePlayer.get(land(s));
                friend.setPos(Vec3.atBottomCenterOf(throne.offset(-9, 0, 9)));
                land(s).players().add(friend);
            });
            context.waitTicks(3);
            float[] both = server.computeOnServer(s -> {
                var king = king(s);
                king.damageCooldownTime = 0;
                float before = king.getHealth();
                king.hurtServer(land(s), land(s).damageSources().playerAttack(FakePlayer.get(land(s))), 5000);
                return new float[] {king.getMaxHealth(), before - king.getHealth()};
            });
            check(both[0] == KingRules.health(grade, 2) && (grade == 5 ? both[0] == alone && Math.abs(both[1] - 40) < 0.1 : both[0] == alone * 1.5f && Math.abs(both[1] - both[0] / 20) < 0.1),
                "two against a king of grade " + grade + ": " + alone + " → " + both[0] + " health, " + both[1] + " at most");
            slay();
            context.waitTicks(10);
            server.runOnServer(s -> land(s).players().remove(FakePlayer.get(land(s))));
            check(carried(BeastContent.CORE) == 3, "the share of one does not depend on the other");
            check(server.computeOnServer(s -> SecretRealms.owed(s, FakePlayer.DEFAULT_UUID)) == (grade == 2 ? 1 : 2), "someone who is gone is still owed theirs");
            leave();
        }
        server.runCommand("clear @p");
    }

    // --- trials

    private Isle island() { return server.computeOnServer(s -> realm(s).layout().isles().stream().filter(i -> i.kind().trial()).findFirst().orElseThrow()); }

    private Vec3 step(Isle isle, double ahead, double right) {
        var middle = server.computeOnServer(s -> realm(s).world(new BlockPos(isle.x(), isle.y(), isle.z())));
        return new Vec3(middle.getX() + 0.5 + isle.dx() * ahead - isle.dz() * right, middle.getY() + 1, middle.getZ() + 0.5 + isle.dz() * ahead + isle.dx() * right);
    }

    private double ahead(Isle isle) {
        var from = step(isle, 0, 0);
        return (at().x - from.x) * isle.dx() + (at().z - from.z) * isle.dz();
    }

    private boolean passed() { return server.computeOnServer(s -> realm(s).passed()); }
    private boolean chest() { return server.computeOnServer(s -> land(s).getBlockState(realm(s).world(realm(s).terrain().reward)).is(Blocks.CHEST)); }

    private boolean holds(BlockPos pos, net.minecraft.world.item.Item item) {
        return server.computeOnServer(s -> land(s).getBlockEntity(pos) instanceof net.minecraft.world.Container chest && chest.countItem(item) == 1);
    }

    private static net.minecraft.world.item.Item seed(dev.alan.cultivation.garden.Plant plant) { return dev.alan.cultivation.garden.GardenContent.SEEDS.get(plant); }

    /** Seeds of spirit plants lie where the handbook says. */
    private void seeds() {
        open(Element.WOOD, 5, Trial.STELE);
        check(holds(world(r -> r.terrain().herbs.getFirst()), seed(dev.alan.cultivation.garden.Plant.TEA_TREE)), "a tea tree seed lies in the herb garden of a wood realm");
        check(holds(world(r -> r.terrain().throne).offset(0, 0, 4), seed(dev.alan.cultivation.garden.Plant.GINSENG_TREE)), "and a ginseng seed in a palace of the fifth grade");
        open(Element.WOOD, 4, Trial.STELE);
        check(!holds(world(r -> r.terrain().throne).offset(0, 0, 4), seed(dev.alan.cultivation.garden.Plant.GINSENG_TREE)), "but not in one of the fourth");
    }

    private void gallery() {
        open(Element.METAL, 3, Trial.GALLERY);
        // In the saddle of a spirit pet, through the vortex and up to the gallery.
        pet(true);
        enter();
        check(petted() && server.computeOnServer(s -> player(s).getVehicle() == Pets.body(player(s))), "one rides through the vortex");
        var isle = island();
        float yaw = Direction.getApproximateNearest(isle.dx(), 0, isle.dz()).toYRot();
        tp(step(isle, -13.6, 0), yaw, 5);
        check(petted() && server.computeOnServer(s -> !player(s).isPassenger()), "but the gallery has to be walked");
        context.waitTicks(30);
        context.takeScreenshot("realm-gallery");
        talismans(isle, step(isle, -13.6, 0));
        tp(step(isle, -13.6, 0), yaw, 5);
        tp(step(isle, 5, 0), yaw, 5);
        context.waitTicks(3);
        check(ahead(isle) < -14 && !passed(), "nobody skips part of the gallery (" + ahead(isle) + ")");
        tp(step(isle, 16, 0), yaw, 5);
        context.waitTicks(3);
        check(!passed(), "or walks around it");
        float before = health();
        tp(step(isle, -13.6, 0), yaw, 5);
        tp(step(isle, GalleryRules.row(0), 0), yaw, 5);
        for (int i = 0; i < 80 && ahead(isle) > -14; i++) context.waitTicks(1);
        check(ahead(isle) < -14 && health() == before && !passed(), "a sword sends one back to the beginning, unhurt (" + ahead(isle) + ")");
        tp(step(isle, -13.6, 0), yaw, 5);
        for (int row = 0; row < GalleryRules.ROWS; row++) for (double side : new double[] {-1, 1}) tp(step(isle, GalleryRules.row(row) + side, 0), yaw, 5);
        check(ahead(isle) > 11, "between two rows one is safe (" + ahead(isle) + ")");
        tp(step(isle, 14.2, 0), yaw, 5);
        tp(step(isle, 16, 0), yaw, 5);
        context.waitTicks(5);
        check(passed() && chest(), "whoever walked all of it has passed, and a chest appears");
        pet(false);
        leave();
    }

    private double haste() { return server.computeOnServer(s -> dev.alan.cultivation.talisman.Support.haste(player(s))); }

    /** Neither a passage nor swift feet carry anyone through the gallery. */
    private void talismans(Isle isle, Vec3 start) {
        check(server.computeOnServer(s -> SecretRealms.trying(player(s)) && dev.alan.cultivation.talisman.TalismanArts.stick(player(s), player(s), dev.alan.cultivation.talisman.Talisman.SWIFT, 5) != null), "swift feet are refused in the gallery");
        check(server.computeOnServer(s -> dev.alan.cultivation.talisman.TalismanArts.stick(player(s), player(s), dev.alan.cultivation.talisman.Talisman.STEALTH, 1)) == null, "hiding is not");
        tp(step(isle, -17, 0), 0, 0);
        context.waitTicks(3);
        check(server.computeOnServer(s -> !SecretRealms.trying(player(s)) && dev.alan.cultivation.talisman.TalismanArts.stick(player(s), player(s), dev.alan.cultivation.talisman.Talisman.SWIFT, 5) == null), "outside they work");
        context.waitTicks(3);
        double outside = haste();
        for (Vec3 at : new Vec3[] {start.add(isle.dx(), 0, isle.dz()), step(isle, -20, 0)}) server.runOnServer(s -> dev.alan.cultivation.talisman.StuckTalisman.put(land(s), player(s), dev.alan.cultivation.talisman.Talisman.PASSAGE, 1,
            new net.minecraft.world.phys.BlockHitResult(at, Direction.UP, BlockPos.containing(at).below(), false)));
        tp(start, 0, 0);
        context.waitTicks(4);
        check(outside > 0.7 && haste() == 0, "and stop inside (" + outside + ", " + haste() + ")");
        var on = start.add(isle.dx(), 0, isle.dz());
        tp(on, 0, 0);
        context.waitTicks(10);
        // A sword may well have sent them back to the beginning meanwhile.
        check(ahead(isle) > -16.6, "a passage does not carry anyone out of it or through it (" + ahead(isle) + ")");
        // Nor does a jar, whoever walks into it.
        var jar = step(isle, -20, 0);
        check(!bind(on) && server.computeOnServer(s -> player(s).getMainHandItem().getCount()) == 4, "inside nobody makes a jar of it, and the talisman comes back");
        tp(step(isle, -17, 0), 0, 0);
        context.waitTicks(3);
        check(bind(jar), "outside one can");
        tp(start, 0, 0);
        context.waitTicks(4);
        server.runCommand("execute in " + SecretRealms.DIMENSION.identifier() + " run summon husk " + jar.x + " " + jar.y + " " + (jar.z + 0.6) + " {Tags:[\"jarred\"],PersistenceRequired:1b,attributes:[{id:\"minecraft:movement_speed\",base:0d}]}");
        context.waitTicks(25);
        check(jarred().distanceTo(jar) < 2, "it does nothing while its owner is in the gallery (" + jarred() + ")");
        tp(step(isle, -17, 0), 0, 0);
        server.runCommand("effect give @p minecraft:resistance 5 4 true");
        // Whoever stands still is not looked at again.
        server.runOnServer(s -> { for (var entity : land(s).getAllEntities()) if (entity.entityTags().contains("jarred")) entity.setDeltaMovement(0, 0.2, 0); });
        context.waitTicks(25);
        check(jarred().distanceTo(on) < 3, "and works as soon as they leave (" + jarred() + ")");
        server.runCommand("kill @e[tag=jarred]");
        server.runCommand("clear @p cultivation:binding_talisman");
        server.runCommand("kill @e[type=cultivation:stuck_talisman]");
        server.runCommand("effect clear @p");
        context.waitTicks(3);
    }

    /** Throws a binding talisman at this spot on the ground. @return whether one became a jar */
    private boolean bind(Vec3 at) {
        server.runOnServer(s -> {
            var player = player(s);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, dev.alan.cultivation.talisman.TalismanItem.stack(dev.alan.cultivation.talisman.Talisman.BINDING, 1, 4));
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
            player.getMainHandItem().use(player.level(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
        });
        context.waitTicks(6);
        return server.computeOnServer(s -> {
            for (var entity : land(s).getAllEntities()) if (entity instanceof dev.alan.cultivation.talisman.StuckTalisman sheet && sheet.combo() != null) return true;
            return false;
        });
    }

    private Vec3 jarred() {
        return server.computeOnServer(s -> {
            for (var entity : land(s).getAllEntities()) if (entity.entityTags().contains("jarred")) return entity.position();
            return Vec3.ZERO;
        });
    }

    private void thunder() {
        open(Element.WATER, 5, Trial.THUNDER);
        server.runCommand("effect clear @p");
        set("reset");
        enter();
        var isle = island();
        var stele = world(r -> r.terrain().stele);
        server.runOnServer(s -> AlchemyContent.update(player(s), r -> r.ward(5)));
        tp(step(isle, 2, 0), 0, 0);
        server.runCommand("effect give @p minecraft:instant_health 1 5 true");
        context.waitTicks(3);
        float before = health();
        pet(true);
        click(stele);
        context.waitTicks(20);
        check(!petted() && server.computeOnServer(s -> !player(s).isPassenger()), "a spirit pet leaves before the thunder");
        check(bars() == 1, "a hand on the stele calls the thunder");
        check(server.computeOnServer(s -> SecretRealms.trying(player(s)) && dev.alan.cultivation.talisman.TalismanArts.stick(player(s), player(s), dev.alan.cultivation.talisman.Talisman.SWIFT, 5) != null
            && dev.alan.cultivation.talisman.TalismanArts.stick(player(s), player(s), dev.alan.cultivation.talisman.Talisman.STEALTH, 1) == null), "in the thunder pool a talisman hides but does not speed anyone up");
        context.takeScreenshot("realm-thunder");
        int waited = 0;
        while (bars() == 1 && waited++ < 150) context.waitTicks(2);
        check(server.computeOnServer(s -> player(s).isAlive()) && health() == before && !passed(), "it is lost before it kills, and gives the health back (" + health() + " of " + before + ")");
        context.waitTicks(5);
        check(petted(), "and is back afterwards");
        pet(false);
        click(stele);
        context.waitTicks(20);
        tp(step(isle, -12, 0), 0, 0);
        context.waitTicks(60);
        check(bars() == 0 && !passed(), "leaving the ring ends it");
        set("path cultivation:body");
        set("realm 4");
        server.runCommand("effect give @p minecraft:regeneration infinite 10 true");
        server.runCommand("effect give @p minecraft:resistance infinite 2 true");
        tp(step(isle, 2, 0), 0, 0);
        context.waitTicks(20);
        int tempered = server.computeOnServer(s -> BodyArts.tempering(player(s)).thunder());
        click(stele);
        waited = 0;
        while (!passed() && waited++ < 250) context.waitTicks(2);
        check(passed() && chest(), "ten strikes later it is passed");
        int after = server.computeOnServer(s -> BodyArts.tempering(player(s)).thunder());
        check(after > tempered, "the lightning tempers a body cultivator (" + tempered + " → " + after + ")");
        check(server.computeOnServer(s -> AlchemyContent.record(player(s)).warded()) == 5, "no tribulation pill is used up");
        check(server.computeOnServer(s -> Cultivations.progress(player(s)).realm()) == 4, "and no realm is won");
        server.runCommand("effect clear @p");
        leave();
    }

    private void stele() {
        open(Element.WOOD, 2, Trial.STELE);
        enter();
        server.runCommand("effect give @p minecraft:resistance infinite 4 true");
        var isle = island();
        var stele = world(r -> r.terrain().stele);
        tp(step(isle, 0, 8).add(0, 6, 0), 0, 30);
        server.runCommand("gamemode creative @p");
        server.runOnServer(s -> { player(s).getAbilities().flying = true; player(s).onUpdateAbilities(); });
        click(stele);
        int before = beasts(b -> b.conjured() && !b.isKing() ? 1 : 0), waited = 0;
        while (beasts(b -> b.conjured() && !b.isKing() ? 1 : 0) == 0 && waited++ < 60) context.waitTicks(2);
        check(before == 0 && beasts(b -> b.conjured() && !b.isKing() ? 1 : 0) == 2, "two beasts come for the stele first");
        context.waitTicks(100);
        var from = Vec3.atCenterOf(stele).add(7, 4, 7);
        tp(from, 135, 25);
        context.waitTicks(10);
        context.takeScreenshot("realm-stele");
        waited = 0;
        while (bars() > 0 && waited++ < 400) context.waitTicks(2);
        check(bars() == 0 && !passed() && beasts(b -> b.conjured() && !b.isKing() ? 1 : 0) == 0, "undefended it gives way, and they are gone (after " + waited * 2 + " ticks)");
        click(stele);
        int killed = 0;
        for (int i = 0; i < 300 && !passed(); i++) {
            context.waitTicks(2);
            killed += server.computeOnServer(s -> {
                int dead = 0;
                for (var entity : List.copyOf(land(s).getEntitiesOfClass(Beast.class, new net.minecraft.world.phys.AABB(stele).inflate(30), b -> b.conjured() && !b.isKing() && b.isAlive()))) {
                    entity.hurtServer(land(s), land(s).damageSources().playerAttack(player(s)), 5000);
                    dead++;
                }
                return dead;
            });
        }
        check(passed() && chest() && killed == 7, "seven beasts in three waves, then it is passed (" + killed + ")");
        check(lying(BeastContent.CORE) == 0, "they leave no cores behind");
        server.runCommand("gamemode survival @p");
        server.runCommand("effect clear @p");
        leave();
    }

    private void slip() {
        server.runCommand("clear @p");
        set("reset");
        String slip = "item replace entity @p weapon.mainhand with cultivation:jade_slip[cultivation:slip_message=3]";
        server.runCommand(slip);
        use();
        check(carried(SecretContent.JADE_SLIP) == 1, "a mortal learns nothing from a slip and keeps it");
        set("path cultivation:sword");
        set("realm 1");
        use();
        check(server.computeOnServer(s -> Cultivations.progress(player(s)).cultivation()) == 750 && carried(SecretContent.JADE_SLIP) == 0, "a slip is worth half a realm");
        set("path cultivation:pill");
        server.runCommand(slip);
        use();
        check(server.computeOnServer(s -> AlchemyContent.record(player(s)).kinds(1) == 1 && Cultivations.progress(player(s)).cultivation() == 1) && carried(SecretContent.JADE_SLIP) == 0, "an alchemist learns a pill of their own grade");
        server.runCommand("clear @p");
        home();
    }

    /** A body that rests in a realm is moved out when the realm goes. */
    private void bodies() {
        set("reset");
        set("path cultivation:demon");
        set("realm 3");
        set("avatar");
        open(Element.FIRE, 1, Trial.STELE);
        enter();
        // The demon stays inside, the avatar wakes up outside.
        server.runOnServer(s -> Avatar.swap(player(s)));
        context.waitTicks(20);
        check(!inRealm() && server.computeOnServer(s -> Avatar.active(player(s))), "the avatar wakes up outside while the demon rests in the realm");
        server.runOnServer(s -> Avatar.swap(player(s)));
        context.waitTicks(20);
        check(inRealm(), "and the demon wakes up inside again");
        server.runOnServer(s -> Avatar.swap(player(s)));
        context.waitTicks(20);
        open(Element.EARTH, 1, Trial.STELE);
        server.runOnServer(s -> Avatar.swap(player(s)));
        context.waitTicks(20);
        check(!inRealm() && server.computeOnServer(s -> !Avatar.active(player(s))) && at().distanceTo(Vec3.atCenterOf(BASE)) < 8, "beside the gate when the realm was replaced meanwhile (" + at() + ")");
        set("reset");
        home();
    }

    private void use() {
        server.runOnServer(s -> player(s).gameMode.useItem(player(s), player(s).level(), player(s).getMainHandItem(), InteractionHand.MAIN_HAND));
        context.waitTicks(4);
    }

    // --- pictures

    private void landscapes() {
        int distance = context.computeOnClient(mc -> mc.options.renderDistance().get());
        context.runOnClient(mc -> mc.options.renderDistance().set(16));
        server.runOnServer(s -> s.getPlayerList().setViewDistance(16));
        server.runCommand("gamemode spectator @p");
        for (Element element : Element.values()) {
            overworld(new Vec3(0.5, 120, 2.5), 180, 0);
            open(element, 1 + element.ordinal(), Trial.values()[element.ordinal() % 3]);
            var middle = world(r -> r.layout().isles().get(1).kind() == Isle.Kind.BEAST ? new BlockPos(r.layout().isles().get(1).x(), r.layout().isles().get(1).y(), r.layout().isles().get(1).z()) : r.terrain().arrival);
            var throne = world(r -> r.terrain().throne);
            var way = Vec3.atCenterOf(throne).subtract(Vec3.atCenterOf(middle)).multiply(1, 0, 1).normalize();
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            tp(Vec3.atCenterOf(middle).subtract(way.scale(22)).add(0, 16, 0), yaw, 24);
            context.waitTicks(element.ordinal() == 0 ? 240 : 120);
            context.takeScreenshot("realm-land-" + element.getSerializedName());
            tp(Vec3.atCenterOf(throne).subtract(way.scale(34)).add(0, 18, 0), yaw, 22);
            context.waitTicks(40);
            context.takeScreenshot("realm-palace-" + element.getSerializedName());
            // Spectators do not count as being there, and without anybody there is no king.
            server.runCommand("gamemode creative @p");
            server.runOnServer(s -> { player(s).getAbilities().flying = true; player(s).onUpdateAbilities(); });
            tp(Vec3.atBottomCenterOf(throne).subtract(way.scale(8)).add(0, 1.5, 0), yaw, 8);
            context.waitTicks(20);
            check(server.computeOnServer(s -> king(s) != null && king(s).kind() == BeastKind.of(element) && king(s).king().borrowed() != king(s).kind()
                && Math.abs(king(s).getScale() * king(s).kind().build - 3) < 0.01), "the king of a realm of " + element + " belongs to it, has a second move and is three times as large as usual");
            context.takeScreenshot("realm-king-" + element.getSerializedName());
            server.runCommand("gamemode spectator @p");
        }
        // Whatever world is made next waits for all it can see.
        context.runOnClient(mc -> mc.options.renderDistance().set(distance));
    }

    // --- where gates stand

    private void nature() {
        double[] found = server.computeOnServer(s -> {
            var level = s.overworld();
            var structure = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, CultivationMod.id("secret_gate"))).value();
            var set = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET).getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE_SET, CultivationMod.id("secret_gate"))).value();
            var placement = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) set.placement();
            var chunks = level.getChunkSource();
            var climate = chunks.randomState().createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.builder().enableCaches().build());
            int tried = 0, stands = 0;
            BlockPos near = null;
            for (int x = -10; x < 10; x++) for (int z = -10; z < 10; z++) {
                var chunk = placement.getPotentialStructureChunk(level.getSeed(), x * placement.spacing(), z * placement.spacing());
                var point = structure.findValidGenerationPoint(new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(s.registryAccess(), chunks.getGenerator(), chunks.getGenerator().getBiomeSource(),
                    climate, chunks.randomState(), s.getStructureTemplateManager(), level.getSeed(), chunk, level, structure.biomes()::contains));
                tried++;
                if (point.isEmpty()) continue;
                stands++;
                var at = point.get().position();
                if (near == null || at.distSqr(BlockPos.ZERO) < near.distSqr(BlockPos.ZERO)) near = at;
            }
            if (near == null) return new double[] {tried, 0, 0, 0, 0, placement.spacing()};
            return new double[] {tried, stands, near.getX(), near.getY(), near.getZ(), placement.spacing()};
        });
        double apart = found[5] * 16 / Math.sqrt(found[1] / found[0]);
        System.out.println("[cultivation] gates at " + found[1] + " of " + found[0] + " places, " + apart + " blocks apart on average");
        check(apart > 450 && apart < 800, "natural gates stand about 600 blocks apart (" + apart + ")");
        var base = BlockPos.containing(found[2], found[3], found[4]);
        server.runCommand("gamemode spectator @p");
        server.runCommand("time set midnight");
        server.runCommand("tp @p " + (base.getX() + 14) + " " + (base.getY() + 8) + " " + (base.getZ() + 14) + " 135 15");
        context.waitTicks(200);
        check(server.computeOnServer(s -> s.overworld().getBlockState(base.above(4)).is(SecretContent.GATE_CORE) && s.overworld().getBlockEntity(base.above(4)) instanceof GateCoreBlockEntity core && core.realm() == -1),
            "and one is really there, not yet opened (" + base + ": " + server.computeOnServer(s -> s.overworld().getBlockState(base.above(4))) + ")");
        context.takeScreenshot("realm-gate-natural-night");
        server.runCommand("time set noon");
        context.waitTicks(40);
        context.takeScreenshot("realm-gate-natural");
    }
}
