package dev.alan.cultivation.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.client.CultivationClient;
import dev.alan.cultivation.client.CultivationScreen;
import dev.alan.cultivation.client.SpellWheelScreen;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.SeatEntity;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.sword.SwordEntity;
import dev.alan.cultivation.sword.SwordFlight;
import dev.alan.cultivation.sword.SwordIntent;
import dev.alan.cultivation.tribulation.Tribulation;
import dev.alan.cultivation.tribulation.TribulationDefense;
import dev.alan.cultivation.tribulation.Tribulations;
import dev.alan.shapeshift.ShapeshiftMod;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The sword path from first swing to sword domain, driven with real key presses, and every way a tribulation can go. */
public final class CultivationGameTest implements FabricClientGameTest {
    private static final List<String> FAILURES = new ArrayList<>();
    private ClientGameTestContext context;
    private TestServerContext server;

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            for (String command : new String[] {
                "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule natural_health_regeneration false", "gamerule keep_inventory true",
                "gamerule immediate_respawn true", "time set noon", "weather clear", "gamemode survival @p", "setworldspawn 0 120 0",
                "fill -24 119 -24 24 119 24 minecraft:grass_block", "fill -24 120 -24 24 135 24 minecraft:air", "give @p minecraft:diamond_sword",
            }) server.runCommand(command);
            place();
            // CULTIVATION_PART=spell skips the sword path while working on the other one.
            if (!"spell".equals(System.getenv("CULTIVATION_PART"))) {
                paths();
                practice();
                qi();
                flight();
                myriad();
                domain();
                tribulations();
            }
            meditation();
            spells();
            combinations();
            soulWalk();
            spellFlight();
            giant();
            if (!FAILURES.isEmpty()) throw new AssertionError("Failed: " + String.join("; ", FAILURES));
        }
    }

    private void paths() {
        check(!server.computeOnServer(s -> Tribulations.start(player(s))), "a mortal cannot start a tribulation");
        press(CultivationClient.MENU);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof CultivationScreen), "the menu key opens the screen");
        context.takeScreenshot("cultivation-screen-mortal");
        check(!server.computeOnServer(s -> Cultivations.select(player(s), CultivationMod.id("pill"))), "closed paths cannot be walked");
        context.clickScreenButton("cultivation.path.cultivation.sword");
        context.waitTicks(5);
        check(server.computeOnServer(s -> Cultivations.path(player(s)) == CultivationMod.SWORD), "the screen button starts the sword path");
        check(near(server.computeOnServer(s -> player(s).getMaxHealth()), 22), "the first realm adds 2 max health");
        server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
        context.setScreen(() -> null);
    }

    private void practice() {
        context.waitTicks(20);
        context.getInput().lookAt(180, -40);
        swing();
        check(progress().equals(new PathProgress(0, 1, 1)), "a full swing at air gives 1 (" + progress() + ")");
        swingNow();
        check(progress().mastery() == 1, "a swing without charge gives nothing");
        server.runCommand("summon minecraft:zombie 0 120 -2 {NoAI:1b,equipment:{head:{id:\"minecraft:stone_button\"}}}");
        context.getInput().lookAt(180, 20);
        context.waitTicks(20);
        swing();
        check(progress().mastery() == 1 + 7, "hitting a zombie gives 7 (" + progress() + ")");
        clear();
        server.runCommand("summon minecraft:iron_golem 0 120 -2 {NoAI:1b}");
        context.waitTicks(20);
        swing();
        check(progress().mastery() == 8 + 23, "a stronger target gives more (" + progress() + ")");
        clear();
    }

    private void qi() {
        intent(SwordIntent.SWORD_QI.need);
        server.runCommand("summon minecraft:pig 0 120 -10 {NoAI:1b,Health:10f}");
        context.getInput().lookAt(180, 5);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(20);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.takeScreenshot("cultivation-sword-qi");
        context.waitTicks(10);
        check(health(EntityTypes.PIG) == 2, "sword qi cuts a pig ten blocks away with the sword's own damage (" + health(EntityTypes.PIG) + ")");
        clear();
        server.runCommand("summon minecraft:pig 0 120 -10 {NoAI:1b}");
        server.runCommand("fill -2 120 -6 2 123 -6 minecraft:stone");
        context.waitTicks(20);
        swing();
        context.waitTicks(10);
        check(health(EntityTypes.PIG) == 10, "a wall stops sword qi");
        server.runCommand("fill -2 120 -6 2 123 -6 minecraft:air");
        clear();
    }

    private void flight() {
        press(CultivationClient.ARTS[0]);
        check(!server.computeOnServer(s -> player(s).getAbilities().mayfly), "sword flight has to be learned first");
        intent(SwordIntent.SWORD_FLIGHT.need);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        press(CultivationClient.ARTS[0]);
        context.waitTicks(15);
        double height = server.computeOnServer(s -> player(s).getY());
        check(server.computeOnServer(s -> player(s).getAbilities().flying) && height > 120.5, "the sword lifts off (y " + height + ")");
        check(swords(SwordEntity.Role.MOUNT) == 1, "there is a sword under the feet");
        check(camera() == CameraType.THIRD_PERSON_BACK, "the flight is seen from behind");
        context.getInput().lookAt(200, 15);
        context.waitTicks(5);
        context.takeScreenshot("cultivation-sword-flight");
        context.getInput().holdKeyFor(o -> o.keyUp, 20);
        check(server.computeOnServer(s -> player(s).position().horizontalDistance()) > 5, "it flies forward");
        server.runCommand("tp @p 0 133 0");
        context.waitTicks(5);
        press(CultivationClient.ARTS[0]);
        check(!server.computeOnServer(s -> player(s).getAbilities().mayfly), "the same key ends the flight");
        context.waitTicks(40);
        check(server.computeOnServer(s -> player(s).onGround() && player(s).getHealth() == player(s).getMaxHealth()), "stepping off high up does not hurt");
        check(swords(SwordEntity.Role.MOUNT) == 0, "the sword is gone");
        check(near(server.computeOnServer(s -> player(s).getAbilities().getFlyingSpeed()), 0.05f), "the flying speed is back to normal");
        check(camera() == CameraType.FIRST_PERSON, "landing brings the old view back");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        place();
    }

    private void myriad() {
        intent(SwordIntent.MYRIAD_SWORDS.need);
        press(CultivationClient.ARTS[1]);
        context.waitTicks(5);
        check(swords(SwordEntity.Role.HUNTER) == 6, "six swords wait behind the back");
        context.takeScreenshot("cultivation-myriad-waiting");
        server.runCommand("summon minecraft:enderman 4 120 -4 {NoAI:1b}");
        server.runCommand("summon minecraft:cow -4 120 -4 {NoAI:1b}");
        context.waitTicks(40);
        check(health(EntityTypes.ENDERMAN) == 40 && health(EntityTypes.COW) == 10, "neutral mobs and animals are left alone");
        int before = progress().mastery();
        server.runCommand("summon minecraft:ravager 0 120 -10 {NoAI:1b}");
        context.waitTicks(16);
        context.takeScreenshot("cultivation-myriad-hunting");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:iron_pickaxe");
        context.waitTicks(60);
        check(health(EntityTypes.RAVAGER) < 60, "the swords chase a ravager by themselves, even with a pickaxe in hand (" + health(EntityTypes.RAVAGER) + ")");
        check(progress().mastery() > before, "their hits are practice too");
        server.runCommand("kill @e[type=minecraft:ravager]");
        context.waitTicks(60);
        check(server.computeOnServer(s -> swordList(s).stream().noneMatch(SwordEntity::striking)), "without enemies they return");
        // Transforming ends every art.
        server.runCommand("execute as @p run shapeshift unlockall");
        server.runOnServer(s -> player(s).setAttached(ShapeshiftMod.FORM, "minecraft:pig"));
        context.waitTicks(3);
        check(swords(SwordEntity.Role.HUNTER) == 0, "taking a form sends the swords away");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
        press(CultivationClient.ARTS[1]);
        check(swords(SwordEntity.Role.HUNTER) == 0, "arts need the human form");
        server.runOnServer(s -> player(s).removeAttached(ShapeshiftMod.FORM));
        clear();
    }

    private void domain() {
        intent(SwordIntent.SWORD_DOMAIN.need);
        server.runCommand("summon minecraft:ravager 5 120 -3 {NoAI:1b}");
        server.runCommand("summon minecraft:zombie 0 120 -14 {NoAI:1b,equipment:{head:{id:\"minecraft:stone_button\"}}}");
        press(CultivationClient.ARTS[2]);
        context.waitTicks(30);
        context.takeScreenshot("cultivation-sword-domain");
        check(swords(SwordEntity.Role.DOMAIN) == 12, "twelve swords circle the domain");
        check(health(EntityTypes.RAVAGER) < 95, "the domain keeps cutting what is inside (" + health(EntityTypes.RAVAGER) + ")");
        check(health(EntityTypes.ZOMBIE) == 20, "and leaves alone what is outside");
        press(CultivationClient.MENU);
        context.takeScreenshot("cultivation-screen-sword");
        context.setScreen(() -> null);
        press(CultivationClient.ARTS[2]);
        context.waitTicks(3);
        check(swords(SwordEntity.Role.DOMAIN) == 0, "the same key closes the domain");
        clear();
    }

    private void tribulations() {
        // A cheat: every hook is asked, a strike can be led elsewhere, and the verdict can be changed.
        var seen = Collections.synchronizedList(new ArrayList<String>());
        var cheat = new TribulationDefense() {
            @Override public void onStart(Tribulation t) { seen.add("start"); t.strikes = 1; }
            @Override public Vec3 chooseTarget(Tribulation t, Vec3 target) { seen.add("target"); return target.add(6, 0, 0); }
            @Override public boolean judge(Tribulation t, boolean success) { seen.add("judge " + success); return false; }
        };
        var id = CultivationMod.id("test_cheat");
        server.runOnServer(s -> TribulationDefense.register(id, cheat));
        set("realm 0");
        press(CultivationClient.TRIBULATION);
        waitForEnd();
        server.runOnServer(s -> TribulationDefense.unregister(id));
        check(seen.equals(List.of("start", "target", "judge true")) && progress().realm() == 0, "defences see all moments and can change the verdict " + seen);
        check(server.computeOnServer(s -> player(s).getHealth() == player(s).getMaxHealth()), "a strike led elsewhere does no damage");

        // Peak of the realm: standing still without armor is survivable (3 x 4.8 of 22).
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
        set("progress 500");
        press(CultivationClient.TRIBULATION);
        check(server.computeOnServer(s -> Tribulations.active(player(s))), "the key starts a tribulation");
        check(!server.computeOnServer(s -> Tribulations.start(player(s))), "only one at a time");
        context.waitTicks(80);
        context.takeScreenshot("cultivation-tribulation-ring");
        context.waitTicks(13);
        context.takeScreenshot("cultivation-tribulation-strike");
        context.waitTicks(10);
        float hurt = server.computeOnServer(s -> player(s).getHealth());
        check(near(hurt, 22 - 4.8f), "one strike at the peak does 4.8 (" + hurt + ")");
        waitForEnd();
        check(progress().realm() == 1 && progress().cultivation() == 0 && progress().mastery() >= 12000, "survived: next realm, intent kept (" + progress() + ")");
        check(server.computeOnServer(s -> player(s).getHealth() == 30 && player(s).getMaxHealth() == 30), "the new realm heals and adds health");
        check(server.computeOnServer(s -> player(s).getRemainingFireTicks() <= 0 && s.overworld().getBlockState(player(s).blockPosition()).isAir()), "no fire");

        // Swinging a sword cuts the lightning, even in the early stage of a harder tribulation.
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
        context.getInput().lookAt(180, -40);
        press(CultivationClient.TRIBULATION);
        while (server.computeOnServer(s -> Tribulations.active(player(s)))) {
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(4);
        }
        check(progress().realm() == 2 && server.computeOnServer(s -> !player(s).isDeadOrDying()), "parrying every strike succeeds (" + progress() + ")");

        // Standing still at the early stage kills; nothing is lost but the attempt.
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
        set("progress 100");
        press(CultivationClient.TRIBULATION);
        waitForEnd();
        context.waitTicks(20);
        check(progress().realm() == 2 && progress().cultivation() == 100, "death costs neither realm nor cultivation (" + progress() + ")");
        check(server.computeOnServer(s -> player(s).isAlive() && player(s).getMaxHealth() == 40 && player(s).getHealth() == 40), "the realm's health is back after respawning ("
            + server.computeOnServer(s -> player(s).isAlive() + " " + player(s).getHealth() + "/" + player(s).getMaxHealth()) + ")");

        // The top realm has nothing after it.
        set("realm 4");
        check(!server.computeOnServer(s -> Tribulations.start(player(s))), "the last realm has no tribulation");
    }

    // --- the spell path

    private void meditation() {
        clear();
        press(CultivationClient.MENU);
        context.clickScreenButton("cultivation.path.cultivation.spell");
        context.waitTicks(5);
        context.setScreen(() -> null);
        check(server.computeOnServer(s -> Cultivations.path(player(s)) == CultivationMod.SPELL), "the spell path is open");
        check(progress().equals(PathProgress.START), "a new path starts from nothing");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        place();
        press(CultivationClient.MEDITATE);
        context.waitTicks(65);
        context.takeScreenshot("cultivation-meditation");
        int earth = energy(Element.EARTH);
        check(server.computeOnServer(s -> player(s).getVehicle() instanceof SeatEntity), "the key sits down");
        check(earth >= 3 && earth <= 4 && progress().cultivation() == earth * 5, "a second gives 1 earth energy and 5 cultivation on the plains (" + earth + ", " + progress() + ")");
        press(CultivationClient.MEDITATE);
        context.waitTicks(3);
        check(server.computeOnServer(s -> !player(s).isPassenger() && Math.abs(player(s).getY() - 120) < 0.1 && s.overworld().getEntities(CultivationMod.SEAT, e -> true).isEmpty()),
            "the same key stands up on the same spot");

        double single = jump(false), twice = jump(true);
        check(single < 1.5 && twice > 2, "the second jump goes higher (" + single + ", " + twice + ")");

        set("realm 1");
        server.runOnServer(s -> player(s).setHealth(30));
        server.runCommand("damage @p 10 minecraft:magic");
        context.waitTicks(2);
        check(near(server.computeOnServer(s -> player(s).getHealth()), 22), "the shield takes a fifth off (" + server.computeOnServer(s -> player(s).getHealth()) + ")");
    }

    private double jump(boolean twice) {
        place();
        context.getInput().holdKeyFor(o -> o.keyJump, 2);
        double top = 0;
        for (int i = 0; i < 30; i++) {
            if (twice && i == 4) context.getInput().holdKeyFor(o -> o.keyJump, 2);
            context.waitTick();
            top = Math.max(top, context.computeOnClient(mc -> mc.player.getY()) - 120);
        }
        return top;
    }

    private void spells() {
        set("energy 120");
        check(server.computeOnServer(s -> SpellArts.book(player(s)).selected().isEmpty()), "no spells before golden core");
        set("realm 2");
        check(server.computeOnServer(s -> SpellArts.book(player(s)).selected().isPresent()), "golden core teaches them");
        server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));

        // Straight up is wood; the next one clockwise is fire.
        wheel("cultivation-wheel", new int[] {0, -60});
        check(selected() == Spell.VINES, "the wheel picks one element (" + selected() + ")");
        wheel(null, new int[] {0, -60}, new int[] {80, -20});
        check(selected() == Spell.FIREBALL, "without a nascent soul the last element counts (" + selected() + ")");

        server.runOnServer(s -> player(s).setHealth(10));
        cast(Spell.VINES, "minecraft:ravager 0 120 -8 {NoAI:1b}", 8);
        check(health(EntityTypes.RAVAGER) == 94 && server.computeOnServer(s -> player(s).getHealth()) == 14, "vines hurt and heal (" + health(EntityTypes.RAVAGER) + ", "
            + server.computeOnServer(s -> player(s).getHealth()) + ")");
        clear();
        cast(Spell.GOLDEN_NEEDLES, "minecraft:ravager 0 120 -8 {NoAI:1b}", 3);
        context.waitTicks(10);
        check(health(EntityTypes.RAVAGER) <= 90, "needles pierce (" + health(EntityTypes.RAVAGER) + ")");
        clear();
        server.runCommand("setblock 0 120 -4 minecraft:fire");
        cast(Spell.TIDE, "minecraft:ravager 0 120 -7 {}", 6);
        context.waitTicks(20);
        check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, e -> true).stream().allMatch(e -> e.getZ() < -8)), "the tide pushes");
        check(server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0, 120, -4)).isAir()), "and puts out fire");
        clear();
        server.runCommand("summon minecraft:cow 2 120 -9 {NoAI:1b}");
        cast(Spell.FIREBALL, "minecraft:ravager 0 120 -9 {NoAI:1b}", 3);
        context.waitTicks(15);
        check(health(EntityTypes.RAVAGER) <= 85 && health(EntityTypes.COW) == 10, "the fireball burns enemies, not cattle (" + health(EntityTypes.RAVAGER) + ", " + health(EntityTypes.COW) + ")");
        check(blocks(Blocks.GRASS_BLOCK) == 49 * 49, "the ground is untouched");
        clear();
        cast(Spell.STONE_WALL, null, 5);
        int stones = blocks(CultivationMod.CONJURED_STONE);
        check(stones == 15, "a wall of 5 by 3 (" + stones + ")");

        // Behind the wall lightning does nothing, once.
        set("progress 0");
        server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
        press(CultivationClient.TRIBULATION);
        context.waitTicks(95);
        check(server.computeOnServer(s -> player(s).getHealth() == player(s).getMaxHealth()) && blocks(CultivationMod.CONJURED_STONE) == 0, "the wall takes one strike and shatters");
        server.runOnServer(s -> Tribulations.onDeath(player(s)));
        // Left standing at the edge; combinations() looks again when its time is up.
        server.runCommand("tp @p 18 120 12 0 0");
        context.waitTicks(5);
        press(CultivationClient.ARTS[SpellArts.CAST]);
        check(blocks(CultivationMod.CONJURED_STONE) == 15, "another wall stands");
        place();
    }

    private void combinations() {
        set("realm 3");
        server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
        wheel("cultivation-wheel-combo", new int[] {0, -60}, new int[] {80, -20});
        check(selected() == Spell.FIRE_PHOENIX, "two elements make a combination (" + selected() + ")");
        String ravager = "minecraft:ravager 0 120 -9 {NoAI:1b}";
        for (Spell spell : new Spell[] {Spell.ICE_LANCE, Spell.MOLTEN_RAIN, Spell.EARTH_SPIKES, Spell.FIRE_PHOENIX, Spell.METEOR, Spell.SWAMP}) {
            cast(spell, ravager, spell == Spell.METEOR ? 17 : spell == Spell.MOLTEN_RAIN ? 25 : spell == Spell.ICE_LANCE ? 3 : 9);
            context.waitTicks(45);
            check(health(EntityTypes.RAVAGER) < 100, spell + " hurts (" + health(EntityTypes.RAVAGER) + ")");
            clear();
            if (spell == Spell.SWAMP) context.waitTicks(90);
        }
        check(blocks(CultivationMod.CONJURED_STONE) == 0, "walls crumble by themselves");
        check(blocks(Blocks.GRASS_BLOCK) == 49 * 49, "no combination leaves a mark on the ground");
        cast(Spell.SWAMP, "minecraft:ravager 0 120 -11 {}", 20);
        double before = server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, e -> true).getFirst().getZ());
        context.waitTicks(40);
        double after = server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, e -> true).getFirst().getZ());
        check(Math.abs(after - before) < 0.3, "mud holds a walking ravager (" + before + ", " + after + ")");
        clear();
        cast(Spell.LEAF_BLADES, "minecraft:ravager 2 120 0 {NoAI:1b}", 12);
        context.waitTicks(20);
        check(health(EntityTypes.RAVAGER) < 90, "leaves cut what stands close (" + health(EntityTypes.RAVAGER) + ")");
        clear();
        server.runOnServer(s -> player(s).setHealth(10));
        cast(Spell.HEALING_RAIN, null, 20);
        context.waitTicks(40);
        check(server.computeOnServer(s -> player(s).getHealth()) > 16, "the rain heals");
        cast(Spell.TREE_SPIRIT, null, 10);
        server.runCommand("summon minecraft:ravager 0 120 -7 {NoAI:1b}");
        context.waitTicks(100);
        context.takeScreenshot("cultivation-tree-spirit-fighting");
        check(health(EntityTypes.RAVAGER) < 100, "the tree spirit fights (" + health(EntityTypes.RAVAGER) + ")");
        clear();
        server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
        cast(Spell.STEAM_BURST, null, 8);
        check(context.computeOnClient(mc -> mc.player.getY()) > 126, "steam throws the caster up (" + context.computeOnClient(mc -> mc.player.getY()) + ")");
        context.waitTicks(70);
        check(server.computeOnServer(s -> player(s).onGround() && player(s).getHealth() == player(s).getMaxHealth()), "and the landing is safe");
        place();
    }

    private void soulWalk() {
        press(CultivationClient.ARTS[SpellArts.SOUL]);
        context.waitTicks(5);
        check(server.computeOnServer(s -> player(s).isSpectator() && bodies(s) == 1), "the soul leaves a body behind");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("tp @p 0 122 6 180 20");
        context.waitTicks(5);
        context.takeScreenshot("cultivation-soul-walk");
        press(CultivationClient.ARTS[SpellArts.SOUL]);
        context.waitTicks(5);
        check(home(), "the same key returns to the body");
        press(CultivationClient.ARTS[SpellArts.SOUL]);
        server.runCommand("tp @p 10 125 10");
        context.waitTicks(3);
        float before = server.computeOnServer(s -> player(s).getHealth());
        server.runCommand("damage @e[type=minecraft:mannequin,limit=1] 10 minecraft:magic");
        context.waitTicks(5);
        float after = server.computeOnServer(s -> player(s).getHealth());
        check(home() && near(before - after, 6), "hurting the body calls the soul back and hurts (" + before + ", " + after + ")");
    }

    private boolean home() {
        return server.computeOnServer(s -> player(s).gameMode() == GameType.SURVIVAL && bodies(s) == 0 && player(s).position().distanceTo(new Vec3(0.5, 120, 0.5)) < 0.5
            && !player(s).hasAttached(CultivationMod.SOUL_ANCHOR));
    }

    private static int bodies(net.minecraft.server.MinecraftServer s) { return s.overworld().getEntities(EntityTypes.MANNEQUIN, e -> !e.isRemoved()).size(); }

    private void spellFlight() {
        var fly = CultivationClient.ARTS[SpellArts.FLIGHT];
        var soul = CultivationClient.ARTS[SpellArts.SOUL];
        clear();
        place();
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
        set("realm 0");
        press(fly);
        check(!riding(), "the spell path flies from foundation on");
        set("realm 1");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
        press(fly);
        check(!riding(), "taking off needs a sword in hand");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
        press(fly);
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:stick");
        context.waitTicks(15);
        check(riding() && swords(SwordEntity.Role.MOUNT) == 1, "foundation is enough, and the hand is free afterwards");
        check(camera() == CameraType.THIRD_PERSON_BACK, "seen from behind here too");
        server.runCommand("tp @p 0 128 0 180 10");
        context.waitTicks(10);
        context.takeScreenshot("cultivation-spell-flight");

        set("realm 2");
        server.runOnServer(s -> SpellArts.select(player(s), Spell.STONE_WALL));
        int stones = blocks(CultivationMod.CONJURED_STONE);
        server.runCommand("tp @p 0 123 0 180 60");
        context.waitTicks(5);
        press(CultivationClient.ARTS[SpellArts.CAST]);
        context.waitTicks(5);
        check(riding() && blocks(CultivationMod.CONJURED_STONE) > stones, "spells work in flight");

        // The soul leaves in mid-air: body and sword hang there, and the flight goes on afterwards.
        set("realm 3");
        server.runCommand("tp @p 0 130 0 180 10");
        context.waitTicks(5);
        press(soul);
        context.waitTicks(20);
        check(server.computeOnServer(s -> player(s).isSpectator() && s.overworld().getEntities(EntityTypes.MANNEQUIN, e -> Math.abs(e.getY() - 130) < 0.1).size() == 1
            && swordList(s).stream().anyMatch(e -> e.role() == SwordEntity.Role.MOUNT && Math.abs(e.getY() - 130) < 0.1)), "the body hangs in the air on its sword");
        check(camera() == CameraType.FIRST_PERSON, "the soul sees through its own eyes");
        server.runCommand("tp @p 3 131 5 150 10");
        context.waitTicks(5);
        context.takeScreenshot("cultivation-soul-hover");
        press(soul);
        context.waitTicks(20);
        check(server.computeOnServer(s -> !player(s).isSpectator() && Math.abs(player(s).getY() - 130) < 0.5) && riding() && swords(SwordEntity.Role.MOUNT) == 1, "back in the body it flies on");
        check(camera() == CameraType.THIRD_PERSON_BACK, "and is seen from behind again");
        press(soul);
        context.waitTicks(5);
        server.runCommand("damage @e[type=minecraft:mannequin,limit=1] 4 minecraft:magic");
        context.waitTicks(20);
        check(server.computeOnServer(s -> !player(s).isSpectator() && Math.abs(player(s).getY() - 130) < 0.5) && riding(), "a blow to the body does not knock it off the sword");

        // Giant and flight take turns.
        set("realm 4");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
        float health = server.computeOnServer(s -> player(s).getHealth());
        press(CultivationClient.ARTS[SpellArts.GIANT]);
        context.waitTicks(3);
        check(!riding() && near(server.computeOnServer(s -> player(s).getScale()), 4) && swords(SwordEntity.Role.MOUNT) == 0, "growing in the air ends the flight");
        context.waitTicks(60);
        check(server.computeOnServer(s -> player(s).onGround()) && near(server.computeOnServer(s -> player(s).getHealth()), health), "the giant lands unhurt");
        press(fly);
        context.waitTicks(15);
        check(riding() && near(server.computeOnServer(s -> player(s).getScale()), 1), "a giant shrinks to take off");
        press(fly);
        context.waitTicks(30);
        check(!riding() && swords(SwordEntity.Role.MOUNT) == 0 && camera() == CameraType.FIRST_PERSON, "the same key ends it and the view returns");
        set("realm 3");
        place();
    }

    private boolean riding() { return server.computeOnServer(s -> SwordFlight.active(player(s)) && player(s).getAbilities().flying); }

    private CameraType camera() { return context.computeOnClient(mc -> mc.options.getCameraType()); }

    private void giant() {
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        press(CultivationClient.ARTS[SpellArts.GIANT]);
        check(near(server.computeOnServer(s -> player(s).getScale()), 1), "the giant form needs the last realm");
        set("realm 4");
        press(CultivationClient.ARTS[SpellArts.GIANT]);
        server.runCommand("summon minecraft:zombie 0 120 -9 {NoAI:1b,equipment:{head:{id:\"minecraft:stone_button\"}}}");
        context.waitTicks(20);
        check(near(server.computeOnServer(s -> player(s).getScale()), 4), "four times as tall");
        context.takeScreenshot("cultivation-giant");
        cast(Spell.STONE_WALL, null, 5);
        check(blocks(CultivationMod.CONJURED_STONE) >= 9 * 5, "its walls are bigger (" + blocks(CultivationMod.CONJURED_STONE) + ")");
        press(CultivationClient.MENU);
        context.takeScreenshot("cultivation-screen-spell");
        context.setScreen(() -> null);
        press(CultivationClient.ARTS[SpellArts.GIANT]);
        check(near(server.computeOnServer(s -> player(s).getScale()), 1), "the same key shrinks back");
    }

    /** Casts at whatever is summoned in front, with the real cast key, and takes a picture after some ticks. */
    private void cast(Spell spell, String summon, int pictureAfter) {
        place();
        if (summon != null) server.runCommand("summon " + summon);
        context.getInput().lookAt(180, 8);
        context.waitTicks(3);
        server.runOnServer(s -> SpellArts.select(player(s), spell));
        // Whatever flies away is seen best through the caster's eyes.
        boolean own = spell == Spell.LEAF_BLADES || spell == Spell.HEALING_RAIN || spell == Spell.TREE_SPIRIT || spell == Spell.STEAM_BURST || spell == Spell.STONE_WALL;
        context.runOnClient(mc -> mc.options.setCameraType(own ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON));
        context.waitTicks(2);
        context.getInput().pressKey(CultivationClient.ARTS[SpellArts.CAST]);
        context.waitTicks(pictureAfter);
        context.takeScreenshot("cultivation-spell-" + spell.getSerializedName().replace('_', '-'));
    }

    /** Holds the wheel key, moves the mouse through points given in gui pixels from the middle, and lets go. */
    private void wheel(String picture, int[]... points) {
        context.getInput().holdKey(CultivationClient.ARTS[SpellArts.WHEEL]);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof SpellWheelScreen), "holding the key opens the wheel");
        for (int[] point : points) {
            double[] at = context.computeOnClient(mc -> new double[] {(mc.getWindow().getGuiScaledWidth() / 2.0 + point[0]) * mc.getWindow().getGuiScale(),
                (mc.getWindow().getGuiScaledHeight() / 2.0 + point[1]) * mc.getWindow().getGuiScale()});
            context.getInput().setCursorPos(at[0], at[1]);
            context.waitTicks(2);
        }
        if (picture != null) context.takeScreenshot(picture);
        context.getInput().releaseKey(CultivationClient.ARTS[SpellArts.WHEEL]);
        context.waitTicks(4);
        check(context.computeOnClient(mc -> mc.gui.screen() == null), "letting go closes it");
    }

    private Spell selected() { return server.computeOnServer(s -> SpellArts.book(player(s)).selected().orElse(null)); }

    private int energy(Element element) { return server.computeOnServer(s -> SpellArts.book(player(s)).energy(element)); }

    private int blocks(Block block) {
        return server.computeOnServer(s -> {
            int count = 0;
            for (BlockPos pos : BlockPos.betweenClosed(-24, 119, -24, 24, 130, 24)) if (s.overworld().getBlockState(pos).is(block)) count++;
            return count;
        });
    }

    // --- helpers

    private void waitForEnd() {
        for (int i = 0; i < 200; i++) {
            if (!server.computeOnServer(s -> Tribulations.active(player(s)))) return;
            context.waitTicks(5);
        }
        throw new AssertionError("the tribulation never ended");
    }

    private void press(KeyMapping key) {
        context.getInput().pressKey(key);
        context.waitTicks(4);
    }

    /** A fully charged swing. */
    private void swing() {
        context.waitTicks(15);
        swingNow();
    }

    private void swingNow() {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private void set(String command) {
        server.runCommand("execute as @p run cultivation " + command);
        context.waitTicks(2);
    }

    private void intent(int value) { set("mastery " + value); }

    private void place() {
        server.runCommand("tp @p 0 120 0 180 0");
        context.waitTicks(5);
    }

    private void clear() {
        server.runCommand("kill @e[type=!minecraft:player]");
        context.waitTicks(25);
    }

    private PathProgress progress() { return server.computeOnServer(s -> Cultivations.progress(player(s))); }

    private float health(EntityType<? extends LivingEntity> type) {
        return server.computeOnServer(s -> s.overworld().getEntities(type, LivingEntity::isAlive).stream().findFirst().map(LivingEntity::getHealth).orElse(0f));
    }

    private static List<? extends SwordEntity> swordList(net.minecraft.server.MinecraftServer s) {
        return s.overworld().getEntities(CultivationMod.FLYING_SWORD, e -> !e.isRemoved());
    }

    private int swords(SwordEntity.Role role) {
        return server.computeOnServer(s -> (int) swordList(s).stream().filter(e -> e.role() == role).count());
    }

    private static boolean near(float a, float b) { return Math.abs(a - b) < 0.01f; }

    private static ServerPlayer player(net.minecraft.server.MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }

    private static void check(boolean ok, String what) {
        // Keep going, so one run shows everything that is wrong.
        if (!ok) FAILURES.add(what);
        System.out.println((ok ? "[cultivation] ok: " : "[cultivation] FAILED: ") + what);
    }
}
