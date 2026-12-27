package dev.alan.cultivation.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayState;
import dev.alan.cultivation.array.ArrayType;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.pet.PetContent;
import dev.alan.cultivation.pet.PetLevel;
import dev.alan.cultivation.pet.PetOrder;
import dev.alan.cultivation.pet.PetRoster;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.talisman.Sheet;
import dev.alan.cultivation.talisman.StuckTalisman;
import dev.alan.cultivation.talisman.Support;
import dev.alan.cultivation.talisman.Talisman;
import dev.alan.cultivation.talisman.TalismanArts;
import dev.alan.cultivation.talisman.TalismanBook;
import dev.alan.cultivation.talisman.TalismanContent;
import dev.alan.cultivation.talisman.ThrownTalisman;
import dev.alan.cultivation.talisman.Traps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What talismans do once they are thrown. Every group has a world of its own, so that CULTIVATION_PART=talisman_element, _control, _support, _passage, _trap and _look can run at the same time. */
final class TalismanEffectTests {
    private static final String STURDY = "attributes:[{id:\"minecraft:max_health\",base:1000d},{id:\"minecraft:armor\",base:0d}],Health:1000f";
    /** Has a mind and falls, but stays where it is. */
    private static final String SLOW = "attributes:[{id:\"minecraft:max_health\",base:1000d},{id:\"minecraft:armor\",base:0d},{id:\"minecraft:movement_speed\",base:0d}],Health:1000f";
    private final ClientGameTestContext context;
    private final List<String> failures;
    private TestServerContext server;

    TalismanEffectTests(ClientGameTestContext context, List<String> failures) {
        this.context = context;
        this.failures = failures;
    }

    private void check(boolean ok, String what) {
        if (!ok) failures.add(what);
        System.out.println((ok ? "[cultivation] ok: " : "[cultivation] FAILED: ") + what);
    }

    private static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }
    private void commands(String... commands) { for (String command : commands) server.runCommand(command.startsWith("cultivation ") ? "execute as @p at @s run " + command : command); }

    void run(String part) {
        String only = part == null || "talisman".equals(part) ? null : part.substring("talisman_".length());
        if (only == null || only.equals("element")) world(this::element);
        if (only == null || only.equals("control")) world(this::control);
        if (only == null || only.equals("support")) world(this::support);
        if (only == null || only.equals("passage")) world(this::passage);
        if (only == null || only.equals("trap")) trap();
        if (only == null || only.equals("look")) world(this::look);
    }

    private TestWorldSave world(Runnable tests) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            commands("gamerule spawn_mobs false", "gamerule advance_time false", "gamerule immediate_respawn true", "gamerule keep_inventory true", "gamerule natural_health_regeneration false", "gamerule random_tick_speed 0",
                "time set noon", "weather clear", "gamemode survival @p", "setworldspawn 0 120 8", "fill -24 118 -24 24 119 24 minecraft:grass_block");
            tests.run();
            return world.getWorldSave();
        }
    }

    // --- shorthands

    private void place(double x, double y, double z, float yaw, float pitch) {
        commands("tp @p " + x + " " + y + " " + z + " " + yaw + " " + pitch);
        context.waitTicks(3);
        context.getInput().lookAt(yaw, pitch);
        context.waitTicks(1);
    }

    /** Whoever stands four blocks ahead is hit in the chest. */
    private void ready() { place(0.5, 120, 0.5, 180, 6); }

    private void hold(Talisman talisman, int quality, int count) {
        commands("item replace entity @p weapon.mainhand with cultivation:" + talisman.key + "_talisman[cultivation:quality=" + quality + "] " + count);
        context.waitTicks(2);
    }

    private void empty() {
        commands("item replace entity @p weapon.mainhand with air");
        context.waitTicks(10);
    }

    private void click() {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
    }

    private void throwAt(Talisman talisman, int quality) {
        hold(talisman, quality, 4);
        click();
    }

    private int held() { return server.computeOnServer(s -> player(s).getMainHandItem().getCount()); }

    private void summon(String type, String tag, double x, double z, String more) { summon(type, tag, x, 120, z, more); }
    private void summon(String type, String tag, double x, double y, double z, String more) {
        commands("summon " + type + " " + x + " " + y + " " + z + " {Tags:[\"foe\",\"" + tag + "\"],PersistenceRequired:1b" + (more.isEmpty() ? "" : "," + more) + "}");
        context.waitTicks(2);
    }

    private static LivingEntity foe(MinecraftServer s, String tag) {
        for (var level : s.getAllLevels()) for (var entity : level.getAllEntities()) if (entity instanceof LivingEntity living && living.isAlive() && living.entityTags().contains(tag)) return living;
        return null;
    }

    private <T> T of(String tag, Function<LivingEntity, T> what) { return server.computeOnServer(s -> what.apply(foe(s, tag))); }
    private float lost(String tag) { return of(tag, e -> e == null ? 9999f : e.getMaxHealth() - e.getHealth()); }
    private int worn(String tag) { return of(tag, e -> e == null ? 0 : e.getAttachedOrElse(TalismanContent.WORN, List.of()).size()); }
    private boolean about(double value, double wanted) { return Math.abs(value - wanted) < 0.06; }
    private float health() { return server.computeOnServer(s -> player(s).getHealth()); }
    private void health(float amount) { server.runOnServer(s -> player(s).setHealth(amount)); }
    private Vec3 me() { return server.computeOnServer(s -> player(s).position()); }
    private int kills() { return server.computeOnServer(s -> player(s).getStats().getValue(Stats.ENTITY_KILLED.get(EntityTypes.HUSK))); }

    /** Also what someone else brought down for the player. */
    private int mobKills() { return server.computeOnServer(s -> player(s).getStats().getValue(Stats.CUSTOM.get(Stats.MOB_KILLS))); }

    /** What it lost right after the talismans on it went off, before anything burns or falls. */
    private float blast(String tag) {
        for (int i = 0; i < 60 && worn(tag) > 0; i++) context.waitTick();
        context.waitTicks(1);
        return lost(tag);
    }

    private void clear() {
        commands("kill @e[tag=foe]", "kill @e[type=cultivation:stuck_talisman]", "kill @e[type=cultivation:thrown_talisman]");
        context.waitTicks(3);
        commands("kill @e[type=item]", "kill @e[type=experience_orb]", "effect clear @p", "fill -24 120 -24 24 128 24 minecraft:air", "fill -24 119 -24 24 119 24 minecraft:grass_block");
        // Longer than a held button counts as held.
        context.waitTicks(10);
        health(20);
    }

    private boolean says(String key) {
        String wanted = context.computeOnClient(mc -> net.minecraft.client.resources.language.I18n.get(key, "%s", "%s"));
        for (String part : wanted.split("%s")) if (!overlay().contains(part.trim())) return false;
        return true;
    }

    private String overlay() {
        return context.computeOnClient(mc -> {
            try {
                var field = mc.gui.hud.getClass().getDeclaredField("overlayMessageString");
                field.setAccessible(true);
                return field.get(mc.gui.hud) instanceof net.minecraft.network.chat.Component text ? text.getString() : "";
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    private StuckTalisman put(Talisman talisman, int quality, Vec3 at, BlockPos block, Direction face) {
        return server.computeOnServer(s -> StuckTalisman.put(s.overworld(), player(s), talisman, quality, new BlockHitResult(at, face, block, false)));
    }
    private void onFloor(Talisman talisman, int quality, double x, double z) { put(talisman, quality, new Vec3(x, 120, z), BlockPos.containing(x, 119, z), Direction.UP); }
    private int traps() { return server.computeOnServer(s -> Traps.count(s.overworld())); }
    private int stuck() {
        return server.computeOnServer(s -> {
            int sum = 0;
            for (var entity : s.overworld().getAllEntities()) if (entity instanceof StuckTalisman) sum++;
            return sum;
        });
    }

    // --- elements

    private void element() {
        ready();
        summon("husk", "a", 0.5, -3.5, "NoAI:1b," + STURDY);
        throwAt(Talisman.FLAME, 3);
        check(held() == 3 && worn("a") == 1 && lost("a") == 0, "a thrown talisman sticks and waits (" + worn("a") + ")");
        check(context.computeOnClient(mc -> {
            for (var entity : mc.level.entitiesForRendering()) if (entity instanceof net.minecraft.world.entity.monster.zombie.Husk) return entity.getAttachedOrElse(TalismanContent.WORN, List.of()).size();
            return -1;
        }) == 1, "and the client can see it");
        float one = blast("a");
        check(one >= 22 && one <= 23.1 && of("a", e -> e.isOnFire()), "a second later it explodes and sets it on fire (" + one + ")");
        check(health() == 20 && server.computeOnServer(s -> !player(s).isOnFire()), "the thrower standing there is not hurt");
        clear();

        // A whole stack with the button held.
        ready();
        summon("husk", "a", 0.5, -3.5, "NoAI:1b," + STURDY);
        summon("husk", "b", 3.5, -3.5, "NoAI:1b," + STURDY);
        summon("cow", "cow", -1.5, -3.5, "NoAI:1b");
        summon("villager", "villager", -1.5, -5, "NoAI:1b");
        summon("iron_golem", "golem", 0.5, -6.5, "NoAI:1b");
        commands("setblock 2 120 -5 minecraft:glass", "setblock 1 120 -5 minecraft:oak_planks");
        hold(Talisman.BLADES, 1, 5);
        hold(Talisman.FLAME, 3, 5);
        context.getInput().holdMouseFor(InputConstants.MOUSE_BUTTON_RIGHT, 18);
        context.waitTicks(1);
        int together = worn("a"), thrown = 5 - held();
        float stack = blast("a"), beside = lost("b");
        check(thrown == 5 && together >= 4, "holding the button throws the whole stack (" + thrown + ", " + together + ")");
        check(stack >= 66 && stack <= 67.1 && beside >= 66 && beside <= 67.1, "five go off as one, half as much again for each, also for the one beside it (" + stack + ", " + beside + ")");
        check(lost("cow") == 0 && lost("villager") == 0 && lost("golem") == 0 && health() == 20, "cow, villager, golem and thrower are unhurt");
        check(server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(2, 120, -5)).is(Blocks.GLASS) && s.overworld().getBlockState(new BlockPos(1, 120, -5)).is(Blocks.OAK_PLANKS)
            && s.overworld().getBlockState(new BlockPos(0, 119, -4)).is(Blocks.GRASS_BLOCK)), "no block breaks or burns");
        clear();

        // A neighbour's goes off early.
        ready();
        summon("husk", "a", 0.5, -3.5, "NoAI:1b," + STURDY);
        summon("husk", "b", 3.5, -3.5, "NoAI:1b," + STURDY);
        server.runOnServer(s -> TalismanArts.stick(player(s), foe(s, "a"), Talisman.BLADES, 1));
        context.waitTicks(14);
        server.runOnServer(s -> TalismanArts.stick(player(s), foe(s, "b"), Talisman.VINE, 1));
        blast("a");
        context.waitTicks(3);
        check(worn("b") == 0, "whatever is stuck on a neighbour goes off with it");
        clear();

        // Vines.
        ready();
        summon("husk", "a", 0.5, -3.5, STURDY);
        summon("husk", "b", 3, -3.5, STURDY);
        health(10);
        server.runOnServer(s -> TalismanArts.stick(player(s), foe(s, "a"), Talisman.BINDING, 1));
        server.runOnServer(s -> TalismanArts.stick(player(s), foe(s, "b"), Talisman.BINDING, 1));
        server.runOnServer(s -> TalismanArts.stick(player(s), foe(s, "a"), Talisman.VINE, 3));
        for (int i = 0; i < 40 && lost("a") == 0; i++) context.waitTick();
        check(about(lost("a"), 13.2) && about(lost("b"), 13.2) && about(health(), 10 + 13.2 > 20 ? 20 : 23.2), "vines hurt everyone near and heal the thrower by half (" + lost("a") + ", " + lost("b") + ", " + health() + ")");
        clear();
        ready();
        summon("husk", "a", 0.5, -5.5, STURDY);
        server.runOnServer(s -> TalismanArts.stick(player(s), foe(s, "a"), Talisman.VINE, 1));
        blast("a");
        var stood = of("a", LivingEntity::position);
        context.waitTicks(45);
        check(of("a", LivingEntity::position).horizontalDistance() > 0 && of("a", LivingEntity::position).subtract(stood).horizontalDistance() < 0.4, "vines hold it in place");
        context.waitTicks(50);
        check(of("a", LivingEntity::position).subtract(stood).horizontalDistance() > 0.5, "for three seconds");
        clear();

        // Frost, on someone and on water.
        ready();
        summon("husk", "a", 0.5, -3.5, "NoAI:1b," + STURDY);
        throwAt(Talisman.FROST, 5);
        check(about(blast("a"), 24) && of("a", e -> e.hasEffect(MobEffects.SLOWNESS)), "frost hurts and slows (" + lost("a") + ")");
        clear();
        commands("fill -8 118 -14 8 119 -1 minecraft:water");
        place(0.5, 120, 0.5, 180, 14);
        hold(Talisman.FROST, 1, 4);
        click();
        int ice = server.computeOnServer(s -> {
            int sum = 0;
            for (BlockPos pos : BlockPos.betweenClosed(-10, 119, -16, 10, 119, 2)) if (s.overworld().getBlockState(pos).is(Blocks.FROSTED_ICE)) sum++;
            return sum;
        });
        check(ice == 81 && held() == 3 && stuck() == 0, "thrown at water it makes a sheet of ice (" + ice + ")");
        context.takeScreenshot("talisman-ice");
        clear();

        // Blades go through one enemy into the next, but not through walls.
        ready();
        summon("husk", "a", 0.5, -3.5, "NoAI:1b," + STURDY);
        summon("husk", "b", 3, -3.5, "NoAI:1b," + STURDY);
        summon("husk", "c", 5.5, -3.5, "NoAI:1b," + STURDY);
        summon("husk", "d", -3, -3.5, "NoAI:1b," + STURDY);
        commands("fill -2 120 -6 -2 123 -1 minecraft:stone");
        throwAt(Talisman.BLADES, 2);
        blast("a");
        context.waitTicks(4);
        context.takeScreenshot("talisman-blades");
        context.waitTicks(4);
        check(about(lost("a"), 16) && about(lost("b"), 16) && about(lost("c"), 16) && lost("d") == 0, "blades strike once each, one behind the other, but not behind a wall (" + lost("a") + ", " + lost("b") + ", " + lost("c") + ", " + lost("d") + ")");
        clear();

        // Mountain.
        ready();
        summon("husk", "a", 0.5, -3.5, SLOW);
        throwAt(Talisman.MOUNTAIN, 1);
        float first = blast("a");
        double top = 0;
        for (int i = 0; i < 40; i++) {
            context.waitTick();
            top = Math.max(top, of("a", LivingEntity::getY));
        }
        check(about(first, 7.2) && top > 122.5 && about(lost("a"), 14.4), "the mountain throws it up and hurts it twice, and the fall itself does nothing (" + first + ", " + top + ", " + lost("a") + ")");
        clear();

        // A dead one counts for the player.
        ready();
        int before = kills();
        summon("husk", "a", 0.5, -3.5, "NoAI:1b");
        throwAt(Talisman.FLAME, 4);
        context.waitTicks(30);
        check(of("a", e -> e == null) && kills() == before + 1, "what a talisman kills was killed by its owner");
        clear();

        // A sealing array keeps everything out, the talisman that holds one still does not.
        ready();
        summon("husk", "a", 0.5, -3.5, SLOW);
        commands("setblock 6 120 -3 cultivation:array_plate");
        server.runOnServer(s -> {
            var array = (ArrayBlockEntity) s.overworld().getBlockEntity(new BlockPos(6, 120, -3));
            array.setOwner(player(s).getUUID());
            array.setType(ArrayType.SEALING);
            array.setState(new ArrayState(5, ArrayState.FULL, 0, 0));
        });
        context.waitTicks(60);
        check(of("a", Arrays::imprisoned), "the array has it");
        hold(Talisman.FLAME, 1, 4);
        click();
        check(worn("a") == 0 && held() == 4 && lost("a") == 0, "nothing sticks inside a sealing array, and the talisman comes back (" + held() + ", " + overlay() + ")");
        clear();
        ready();
        summon("husk", "a", 0.5, -3.5, STURDY);
        server.runOnServer(s -> TalismanArts.stick(player(s), foe(s, "a"), Talisman.BINDING, 5));
        throwAt(Talisman.FLAME, 1);
        check(of("a", Arrays::sealed) && !of("a", Arrays::imprisoned) && worn("a") == 2, "on one that a talisman holds more of them stick");
        for (int i = 0; i < 40 && lost("a") == 0; i++) context.waitTick();
        check(lost("a") >= 12 && lost("a") < 13.1 && of("a", Arrays::sealed), "and hurt it, without freeing it (" + lost("a") + ")");
        clear();

        // Nothing there.
        place(0.5, 124, 0.5, 180, -60);
        commands("setblock 0 123 0 minecraft:glass");
        hold(Talisman.FLAME, 1, 4);
        click();
        context.waitTicks(25);
        check(held() + server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(-20, 100, -40, 20, 180, 20)).size()) == 4 && server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ThrownTalisman.class, new AABB(-60, 60, -60, 60, 200, 60)).isEmpty()),
            "one that hits nothing drops as an item");
        clear();
    }

    // --- control

    private void control() {
        ready();
        health(20);
        summon("husk", "a", 0.5, -2.5, STURDY);
        throwAt(Talisman.BINDING, 1);
        var stood = of("a", LivingEntity::position);
        place(0.5, 120, stood.z + 1.2, 180, 6);
        context.waitTicks(50);
        check(of("a", LivingEntity::position).distanceTo(stood) < 0.3 && health() == 20, "bound it neither moves nor hurts anyone right beside it (" + health() + ")");
        context.takeScreenshot("talisman-bound");
        server.runOnServer(s -> foe(s, "a").hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 5));
        context.waitTicks(5);
        check(lost("a") == 5 && of("a", Arrays::sealed), "a blow hurts it without freeing it");
        context.waitTicks(40);
        check(!of("a", Arrays::sealed) && worn("a") == 0 && health() < 20, "after four seconds it is free again, and the sheet is gone (" + health() + ")");
        clear();

        // Torn off.
        ready();
        summon("husk", "a", 0.5, -2, STURDY);
        throwAt(Talisman.BINDING, 5);
        empty();
        click();
        check(worn("a") == 0 && held() == 1 && !of("a", Arrays::sealed) && server.computeOnServer(s -> player(s).getMainHandItem().is(TalismanContent.ITEMS.get(Talisman.BINDING))), "an empty hand tears it off again, and it is free");
        clear();

        // Whom it does nothing to.
        for (String type : new String[] {"wither", "warden", "king", "cow", "villager"}) {
            place(0.5, 120, 0.5, 180, type.equals("cow") ? 13 : 4);
            if (type.equals("king")) {
                commands("summon cultivation:mountain_bear 0.5 120 -5.5 {Tags:[\"foe\",\"a\"],NoAI:1b,grade:1}");
                context.waitTicks(2);
                server.runOnServer(s -> ((Beast) foe(s, "a")).crown(BeastKind.FLAME_FOX));
            } else summon(type, "a", 0.5, -4.5, "NoAI:1b");
            for (Talisman talisman : new Talisman[] {Talisman.BINDING, Talisman.CHARM}) {
                hold(talisman, 5, 4);
                click();
                check(held() == 4 && worn("a") == 0 && !of("a", Arrays::sealed), talisman.key + " does nothing to a " + type + " and is not used up");
                check(says(type.equals("cow") || type.equals("villager") ? "cultivation.talisman.misplaced" : "cultivation.talisman.boss"), "and one is told so: " + overlay());
            }
            hold(Talisman.FLAME, 1, 4);
            click();
            boolean boss = !type.equals("cow") && !type.equals("villager");
            check((worn("a") == 1) == boss && held() == (boss ? 3 : 4), "an element " + (boss ? "sticks to" : "does not stick to") + " a " + type);
            clear();
            context.waitTicks(20);
        }

        // Charmed.
        ready();
        summon("husk", "a", 0.5, -3.5, "attributes:[{id:\"minecraft:max_health\",base:1000d},{id:\"minecraft:attack_damage\",base:30d}],Health:1000f");
        summon("husk", "b", 4.5, -6.5, "attributes:[{id:\"minecraft:movement_speed\",base:0d}]");
        summon("husk", "c", 5.5, -6.5, "attributes:[{id:\"minecraft:movement_speed\",base:0d}]");
        summon("cow", "cow", -1.5, -4.5, "NoAI:1b");
        int before = mobKills();
        throwAt(Talisman.CHARM, 1);
        for (int i = 0; i < 300 && (of("b", e -> e != null) || of("c", e -> e != null)); i++) {
            context.waitTick();
        }
        check(of("b", e -> e == null) && of("c", e -> e == null) && mobKills() == before + 2, "a charmed husk brings the others down, and they count for the player (" + (mobKills() - before) + ")");
        check(health() == 20 && lost("cow") == 0 && worn("a") == 1, "it leaves its master and the cow alone (" + health() + ")");
        context.waitTicks(20);
        check(of("a", e -> ((Mob) e).getTarget() == null), "and when nobody is left it does nothing");
        // With nobody to fight it strolls about.
        server.runOnServer(s -> {
            ((Mob) foe(s, "a")).setNoAi(true);
            foe(s, "a").setPos(0.5, 120, -1.5);
        });
        empty();
        context.getInput().lookAt(180, 20);
        click();
        check(held() == 1 && worn("a") == 0, "torn off");
        server.runOnServer(s -> ((Mob) foe(s, "a")).setNoAi(false));
        for (int i = 0; i < 100 && health() == 20; i++) context.waitTick();
        check(health() < 20, "it is after the player again");
        clear();
        commands("clear @p");

        // Minds of another make, and slimes, which have none to speak of.
        String[][] kinds = {{"slime", "Size:3"}, {"piglin_brute", "IsImmuneToZombification:1b"}, {"skeleton", "equipment:{mainhand:{id:\"minecraft:bow\"},head:{id:\"minecraft:iron_helmet\"}}"}, {"creeper", ""}, {"spider", ""}, {"blaze", ""},
            {"piglin", "IsImmuneToZombification:1b"}, {"hoglin", "IsImmuneToZombification:1b"}, {"zoglin", ""}, {"breeze", ""}, {"vindicator", ""}, {"witch", ""}, {"enderman", ""}, {"cultivation:goldrend_wolf", "grade:1"}};
        for (String[] kind : kinds) {
            place(0.5, 120, 10.5, 180, 0);
            summon(kind[0], "a", 0.5, -3.5, kind[1]);
            // The potions of a witch do the undead good and raiders as well, and spiders cannot be poisoned.
            summon(kind[0].equals("witch") ? "creeper" : "husk", "b", 4.5, -3.5, SLOW);
            server.runOnServer(s -> check(TalismanArts.stick(player(s), foe(s, "a"), Talisman.CHARM, 5) == null, "a " + kind[0] + " can be charmed"));
            for (int i = 0; i < 600 && lost("b") == 0; i++) {
                context.waitTick();
                }
            check(lost("b") > 0 && health() == 20, "and a charmed " + kind[0] + " fights for its master (" + lost("b") + ")");
            check(server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(4, 119, -4)).is(Blocks.GRASS_BLOCK)), "without breaking the ground");
            clear();
        }
    }

    // --- for friends

    private double speed() { return server.computeOnServer(s -> player(s).getAttributeValue(Attributes.MOVEMENT_SPEED)); }

    private void support() {
        ready();
        double plain = speed();
        hold(Talisman.SWIFT, 1, 4);
        context.getInput().holdKey(o -> o.keyShift);
        context.waitTicks(3);
        context.getInput().holdMouseFor(InputConstants.MOUSE_BUTTON_RIGHT, 20);
        context.waitTicks(2);
        context.getInput().releaseKey(o -> o.keyShift);
        context.waitTicks(3);
        check(held() == 3 && about(speed() / plain, 1.8), "sneaking one sticks it on oneself, only one however long the button is held (" + held() + ", " + speed() / plain + ")");
        int left = server.computeOnServer(s -> player(s).getEffect(TalismanContent.DIVINE_SPEED).getDuration());
        check(left > 1100 && left <= 1200, "for a minute (" + left + ")");
        double top = 0;
        context.getInput().holdKey(o -> o.keyJump);
        for (int i = 0; i < 14; i++) {
            context.waitTick();
            top = Math.max(top, me().y);
        }
        context.getInput().releaseKey(o -> o.keyJump);
        check(top > 122.8 && top < 123.5, "one jumps three blocks high (" + (top - 120) + ")");
        commands("tp @p 0.5 145 0.5");
        context.waitTicks(60);
        check(me().y < 121 && health() == 20, "and lands softly (" + health() + ")");
        commands("give @p cultivation:wind_fire_wheels[cultivation:quality=5]");
        double both = speed();
        // The wheels run while they are carried and switched on; use them once.
        commands("item replace entity @p weapon.mainhand with cultivation:wind_fire_wheels[cultivation:quality=5]");
        context.waitTicks(3);
        click();
        both = speed();
        commands("effect clear @p");
        context.waitTicks(4);
        double wheels = speed();
        check(wheels > plain && about(both / plain, Math.max(1.8, wheels / plain)), "with the wheels the better one counts (" + both / plain + ", wheels " + wheels / plain + ")");
        commands("clear @p");
        context.waitTicks(4);
        check(about(speed() / plain, 1), "and everything ends (" + speed() / plain + ")");

        // Hidden.
        ready();
        hold(Talisman.STEALTH, 5, 4);
        context.getInput().holdKey(o -> o.keyShift);
        context.waitTicks(3);
        click();
        context.getInput().releaseKey(o -> o.keyShift);
        summon("husk", "a", 0.5, -4.5, STURDY);
        context.waitTicks(60);
        check(held() == 3 && of("a", e -> ((Mob) e).getTarget() == null) && health() == 20, "monsters do not see a hidden player");
        context.takeScreenshot("talisman-hidden");
        server.runOnServer(s -> foe(s, "a").setPos(6.5, 120, -4.5));
        onFloor(Talisman.FLAME, 1, 6.5, -3.5);
        context.waitTicks(20);
        check(lost("a") > 0 && server.computeOnServer(s -> player(s).hasEffect(TalismanContent.CONCEALED)), "a trap that goes off does not give anyone away (" + lost("a") + ")");
        clear();
        for (boolean blow : new boolean[] {true, false}) {
            ready();
            server.runOnServer(s -> TalismanArts.stick(player(s), player(s), Talisman.STEALTH, 5));
            summon("husk", "a", 0.5, blow ? -1.5 : -4.5, STURDY);
            check(server.computeOnServer(s -> Support.hidden(player(s))), "hidden again");
            if (blow) {
                empty();
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTicks(3);
            } else throwAt(Talisman.FLAME, 1);
            check(!server.computeOnServer(s -> player(s).hasEffect(TalismanContent.CONCEALED)) && says("cultivation.talisman.revealed") , blow ? "a blow shows where one is" : "and so does a talisman thrown at someone");
            for (int i = 0; i < 60 && of("a", e -> ((Mob) e).getTarget() == null); i++) context.waitTick();
            check(of("a", e -> ((Mob) e).getTarget() != null), "and it attacks");
            clear();
        }

        // Spirit pets.
        ready();
        pet(BeastKind.GOLDREND_WOLF, 1);
        double size = body(e -> (double) e.getBbHeight()), strength = body(e -> e.getAttributeValue(Attributes.ATTACK_DAMAGE)), pace = body(e -> e.getAttributeValue(Attributes.MOVEMENT_SPEED));
        hold(Talisman.GIANT, 1, 4);
        context.getInput().lookAt(180, 20);
        click();
        context.waitTicks(20);
        check(held() == 3 && server.computeOnServer(s -> !player(s).isPassenger()), "a talisman thrown at a pet does not mount it (" + held() + ")");
        check(about(body(e -> (double) e.getBbHeight()) / size, 1.5) && about(body(e -> e.getAttributeValue(Attributes.ATTACK_DAMAGE)) / strength, 1.5), "a giant is half as large and strong again (" + body(e -> (double) e.getBbHeight()) / size + ")");
        context.takeScreenshot("talisman-giant-pet");
        hold(Talisman.SWIFT, 1, 1);
        click();
        check(held() == 0 && server.computeOnServer(s -> !player(s).isPassenger()) && about(body(e -> e.getAttributeValue(Attributes.MOVEMENT_SPEED)) / pace, 1.8), "nor does the last one of a stack, and it runs faster (" + body(e -> e.getAttributeValue(Attributes.MOVEMENT_SPEED)) / pace + ")");
        context.waitTicks(12);
        context.getInput().holdKey(o -> o.keyShift);
        context.waitTicks(3);
        click();
        context.getInput().releaseKey(o -> o.keyShift);
        context.waitTicks(3);
        check(held() == 1 && about(body(e -> e.getAttributeValue(Attributes.MOVEMENT_SPEED)) / pace, 1), "sneaking with an empty hand tears the last one off (" + held() + ")");
        empty();
        click();
        check(server.computeOnServer(s -> player(s).isPassenger()), "a plain click still mounts it");
        double slow = ride();
        server.runOnServer(s -> TalismanArts.stick(player(s), Pets.body(player(s)), Talisman.SWIFT, 1));
        double fast = ride();
        check(fast > slow * 1.6 && fast < slow * 2, "and a swift one carries its rider faster (" + slow + " → " + fast + ")");
        // From the saddle, over the head of the pet.
        server.runOnServer(s -> {
            Pets.body(player(s)).setNoAi(true);
            Pets.body(player(s)).teleportTo(0.5, 120, 0.5);
        });
        context.waitTicks(5);
        summon("husk", "a", 0.5, -5.5, "NoAI:1b," + STURDY);
        context.getInput().lookAt(180, 12);
        hold(Talisman.FLAME, 1, 4);
        click();
        check(worn("a") == 1 && held() == 3 && server.computeOnServer(s -> player(s).isPassenger()), "one can throw them from the saddle (" + worn("a") + ", " + held() + ")");
        commands("ride @p dismount");
        // Too low for a giant.
        server.runOnServer(s -> Pets.stow(player(s)));
        ready();
        pet(BeastKind.GOLDREND_WOLF, 1);
        double small = body(e -> (double) e.getBbHeight()), normal = body(e -> e.getAttributeValue(Attributes.ATTACK_DAMAGE));
        server.runOnServer(s -> {
            var body = Pets.body(player(s));
            // Half a block above its head at most.
            double crown = body.getY() + body.getBbHeight();
            int roof = (int) Math.floor(crown + 0.499);
            boolean half = roof < crown;
            for (BlockPos pos : BlockPos.betweenClosed(-6, roof, -9, 6, roof, 3)) s.overworld().setBlockAndUpdate(pos, half ? Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP) : Blocks.GLASS.defaultBlockState());
            TalismanArts.stick(player(s), body, Talisman.GIANT, 1);
        });
        context.waitTicks(25);
        check(body(e -> (double) e.getBbHeight()) < small * 1.4 && about(body(e -> e.getAttributeValue(Attributes.ATTACK_DAMAGE)) / normal, 1.5), "without room it only grows stronger (" + body(e -> (double) e.getBbHeight()) / small + ")");
        server.runOnServer(s -> Pets.stow(player(s)));
        clear();

        // Wrong places, and death.
        place(0.5, 120, 0.5, 180, 30);
        for (Talisman talisman : new Talisman[] {Talisman.SWIFT, Talisman.STEALTH, Talisman.GIANT, Talisman.BINDING, Talisman.CHARM}) {
            hold(talisman, 1, 4);
            click();
            check(held() == 4 && stuck() == 0 && says("cultivation.talisman.misplaced"), talisman.key + " does not stick to the ground: " + overlay());
        }
        server.runOnServer(s -> {
            check(TalismanArts.stick(player(s), player(s), Talisman.GIANT, 1) != null, "a player cannot become a giant");
            TalismanArts.stick(player(s), player(s), Talisman.SWIFT, 5);
            player(s).setAttached(TalismanContent.BOOK, new TalismanBook(Map.of(Talisman.FLAME, 4)));
        });
        commands("kill @p");
        context.waitTicks(20);
        check(server.computeOnServer(s -> player(s).isAlive() && !player(s).hasEffect(TalismanContent.DIVINE_SPEED) && player(s).getAttachedOrElse(TalismanContent.WORN, List.of()).isEmpty()) && about(speed() / plain, 1), "death ends them");
        check(server.computeOnServer(s -> player(s).getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY).quality(Talisman.FLAME)) == 4, "but not what one can draw");
        commands("cultivation path cultivation:demon", "cultivation realm 3", "cultivation avatar");
        context.waitTicks(5);
        server.runOnServer(s -> Avatar.swap(player(s)));
        context.waitTicks(5);
        check(server.computeOnServer(s -> Avatar.active(player(s)) && player(s).getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY).quality(Talisman.FLAME) == 4), "an avatar draws as well as its other body");
    }

    private void pet(BeastKind kind, int grade) {
        server.runOnServer(s -> {
            var player = player(s);
            Pets.stow(player);
            player.setAttached(PetContent.ROSTER, PetRoster.EMPTY);
            Pets.add(player, kind, PetLevel.first(grade), 10000);
            Pets.order(player, PetOrder.CALL, null, "");
            Pets.body(player).teleportTo(0.5, 120, -2);
            Pets.body(player).setNoAi(true);
        });
        context.waitTicks(20);
    }

    private double body(Function<LivingEntity, Double> what) { return server.computeOnServer(s -> what.apply(Pets.body(player(s)))); }

    /** Blocks in one second, straight ahead. */
    private double ride() {
        server.runOnServer(s -> {
            Pets.body(player(s)).setNoAi(false);
            Pets.body(player(s)).teleportTo(0.5, 120, 22);
        });
        context.waitTicks(5);
        context.getInput().lookAt(180, 0);
        context.getInput().holdKey(o -> o.keyUp);
        context.waitTicks(8);
        var from = me();
        context.waitTicks(20);
        double far = me().distanceTo(from);
        context.getInput().releaseKey(o -> o.keyUp);
        context.waitTicks(10);
        return far;
    }

    // --- passages

    private void passage() {
        commands("fill -20 120 -20 -20 124 20 minecraft:stone", "fill 20 120 -20 20 124 20 minecraft:stone");
        place(-15.5, 120, 0.5, 90, 0);
        hold(Talisman.PASSAGE, 1, 4);
        click();
        check(stuck() == 1 && held() == 3 && says("cultivation.talisman.passage.waiting"), "the first one waits: " + overlay());
        context.waitTicks(5);
        // Upright on the wall, seen from the side of it.
        context.takeScreenshot("talisman-passage");
        place(15.5, 120, 0.5, -90, 0);
        click();
        check(stuck() == 2 && says("cultivation.talisman.passage.open"), "the second one makes a pair: " + overlay());
        pet(BeastKind.FLAME_FOX, 1);
        server.runOnServer(s -> Pets.body(player(s)).setNoAi(false));
        summon("husk", "a", 14, 5.5, "NoAI:1b");
        place(18, 120, 0.5, -90, 0);
        walk();
        check(me().x < -18 && Math.abs(me().z - 0.5) < 1.5, "walking into one leads out of the other (" + me() + ")");
        check(server.computeOnServer(s -> Pets.body(player(s)) != null && Pets.body(player(s)).distanceTo(player(s)) < 6), "the pet comes along");
        context.waitTicks(30);
        check(me().x < -18, "and one stays there");
        place(-15.5, 120, 0.5, 90, 0);
        walk();
        check(me().x > 18, "the way back works as well, as often as one likes (" + me() + ")");
        server.runOnServer(s -> foe(s, "a").setPos(-19.5, 120, 0.5));
        context.waitTicks(10);
        check(of("a", LivingEntity::getX) < -18, "monsters stay where they are");
        clear();
        commands("fill -20 120 -20 -20 124 20 minecraft:stone", "fill 20 120 -20 20 124 20 minecraft:stone");
        server.runOnServer(s -> Pets.stow(player(s)));

        // On the floor and under the ceiling; one torn off, and the third takes its place.
        commands("fill -3 124 -13 3 124 -7 minecraft:stone");
        ready();
        onFloor(Talisman.PASSAGE, 1, 10.5, 0.5);
        put(Talisman.PASSAGE, 1, new Vec3(0.5, 124, -9.5), new BlockPos(0, 124, -10), Direction.DOWN);
        place(8.5, 120, 0.5, -90, 0);
        walk();
        check(me().distanceTo(new Vec3(0.5, 120, -9.5)) < 2.5, "from the floor to below a ceiling (" + me() + ")");
        ready();
        commands("clear @p");
        place(12.5, 120, 0.5, 90, 38);
        click();
        check(stuck() == 1 && held() == 1, "an empty hand tears one off (" + stuck() + ", " + held() + ")");
        onFloor(Talisman.PASSAGE, 1, 6.5, 8.5);
        place(6.5, 120, 11.5, 180, 0);
        walk();
        check(me().distanceTo(new Vec3(0.5, 120, -9.5)) < 2.5, "and the other one takes the next partner (" + me() + ")");
        // The block it is on goes.
        ready();
        commands("setblock 0 124 -10 minecraft:air");
        context.waitTicks(15);
        check(stuck() == 1 && server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(0.5, 122, -9.5, 0.5, 122, -9.5).inflate(4)).size()) == 1, "without its block it falls off");
        place(6.5, 120, 11.5, 180, 0);
        walk();
        check(me().z > 5 || me().z > -12 && Math.abs(me().x - 6.5) < 1, "and the way is closed (" + me() + ")");
        clear();
        // Too far apart.
        commands("forceload add 180 0", "fill 178 119 -2 182 119 2 minecraft:stone");
        context.waitTicks(20);
        onFloor(Talisman.PASSAGE, 1, 0.5, 0.5);
        onFloor(Talisman.PASSAGE, 1, 180.5, 0.5);
        context.waitTicks(3);
        check(says("cultivation.talisman.passage.waiting"), "more than 128 blocks apart they do not find each other: " + overlay());
    }

    private void walk() {
        context.getInput().holdKey(o -> o.keyUp);
        var from = me();
        for (int i = 0; i < 40; i++) {
            context.waitTick();
            var now = me();
            if (now.distanceTo(from) > 3) break;
            from = now;
        }
        context.getInput().releaseKey(o -> o.keyUp);
        context.waitTicks(3);
    }

    // --- traps

    private void trap() {
        var kept = new int[1];
        var save = world(() -> {
            ready();
            place(0.5, 120, 0.5, 180, 30);
            hold(Talisman.FLAME, 3, 4);
            click();
            check(stuck() == 1 && held() == 3 && traps() == 1, "on the ground it waits as a trap");
            place(0.5, 120, -2.5, 180, 30);
            context.waitTicks(10);
            summon("cow", "cow", 0.5, -2.5, "NoAI:1b");
            context.waitTicks(10);
            check(stuck() == 1, "neither its owner nor a cow sets it off");
            ready();
            summon("husk", "a", 0.5, -9.5, STURDY);
            for (int i = 0; i < 100 && traps() > 0; i++) context.waitTick();
            context.waitTicks(1);
            float hit = lost("a");
            check(traps() == 0 && stuck() == 0 && hit >= 22 && hit < 24.1 && of("a", LivingEntity::getZ) < -3, "a husk that comes within two blocks does (" + hit + " at " + of("a", LivingEntity::getZ) + ")");
            check(lost("cow") == 0 && health() == 20, "and nobody else is hurt");
            clear();
            // Side by side: one after the other, so that none is wasted.
            place(0.5, 120, 14, 180, 0);
            for (int i = 0; i < 3; i++) onFloor(Talisman.BLADES, 1, 0.5 + i * 0.5, -3.5);
            summon("husk", "a", 0.5, -3.5, "NoAI:1b," + STURDY);
            context.waitTicks(60);
            check(about(lost("a"), 36) && traps() == 0, "three traps in one place all do their damage, even to one that stands still (" + lost("a") + ")");
            clear();
            // Torn off a wall, and by hand as well.
            commands("fill -2 120 -3 2 123 -3 minecraft:stone", "clear @p");
            put(Talisman.VINE, 2, new Vec3(0.5, 121.5, -2), new BlockPos(0, 121, -3), Direction.SOUTH);
            place(0.5, 120, 0.5, 180, 0);
            click();
            check(stuck() == 0 && held() == 1, "an empty hand takes a trap off the wall");
            clear();
            stress();
            // What is there when the world closes.
            clear();
            commands("clear @p");
            onFloor(Talisman.FLAME, 4, 5.5, -10.5);
            put(Talisman.PASSAGE, 1, new Vec3(-10.5, 120, 0.5), new BlockPos(-11, 119, 0), Direction.UP);
            put(Talisman.PASSAGE, 1, new Vec3(-10.5, 120, 9.5), new BlockPos(-11, 119, 9), Direction.UP);
            server.runOnServer(s -> player(s).setAttached(TalismanContent.BOOK, new TalismanBook(Map.of(Talisman.FLAME, 4, Talisman.GIANT, 2))));
            place(0.5, 120, 0.5, 180, 0);
            kept[0] = stuck();
        });
        try (TestSingleplayerContext world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(20);
            check(kept[0] == 3 && stuck() == 3 && traps() == 1, "all of them are still there after a restart (" + stuck() + ", " + traps() + ")");
            check(server.computeOnServer(s -> player(s).getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY)).equals(new TalismanBook(Map.of(Talisman.FLAME, 4, Talisman.GIANT, 2))), "and so is what the player can draw");
            summon("husk", "a", 5.5, -10.5, "NoAI:1b," + STURDY);
            context.waitTicks(4);
            check(lost("a") >= 30 && lost("a") < 32, "the trap still works, with its quality (" + lost("a") + ")");
            place(-10.5, 120, 3, 180, 0);
            walk();
            check(me().distanceTo(new Vec3(-10.5, 120, 9.5)) < 2.5, "and so does the pair (" + me() + ")");
        }
    }

    /** Five hundred traps and sixty husks that keep walking among them without ever coming near one. */
    private void stress() {
        place(0.5, 120, 22, 180, 20);
        commands("gamemode creative @p", "difficulty hard", "fill -24 124 -24 24 124 24 minecraft:glass");
        for (int i = 0; i < 60; i++) commands("summon husk " + (-14 + i % 10 * 3) + " 125 " + (-20 + i / 10 * 6) + " {Tags:[\"foe\"],PersistenceRequired:1b}");
        // On the glass above; the traps are more than two blocks below them.
        context.waitTicks(60);
        double without = pace();
        server.runOnServer(s -> {
            for (int i = 0; i < 500; i++) {
                double x = -23.5 + i % 32 * 1.45, z = -23.5 + i / 32 * 2.8;
                StuckTalisman.put(s.overworld(), player(s), Talisman.values()[i % 5], 5, new BlockHitResult(new Vec3(x, 120, z), Direction.UP, BlockPos.containing(x, 119, z), false));
            }
        });
        context.waitTicks(20);
        int there = traps();
        double with = pace();
        System.out.println("[cultivation] 500 traps: " + with + " ms a tick, without them " + without + " ms");
        context.takeScreenshot("talisman-500-traps");
        check(there == 500 && traps() == 500, "five hundred traps wait (" + there + ", " + traps() + ")");
        check(with - without < 3, "and hardly take any time (" + without + " → " + with + " ms)");
        commands("gamemode survival @p", "difficulty normal");
    }

    /** What a tick takes the server on average, over a hundred of them. */
    private double pace() {
        context.waitTicks(110);
        return server.computeOnServer(s -> s.getAverageTickTimeNanos() / 1e6);
    }

    // --- how they look

    private void look() {
        commands("gamemode creative @p", "time set noon", "gamerule send_command_feedback false");
        String[][] rows = {
            {"husk", "creeper", "skeleton", "spider", "enderman", "witch", "pillager"},
            {"slime", "magma_cube", "blaze", "guardian", "silverfish", "shulker", "phantom"},
            {"cultivation:goldrend_wolf", "cultivation:vine_spider", "cultivation:darkwater_turtle", "cultivation:flame_fox", "cultivation:mountain_bear"},
            {"piglin_brute", "hoglin", "warden", "drowned", "breeze", "vex", "endermite"}};
        for (int row = 0; row < rows.length; row++) {
            double gap = row == 2 ? 4 : 2.6;
            for (int i = 0; i < rows[row].length; i++) summon(rows[row][i], "m" + i, 0.5 + (i - (rows[row].length - 1) / 2.0) * gap, 121, -5, "NoAI:1b,NoGravity:1b,Rotation:[0f,0f],Size:1,equipment:{head:{id:\"minecraft:leather_helmet\"}},IsImmuneToZombification:1b");
            int all = row;
            server.runOnServer(s -> {
                for (int i = 0; i < rows[all].length; i++) {
                    var sheets = new ArrayList<Sheet>();
                    for (int n = 0; n < (i == 0 ? 3 : 1); n++) sheets.add(new Sheet(Talisman.values()[(i + all) % Talisman.values().length], 3, player(s).getUUID(), 0, Sheet.OPEN));
                    foe(s, "m" + i).setAttached(TalismanContent.WORN, sheets);
                    foe(s, "m" + i).setYHeadRot(0);
                    foe(s, "m" + i).setYBodyRot(0);
                }
            });
            place(0.5, 120, row == 2 ? 6 : 4, 180, 0);
            context.waitTicks(25);
            context.takeScreenshot("talisman-worn-" + (row + 1));
            clear();
        }
        summon("ghast", "a", 0.5, 122, -12, "NoAI:1b,Rotation:[0f,0f]");
        summon("wither", "b", -7.5, 121, -8, "NoAI:1b,Rotation:[0f,0f]");
        server.runOnServer(s -> { for (String tag : new String[] {"a", "b"}) foe(s, tag).setAttached(TalismanContent.WORN, List.of(new Sheet(Talisman.FLAME, 3, player(s).getUUID(), 0, Sheet.OPEN))); });
        place(0.5, 120, 0.5, 180, -8);
        context.waitTicks(10);
        context.takeScreenshot("talisman-worn-ghast");
        clear();

        // On walls, on the floor and under a ceiling.
        commands("fill -8 120 -5 8 124 -5 minecraft:stone", "fill -8 124 -5 8 124 -2 minecraft:stone");
        for (int i = 0; i < 11; i++) put(Talisman.values()[i], 3, new Vec3(-4.5 + i, 121.6, -4), new BlockPos(-5 + i, 121, -5), Direction.SOUTH);
        for (int i = 0; i < 5; i++) {
            put(Talisman.values()[i], 3, new Vec3(-2.5 + i * 1.5, 120, -2.5), BlockPos.containing(-2.5 + i * 1.5, 119, -2.5), Direction.UP);
            put(Talisman.values()[i], 3, new Vec3(-2.5 + i * 1.5, 124, -2.5), BlockPos.containing(-2.5 + i * 1.5, 124, -2.5), Direction.DOWN);
        }
        place(0.5, 120, 2.5, 180, 0);
        context.waitTicks(10);
        context.takeScreenshot("talisman-on-blocks");
        clear();

        // The player, from the front, and one on its way.
        server.runOnServer(s -> TalismanArts.stick(player(s), player(s), Talisman.SWIFT, 3));
        ready();
        context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(5);
        context.takeScreenshot("talisman-worn-player");
        context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        place(0.5, 120, 20, 180, -3);
        hold(Talisman.FLAME, 3, 4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        context.takeScreenshot("talisman-flying");

        // The five qualities.
        commands("clear @p", "gamemode survival @p");
        for (int row = 0; row < 5; row++) for (int i = 0; i < 9 && row * 9 + i < 36; i++) {
            int slot = row * 9 + i;
            server.runOnServer(s -> {
                if (slot / 5 < 7) player(s).getInventory().setItem(slot, dev.alan.cultivation.talisman.TalismanItem.stack(Talisman.values()[slot / 5], slot % 5 + 1, 8));
            });
        }
        context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(3);
        for (int quality = 1; quality <= 5; quality++) {
            int slot = quality;
            double[] at = context.computeOnClient(mc -> new double[] {((mc.gui.screen().width - 176) / 2.0 + 8 + 18 * (slot - 1) + 8) * mc.getWindow().getGuiScale(), ((mc.gui.screen().height - 166) / 2.0 + 142 + 8) * mc.getWindow().getGuiScale()});
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(3);
            context.takeScreenshot("talisman-quality-" + quality);
        }
        context.setScreen(() -> null);
    }
}
