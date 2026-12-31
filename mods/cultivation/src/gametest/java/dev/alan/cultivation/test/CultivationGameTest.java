package dev.alan.cultivation.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.AlchemyMenu;
import dev.alan.cultivation.alchemy.BrewOrder;
import dev.alan.cultivation.alchemy.Catalyst;
import dev.alan.cultivation.alchemy.CauldronSkill;
import dev.alan.cultivation.alchemy.CauldronType;
import dev.alan.cultivation.alchemy.ElementStore;
import dev.alan.cultivation.alchemy.Herb;
import dev.alan.cultivation.alchemy.Pill;
import dev.alan.cultivation.alchemy.PillArts;
import dev.alan.cultivation.alchemy.PillItem;
import dev.alan.cultivation.array.ArrayBlock;
import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.ArrayEye;
import dev.alan.cultivation.array.ArrayMenu;
import dev.alan.cultivation.array.ArrayState;
import dev.alan.cultivation.array.ArrayType;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.bag.BagContent;
import dev.alan.cultivation.bag.BagMark;
import dev.alan.cultivation.bag.BagMenu;
import dev.alan.cultivation.bag.BagStore;
import dev.alan.cultivation.bag.BagTier;
import dev.alan.cultivation.bag.Bags;
import dev.alan.cultivation.bag.StorageBagItem;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.beast.BeastContent;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.BeastSpawner;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.body.Tempering;
import dev.alan.cultivation.client.AlchemyScreen;
import dev.alan.cultivation.client.ArrayScreen;
import dev.alan.cultivation.client.BloodAltarScreen;
import dev.alan.cultivation.client.CauldronWheelScreen;
import dev.alan.cultivation.client.CultivationClient;
import dev.alan.cultivation.client.ForgeScreen;
import dev.alan.cultivation.client.CultivationScreen;
import dev.alan.cultivation.client.DemonWheelScreen;
import dev.alan.cultivation.client.SoulBannerScreen;
import dev.alan.cultivation.client.SpellWheelScreen;
import dev.alan.cultivation.client.StorageBagScreen;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonContent;
import dev.alan.cultivation.demon.DemonMove;
import dev.alan.cultivation.demon.DemonState;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.grotto.Plot;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.soul.SoulBannerItem;
import dev.alan.cultivation.soul.SoulContent;
import dev.alan.cultivation.soul.SoulEntity;
import dev.alan.cultivation.soul.SoulStore;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.SeatEntity;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.sword.SwordEntity;
import dev.alan.cultivation.sword.SwordFlight;
import dev.alan.cultivation.sword.SwordIntent;
import dev.alan.cultivation.treasure.FlyingBoat;
import dev.alan.cultivation.treasure.ForgeMenu;
import dev.alan.cultivation.treasure.Forging;
import dev.alan.cultivation.treasure.Inlay;
import dev.alan.cultivation.treasure.Treasure;
import dev.alan.cultivation.treasure.TreasureContent;
import dev.alan.cultivation.treasure.TreasureItem;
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
        net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save = null;
        // CULTIVATION_PART=sword, =spell, =pill, =soul, =body, =demon, =array, =bag, =treasure, =beast, =grotto, =pet, =talisman, =realm, =garden, =flying, =sense, =sense_use or =tabs runs one path only while working on it.
        String part = System.getenv("CULTIVATION_PART");
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            for (String command : new String[] {
                "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule natural_health_regeneration false", "gamerule keep_inventory true",
                "gamerule immediate_respawn true", "time set noon", "weather clear", "gamemode survival @p", "setworldspawn 0 120 0",
                "fill -24 119 -24 24 119 24 minecraft:grass_block", "fill -24 120 -24 24 135 24 minecraft:air", "give @p minecraft:diamond_sword",
            }) server.runCommand(command);
            place();
            if (part == null || part.equals("sword")) {
                paths();
                practice();
                qi();
                flight();
                myriad();
                domain();
                tribulations();
            }
            if (part == null || part.equals("spell")) {
                meditation();
                stoneMeditation();
                spells();
                combinations();
                soulWalk();
                spellFlight();
                giant();
            }
            if (part == null || part.equals("pill")) {
                server.runCommand("clear @p");
                clear();
                forging();
                brewing();
                pills();
                rising();
                pillArts();
                nativeCauldron();
                skills();
                world();
            }
            if (part == null || part.equals("soul")) {
                server.runCommand("clear @p");
                clear();
                gathering();
                refining();
                stoneRefining();
                soulHost();
                mainSouls();
                possession();
                warSoul();
                nightParade();
                soulEnds();
            }
            // Before the demonic part: from there no way leads back to the other paths.
            if (part == null || part.equals("body")) {
                // Nothing may end up in the empty hand.
                server.runCommand("gamerule mob_drops false");
                server.runCommand("clear @p");
                clear();
                bareHands();
                beingHurt();
                horseStance();
                thunderTempering();
                bodyMoves();
                server.runCommand("gamerule mob_drops true");
            }
            if (part == null || part.equals("demon")) {
                server.runCommand("clear @p");
                clear();
                falling();
                demonStones();
                plunder();
                sacrifice();
                borrowed();
                ownMoves();
                avatar();
                heavenlyDemon();
                save = world.getWorldSave();
            }
            if (part == null || part.equals("array")) {
                server.runCommand("clear @p");
                clear();
                spiritStones();
                forming();
                gatheringArrays();
                walls();
                shelter();
                killing();
                minds();
                growth();
                travel();
                seals();
            }
            if (part == null || part.equals("treasure")) {
                server.runCommand("clear @p");
                clear();
                hammering();
                hammeringAgain();
                plainBoat();
                soulBell();
                heavenSeal();
                flyingBoat();
                treasureEyes();
                jadeVase();
                plantainFan();
                treasureBasin();
                windFireWheels();
                godWhip();
                cosmosRing();
                inlaying();
                inlaidHands();
                inlaidEyes();
                set("path cultivation:sword");
            }
            if (part == null || part.equals("bag")) {
                server.runCommand("clear @p");
                clear();
                place();
                bagOpening();
                bagRefill();
                bagCollect();
                bagUpgrade();
                bagScreen();
                bagDeath();
                save = world.getWorldSave();
            }
        }
        // Its own world as well: it walks every path, the demonic one last.
        if (part == null || part.equals("beast")) try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            beasts();
        }
        // Out of the world and back in: both bodies have to be where they were.
        if (save != null) try (TestSingleplayerContext world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            if (System.getenv("CULTIVATION_PART") == null || System.getenv("CULTIVATION_PART").equals("bag")) bagReopened();
            if (System.getenv("CULTIVATION_PART") == null || System.getenv("CULTIVATION_PART").equals("demon")) {
                reopened();
                demonEnds();
            }
        }
        // The test world is flat; ores need a real one.
        if (part == null || part.equals("array")) try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).create()) {
            server = world.getServer();
            naturalOres();
        }
        // A world of its own: walking other paths would undo what the demonic part left behind.
        if (part == null || part.equals("grotto")) grotto();
        if (part == null || part.equals("realm")) new RealmTests(context, FAILURES).run();
        if (part == null || part.startsWith("garden")) new GardenTests(context, FAILURES).run(part);
        if (part == null || part.equals("arts")) new ArtTests(context, FAILURES).run();
        if (part == null || part.equals("sense")) new SenseTests(context, FAILURES).found();
        if (part == null || part.equals("sense_use")) new SenseTests(context, FAILURES).use();
        if (part == null || part.startsWith("flying")) new FlyingTests(context, FAILURES).run(part);
        if (part == null || part.equals("tabs")) new dev.alan.test.CreativeTabGameTest().runTest(context);
        // Split for scripts/test_all.py, which looks for part.equals; plain talisman runs all of them one after the other.
        boolean talismans = part == null || "talisman".equals(part);
        if (talismans || part.equals("talisman_desk") || part.equals("talisman_draw")) new TalismanTests(context, FAILURES).run(part);
        if (talismans || part.equals("talisman_element") || part.equals("talisman_control") || part.equals("talisman_support") || part.equals("talisman_passage") || part.equals("talisman_trap") || part.equals("talisman_look"))
            new TalismanEffectTests(context, FAILURES).run(part);
        if (talismans || part.equals("talisman_combo") || part.equals("talisman_combo_trap") || part.equals("talisman_volley") || part.equals("talisman_high") || part.equals("talisman_combo_look"))
            new TalismanComboTests(context, FAILURES).run(part);
        if (part == null || part.equals("pet") || part.startsWith("pet_")) new PetTests(context, FAILURES).run(part);
        if (!FAILURES.isEmpty()) throw new AssertionError("Failed: " + String.join("; ", FAILURES));
    }

    /** One key opens and closes a screen: held for too long it must not do both in turn. */
    private void sameKey(net.minecraft.client.KeyMapping key, Class<? extends net.minecraft.client.gui.screens.Screen> screen, String name) {
        context.getInput().holdKey(key);
        context.waitTicks(3);
        repeat(key);
        check(context.computeOnClient(mc -> screen.isInstance(mc.gui.screen())), "holding the key for too long does not close the " + name);
        context.getInput().releaseKey(key);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> screen.isInstance(mc.gui.screen())), "nor does letting go close the " + name);
        context.getInput().holdKey(key);
        context.waitTicks(3);
        repeat(key);
        context.getInput().releaseKey(key);
        context.waitTicks(6);
        check(context.computeOnClient(mc -> mc.gui.screen() == null), "a new press closes the " + name + " for good, however long");
    }

    /** What the system sends while a key is held; the test input only sends the first press. */
    private void repeat(net.minecraft.client.KeyMapping key) {
        for (int i = 0; i < 10; i++) {
            context.runOnClient(mc -> {
                if (mc.gui.screen() != null) mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(key.getDefaultKey().getValue(), 0, 0));
            });
            context.waitTick();
        }
    }

    private void paths() {
        check(!server.computeOnServer(s -> Tribulations.start(player(s))), "a mortal cannot start a tribulation");
        sameKey(CultivationClient.MENU, CultivationScreen.class, "panel");
        press(CultivationClient.MENU);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof CultivationScreen), "the menu key opens the screen");
        context.takeScreenshot("cultivation-screen-mortal");
        check(!server.computeOnServer(s -> Cultivations.select(player(s), CultivationMod.id("demon"))), "nobody falls to the demonic path from the screen");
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

    private int stones(String grade) {
        return server.computeOnServer(s -> {
            var stack = player(s).getInventory().getItem(8);
            return id(stack).equals("cultivation:" + grade + "_spirit_stone") ? stack.getCount() : 0;
        });
    }

    private void giveStones(String grade, int count) {
        server.runCommand("item replace entity @p hotbar.8 with cultivation:" + grade + "_spirit_stone " + count);
        hold(8);
    }

    private void endStones() {
        press(CultivationClient.MEDITATE);
        server.runCommand("item replace entity @p hotbar.8 with minecraft:air");
        hold(0);
    }

    /** Stones in hand turn into cultivation while meditating. */
    private void stoneMeditation() {
        place();
        set("realm 1");
        giveStones("mid_grade", 10);
        context.waitTicks(60);
        check(stones("mid_grade") == 10 && progress().cultivation() == 0, "a stone only held is kept");
        press(CultivationClient.MEDITATE);
        context.waitTicks(110);
        int used = 10 - stones("mid_grade"), gained = progress().cultivation();
        check(used == 2, "a stone lasts two seconds (" + used + ")");
        check(gained >= used * 200 + 5 * 8 && gained <= used * 200 + 6 * 8, "each gives 200 on top of meditating (" + gained + ")");
        context.takeScreenshot("cultivation-stone-meditation");
        int need = server.computeOnServer(s -> Cultivations.progress(player(s)).realm(CultivationMod.SPELL.realms()).need());
        set("progress " + need);
        int left = stones("mid_grade");
        context.waitTicks(90);
        check(stones("mid_grade") == left, "at the peak the stones are kept");
        set("progress 0");
        giveStones("immortal", 3);
        context.waitTicks(90);
        check(stones("immortal") == 3, "immortal stones are never absorbed");
        endStones();
        set("realm 1");
    }

    private void stoneRefining() {
        SoulStore saved = souls();
        set("progress 0");
        giveStones("low_grade", 10);
        int before = souls().pending();
        // It counts once a second by the player's own clock: start early in a second, so that exactly three pass.
        server.waitFor(s -> player(s).tickCount % 20 == 4, 40);
        press(CultivationClient.MEDITATE);
        context.waitTicks(60);
        int used = 10 - stones("low_grade"), refined = before - souls().pending();
        check(used == 1 && progress().cultivation() == refined, "a stone refines soul power and adds none (" + used + ", " + progress() + ", " + refined + ")");
        check(refined == 50 + 3 * 25, "it refines 50 more (" + refined + ")");
        server.runOnServer(s -> player(s).setAttached(SoulContent.SOULS, SoulArts.store(player(s)).refine(1000000)));
        int left = stones("low_grade");
        context.waitTicks(90);
        check(stones("low_grade") == left, "with nothing to refine the stones are kept");
        endStones();
        server.runOnServer(s -> player(s).setAttached(SoulContent.SOULS, saved));
    }

    private void demonStones() {
        int before = progress().cultivation();
        giveStones("low_grade", 5);
        press(CultivationClient.MEDITATE);
        context.waitTicks(90);
        check(server.computeOnServer(s -> player(s).getVehicle() instanceof SeatEntity), "the demon sits");
        check(stones("low_grade") == 5 && progress().cultivation() == before, "a demon cannot absorb stones");
        endStones();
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
        // A window out of focus opens the wheel with the cursor wherever the real mouse is, and that may count as a pick. Passing metal first makes it drop out.
        wheel("cultivation-wheel-combo", new int[] {-35, 49}, new int[] {0, -60}, new int[] {80, -20});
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
        check(near(server.computeOnServer(s -> (float) player(s).getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT)), 3), "three blocks are one step");
        // The view gets no wider than it did when giants were slow.
        float wide = context.computeOnClient(mc -> mc.player.getFieldOfViewModifier(true, 1));
        check(Math.abs(wide - 1.25f) < 0.01, "and its view is not stretched (" + wide + ")");
        server.runCommand("fill -3 120 3 3 122 8 minecraft:stone");
        place();
        context.getInput().lookAt(0, 0);
        context.waitTicks(3);
        double from = server.computeOnServer(s -> player(s).getZ());
        context.getInput().holdKeyFor(o -> o.keyUp, 20);
        double way = server.computeOnServer(s -> player(s).getZ()) - from;
        check(way > 9 && server.computeOnServer(s -> player(s).getY()) < 123.1, "a giant strides on, over a wall of three blocks (" + way + ")");
        server.runCommand("fill -3 120 3 3 122 8 minecraft:air");
        place();
        context.waitTicks(5);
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

    // --- the pill path

    private void forging() {
        place();
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        check(!server.computeOnServer(s -> Cultivations.select(player(s), CultivationMod.id("pill"))), "the pill path needs a cauldron first");
        server.runCommand("give @p cultivation:five_element_ding");
        server.runCommand("give @p minecraft:copper_ingot 64");
        server.runCommand("give @p minecraft:kelp 64");
        server.runCommand("give @p minecraft:diamond_sword");
        server.runCommand("give @p cultivation:copper_cauldron");
        hold("cultivation:five_element_ding");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof AlchemyScreen), "using the ding opens the alchemy screen");
        shiftClick("minecraft:kelp");
        check(elements(Element.WOOD) == 64 && elements(Element.WATER) == 64, "a stack of kelp becomes 64 wood and 64 water");
        shiftClick("minecraft:diamond_sword");
        shiftClick("cultivation:copper_cauldron");
        check(count("minecraft:diamond_sword") == 1 && count("cultivation:copper_cauldron") == 1, "gear and cauldrons are not dissolved by a shift-click");
        context.takeScreenshot("cultivation-alchemy-forge-poor");
        server.runCommand("clear @p cultivation:copper_cauldron");
        set("elements 100");
        context.waitTicks(3);
        long before = elements(Element.FIRE);
        clickAlchemy(12 + 22, 34);
        check(chosen("kind") == CauldronType.values()[1], "a click picks another cauldron to forge (" + chosen("kind") + ")");
        clickAlchemy(12, 34);
        check(chosen("kind") == CauldronType.COPPER, "and back again");
        context.clickScreenButton("cultivation.alchemy.forge_now");
        context.waitTicks(5);
        context.takeScreenshot("cultivation-alchemy-forge");
        check(count("cultivation:copper_cauldron") == 1 && count("minecraft:copper_ingot") == 56 && elements(Element.FIRE) == before - 16, "forging takes 8 copper and 16 of each element");
        context.setScreen(() -> null);
        context.waitTicks(3);
        check(server.computeOnServer(s -> Cultivations.select(player(s), CultivationMod.id("pill"))), "a forged cauldron opens the pill path");
        check(near(server.computeOnServer(s -> player(s).getMaxHealth()), 22), "a grade 1 alchemist has 2 more health");
    }

    private void brewing() {
        server.runCommand("setblock 0 120 -2 cultivation:copper_cauldron");
        server.runCommand("give @p cultivation:spirit_grass 64");
        hold(8);
        open();
        context.takeScreenshot("cultivation-alchemy-brew");
        clickAlchemy(12 + 22, 34);
        clickAlchemy(172 + 22, 34);
        check(chosen("pill") == Pill.values()[1] && chosen("catalyst") == Catalyst.of(Herb.values()[1]), "a click picks a pill and a herb (" + chosen("pill") + ", " + chosen("catalyst") + ")");
        clickAlchemy(12, 34);
        clickAlchemy(172, 34);
        check(chosen("pill") == Pill.QI_GATHERING && chosen("catalyst") == Catalyst.of(Herb.SPIRIT_GRASS), "and the first ones again");
        long wood = elements(Element.WOOD);
        click("cultivation.alchemy.start", 1);
        context.waitTicks(5);
        int brewed = pillCount(Pill.QI_GATHERING, 1);
        check(brewed == 1 || brewed == 2, "a certain brew gives one pill, or two (" + brewed + ")");
        check(count("cultivation:spirit_grass") == 63 && elements(Element.WOOD) == wood - 4, "it takes one herb and four of each element");
        check(progress().cultivation() == 1, "the first kind counts for the grade (" + progress() + ")");
        context.takeScreenshot("cultivation-alchemy-brewed");
        order(Pill.QI_GATHERING, Herb.SPIRIT_GRASS, 1, 8);
        check(progress().cultivation() == 1, "the same kind again does not count");
        check(pillCount(Pill.QI_GATHERING, 1) >= brewed + 8, "eight at once gives at least eight");
        check(!order(Pill.VAJRA, Herb.SPIRIT_GRASS, 4, 1), "the herb limits the grade");
        order(Pill.VAJRA, Herb.SPIRIT_GRASS, 1, 1);
        order(Pill.TRIBULATION, Herb.SPIRIT_GRASS, 1, 1);
        check(progress().cultivation() == 3, "three kinds are the middle stage");
        check(!server.computeOnServer(s -> Tribulations.start(player(s))), "no tribulation without a better pill");

        order(Pill.SWIFTNESS, Herb.SPIRIT_GRASS, 2, 1);
        context.waitTicks(12);
        check(menu(m -> m.needleRuns() && m.zoneSize() == 500), "above the cauldron's grade the needle runs, with half the bar to hit");
        context.takeScreenshot("cultivation-alchemy-needle");
        stop(false);
        check(pillCount(Pill.SWIFTNESS, 1) == 1 && pillCount(Pill.SWIFTNESS, 2) == 0, "a miss gives the cauldron's own grade");
        context.waitTicks(3);
        context.takeScreenshot("cultivation-alchemy-missed");
        order(Pill.SWIFTNESS, Herb.SPIRIT_GRASS, 2, 1);
        context.waitTicks(5);
        context.getInput().pressKey(InputConstants.KEY_SPACE);
        context.waitTicks(5);
        check(menu(m -> !m.needleRuns()) && pillCount(Pill.SWIFTNESS, 1) + pillCount(Pill.SWIFTNESS, 2) == 2, "the space bar stops the needle");
        int low = pillCount(Pill.SWIFTNESS, 1);
        set("elements 100");
        order(Pill.SWIFTNESS, Herb.SPIRIT_GRASS, 3, 1);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
        check(pillCount(Pill.SWIFTNESS, 1) == low + 1, "closing the screen counts as a miss");
        open();
        order(Pill.SWIFTNESS, Herb.SPIRIT_GRASS, 3, 1);
        stop(true);
        check(pillCount(Pill.SWIFTNESS, 3) == 1, "a hit gives the better pill");
        context.setScreen(() -> null);
        check(server.computeOnServer(s -> Cultivations.nextRealm(player(s))) == 2, "two grades higher is one tribulation away");
    }

    private void pills() {
        server.runCommand("clear @p");
        givePill(Pill.REJUVENATION, 2);
        server.runOnServer(s -> player(s).setHealth(5));
        eat();
        check(near(server.computeOnServer(s -> player(s).getHealth()), 15), "a grade 2 rejuvenation pill heals 10");
        check(server.computeOnServer(s -> player(s).getMainHandItem().isEmpty()), "and is used up");
        givePill(Pill.VAJRA, 5);
        eat();
        server.runOnServer(s -> {
            player(s).setHealth(20);
            player(s).hurtServer(s.overworld(), s.overworld().damageSources().magic(), 10);
        });
        check(near(server.computeOnServer(s -> player(s).getHealth()), 15), "a grade 5 vajra pill halves damage (" + server.computeOnServer(s -> player(s).getHealth()) + ")");
        double speed = server.computeOnServer(s -> player(s).getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));
        givePill(Pill.SWIFTNESS, 4);
        eat();
        double fast = server.computeOnServer(s -> player(s).getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));
        check(Math.abs(fast / speed - 1.6) < 0.01, "a grade 4 swiftness pill adds 60% speed (" + fast / speed + ")");
        context.takeScreenshot("cultivation-pill-effects");
        server.runCommand("effect clear @p");
        int before = progress().cultivation();
        givePill(Pill.QI_GATHERING, 1);
        eat();
        check(progress().cultivation() == before + 1, "a qi gathering pill of the own grade counts as one more kind");
        server.runCommand("give @p cultivation:five_element_ding");
        for (Pill pill : Pill.values()) for (int grade = 1; grade <= 9; grade += 2) {
            var stack = grade;
            server.runOnServer(s -> player(s).getInventory().add(PillItem.stack(pill, stack, 3)));
        }
        context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(3);
        context.takeScreenshot("cultivation-pill-items");
        context.setScreen(() -> null);
        server.runCommand("clear @p");
    }

    private void rising() {
        givePill(Pill.TRIBULATION, 5);
        eat();
        check(server.computeOnServer(s -> AlchemyContent.record(player(s)).warded()) == 5, "a tribulation pill waits for the tribulation");
        place();
        press(CultivationClient.MENU);
        context.waitTicks(3);
        context.takeScreenshot("cultivation-screen-pill");
        context.setScreen(() -> null);
        set("progress 5");
        check(server.computeOnServer(s -> dev.alan.cultivation.tribulation.CauldronShelter.best(player(s))) == 1, "the cauldron nearby shelters");
        server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
        float full = server.computeOnServer(s -> player(s).getHealth());
        press(CultivationClient.TRIBULATION);
        check(server.computeOnServer(s -> Tribulations.active(player(s))), "a better pill allows the tribulation");
        waitForEnd();
        check(progress().equals(new PathProgress(2, 1, progress().mastery())), "straight to grade 3, and the pill that led there counts (" + progress() + ")");
        check(server.computeOnServer(s -> AlchemyContent.record(player(s)).warded()) == 0 && full > 20, "the tribulation pill is used up");
    }

    private void pillArts() {
        server.runCommand("clear @p");
        server.runOnServer(s -> player(s).getInventory().setItem(0, PillItem.stack(Pill.REJUVENATION, 3, 7)));
        hold(0);
        press(CultivationClient.ARTS[PillArts.FUSE]);
        check(pillCount(Pill.REJUVENATION, 3) == 4 && pillCount(Pill.REJUVENATION, 4) == 1, "three pills become one of the next grade");
        check(server.computeOnServer(s -> AlchemyContent.record(player(s)).best()) == 3, "fused pills do not count as brewed");
        press(CultivationClient.ARTS[PillArts.MIST]);
        check(pillCount(Pill.REJUVENATION, 3) == 4, "pill mist has to be learned first");
        set("realm 3");
        server.runCommand("summon minecraft:cow 2 120 -4 {NoAI:1b,Health:1f}");
        server.runCommand("summon minecraft:ravager -3 120 -3 {NoAI:1b,Health:10f}");
        context.waitTicks(5);
        press(CultivationClient.ARTS[PillArts.MIST]);
        context.takeScreenshot("cultivation-pill-mist");
        check(health(EntityTypes.COW) == 10 && health(EntityTypes.RAVAGER) == 10, "the mist heals animals but not enemies");
        check(pillCount(Pill.REJUVENATION, 3) == 3, "it takes one pill");
        clear();

        // Instant refining: with a ding in hand, one element a time.
        server.runCommand("clear @p");
        press(CultivationClient.ARTS[PillArts.CAST]);
        server.runCommand("give @p cultivation:five_element_ding");
        hold("cultivation:five_element_ding");
        set("elements 10");
        cauldronWheel(null, 0, -50);
        check(skill() == CauldronSkill.REFINE_WOOD, "the wheel starts at the top");
        cauldronWheel("cultivation-cauldron-wheel-small", 90, -15);
        check(skill() == CauldronSkill.REFINE_FIRE, "to the right of it lies fire (" + skill() + ")");
        server.runCommand("summon minecraft:ravager 0 120 -10 {NoAI:1b}");
        place();
        press(CultivationClient.ARTS[PillArts.CAST]);
        context.waitTicks(20);
        check(health(EntityTypes.RAVAGER) < 100 && elements(Element.FIRE) == 9, "a refined fireball hits and costs one fire (" + health(EntityTypes.RAVAGER) + ", " + elements(Element.FIRE) + ")");
        clear();
    }

    private void nativeCauldron() {
        server.runCommand("clear @p");
        server.runCommand("give @p cultivation:five_element_ding");
        set("elements 500");
        server.runCommand("item replace entity @p weapon.offhand with cultivation:void_cauldron");
        server.runCommand("item replace entity @p weapon.mainhand with cultivation:void_cauldron");
        press(CultivationClient.ARTS[PillArts.OPEN]);
        check(!server.computeOnServer(s -> ElementStore.nativeCauldron(player(s)).bound()), "binding needs a grade 6 alchemist");
        set("realm 5");
        // The replaced main hand held the ding: bring one back, with something inside.
        server.runOnServer(s -> {
            var ding = new net.minecraft.world.item.ItemStack(AlchemyContent.DING);
            ding.set(AlchemyContent.ELEMENTS, dev.alan.cultivation.alchemy.Elements.each(500));
            player(s).getInventory().setItem(5, ding);
        });
        press(CultivationClient.ARTS[PillArts.OPEN]);
        check(server.computeOnServer(s -> ElementStore.nativeCauldron(player(s)).grade()) == 8, "the cauldron in hand is bound");
        check(count("cultivation:five_element_ding") == 0 && elements(Element.WOOD) == 500, "the ding becomes part of it with everything inside");
        press(CultivationClient.ARTS[PillArts.OPEN]);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof AlchemyScreen) && menu(m -> m.cauldron() == CauldronType.VOID), "the key opens it anywhere");
        context.takeScreenshot("cultivation-alchemy-native");
        clickAlchemy(12 + 25, 56);
        check(chosen("grade").equals(2), "a click picks the grade (" + chosen("grade") + ")");
        clickAlchemy(12, 56);
        check(chosen("grade").equals(1), "and the first again");
        context.setScreen(() -> null);
        for (CauldronType type : CauldronType.values()) if (type.bindable() && type != CauldronType.VOID) {
            server.runCommand("item replace entity @p weapon.mainhand with cultivation:" + type.key());
            press(CultivationClient.ARTS[PillArts.OPEN]);
        }
        check(server.computeOnServer(s -> CauldronSkill.all(ElementStore.nativeCauldron(player(s))).size()) == 16, "devouring every kind collects every skill");
        server.runCommand("kill @p");
        context.waitTicks(20);
        check(server.computeOnServer(s -> ElementStore.nativeCauldron(player(s)).grade()) == 9 && elements(Element.WOOD) == 500, "death takes nothing from it");
        server.runCommand("clear @p");
        cauldronWheel("cultivation-cauldron-wheel", -60, 80);
        place();
    }

    private void skills() {
        server.runCommand("setblock 0 120 -2 minecraft:air");
        skill(CauldronSkill.SUPPRESS, "minecraft:ravager 0 120 -9 {NoAI:1b}", 15);
        context.waitTicks(15);
        check(health(EntityTypes.RAVAGER) == 0 || health(EntityTypes.RAVAGER) <= 100 - 35 + 0.5f, "suppress crushes (" + health(EntityTypes.RAVAGER) + ")");
        check(server.computeOnServer(s -> player(s).level().getEntitiesOfClass(dev.alan.cultivation.spell.SpellEntity.class, player(s).getBoundingBox().inflate(40)).isEmpty()), "the landed cauldron vanishes");
        clear();
        long wood = elements(Element.WOOD);
        skill(CauldronSkill.CAPTURE, "minecraft:cow 0 120 -5 {NoAI:1b}", 1);
        context.waitTicks(3);
        check(health(EntityTypes.COW) == 0 && elements(Element.WOOD) == wood + 10, "a cow becomes 10 wood (" + (elements(Element.WOOD) - wood) + ")");
        skill(CauldronSkill.CAPTURE, "minecraft:villager 0 120 -5 {NoAI:1b}", 1);
        check(health(EntityTypes.VILLAGER) == 20, "villagers stay out");
        clear();
        skill(CauldronSkill.CAPTURE, "minecraft:warden 0 120 -5 {NoAI:1b}", 1);
        check(health(EntityTypes.WARDEN) == 500, "a warden stays out");
        clear();
        skill(CauldronSkill.WARD, null, 10);
        server.runOnServer(s -> {
            player(s).setHealth(20);
            player(s).hurtServer(s.overworld(), s.overworld().damageSources().magic(), 10);
        });
        check(near(server.computeOnServer(s -> player(s).getHealth()), 18), "the ward keeps 80% off (" + server.computeOnServer(s -> player(s).getHealth()) + ")");
        press(CultivationClient.ARTS[PillArts.CAST]);
        clear();
        skill(CauldronSkill.FLAMES, "minecraft:ravager 0 120 -6 {NoAI:1b}", 15);
        context.waitTicks(40);
        check(health(EntityTypes.RAVAGER) < 90, "flames burn (" + health(EntityTypes.RAVAGER) + ")");
        clear();
        skill(CauldronSkill.FROST, "minecraft:ravager 3 120 -5 {NoAI:1b}", 3);
        check(health(EntityTypes.RAVAGER) < 100 && server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, e -> e.getTicksFrozen() > 0)).size() == 1, "frost freezes");
        clear();
        server.runCommand("fill -2 120 -6 2 123 -6 minecraft:stone");
        skill(CauldronSkill.SONIC, "minecraft:ravager 0 120 -12 {NoAI:1b}", 2);
        check(health(EntityTypes.RAVAGER) < 100, "the sonic boom goes through a wall (" + health(EntityTypes.RAVAGER) + ")");
        server.runCommand("fill -2 120 -6 2 123 -6 minecraft:air");
        clear();
        skill(CauldronSkill.SPIRIT, null, 10);
        check(server.computeOnServer(s -> s.overworld().getEntities(AlchemyContent.CAULDRON_SPIRIT, e -> !e.isRemoved()).size()) == 1, "a cauldron spirit appears");
        press(CultivationClient.ARTS[PillArts.CAST]);
        check(server.computeOnServer(s -> s.overworld().getEntities(AlchemyContent.CAULDRON_SPIRIT, e -> !e.isRemoved()).size()) == 0, "and goes when called again");
        skill(CauldronSkill.BLINK, null, 3);
        check(server.computeOnServer(s -> player(s).getZ()) < -8, "blink goes where the player looks (" + server.computeOnServer(s -> player(s).position()) + ")");
        place();
        server.runCommand("summon minecraft:item 3 120 3 {Item:{id:\"minecraft:iron_ingot\",count:10},PickupDelay:200}");
        server.runCommand("summon minecraft:item -3 120 3 {Item:{id:\"minecraft:diamond_sword\",count:1},PickupDelay:200}");
        long metal = elements(Element.METAL);
        skill(CauldronSkill.GATHER, null, 3);
        check(elements(Element.METAL) == metal + 90 && server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.ITEM, e -> e.isAlive()).size()) == 1, "gather takes the iron and leaves the sword (" + (elements(Element.METAL) - metal) + ")");
        clear();
        skill(CauldronSkill.DRAGONS, "minecraft:ravager 0 120 -14 {NoAI:1b,Health:100f}", 14);
        context.waitTicks(60);
        check(health(EntityTypes.RAVAGER) < 85, "nine dragons hunt (" + health(EntityTypes.RAVAGER) + ")");
        clear();
        skill(CauldronSkill.CREATION, null, 5);
        press(CultivationClient.ARTS[PillArts.OPEN]);
        long before = elements(Element.WOOD);
        check(order(Pill.QI_GATHERING, Herb.THUNDER_BLOSSOM, 6, 1) && elements(Element.WOOD) == before && pillCount(Pill.QI_GATHERING, 6) >= 1, "creation brews for free");
        context.waitTicks(3);
        context.takeScreenshot("cultivation-alchemy-free");
        context.setScreen(() -> null);
        set("realm 7");
        press(CultivationClient.ARTS[PillArts.OPEN]);
        order(Pill.VAJRA, Herb.THUNDER_BLOSSOM, 8, 1);
        int nine = pillCount(Pill.VAJRA, 8);
        check(nine == 9 || nine == 18, "from grade 8 one set makes nine pills (" + nine + ")");
        context.setScreen(() -> null);

        // Every path keeps the store.
        set("path cultivation:spell");
        press(CultivationClient.MENU);
        context.clickScreenButton("cultivation.screen.store");
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof AlchemyScreen) && menu(m -> m.cauldron() == null), "another path can still open the store");
        context.setScreen(() -> null);
        server.runCommand("clear @p");
        server.runCommand("give @p cultivation:thunder_blossom 5");
        check(server.computeOnServer(s -> dev.alan.cultivation.alchemy.Brewing.possible(player(s), Pill.VAJRA, Catalyst.of(Herb.THUNDER_BLOSSOM), 4, false) == 0
            && dev.alan.cultivation.alchemy.Brewing.possible(player(s), Pill.VAJRA, Catalyst.of(Herb.THUNDER_BLOSSOM), 3, false) == 5), "other paths brew up to grade 3");
    }

    private void world() {
        for (Herb herb : Herb.values()) {
            server.runCommand("fill -8 120 -8 8 123 8 minecraft:air");
            String ground = herb == Herb.BLOOD_GINSENG ? "netherrack" : herb == Herb.THUNDER_BLOSSOM ? "snow_block" : "grass_block";
            server.runCommand("fill -8 119 -8 8 119 8 minecraft:" + ground);
            server.runCommand("place feature cultivation:" + herb.key() + " 4 120 -4");
            var block = AlchemyContent.HERBS.get(herb);
            context.waitTicks(10);
            check(blocks(block) == 1, herb.key() + " can grow on " + ground);
            int drops = server.computeOnServer(s -> {
                int least = 99;
                var state = s.overworld().getBlockState(new BlockPos(4, 120, -4));
                for (int i = 0; i < 20; i++) least = Math.min(least, Block.getDrops(state, s.overworld(), new BlockPos(4, 120, -4), null).stream().mapToInt(net.minecraft.world.item.ItemStack::getCount).sum());
                return least;
            });
            check(drops == 2, "a ripe " + herb.key() + " drops at least two (" + drops + ")");
        }
        server.runCommand("fill -8 119 -8 8 119 8 minecraft:grass_block");
        // Lay everything out for a picture: every cauldron, every stage of every herb.
        for (CauldronType type : CauldronType.values()) server.runCommand("setblock " + (type.ordinal() % 7 * 2 - 6) + " 120 " + (type.ordinal() < 7 ? -5 : -7) + " cultivation:" + type.key());
        for (Herb herb : Herb.values()) for (int age = 0; age < 4; age++)
            server.runCommand("setblock " + (herb.ordinal() * 4 + age - 6 + herb.ordinal()) + " 120 -3 cultivation:" + herb.key() + "[age=" + age + "]");
        server.runCommand("tp @p 0 121.5 0 180 25");
        context.waitTicks(20);
        context.takeScreenshot("cultivation-cauldron-blocks");
        for (String table : new String[] {"chests/stronghold_corridor", "chests/nether_bridge", "chests/ancient_city", "chests/end_city_treasure"}) {
            int found = server.computeOnServer(s -> {
                var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(s.overworld())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.Identifier.withDefaultNamespace(table));
                int ours = 0;
                for (int i = 0; i < 300; i++) for (var stack : s.reloadableRegistries().getLootTable(key).getRandomItems(params))
                    if (AlchemyContent.typeOf(stack) != null) ours++;
                return ours;
            });
            check(found > 10 && found < 150, table + " sometimes holds a cauldron (" + found + " in 300)");
        }
    }

    /** Opens the copper cauldron in front of the player. */
    private void open() {
        server.runCommand("tp @p 0 120 0 180 30");
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof AlchemyScreen), "using a cauldron opens it");
    }

    /** A real click at a place inside a window of this size in the middle of the screen. */
    private void clickAt(int width, int height, int x, int y) {
        double[] at = context.computeOnClient(mc -> new double[] {((mc.gui.screen().width - width) / 2 + x) * (double) mc.getWindow().getGuiScale(), ((mc.gui.screen().height - height) / 2 + y) * (double) mc.getWindow().getGuiScale()});
        context.getInput().setCursorPos(at[0], at[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    /** Clicks the alchemy screen's icon whose corner is here. */
    private void clickAlchemy(int x, int y) { clickAt(AlchemyMenu.WIDTH, AlchemyMenu.HEIGHT, x + 8, y + 8); }

    /** What is picked on the alchemy screen, which keeps it to itself. */
    private Object chosen(String field) {
        return context.computeOnClient(mc -> {
            try {
                var f = AlchemyScreen.class.getDeclaredField(field);
                f.setAccessible(true);
                return f.get(null);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    /** For buttons whose text has a number in it: a real click in the middle. */
    private void click(String key, Object... args) {
        double[] at = context.computeOnClient(mc -> {
            String text = net.minecraft.network.chat.Component.translatable(key, args).getString();
            for (var child : mc.gui.screen().children()) if (child instanceof net.minecraft.client.gui.components.Button button && button.visible && button.getMessage().getString().equals(text))
                return new double[] {(button.getX() + button.getWidth() / 2.0) * mc.getWindow().getGuiScale(), (button.getY() + button.getHeight() / 2.0) * mc.getWindow().getGuiScale()};
            throw new AssertionError("no button " + text);
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private boolean menu(java.util.function.Predicate<AlchemyMenu> test) {
        return context.computeOnClient(mc -> mc.player.containerMenu instanceof AlchemyMenu menu && test.test(menu));
    }

    private boolean order(Pill pill, Herb herb, int grade, int count) { return order(pill, Catalyst.of(herb), grade, count); }

    private boolean order(Pill pill, Catalyst catalyst, int grade, int count) {
        boolean done = server.computeOnServer(s -> player(s).containerMenu.clickMenuButton(player(s), new BrewOrder(pill, catalyst, grade, count).encode()));
        context.waitTicks(3);
        return done;
    }

    private void stop(boolean hit) {
        server.runOnServer(s -> {
            var menu = (AlchemyMenu) player(s).containerMenu;
            int middle = menu.zoneStart() + menu.zoneSize() / 2;
            menu.clickMenuButton(player(s), AlchemyMenu.STOP + (hit ? middle : menu.zoneStart() > 0 ? menu.zoneStart() - 1 : menu.zoneSize() + 1));
        });
        context.waitTicks(3);
    }

    private void shiftClick(String item) {
        server.runOnServer(s -> {
            var menu = player(s).containerMenu;
            for (var slot : menu.slots) if (id(slot.getItem()).equals(item)) {
                menu.quickMoveStack(player(s), slot.index);
                return;
            }
        });
        context.waitTicks(3);
    }

    private static String id(net.minecraft.world.item.ItemStack stack) { return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }

    private int count(String item) {
        return server.computeOnServer(s -> {
            int count = 0;
            var inventory = player(s).getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) if (id(inventory.getItem(i)).equals(item)) count += inventory.getItem(i).getCount();
            return count;
        });
    }

    private int pillCount(Pill pill, int grade) {
        return server.computeOnServer(s -> {
            int count = 0;
            var inventory = player(s).getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++)
                if (inventory.getItem(i).getItem() instanceof PillItem item && item.pill == pill && PillItem.grade(inventory.getItem(i)) == grade) count += inventory.getItem(i).getCount();
            return count;
        });
    }

    private long elements(Element element) { return server.computeOnServer(s -> ElementStore.total(player(s)).get(element)); }

    private CauldronSkill skill() { return server.computeOnServer(s -> PillArts.selected(player(s))); }

    private void hold(String item) {
        int slot = server.computeOnServer(s -> {
            for (int i = 0; i < 9; i++) if (id(player(s).getInventory().getItem(i)).equals(item)) return i;
            return 0;
        });
        hold(slot);
    }

    private void hold(int slot) {
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(slot));
        context.waitTicks(3);
    }

    private void givePill(Pill pill, int grade) {
        server.runOnServer(s -> player(s).getInventory().setItem(player(s).getInventory().getSelectedSlot(), PillItem.stack(pill, grade, 1)));
        context.waitTicks(3);
    }

    private void eat() {
        // Away from the cauldron block, which would open instead.
        context.getInput().lookAt(0, -40);
        context.getInput().holdMouseFor(InputConstants.MOUSE_BUTTON_RIGHT, 25);
        context.waitTicks(3);
    }

    private void skill(CauldronSkill skill, String summon, int pictureAfter) {
        place();
        if (summon != null) server.runCommand("summon " + summon);
        context.getInput().lookAt(180, 8);
        boolean own = skill == CauldronSkill.WARD || skill == CauldronSkill.SPIRIT || skill == CauldronSkill.FROST || skill == CauldronSkill.DRAGONS;
        context.runOnClient(mc -> mc.options.setCameraType(own ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON));
        server.runOnServer(s -> PillArts.select(player(s), skill));
        context.waitTicks(4);
        context.getInput().pressKey(CultivationClient.ARTS[PillArts.CAST]);
        context.waitTicks(pictureAfter);
        context.takeScreenshot("cultivation-cauldron-" + skill.getSerializedName().replace('_', '-'));
    }

    private void cauldronWheel(String picture, int dx, int dy) {
        context.getInput().holdKey(CultivationClient.ARTS[PillArts.WHEEL]);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof CauldronWheelScreen), "holding the key opens the cauldron wheel");
        double[] at = context.computeOnClient(mc -> new double[] {(mc.getWindow().getGuiScaledWidth() / 2.0 + dx) * mc.getWindow().getGuiScale(),
            (mc.getWindow().getGuiScaledHeight() / 2.0 + dy) * mc.getWindow().getGuiScale()});
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        if (picture != null) context.takeScreenshot(picture);
        context.getInput().releaseKey(CultivationClient.ARTS[PillArts.WHEEL]);
        context.waitTicks(4);
    }

    // --- the soul path

    private void gathering() {
        server.runCommand("clear @p");
        check(!server.computeOnServer(s -> Cultivations.select(player(s), CultivationMod.id("soul"))), "the soul path needs a banner first");
        server.runCommand("item replace entity @p inventory.20 with cultivation:soul_banner");
        check(server.computeOnServer(s -> Cultivations.select(player(s), CultivationMod.id("soul"))), "carried anywhere it opens the soul path");
        server.runCommand("clear @p");
        context.waitTicks(4);
        check(server.computeOnServer(s -> Cultivations.path(player(s)) == CultivationMod.SOUL), "losing the banner afterwards does not end it");
        set("realm 0");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        // Without a banner the soul is lost.
        server.runCommand("give @p minecraft:diamond_sword");
        slay("minecraft:zombie");
        check(souls().total() == 0, "without a banner no soul is gathered");
        server.runCommand("give @p minecraft:white_banner");
        server.runCommand("give @p minecraft:bone 4");
        check(server.computeOnServer(s -> {
            var recipe = s.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, net.minecraft.world.item.crafting.CraftingInput.of(3, 2,
                List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE),
                    new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("white_banner"))), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE),
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE), net.minecraft.world.item.ItemStack.EMPTY)), s.overworld());
            return recipe.isPresent() && id(recipe.get().value().assemble(null)).equals("cultivation:soul_banner");
        }), "a banner and four bones make a soul banner");
        server.runCommand("give @p cultivation:soul_banner");
        slay("minecraft:zombie");
        check(souls().count(net.minecraft.resources.Identifier.withDefaultNamespace("zombie")) == 1 && souls().pending() == 20, "a zombie gives 20 (" + souls() + ")");
        slay("minecraft:cow");
        check(souls().total() == 2 && souls().pending() == 25, "a cow gives half its health (" + souls().pending() + ")");
        // Seen through a wall.
        server.runCommand("fill -5 120 -6 5 125 -6 minecraft:stone");
        server.runCommand("summon minecraft:zombie -2 120 -9 {NoAI:1b,equipment:{head:{id:\"minecraft:stone_button\"}}}");
        server.runCommand("summon minecraft:cow 1 120 -9 {NoAI:1b}");
        server.runCommand("summon minecraft:iron_golem 4 120 -10 {NoAI:1b}");
        place();
        context.waitTicks(10);
        check(context.computeOnClient(mc -> {
            int seen = 0;
            for (var entity : mc.level.entitiesForRendering()) if (dev.alan.cultivation.client.SoulSight.color(entity) != 0) seen++;
            return seen;
        }) == 3, "three creatures behind the wall are outlined");
        context.takeScreenshot("cultivation-soul-sight");
        server.runCommand("fill -5 120 -6 5 125 -6 minecraft:air");
        clear();
    }

    private void refining() {
        set("souls minecraft:zombie 40");
        int before = souls().pending();
        press(CultivationClient.MEDITATE);
        context.waitTicks(45);
        check(progress().cultivation() >= 50 && progress().cultivation() + souls().pending() == before, "refining turns soul power into cultivation (" + progress() + ", " + souls().pending() + ")");
        check(souls().total() == 42, "the souls stay (" + souls().total() + ")");
        set("progress 490");
        context.waitTicks(45);
        check(progress().cultivation() == 500 && souls().pending() > 0, "at the peak the rest waits (" + progress() + ", " + souls().pending() + ")");
        context.takeScreenshot("cultivation-soul-refining");
        press(CultivationClient.MEDITATE);
        press(CultivationClient.MENU);
        context.takeScreenshot("cultivation-screen-soul");
        context.setScreen(() -> null);
    }

    private void soulHost() {
        press(CultivationClient.ARTS[SoulArts.WAVE]);
        check(ghosts(SoulEntity.Role.SOUL) == 0, "qi condensation cannot call the host");
        set("realm 1");
        set("souls minecraft:blaze 5");
        set("souls minecraft:spider 20");
        set("souls minecraft:creeper 20");
        context.waitTicks(3);
        check(server.computeOnServer(s -> player(s).getInventory().getNonEquipmentItems().stream().anyMatch(i -> i.is(SoulContent.BANNER) && SoulBannerItem.rank(i) == 1)), "the banner rises with its owner");
        place();
        press(CultivationClient.ARTS[SoulArts.WAVE]);
        context.waitTicks(20);
        check(ghosts(SoulEntity.Role.SOUL) == 4, "a wave calls four souls (" + ghosts(SoulEntity.Role.SOUL) + ")");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(20);
        context.takeScreenshot("cultivation-soul-host");
        int before = souls().total();
        server.runCommand("summon minecraft:husk 0 120 -10");
        context.waitTicks(100);
        check(health(EntityTypes.HUSK) == 0 && souls().total() == before + 1, "the host kills on its own, and its master gets the soul (" + health(EntityTypes.HUSK) + ")");
        float full = server.computeOnServer(s -> player(s).getHealth());
        server.runOnServer(s -> SoulArts.out(player(s)).getFirst().kill(s.overworld()));
        context.waitTicks(12);
        check(ghosts(SoulEntity.Role.SOUL) == 3, "a fallen soul is gone for a while");
        context.waitTicks(70);
        check(ghosts(SoulEntity.Role.SOUL) == 4, "and comes back");
        check(near(full, server.computeOnServer(s -> player(s).getHealth())), "souls do not hurt their master");
        press(CultivationClient.ARTS[SoulArts.WAVE]);
        check(ghosts(SoulEntity.Role.SOUL) == 0, "another wave calls them back");
    }

    private void mainSouls() {
        set("realm 2");
        set("souls minecraft:warden 1");
        set("souls minecraft:ghast 3");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        sameKey(CultivationClient.ARTS[SoulArts.BANNER], SoulBannerScreen.class, "banner");
        press(CultivationClient.ARTS[SoulArts.BANNER]);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof SoulBannerScreen), "the banner key opens the banner");
        context.waitTicks(3);
        context.takeScreenshot("cultivation-soul-banner");
        context.clickScreenButton("cultivation.banner.condense");
        context.waitTicks(4);
        check(souls().mains().size() == 1, "the button condenses a main soul (" + souls().mains() + ")");
        order(SoulArts.Order.MAIN, "ghast");
        check(souls().mains().size() == 1, "three ghasts are not enough");
        order(SoulArts.Order.MAIN, "warden");
        order(SoulArts.Order.MAIN, "spider");
        order(SoulArts.Order.MAIN, "creeper");
        check(souls().mains().size() == 3, "golden core keeps three main souls (" + souls().mains() + ")");
        context.takeScreenshot("cultivation-soul-banner-mains");
        context.setScreen(() -> null);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        press(CultivationClient.ARTS[SoulArts.WAVE]);
        context.waitTicks(40);
        check(ghosts(SoulEntity.Role.MAIN) == 3 && ghosts(SoulEntity.Role.SOUL) == 6, "main souls come along (" + ghosts(SoulEntity.Role.MAIN) + ", " + ghosts(SoulEntity.Role.SOUL) + ")");
        context.takeScreenshot("cultivation-soul-mains");
    }

    private void possession() {
        server.runCommand("effect clear @p");
        possess("blaze");
        check(server.computeOnServer(s -> player(s).getAbilities().mayfly && player(s).hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)), "a blaze lends flight and fireproof skin");
        check(near(server.computeOnServer(s -> player(s).getMaxHealth()), 20 + 20 + 10), "and half its health (" + server.computeOnServer(s -> player(s).getMaxHealth()) + ")");
        // The skill needs the banner in hand.
        hold("cultivation:soul_banner");
        place();
        press(CultivationClient.ARTS[SoulArts.WAVE]);
        server.runCommand("summon minecraft:ravager 0 120 -8 {NoAI:1b}");
        context.getInput().lookAt(180, 3);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(20);
        check(health(EntityTypes.RAVAGER) < 100, "right-click throws its fireball (" + health(EntityTypes.RAVAGER) + ")");
        clear();
        possess("spider");
        check(!server.computeOnServer(s -> player(s).getAbilities().mayfly || player(s).hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)), "another soul takes the place of the first");
        server.runCommand("fill -2 120 -3 2 128 -3 minecraft:stone");
        place();
        context.getInput().lookAt(180, 0);
        context.getInput().holdKeyFor(options -> options.keyUp, 40);
        check(server.computeOnServer(s -> player(s).getY()) > 122, "a spider climbs walls (" + server.computeOnServer(s -> player(s).getY()) + ")");
        server.runCommand("fill -2 120 -3 2 128 -3 minecraft:air");
        place();
        possess("creeper");
        server.runCommand("summon minecraft:ravager 0 120 -3 {NoAI:1b}");
        float before = server.computeOnServer(s -> player(s).getHealth());
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(health(EntityTypes.RAVAGER) < 100 && near(before, server.computeOnServer(s -> player(s).getHealth())), "the creeper's burst spares its host (" + health(EntityTypes.RAVAGER) + ")");
        clear();
        place();
        possess("zombie");
        server.runCommand("summon minecraft:ravager 0 120 -4 {NoAI:1b}");
        context.getInput().lookAt(180, 0);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(12);
        check(health(EntityTypes.RAVAGER) < 100, "a soul without a gift of its own pounces (" + health(EntityTypes.RAVAGER) + ")");
        clear();
        place();
        press(CultivationClient.ARTS[SoulArts.POSSESS]);
        check(near(server.computeOnServer(s -> player(s).getMaxHealth()), 40), "letting go gives everything back (" + server.computeOnServer(s -> player(s).getMaxHealth()) + ")");
        press(CultivationClient.ARTS[SoulArts.POSSESS]);
        check(server.computeOnServer(s -> player(s).getMaxHealth()) > 40, "the key calls the same soul again");
        press(CultivationClient.ARTS[SoulArts.POSSESS]);
    }

    private void warSoul() {
        set("realm 3");
        press(CultivationClient.ARTS[SoulArts.WAVE]);
        context.waitTicks(20);
        place();
        press(CultivationClient.ARTS[SoulArts.WAR]);
        context.waitTicks(20);
        check(ghosts(SoulEntity.Role.WAR) == 1 && ghosts(SoulEntity.Role.MAIN) == 0, "the main souls fuse into one war soul");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(10);
        context.takeScreenshot("cultivation-war-soul");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        for (int x = -2; x <= 2; x += 2) server.runCommand("summon minecraft:ravager " + x + " 120 -12 {NoAI:1b}");
        context.getInput().lookAt(180, -5);
        context.waitTicks(35);
        context.takeScreenshot("cultivation-war-soul-fighting");
        context.waitTicks(60);
        check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, LivingEntity::isAlive).isEmpty()), "the war soul crushes three ravagers");
        press(CultivationClient.ARTS[SoulArts.WAR]);
        context.waitTicks(10);
        check(ghosts(SoulEntity.Role.WAR) == 0 && ghosts(SoulEntity.Role.MAIN) == 3, "and splits up again (" + ghosts(SoulEntity.Role.MAIN) + ")");
        press(CultivationClient.ARTS[SoulArts.WAVE]);
        clear();
    }

    private void nightParade() {
        set("realm 4");
        for (String kind : new String[] {"skeleton", "enderman", "pig", "slime", "phantom", "wither_skeleton", "villager", "ender_dragon", "wither", "bat", "horse"}) set("souls minecraft:" + kind + " 15");
        place();
        for (int[] at : new int[][] {{0, -10}, {9, 0}, {-9, 3}, {2, 10}}) server.runCommand("summon minecraft:ravager " + at[0] + " 120 " + at[1] + " {NoAI:1b}");
        server.runCommand("summon minecraft:cow 5 120 -5 {NoAI:1b}");
        press(CultivationClient.ARTS[SoulArts.PARADE]);
        context.waitTicks(30);
        context.getInput().lookAt(180, 5);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(3);
        int out = ghosts(SoulEntity.Role.PARADE);
        context.takeScreenshot("cultivation-night-parade");
        check(out > 40, "the parade pours out (" + out + ")");
        context.waitTicks(140);
        check(ghosts(SoulEntity.Role.PARADE) == 0, "and is over after a while");
        check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, LivingEntity::isAlive).isEmpty()), "nothing hostile is left around");
        check(health(EntityTypes.COW) == 10, "the parade spares a cow");
        press(CultivationClient.ARTS[SoulArts.BANNER]);
        context.waitTicks(3);
        context.takeScreenshot("cultivation-soul-banner-full");
        context.setScreen(() -> null);
        clear();
    }

    private void soulEnds() {
        press(CultivationClient.ARTS[SoulArts.WAVE]);
        possess("blaze");
        context.waitTicks(10);
        check(ghosts(SoulEntity.Role.SOUL) == 12, "a deity calls twelve souls (" + ghosts(SoulEntity.Role.SOUL) + ")");
        // Dying ends everything, but loses no souls.
        int total = souls().total();
        server.runCommand("kill @p");
        context.waitTicks(20);
        check(ghosts(SoulEntity.Role.SOUL) == 0 && !server.computeOnServer(s -> player(s).getAbilities().mayfly), "death calls everyone back");
        check(souls().total() == total, "but the souls stay");
        possess("blaze");
        press(CultivationClient.ARTS[SoulArts.WAVE]);
        set("path cultivation:sword");
        context.waitTicks(5);
        check(ghosts(SoulEntity.Role.SOUL) == 0 && !server.computeOnServer(s -> player(s).getAbilities().mayfly), "so does another path");
        slay("minecraft:zombie");
        check(souls().total() == total, "other paths gather no souls");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    // --- the body path

    private Tempering tempering() { return server.computeOnServer(s -> BodyArts.tempering(player(s))); }

    private float life() { return server.computeOnServer(s -> player(s).getHealth()); }

    /** Hurts the player at full health and out of any cooldown. @return the health it cost */
    private float hurt(java.util.function.Function<ServerPlayer, net.minecraft.world.damagesource.DamageSource> source, float amount) {
        return server.computeOnServer(s -> {
            var player = player(s);
            player.setHealth(player.getMaxHealth());
            player.damageCooldownTime = 0;
            player.hurtServer(player.level(), source.apply(player), amount);
            return player.getMaxHealth() - player.getHealth();
        });
    }

    /** Of the ravager closest to a spot on the line ahead. */
    private float ravager(int z) {
        return server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, LivingEntity::isAlive).stream()
            .filter(e -> Math.abs(e.getZ() - z) < 1.5).findFirst().map(LivingEntity::getHealth).orElse(0f));
    }

    private void bareHands() {
        press(CultivationClient.MENU);
        context.clickScreenButton("cultivation.path.cultivation.body");
        context.waitTicks(5);
        context.setScreen(() -> null);
        check(server.computeOnServer(s -> BodyArts.is(player(s))), "the screen button starts the body path");
        for (String command : new String[] {"realm 0", "progress 0", "tempering 0", "thunder 0"}) set(command);
        place();
        for (int z : new int[] {-2, -5}) server.runCommand("summon minecraft:ravager 0 120 " + z + " {NoAI:1b}");
        context.getInput().lookAt(180, 10);
        context.waitTicks(20);
        swing();
        check(near(ravager(-2), 94), "an iron fist does 6 (" + ravager(-2) + ")");
        check(near(ravager(-5), 100 - 3.6f), "its wind does 60% to whoever stands behind (" + ravager(-5) + ")");
        check(progress().cultivation() == 23 * 2, "both hits are practice (" + progress() + ")");
        swingNow();
        check(near(ravager(-5), 100 - 3.6f), "a punch without charge has no wind (" + ravager(-5) + ")");
        // Holding back.
        press(CultivationClient.ARTS[BodyArts.RESTRAINT]);
        check(tempering().restrained() && context.computeOnClient(mc -> BodyArts.tempering(mc.player).restrained()), "the key holds back, and the client knows");
        float before = ravager(-2), behind = ravager(-5);
        int practised = progress().cultivation();
        swing();
        check(near(before - ravager(-2), 1) && near(behind, ravager(-5)), "a restrained punch does 1 and has no wind (" + (before - ravager(-2)) + ")");
        check(progress().cultivation() == practised + 23, "but is practice all the same");
        press(CultivationClient.ARTS[BodyArts.RESTRAINT]);
        check(!tempering().restrained(), "the same key lets go");
        // Weapons teach nothing, and get nothing from the fists.
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
        before = ravager(-2);
        behind = ravager(-5);
        practised = progress().cultivation();
        context.waitTicks(20);
        swing();
        check(near(before - ravager(-2), 7 + 1) && near(behind, ravager(-5)), "a sword does what it always does (" + (before - ravager(-2)) + ")");
        check(progress().cultivation() == practised, "and is no practice");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
        clear();
    }

    private void beingHurt() {
        set("realm 0");
        set("progress 0");
        set("tempering 0");
        check(near(hurt(p -> p.damageSources().generic(), 4), 4) && progress().cultivation() == 4, "damage is cultivation (" + progress() + ")");
        server.runOnServer(s -> {
            var player = player(s);
            player.setHealth(player.getMaxHealth());
            player.damageCooldownTime = 0;
            for (float amount : new float[] {4, 3, 6}) player.hurtServer(player.level(), player.damageSources().generic(), amount);
        });
        check(progress().cultivation() == 10, "what the hurt cooldown swallows does not count (" + progress() + ")");
        server.runCommand("item replace entity @p armor.chest with minecraft:netherite_chestplate");
        context.waitTicks(3);
        set("progress 0");
        set("tempering 0");
        server.runCommand("summon minecraft:husk 6 120 6 {NoAI:1b}");
        context.waitTicks(3);
        java.util.function.Function<ServerPlayer, net.minecraft.world.damagesource.DamageSource> husk = p -> p.damageSources().mobAttack(p.level().getEntities(EntityTypes.HUSK, LivingEntity::isAlive).getFirst());
        float armoured = hurt(husk, 10);
        check(armoured < 9 && progress().cultivation() == 10 && tempering().points(Element.METAL) == 10, "armour hurts less but teaches as much (" + armoured + ", " + progress() + ", " + tempering() + ")");
        server.runCommand("item replace entity @p armor.chest with minecraft:air");
        context.waitTicks(3);
        hurt(p -> p.damageSources().cactus(), 2);
        hurt(p -> p.damageSources().drown(), 2);
        hurt(p -> p.damageSources().lava(), 4);
        hurt(p -> p.damageSources().fall(), 3);
        var lessons = tempering();
        check(lessons.points(Element.WOOD) == 8 && lessons.points(Element.WATER) == 8 && lessons.points(Element.FIRE) == 4 && lessons.points(Element.EARTH) == 3, "every harm has its element (" + lessons + ")");
        int before = progress().cultivation();
        hurt(p -> p.damageSources().starve(), 2);
        hurt(p -> p.damageSources().fellOutOfWorld(), 2);
        server.runCommand("effect give @p minecraft:fire_resistance 100 0 true");
        check(near(hurt(p -> p.damageSources().lava(), 4), 0), "a potion protects from lava");
        check(progress().cultivation() == before && tempering().equals(lessons), "hunger, the void and what never hurt teach nothing (" + progress() + ")");
        set("tempering 1000");
        hurt(p -> p.damageSources().lava(), 4);
        check(progress().cultivation() == before, "not even once fire is mastered (" + progress() + ")");
        server.runCommand("effect clear @p");
        context.waitTicks(20);
        // Mastered.
        before = progress().cultivation();
        check(near(hurt(p -> p.damageSources().lava(), 4), 0) && near(hurt(p -> p.damageSources().drown(), 4), 0) && near(hurt(p -> p.damageSources().wither(), 4), 0), "fire, water and wood are mastered");
        check(progress().cultivation() > before, "and still teach (" + progress() + ")");
        check(near(hurt(p -> p.damageSources().fall(), 50), 0), "so is falling");
        check(near(hurt(p -> p.damageSources().magic(), 10), 5), "magic is halved");
        check(near(hurt(p -> p.damageSources().explosion(null, null), 10), 5), "so are blasts");
        check(near(hurt(husk, 10), 7), "metal takes 30% off a blow (" + hurt(husk, 10) + ")");
        set("tempering 500");
        check(near(hurt(p -> p.damageSources().lava(), 4), 2), "half way there is half the protection");
        set("tempering 999");
        hurt(p -> p.damageSources().lava(), 4);
        check(tempering().full(Element.FIRE) && !tempering().full(Element.WATER), "the last lesson completes an element (" + tempering() + ")");
        clear();
    }

    private void horseStance() {
        set("realm 0");
        set("progress 0");
        set("tempering 0");
        place();
        press(CultivationClient.MEDITATE);
        check(server.computeOnServer(s -> BodyArts.stands(player(s))) && context.computeOnClient(mc -> BodyArts.stands(mc.player)), "the key takes the horse stance");
        context.getInput().holdKeyFor(o -> o.keyUp, 15);
        context.getInput().holdKeyFor(o -> o.keyJump, 5);
        double moved = server.computeOnServer(s -> player(s).position().distanceTo(new Vec3(0.5, 120, 0.5)));
        check(moved < 0.1, "nothing moves it (" + moved + ")");
        context.getInput().holdKeyFor(o -> o.keyShift, 4);
        context.waitTicks(3);
        check(!server.computeOnServer(s -> BodyArts.stands(player(s))), "sneaking ends it");
        context.getInput().holdKeyFor(o -> o.keyUp, 10);
        check(server.computeOnServer(s -> player(s).position().subtract(0.5, 0, 0.5).horizontalDistance()) > 0.8, "and the legs work again");
        // A bath in lava.
        server.runCommand("fill -2 118 -2 2 118 2 minecraft:stone");
        server.runCommand("fill -1 119 -1 1 119 1 minecraft:lava");
        server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
        server.runCommand("tp @p 0 119 0 180 0");
        context.waitTicks(3);
        press(CultivationClient.MEDITATE);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        float lowest = 100;
        for (int i = 0; i < 40; i++) {
            context.waitTicks(5);
            lowest = Math.min(lowest, life());
            if (i == 20) context.takeScreenshot("cultivation-horse-stance");
        }
        int points = tempering().points(Element.FIRE), gained = progress().cultivation();
        check(lowest >= 1 && lowest < 5, "ten seconds of lava do not kill (" + lowest + ")");
        check(points >= 60 && points <= 100 && gained >= 60, "about eight points a second (" + points + ", " + gained + ")");
        // Everything else around it, too.
        for (int i = 0; i < 2; i++) check(near(server.computeOnServer(s -> player(s).getMaxHealth()) - hurt(p -> p.damageSources().fall(), 100), 1), "a deadly fall leaves 1");
        check(near(server.computeOnServer(s -> player(s).getMaxHealth()) - hurt(p -> p.damageSources().explosion(p, p), 100), 1), "one's own explosives as well");
        // Out of the pit first: whoever wakes up inside it does not get anywhere.
        press(CultivationClient.MEDITATE);
        server.runCommand("fill -2 118 -2 2 118 2 minecraft:air");
        server.runCommand("fill -2 119 -2 2 119 2 minecraft:grass_block");
        server.runCommand("fill -4 120 -4 4 124 4 minecraft:air");
        place();
        server.runOnServer(s -> player(s).clearFire());
        press(CultivationClient.MEDITATE);
        server.runCommand("summon minecraft:husk 6 120 6 {NoAI:1b}");
        context.waitTicks(3);
        check(server.computeOnServer(s -> BodyArts.stands(player(s))), "the stance once more");
        hurt(p -> p.damageSources().mobAttack(p.level().getEntities(EntityTypes.HUSK, LivingEntity::isAlive).getFirst()), 100);
        context.waitTicks(20);
        check(server.computeOnServer(s -> player(s).isAlive() && player(s).getY() > 119.9 && !BodyArts.stands(player(s))), "but creatures kill, and that ends the stance (" + server.computeOnServer(s -> player(s).position() + " " + player(s).isAlive() + " " + BodyArts.stands(player(s))) + ")");
        check(tempering().points(Element.FIRE) >= points, "death takes no tempering");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        clear();
        // It mends.
        set("tempering 0");
        place();
        press(CultivationClient.MEDITATE);
        server.runOnServer(s -> player(s).setHealth(5));
        context.waitTicks(60);
        check(near(life(), 5 + 3 * 22 * 0.08f), "8% a second (" + life() + ")");
        press(CultivationClient.MEDITATE);
        check(!server.computeOnServer(s -> BodyArts.stands(player(s))), "the same key ends it");
    }

    private void thunderTempering() {
        set("realm 0");
        set("progress 0");
        set("tempering 0");
        set("thunder 0");
        place();
        server.runCommand("summon minecraft:lightning_bolt 0 120 0");
        context.waitTicks(30);
        check(tempering().thunder() == 1 && near(server.computeOnServer(s -> player(s).getMaxHealth()), 23), "a bolt out of the sky is one layer and one health (" + tempering() + ")");
        server.runCommand("fill -4 120 -4 4 122 4 minecraft:air");
        server.runOnServer(s -> player(s).clearFire());
        set("thunder 36");
        context.waitTicks(20);
        hurt(p -> p.damageSources().lightningBolt(), 5);
        check(tempering().thunder() == 36 && near(server.computeOnServer(s -> player(s).getMaxHealth()), 22 + 36), "36 at most");
        // Another path leaves it all behind, but not for good.
        set("tempering 1000");
        set("path cultivation:sword");
        check(near(server.computeOnServer(s -> player(s).getMaxHealth()), server.computeOnServer(s -> (float) (20 + CultivationMod.SWORD.realms().get(Cultivations.progress(player(s)).realm()).health()))), "other paths do not get the health");
        check(near(hurt(p -> p.damageSources().lava(), 4), 4), "nor the skin");
        set("path cultivation:body");
        check(near(server.computeOnServer(s -> player(s).getMaxHealth()), 22 + 36) && near(hurt(p -> p.damageSources().lava(), 4), 0), "coming back brings both back");

        // A whole tribulation taken standing.
        set("thunder 0");
        set("tempering 0");
        set("progress 500");
        place();
        server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
        press(CultivationClient.TRIBULATION);
        waitForEnd();
        check(progress().equals(new PathProgress(1, 0, 0)) && tempering().thunder() == 3, "three strikes, three layers, and nothing else learned from them (" + progress() + ", " + tempering() + ")");
        // Fists break half of it, on any path; what is left still tempers.
        set("realm 0");
        set("progress 500");
        float cost = punched();
        check(near(cost, 2.4f), "a punch halves the strike (" + cost + ")");
        check(tempering().thunder() == 6, "and it still counts (" + tempering() + ")");
        set("path cultivation:sword");
        set("realm 0");
        set("progress 500");
        cost = punched();
        check(near(cost, 2.4f), "swordsmen have fists, too (" + cost + ")");
        set("path cultivation:body");
        // The stance is no shelter from heaven.
        set("realm 2");
        set("progress 0");
        place();
        press(CultivationClient.TRIBULATION);
        press(CultivationClient.MEDITATE);
        check(server.computeOnServer(s -> BodyArts.stands(player(s)) && Tribulations.active(player(s))), "the stance can be taken in a tribulation");
        for (int i = 0; i < 300 && server.computeOnServer(s -> Tribulations.active(player(s))); i++) {
            server.runOnServer(s -> { if (player(s).isAlive()) player(s).setHealth(2); });
            context.waitTick();
        }
        context.waitTicks(20);
        check(progress().realm() == 2 && tempering().thunder() == 7, "heaven kills in the horse stance, and the last strike tempers as well (" + progress() + ", " + tempering() + ")");
    }

    /** Goes through a tribulation with swinging fists. @return what the first strike cost */
    private float punched() {
        place();
        context.getInput().lookAt(180, -40);
        server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
        float full = life(), cost = 0;
        press(CultivationClient.TRIBULATION);
        while (server.computeOnServer(s -> Tribulations.active(player(s)))) {
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(4);
            if (cost == 0) cost = full - life();
        }
        return cost;
    }

    private void bodyMoves() {
        set("tempering 0");
        set("thunder 0");
        set("realm 0");
        place();
        press(CultivationClient.ARTS[BodyArts.CHARGE]);
        context.waitTicks(15);
        check(server.computeOnServer(s -> player(s).position().subtract(0.5, 0, 0.5).horizontalDistance()) < 0.5, "qi condensation cannot charge");
        double single = steps();
        set("realm 1");
        server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
        double many = steps();
        check(single < 1.5 && many > 4, "steps on thin air go on and on (" + single + ", " + many + ")");
        context.waitTicks(30);
        check(server.computeOnServer(s -> player(s).onGround() && player(s).getHealth() == player(s).getMaxHealth()), "and the landing is soft (" + life() + ")");

        // Iron mountain charge.
        place();
        for (int z : new int[] {-4, -8}) server.runCommand("summon minecraft:ravager 0 120 " + z + " {NoAI:1b}");
        server.runCommand("summon minecraft:cow 0 120 -6 {NoAI:1b}");
        context.waitTicks(3);
        press(CultivationClient.ARTS[BodyArts.CHARGE]);
        context.waitTicks(2);
        context.takeScreenshot("cultivation-iron-charge");
        context.waitTicks(15);
        double z = server.computeOnServer(s -> player(s).getZ());
        check(z < -9 && z > -11, "the charge goes 10 blocks (" + z + ")");
        check(near(health(EntityTypes.COW), 10) && server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, LivingEntity::isAlive).stream().allMatch(e -> near(e.getHealth(), 88))), "12 to everything hostile on the way, once ("
            + server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, LivingEntity::isAlive).stream().map(LivingEntity::getHealth).toList()) + ")");
        clear();
        server.runCommand("fill -2 120 -5 2 123 -5 minecraft:stone");
        place();
        press(CultivationClient.ARTS[BodyArts.CHARGE]);
        context.waitTicks(25);
        z = server.computeOnServer(s -> player(s).getZ());
        check(z > -4 && z < -3, "a wall stops it (" + z + ")");
        server.runCommand("fill -2 120 -5 2 123 -5 minecraft:air");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:stick");
        place();
        press(CultivationClient.ARTS[BodyArts.CHARGE]);
        context.waitTicks(15);
        check(server.computeOnServer(s -> player(s).position().subtract(0.5, 0, 0.5).horizontalDistance()) < 0.5, "moves need an empty hand");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");

        // Golden body.
        set("realm 2");
        place();
        press(CultivationClient.ARTS[BodyArts.GOLDEN]);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(10);
        context.takeScreenshot("cultivation-golden-body");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        check(context.computeOnClient(mc -> BodyArts.shining(mc.player)), "the golden body shines");
        check(near(hurt(p -> p.damageSources().generic(), 10), 5), "halves damage");
        check(server.computeOnServer(s -> player(s).getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)) >= 1, "and stands firm");
        press(CultivationClient.ARTS[BodyArts.GOLDEN]);
        check(!server.computeOnServer(s -> BodyArts.shining(player(s))) && near(hurt(p -> p.damageSources().generic(), 10), 10)
            && server.computeOnServer(s -> player(s).getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)) < 0.01, "until the key is pressed again");

        // Regrowth and earthshaker.
        set("realm 3");
        server.runOnServer(s -> player(s).setHealth(10));
        context.waitTicks(40);
        check(near(life(), 10 + 2 * 60 * 0.04f), "4% come back every second (" + life() + ")");
        place();
        server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth()));
        for (String at : new String[] {"0 120 -4", "7 120 0", "0 120 13"}) server.runCommand("summon minecraft:ravager " + at + " {NoAI:1b,Tags:[\"q\"]}");
        server.runCommand("summon minecraft:cow -3 120 0 {NoAI:1b}");
        context.waitTicks(3);
        press(CultivationClient.ARTS[BodyArts.QUAKE]);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        double top = 0;
        boolean seen = false;
        for (int i = 0; i < 40; i++) {
            context.waitTick();
            top = Math.max(top, server.computeOnServer(s -> player(s).getY()));
            if (!seen && ravager(-4) < 100) {
                seen = true;
                context.takeScreenshot("cultivation-quake");
            }
        }
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        check(top > 122, "a leap (" + top + ")");
        check(near(ravager(-4), 50) && near(ravager(0), 50) && near(ravager(13), 100) && near(health(EntityTypes.COW), 10), "then 50 to every enemy within 8 (" + ravager(-4) + ", " + ravager(0) + ", " + ravager(13) + ")");
        check(near(life(), 60), "and the landing does not hurt (" + life() + ")");
        clear();
        server.runCommand("summon minecraft:ravager 0 120 -5");
        place();
        press(CultivationClient.ARTS[BodyArts.QUAKE]);
        int held = 0;
        for (int i = 0; i < 60; i++) {
            context.waitTick();
            if (server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, Arrays::sealed).size()) > 0) held++;
        }
        check(held >= 15 && held <= 25, "whoever is hit stands still for a second (" + held + ")");
        clear();

        // The last fist.
        set("realm 4");
        place();
        String giant = " {NoAI:1b,Health:500f,attributes:[{id:\"minecraft:max_health\",base:500}]}";
        for (int at : new int[] {-10, -20, -30, -38}) server.runCommand("summon minecraft:ravager 0 120 " + at + giant);
        context.getInput().lookAt(180, 1);
        context.waitTicks(5);
        press(CultivationClient.ARTS[BodyArts.VOID_FIST]);
        context.waitTicks(4);
        context.takeScreenshot("cultivation-void-fist");
        context.waitTicks(20);
        check(near(ravager(-10), 285) && near(ravager(-20), 285) && near(ravager(-30), 285) && near(ravager(-38), 500), "215 to everyone within 32 blocks (" + ravager(-10) + ", " + ravager(-20) + ", " + ravager(-30) + ", " + ravager(-38) + ")");
        clear();
        set("tempering 640");
        set("thunder 24");
        press(CultivationClient.ARTS[BodyArts.GOLDEN]);
        context.waitTicks(40);
        context.takeScreenshot("cultivation-hud-body");
        press(CultivationClient.MENU);
        context.waitTicks(3);
        context.takeScreenshot("cultivation-screen-body");
        context.setScreen(() -> null);
        server.runCommand("kill @p");
        context.waitTicks(20);
        check(!server.computeOnServer(s -> BodyArts.shining(player(s))) && tempering().thunder() == 24 && tempering().points(Element.EARTH) == 640, "death puts the light out and keeps the tempering");
    }

    /** Jumps, then presses again and again in the air. @return how high it went */
    private double steps() {
        place();
        double top = 0;
        for (int i = 0; i < 8; i++) {
            context.getInput().holdKeyFor(o -> o.keyJump, 2);
            for (int tick = 0; tick < 4; tick++) {
                context.waitTick();
                top = Math.max(top, context.computeOnClient(mc -> mc.player.getY()) - 120);
            }
        }
        return top;
    }

    // --- the demonic path

    private DemonState demon() { return server.computeOnServer(s -> DemonContent.state(player(s))); }

    /** Looks at the altar two blocks ahead and right-clicks it. */
    private void altar() {
        place();
        context.getInput().lookAt(180, 38);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof BloodAltarScreen), "right-clicking the altar opens its screen");
    }

    private void falling() {
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        // Something to lose: 500 + 100 on the sword path, 40 on the spell path.
        set("path cultivation:spell");
        set("realm 0");
        set("progress 40");
        set("path cultivation:sword");
        set("realm 1");
        set("progress 100");
        set("mastery 1200");
        for (String other : new String[] {"pill", "soul"}) server.runOnServer(s -> player(s).setAttached(CultivationMod.CULTIVATION, without(Cultivations.of(player(s)), other)));
        server.runOnServer(s -> {
            player(s).setAttached(SoulContent.SOULS, SoulStore.EMPTY);
            player(s).setHealth(player(s).getMaxHealth());
        });
        check(server.computeOnServer(s -> s.getRecipeManager().getRecipes().stream().anyMatch(x -> x.id().identifier().equals(CultivationMod.id("blood_altar")))), "the altar has a recipe");
        server.runCommand("setblock 0 120 -2 cultivation:blood_altar");
        altar();
        context.takeScreenshot("cultivation-altar-fall");
        context.clickScreenButton("cultivation.altar.leave");
        context.waitTicks(3);
        check(!server.computeOnServer(s -> DemonArts.is(player(s))), "leaving the screen changes nothing");
        altar();
        context.clickScreenButton("cultivation.altar.fall");
        context.waitTicks(5);
        context.takeScreenshot("cultivation-fallen");
        check(server.computeOnServer(s -> DemonArts.is(player(s))), "giving blood starts the demonic path");
        check(progress().equals(new PathProgress(0, 500, 1200)), "the seed eats the old cultivation up to its peak, the sword intent stays (" + progress() + ")");
        check(demon().nourishment() == 140, "the rest waits (" + demon().nourishment() + ")");
        check(server.computeOnServer(s -> Cultivations.of(player(s)).progress().size()) == 1, "all other paths are gone");
        check(server.computeOnServer(s -> player(s).getHealth()) <= 20 && server.computeOnServer(s -> player(s).getHealth()) >= 1, "it cost blood");
        check(!server.computeOnServer(s -> Cultivations.select(player(s), CultivationMod.id("spell"))), "a demon cannot change paths");
        press(CultivationClient.MENU);
        context.takeScreenshot("cultivation-screen-demon");
        context.setScreen(() -> null);
        altar();
        context.takeScreenshot("cultivation-altar-sacrifice");
        context.setScreen(() -> null);
        server.runOnServer(s -> Cultivations.breakthrough(player(s), 1));
        check(progress().cultivation() == 140 && demon().nourishment() == 0, "a breakthrough digests the rest (" + progress() + ")");
        server.runCommand("setblock 0 120 -2 minecraft:air");
        clear();
    }

    private static dev.alan.cultivation.Cultivation without(dev.alan.cultivation.Cultivation all, String path) {
        var left = new java.util.HashMap<>(all.progress());
        left.remove(CultivationMod.id(path));
        return new dev.alan.cultivation.Cultivation(all.path(), left);
    }

    private void plunder() {
        set("realm 1");
        set("progress 0");
        slay("minecraft:zombie");
        check(progress().cultivation() == 40, "a kill nearby gives its worth and its soul (" + progress().cultivation() + ")");
        // Dies by itself, close by and too far away.
        server.runCommand("summon minecraft:zombie 6 120 -6 {NoAI:1b,Tags:[\"near\"]}");
        server.runCommand("summon minecraft:zombie 22 120 -22 {NoAI:1b,Tags:[\"far\"]}");
        context.waitTicks(3);
        server.runCommand("kill @e[tag=far]");
        context.waitTicks(3);
        check(progress().cultivation() == 40, "a soul 30 blocks away is out of reach");
        server.runCommand("kill @e[tag=near]");
        context.waitTicks(3);
        check(progress().cultivation() == 60, "a soul nearby is devoured, whoever killed it (" + progress().cultivation() + ")");
        server.runOnServer(s -> player(s).setHealth(5));
        server.runCommand("summon minecraft:iron_golem 0 120 -2 {NoAI:1b}");
        context.waitTicks(3);
        server.runOnServer(s -> golem(s).hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 20));
        float health = server.computeOnServer(s -> player(s).getHealth());
        check(near(health, 9), "a fifth of the damage comes back as health (" + health + ")");
        clear();
        // Any pill is food.
        int before = progress().cultivation();
        givePill(Pill.REJUVENATION, 1);
        eat();
        check(progress().cultivation() > before, "a healing pill also feeds the seed (" + progress().cultivation() + ")");
        // Sitting down only mends.
        before = progress().cultivation();
        server.runOnServer(s -> player(s).setHealth(5));
        server.runCommand("effect give @p minecraft:poison 100 0");
        server.runCommand("effect give @p minecraft:speed 100 0");
        place();
        press(CultivationClient.MEDITATE);
        // Poison may bite twice before the first healing second; three of those make up for it.
        context.waitTicks(65);
        check(server.computeOnServer(s -> player(s).getHealth()) >= 8 && !server.computeOnServer(s -> player(s).hasEffect(net.minecraft.world.effect.MobEffects.POISON)), "meditation heals and clears poison");
        check(server.computeOnServer(s -> player(s).hasEffect(net.minecraft.world.effect.MobEffects.SPEED)), "but keeps good effects");
        check(progress().cultivation() == before, "and gives no cultivation");
        press(CultivationClient.MEDITATE);
        server.runCommand("effect clear @p");
        set("realm 3");
        set("progress 0");
        slay("minecraft:zombie");
        check(progress().cultivation() == 0, "an infant gets nothing from a zombie");
        slay("minecraft:ravager");
        check(progress().cultivation() == 400, "but a ravager still counts (" + progress().cultivation() + ")");
        clear();
    }

    private static LivingEntity golem(net.minecraft.server.MinecraftServer s) { return s.overworld().getEntities(EntityTypes.IRON_GOLEM, LivingEntity::isAlive).getFirst(); }

    private void sacrifice() {
        set("realm 1");
        set("progress 0");
        server.runCommand("setblock 0 120 -4 cultivation:blood_altar");
        // With a mind of its own, or it would not stand on anything.
        server.runCommand("summon minecraft:cow 0.5 120.5 -3.5");
        place();
        context.waitTicks(15);
        context.takeScreenshot("cultivation-sacrifice");
        check(health(EntityTypes.COW) < 10, "the altar drains a cow (" + health(EntityTypes.COW) + ")");
        context.waitTicks(40);
        check(health(EntityTypes.COW) == 0 && progress().cultivation() == 20, "and gives four times its worth (" + progress().cultivation() + ")");
        server.runCommand("summon minecraft:cow 0.5 120.5 -3.5 {CustomName:\"Milka\"}");
        context.waitTicks(30);
        check(health(EntityTypes.COW) == 10, "a named cow is spared");
        server.runCommand("setblock 0 120 -4 minecraft:air");
        clear();
    }

    private void choose(DemonMove move) {
        server.runOnServer(s -> DemonArts.select(player(s), move));
        context.waitTicks(3);
    }

    private void borrowed() {
        set("realm 0");
        set("mastery 0");
        choose(DemonMove.FIREBALL);
        check(demon().move().isEmpty(), "spells need the third turn");
        set("realm 2");
        set("mastery 1200");
        place();
        context.getInput().holdKey(CultivationClient.ARTS[DemonArts.WHEEL]);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof DemonWheelScreen), "holding the key opens the demon wheel");
        double[] at = context.computeOnClient(mc -> new double[] {mc.getWindow().getGuiScaledWidth() / 2.0 * mc.getWindow().getGuiScale(), (mc.getWindow().getGuiScaledHeight() / 2.0 - 60) * mc.getWindow().getGuiScale()});
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.takeScreenshot("cultivation-demon-wheel");
        context.getInput().releaseKey(CultivationClient.ARTS[DemonArts.WHEEL]);
        context.waitTicks(4);
        check(demon().move().equals(java.util.Optional.of(DemonMove.GOLDEN_NEEDLES)), "letting go picks the move at the top (" + demon().move() + ")");
        float whole = server.computeOnServer(s -> dev.alan.cultivation.spell.Spells.power(2));
        check(near(server.computeOnServer(s -> DemonArts.share(player(s))), 0.6f), "borrowed moves keep 60% of " + whole);
        server.runCommand("summon minecraft:iron_golem 0 120 -8 {NoAI:1b}");
        context.getInput().lookAt(180, 5);
        context.waitTicks(3);
        press(CultivationClient.ARTS[DemonArts.CAST]);
        context.waitTicks(20);
        check(health(EntityTypes.IRON_GOLEM) < 100, "the needles hit (" + health(EntityTypes.IRON_GOLEM) + ")");
        clear();
        choose(DemonMove.SWORD_FLIGHT);
        server.runCommand("clear @p");
        server.runCommand("give @p minecraft:diamond_sword");
        context.waitTicks(3);
        press(CultivationClient.ARTS[DemonArts.CAST]);
        context.waitTicks(10);
        check(riding(), "a demon rides the sword as well");
        press(CultivationClient.ARTS[DemonArts.CAST]);
        context.waitTicks(10);
        check(!riding(), "and gets off again");
        place();
        set("mastery 4000");
        choose(DemonMove.MYRIAD_SWORDS);
        press(CultivationClient.ARTS[DemonArts.CAST]);
        context.waitTicks(10);
        int swords = swords(SwordEntity.Role.HUNTER);
        check(swords > 0, "swords circle a demon (" + swords + ")");
        press(CultivationClient.ARTS[DemonArts.CAST]);
        context.waitTicks(40);
        check(swords(SwordEntity.Role.HUNTER) == 0, "and leave");
        server.runCommand("give @p cultivation:soul_banner");
        slay("minecraft:zombie");
        check(souls().total() == 1 && souls().pending() == 0, "the banner keeps the shape, the demon the power (" + souls() + ")");
        set("souls minecraft:zombie 40");
        choose(DemonMove.WAVE);
        press(CultivationClient.ARTS[DemonArts.CAST]);
        context.waitTicks(10);
        check(ghosts(SoulEntity.Role.SOUL) > 0, "a demon waves the banner");
        press(CultivationClient.ARTS[DemonArts.CAST]);
        context.waitTicks(10);
        check(ghosts(SoulEntity.Role.SOUL) == 0, "and calls the souls back");
        server.runCommand("clear @p");
        server.runOnServer(s -> player(s).getInventory().add(PillItem.stack(Pill.REJUVENATION, 2, 3)));
        choose(DemonMove.FUSE);
        press(CultivationClient.ARTS[DemonArts.CAST]);
        check(pillCount(Pill.REJUVENATION, 3) == 1, "three pills of grade 2 fuse into grade 3 (" + pillCount(Pill.REJUVENATION, 3) + ")");
        server.runCommand("clear @p");
        server.runOnServer(s -> player(s).getInventory().add(PillItem.stack(Pill.REJUVENATION, 3, 3)));
        press(CultivationClient.ARTS[DemonArts.CAST]);
        check(pillCount(Pill.REJUVENATION, 3) == 3, "but no further");
        server.runCommand("clear @p");
        clear();
        // Two of the body path's moves: 60% of (1 + 6 + 8).
        place();
        server.runCommand("summon minecraft:ravager 0 120 -4 {NoAI:1b}");
        context.getInput().lookAt(180, 5);
        context.waitTicks(3);
        choose(DemonMove.BURST);
        press(CultivationClient.ARTS[DemonArts.CAST]);
        check(near(health(EntityTypes.RAVAGER), 100 - 5.4f), "a borrowed fist does 60% of 60% (" + health(EntityTypes.RAVAGER) + ")");
        choose(DemonMove.CHARGE);
        press(CultivationClient.ARTS[DemonArts.CAST]);
        context.waitTicks(15);
        check(near(health(EntityTypes.RAVAGER), 100 - 5.4f - 10.8f) && server.computeOnServer(s -> player(s).getZ()) < -9, "a borrowed charge 60% of 120% (" + health(EntityTypes.RAVAGER) + ")");
        check(tempering().equals(Tempering.NONE), "but demons learn nothing from being hurt");
        clear();
    }

    /** Lets the avatar reach a realm of another path, and comes back. */
    private void nascent(String path, int realm) {
        press(CultivationClient.SWAP);
        context.waitTicks(20);
        set("path cultivation:" + path);
        set("realm " + realm);
        press(CultivationClient.SWAP);
        context.waitTicks(20);
    }

    private static PathProgress progress(net.minecraft.server.MinecraftServer s) { return Cultivations.progress(player(s)); }

    private void ownMoves() {
        set("realm 0");
        place();
        press(CultivationClient.ARTS[DemonArts.ESCAPE]);
        check(server.computeOnServer(s -> player(s).getZ()) > -0.5, "the first turn cannot escape yet");
        set("realm 2");
        place();
        server.runCommand("summon minecraft:ravager 0 120 -6 {NoAI:1b}");
        context.getInput().lookAt(180, 0);
        context.waitTicks(5);
        press(CultivationClient.ARTS[DemonArts.ESCAPE]);
        double z = server.computeOnServer(s -> player(s).getZ());
        check(z < -17 && z > -21, "blood escape goes 20 blocks, through a ravager (" + z + ")");
        check(health(EntityTypes.RAVAGER) < 100, "and cuts it on the way (" + health(EntityTypes.RAVAGER) + ")");
        clear();
        // The hand.
        place();
        server.runCommand("summon minecraft:iron_golem 0 120 -14 {NoAI:1b,active_effects:[{id:\"minecraft:strength\",duration:2000,amplifier:1}]}");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.getInput().lookAt(180, 3);
        context.waitTicks(5);
        press(CultivationClient.ARTS[DemonArts.HAND]);
        // Seen from the side: the hand keeps to its prey, wherever the player looks.
        context.getInput().lookAt(125, 12);
        context.waitTicks(1);
        context.takeScreenshot("cultivation-demon-hand-out");
        context.waitTicks(3);
        context.takeScreenshot("cultivation-demon-hand-grab");
        context.waitTicks(8);
        context.takeScreenshot("cultivation-demon-hand");
        double distance = server.computeOnServer(s -> (double) golem(s).distanceTo(player(s)));
        check(distance < 4, "the hand drags the golem here (" + distance + ")");
        check(health(EntityTypes.IRON_GOLEM) < 100, "hurts it");
        check(server.computeOnServer(s -> player(s).hasEffect(net.minecraft.world.effect.MobEffects.STRENGTH) && !golem(s).hasEffect(net.minecraft.world.effect.MobEffects.STRENGTH)), "and takes its strength");
        context.waitTicks(20);
        check(server.computeOnServer(s -> s.overworld().getEntities(CultivationMod.SPELL_ENTITY, e -> !e.isRemoved()).isEmpty()), "then the hand is gone");
        server.runCommand("effect clear @p");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        clear();
    }

    private void avatar() {
        set("realm 2");
        press(CultivationClient.SWAP);
        check(!server.computeOnServer(s -> Avatar.active(player(s))), "without an avatar there is nothing to swap");
        set("realm 3");
        set("progress 77");
        server.runCommand("setblock 0 120 -2 cultivation:blood_altar");
        server.runCommand("clear @p");
        altar();
        context.takeScreenshot("cultivation-altar-avatar-missing");
        server.runOnServer(s -> DemonArts.rite(player(s), new BlockPos(0, 120, -2)));
        check(!server.computeOnServer(s -> Avatar.made(player(s))), "the rite needs its materials");
        context.setScreen(() -> null);
        server.runCommand("give @p minecraft:totem_of_undying");
        server.runCommand("give @p cultivation:five_element_ding");
        set("elements 100");
        altar();
        context.takeScreenshot("cultivation-altar-avatar");
        context.clickScreenButton("cultivation.altar.shape");
        context.waitTicks(15);
        check(server.computeOnServer(s -> Avatar.made(player(s))), "with them the avatar is made");
        check(count("minecraft:totem_of_undying") == 0, "the totem is used up");
        check(server.computeOnServer(s -> bodies(s)) == 1, "the avatar sits beside its maker");
        context.setScreen(() -> null);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(3);
        context.takeScreenshot("cultivation-avatar-rests");
        server.runCommand("setblock 0 120 -2 minecraft:air");
        // Swap, choose a path, practise twice as fast.
        server.runCommand("tp @p 12 120 12 180 0");
        context.waitTicks(5);
        press(CultivationClient.SWAP);
        context.waitTicks(15);
        check(server.computeOnServer(s -> Avatar.active(player(s)) && Cultivations.path(player(s)) == null), "the key wakes the avatar, which has no path");
        check(server.computeOnServer(s -> player(s).distanceToSqr(12, 120, 12)) > 64, "the player is where the avatar sat");
        check(server.computeOnServer(s -> bodies(s)) == 1 && server.computeOnServer(s -> figure(s).distanceToSqr(12, 120, 12)) < 2, "the demon sits where it was left");
        check(server.computeOnServer(s -> figure(s).isPassenger()), "cross-legged");
        server.runOnServer(s -> figure(s).hurtServer(s.overworld(), s.overworld().damageSources().generic(), 50));
        check(server.computeOnServer(s -> figure(s).getHealth()) >= 20, "and cannot be hurt");
        check(!server.computeOnServer(s -> Cultivations.select(player(s), CultivationMod.id("demon"))), "an avatar cannot fall");
        press(CultivationClient.MENU);
        context.takeScreenshot("cultivation-screen-avatar");
        context.clickScreenButton("cultivation.path.cultivation.soul");
        context.waitTicks(4);
        check(server.computeOnServer(s -> Cultivations.path(player(s)) == null), "no soul path without a banner, not even for an avatar");
        server.runCommand("give @p cultivation:soul_banner");
        context.waitTicks(4);
        context.clickScreenButton("cultivation.path.cultivation.soul");
        context.waitTicks(4);
        context.setScreen(() -> null);
        check(server.computeOnServer(s -> Cultivations.path(player(s)) == CultivationMod.SOUL), "it walks another path");
        set("path cultivation:sword");
        check(progress().equals(PathProgress.START), "from the very start (" + progress() + ")");
        server.runOnServer(s -> Cultivations.practise(player(s), 10, 10));
        check(progress().equals(new PathProgress(0, 20, 20)), "twice as fast (" + progress() + ")");
        set("path cultivation:body");
        hurt(p -> p.damageSources().lava(), 4);
        check(progress().cultivation() == 8 && tempering().points(Element.FIRE) == 8, "its skin learns twice as fast, too (" + progress() + ", " + tempering() + ")");
        press(CultivationClient.SWAP);
        context.waitTicks(20);
        check(tempering().equals(Tempering.NONE), "the demon's own skin knows nothing of it");
        press(CultivationClient.SWAP);
        context.waitTicks(20);
        check(tempering().points(Element.FIRE) == 8, "the avatar's remembers");
        set("path cultivation:sword");
        // Across dimensions.
        server.runCommand("execute in minecraft:the_nether run fill -3 99 -3 3 99 3 minecraft:stone");
        server.runCommand("execute in minecraft:the_nether run fill -3 100 -3 3 103 3 minecraft:air");
        server.runCommand("execute in minecraft:the_nether run tp @p 0 100 0");
        context.waitTicks(20);
        press(CultivationClient.SWAP);
        context.waitTicks(30);
        check(server.computeOnServer(s -> player(s).level() == s.overworld() && DemonArts.is(player(s))), "from the nether back into the demon");
        check(progress().equals(new PathProgress(3, 77, progress().mastery())), "whose realm is untouched (" + progress() + ")");
        press(CultivationClient.SWAP);
        context.waitTicks(30);
        check(server.computeOnServer(s -> player(s).level().dimension() == net.minecraft.world.level.Level.NETHER), "and to the nether again");
        check(progress().equals(new PathProgress(0, 20, 20)), "where the avatar kept its own (" + progress() + ")");
        server.runCommand("execute in minecraft:overworld run tp @p 0 120 0 180 0");
        context.waitTicks(30);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private static LivingEntity figure(net.minecraft.server.MinecraftServer s) { return s.overworld().getEntities(EntityTypes.MANNEQUIN, e -> !e.isRemoved()).getFirst(); }

    private void heavenlyDemon() {
        // The avatar brings two paths to nascent soul.
        set("realm 3");
        press(CultivationClient.SWAP);
        context.waitTicks(20);
        set("progress 10000");
        check(!server.computeOnServer(s -> Tribulations.start(player(s))), "one path is not enough for the heavenly demon");
        press(CultivationClient.SWAP);
        context.waitTicks(20);
        set("path cultivation:spell");
        set("realm 3");
        press(CultivationClient.SWAP);
        context.waitTicks(20);
        check(server.computeOnServer(s -> Cultivations.nextRealm(player(s))) == 4, "two open the last realm");
        place();
        server.runCommand("effect give @p minecraft:resistance 1000 4 true");
        check(server.computeOnServer(s -> Tribulations.start(player(s))), "the tribulation starts");
        press(CultivationClient.SWAP);
        check(server.computeOnServer(s -> DemonArts.is(player(s))), "nobody slips away from a tribulation");
        // 36 strikes take a while; nothing in between is looked at.
        server.runCommand("tick rate 100");
        waitForEnd();
        server.runCommand("tick rate 20");
        server.runCommand("effect clear @p");
        check(progress().realm() == 4 && progress().cultivation() == 0, "the heavenly demon, early stage (" + progress() + ")");
        press(CultivationClient.SWAP);
        context.waitTicks(20);
        set("path cultivation:pill");
        set("realm 5");
        press(CultivationClient.SWAP);
        context.waitTicks(20);
        check(progress().cultivation() == 30, "a third path at the sixth grade is the middle stage (" + progress() + ")");
        nascent("soul", 4);
        check(progress().cultivation() == 60, "a fourth is the late stage, even at deity (" + progress() + ")");
        nascent("body", 3);
        check(progress().cultivation() == 100, "all five complete the heavenly demon (" + progress() + ")");
        // A save from when four paths and a deity were enough.
        nascent("body", 0);
        server.runOnServer(s -> player(s).setAttached(CultivationMod.CULTIVATION, Cultivations.of(player(s)).with(CultivationMod.DEMON.id(), new PathProgress(4, 100, progress(s).mastery()))));
        server.runOnServer(s -> DemonArts.follow(player(s)));
        check(progress().cultivation() == 60, "older saves fall back to the late stage (" + progress() + ")");
        slay("minecraft:ravager");
        check(progress().cultivation() == 60, "killing adds nothing any more");
        press(CultivationClient.MENU);
        context.takeScreenshot("cultivation-screen-heavenly");
        context.setScreen(() -> null);
        // Demon descent.
        place();
        clear();
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        press(CultivationClient.ARTS[DemonArts.DESCENT]);
        context.getInput().lookAt(180, 5);
        // A few steps turn the body the way the player looks.
        context.getInput().holdKeyFor(options -> options.keyUp, 12);
        context.waitTicks(13);
        context.takeScreenshot("cultivation-descent-back");
        check(server.computeOnServer(s -> player(s).getBbHeight()) > 3.4, "twice as tall (" + server.computeOnServer(s -> player(s).getBbHeight()) + ")");
        check(near(server.computeOnServer(s -> DemonArts.share(player(s))), 1), "borrowed moves have their full power");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(5);
        context.takeScreenshot("cultivation-descent-front");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        server.runCommand("tick rate 100");
        context.waitTicks(580);
        server.runCommand("tick rate 20");
        check(server.computeOnServer(s -> player(s).getBbHeight()) < 2 && !server.computeOnServer(s -> player(s).hasAttached(DemonContent.FORM)), "half a minute later it is over");
    }

    // --- arrays

    private static final BlockPos PLATE = new BlockPos(0, 120, 0);

    private static ArrayBlockEntity array(net.minecraft.server.MinecraftServer s, BlockPos pos) { return (ArrayBlockEntity) s.overworld().getBlockEntity(pos); }

    private ArrayState energy() { return server.computeOnServer(s -> array(s, PLATE).state()); }

    /** An array of the player's own, already running. */
    private void array(BlockPos pos, ArrayType type, int star) {
        server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " cultivation:array_plate");
        server.runOnServer(s -> {
            array(s, pos).setOwner(player(s).getUUID());
            array(s, pos).setType(type);
            array(s, pos).setState(new ArrayState(star, ArrayState.FULL, 0, 0));
        });
        context.waitTicks(3);
    }

    private void noArrays() {
        server.runCommand("fill -24 119 -24 24 119 24 minecraft:grass_block");
        server.runCommand("fill -24 120 -24 24 125 24 minecraft:air");
        clear();
    }

    private void spiritStones() {
        noArrays();
        String[][] ores = {{"low_grade_spirit_stone_ore", "wooden", "stone", "low_grade_spirit_stone"}, {"mid_grade_spirit_stone_ore", "stone", "iron", "mid_grade_spirit_stone"},
            {"high_grade_spirit_stone_ore", "iron", "diamond", "high_grade_spirit_stone"}, {"nether_high_grade_spirit_stone_ore", "iron", "diamond", "high_grade_spirit_stone"}};
        for (int i = 0; i < ores.length; i++) {
            String[] ore = ores[i];
            var state = ArrayContent.ORES.get(i).defaultBlockState();
            var weak = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(ore[1] + "_pickaxe")).getDefaultInstance();
            var good = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(ore[2] + "_pickaxe")).getDefaultInstance();
            check(!weak.isCorrectToolForDrops(state) && good.isCorrectToolForDrops(state), ore[0] + " needs a " + ore[2] + " pickaxe");
            check(server.computeOnServer(s -> Block.getDrops(state, s.overworld(), PLATE, null, player(s), good).stream().allMatch(d -> id(d).equals("cultivation:" + ore[3]) && d.getCount() > 0)), ore[0] + " drops its stone");
        }
        String[] features = {"low_grade_spirit_stone_ore", "mid_grade_spirit_stone_ore", "nether_high_grade_spirit_stone_ore", "high_grade_spirit_stone_ore"};
        String[] grounds = {"stone", "deepslate", "netherrack", "stone"}, blocks = {"low_grade_spirit_stone_ore", "mid_grade_spirit_stone_ore", "nether_high_grade_spirit_stone_ore", "high_grade_spirit_stone_ore"};
        for (int i = 0; i < features.length; i++) {
            server.runCommand("fill 4 121 4 14 131 14 minecraft:" + grounds[i]);
            for (int n = 0; n < 6; n++) server.runCommand("place feature cultivation:" + features[i] + " 9 126 9");
            var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(CultivationMod.id(blocks[i]));
            int found = server.computeOnServer(s -> (int) BlockPos.betweenClosedStream(4, 121, 4, 14, 131, 14).filter(p -> s.overworld().getBlockState(p).is(block)).count());
            check(found > 0, features[i] + " grows in " + grounds[i] + " (" + found + ")");
        }
        server.runCommand("fill 4 120 4 14 131 14 minecraft:air");
        for (String table : new String[] {"chests/ancient_city", "chests/end_city_treasure"}) {
            int found = server.computeOnServer(s -> {
                var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(s.overworld())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
                var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.Identifier.withDefaultNamespace(table));
                int chests = 0;
                for (int i = 0; i < 300; i++) if (s.reloadableRegistries().getLootTable(key).getRandomItems(params).stream().anyMatch(d -> id(d).equals("cultivation:supreme_spirit_stone"))) chests++;
                return chests;
            });
            check(found > 50 && found < 140, table + " holds supreme spirit stones in three of ten chests (" + found + " in 300)");
        }
        for (String recipe : new String[] {"array_plate", "gathering_array_1", "gathering_array_2", "gathering_array_3", "gathering_array_4", "gathering_array_5", "mid_grade_spirit_stone", "high_grade_spirit_stone", "supreme_spirit_stone", "immortal_spirit_stone"})
            check(server.computeOnServer(s -> s.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, CultivationMod.id(recipe))).isPresent()), "there is a recipe for " + recipe);
        place();
        server.runCommand("summon minecraft:wither 0 122 -6 {NoAI:1b,Health:1f}");
        context.waitTicks(3);
        server.runOnServer(s -> s.overworld().getEntities(EntityTypes.WITHER, LivingEntity::isAlive).forEach(w -> w.hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 1000)));
        context.waitTicks(60);
        check(count("cultivation:immortal_spirit_stone") == 1, "the wither leaves one immortal spirit stone at the player's feet (" + count("cultivation:immortal_spirit_stone") + ")");
        server.runCommand("clear @p");
        // Everything side by side for a picture.
        for (int i = 0; i < 4; i++) server.runCommand("setblock " + (i * 2 - 3) + " 120 -5 cultivation:" + blocks[i]);
        for (int i = 1; i <= 5; i++) server.runCommand("setblock " + (i * 2 - 6) + " 120 -3 cultivation:gathering_array_" + i);
        server.runCommand("tp @p 0 121 1 180 25");
        context.waitTicks(20);
        context.takeScreenshot("cultivation-array-blocks");
        noArrays();
    }

    private void naturalOres() {
        for (var dimension : List.of(net.minecraft.world.level.Level.OVERWORLD, net.minecraft.world.level.Level.NETHER)) {
            var counts = server.computeOnServer(s -> {
                var found = new java.util.TreeMap<String, Integer>();
                var level = s.getLevel(dimension);
                for (int cx = 0; cx < 8; cx++) for (int cz = 0; cz < 8; cz++) {
                    var chunk = level.getChunk(cx, cz);
                    for (BlockPos p : BlockPos.betweenClosed(cx * 16, level.getMinY(), cz * 16, cx * 16 + 15, 127, cz * 16 + 15)) {
                        String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(p).getBlock()).getPath();
                        if (name.contains("spirit_stone") || name.contains("iron_ore") || name.contains("diamond_ore") || name.equals("ancient_debris")) found.merge(name, 1, Integer::sum);
                    }
                }
                return found;
            });
            System.out.println("[cultivation] ores in 64 chunks of " + dimension.identifier() + ": " + counts);
            for (String ore : dimension == net.minecraft.world.level.Level.NETHER ? List.of("nether_high_grade_spirit_stone_ore") : List.of("low_grade_spirit_stone_ore", "mid_grade_spirit_stone_ore"))
                check(counts.getOrDefault(ore, 0) > 20, ore + " lies in the ground of a new world");
        }
    }

    private void openPlate() {
        server.runCommand("tp @p 0 120 1.6 180 45");
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof ArrayScreen), "using a plate opens it");
    }

    private void closeScreen() {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
    }

    private void forming() {
        server.runCommand("setblock 0 120 0 cultivation:array_plate");
        server.runOnServer(s -> array(s, PLATE).setOwner(player(s).getUUID()));
        server.runCommand("give @p cultivation:low_grade_spirit_stone 3");
        server.runCommand("give @p cultivation:high_grade_spirit_stone 1");
        server.runCommand("give @p cultivation:gathering_array_1 1");
        server.runCommand("give @p cultivation:gathering_array_3 1");
        openPlate();
        context.takeScreenshot("cultivation-array-screen-empty");
        check(!energy().formed(), "a new plate is not an array yet");
        context.clickScreenButton("cultivation.array.killing");
        context.waitTicks(5);
        check(server.computeOnServer(s -> array(s, PLATE).type()) == ArrayType.KILLING, "a button chooses the kind");
        shiftClick("cultivation:low_grade_spirit_stone");
        context.waitTicks(5);
        check(energy().star() == 1 && energy().qi() > ArrayState.FULL - 40, "a stone forms the array at once (" + energy() + ")");
        check(server.computeOnServer(s -> array(s, PLATE).items().getItem(ArrayBlockEntity.STONES).getCount()) == 2, "the other stones wait");
        context.takeScreenshot("cultivation-array-screen-stone");
        server.runOnServer(s -> array(s, PLATE).setState(new ArrayState(1, 1, 0, 0)));
        context.waitTicks(5);
        check(energy().qi() > ArrayState.FULL - 40 && server.computeOnServer(s -> array(s, PLATE).items().getItem(ArrayBlockEntity.STONES).getCount()) == 1, "the next stone goes in when there is room");
        server.runOnServer(s -> array(s, PLATE).items().clearContent());
        shiftClick("cultivation:high_grade_spirit_stone");
        context.waitTicks(5);
        check(energy().star() == 3, "a better stone lifts the array (" + energy() + ")");
        shiftClick("cultivation:gathering_array_1");
        check(count("cultivation:gathering_array_1") == 1, "a gathering array that is too weak is refused");
        shiftClick("cultivation:gathering_array_3");
        context.waitTicks(25);
        check(server.computeOnServer(s -> array(s, PLATE).permanent()), "one of the same stars makes it permanent");
        check(context.computeOnClient(mc -> mc.player.containerMenu instanceof ArrayMenu menu && menu.permanent() && menu.star() == 3 && menu.type() == ArrayType.KILLING), "and the screen knows");
        context.takeScreenshot("cultivation-array-screen-permanent");
        closeScreen();
        // Empty means resting, not gone.
        server.runOnServer(s -> { array(s, PLATE).items().clearContent(); array(s, PLATE).setState(new ArrayState(3, 0, 0, 0)); });
        context.waitTicks(3);
        check(energy().star() == 3 && server.computeOnServer(s -> !s.overworld().getBlockState(PLATE).getValue(ArrayBlock.ACTIVE)), "without energy the array rests and keeps its stars");
        // A spell cultivator meditating next to it.
        set("path cultivation:spell");
        set("realm 1");
        server.runOnServer(s -> array(s, PLATE).setState(ArrayState.EMPTY));
        server.runCommand("tp @p 0 120 1.6 180 45");
        context.waitTicks(3);
        press(CultivationClient.MEDITATE);
        context.waitTicks(120);
        check(energy().star() == 0 && energy().riseStar() == 2 && energy().rise() > ArrayState.FULL / 3, "meditation works on an array of the realm's stars (" + energy() + ")");
        context.takeScreenshot("cultivation-array-feeding");
        context.waitTicks(140);
        check(energy().star() == 2, "which forms after about ten seconds (" + energy() + ")");
        press(CultivationClient.MEDITATE);
        context.waitTicks(5);
        // Broken: the plate and what is in it fall out.
        server.runCommand("clear @p");
        server.runOnServer(s -> array(s, PLATE).items().setItem(ArrayBlockEntity.STONES, new net.minecraft.world.item.ItemStack(ArrayContent.STONES.get(SpiritStone.LOW), 5)));
        server.runOnServer(s -> s.overworld().destroyBlock(PLATE, true));
        context.waitTicks(20);
        // They scatter at random, sometimes out of reach from where the player sat.
        server.runCommand("tp @p 0.5 120 0.5");
        context.waitTicks(40);
        check(count("cultivation:array_plate") == 1 && count("cultivation:low_grade_spirit_stone") == 5, "breaking the plate gives everything back (" + count("cultivation:array_plate") + ", " + count("cultivation:low_grade_spirit_stone") + "; on the ground " + server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.ITEM, e -> true).stream().map(e -> e.getItem() + " at " + e.position() + " from " + player(s).position()).toList()) + ")");
        server.runCommand("clear @p");
        noArrays();
    }

    private void gatheringArrays() {
        server.runCommand("give @p cultivation:gathering_array_1 1");
        hold("cultivation:gathering_array_1");
        server.runCommand("tp @p 0.5 120 2.5 180 45");
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        BlockPos at = server.computeOnServer(s -> BlockPos.betweenClosedStream(-3, 120, -3, 3, 120, 3).filter(p -> s.overworld().getBlockState(p).getBlock() instanceof ArrayBlock).findFirst().map(BlockPos::immutable).orElse(null));
        check(at != null, "a gathering array can be placed");
        if (at == null) return;
        check(server.computeOnServer(s -> player(s).getUUID().equals(array(s, at).owner())), "and belongs to whoever placed it");
        // The unit test counts the whole minute. Here: is it working at that speed, and what happens at the end of it?
        int start = server.computeOnServer(s -> array(s, at).state().rise());
        context.waitTicks(100);
        int per100 = server.computeOnServer(s -> array(s, at).state().rise()) - start;
        check(Math.abs(per100 - ArrayState.FULL / 12) < ArrayState.FULL / 120 && server.computeOnServer(s -> !array(s, at).state().formed()), "it forms at the speed of one minute (" + per100 + " in 5 seconds)");
        server.runOnServer(s -> array(s, at).setState(new ArrayState(0, 0, 1, ArrayState.FULL - 1000)));
        context.waitTicks(25);
        check(server.computeOnServer(s -> array(s, at).running(ArrayType.GATHERING) && array(s, at).permanent()), "then runs forever, all by itself");
        // A plate that has nothing but a gathering array.
        array(new BlockPos(6, 120, 6), ArrayType.DEFENSE, 1);
        server.runOnServer(s -> {
            array(s, new BlockPos(6, 120, 6)).setState(new ArrayState(0, 0, 1, ArrayState.FULL - 1000));
            array(s, new BlockPos(6, 120, 6)).items().setItem(ArrayBlockEntity.GATHERING, new net.minecraft.world.item.ItemStack(ArrayContent.GATHERING.get(0)));
        });
        context.waitTicks(25);
        check(server.computeOnServer(s -> array(s, new BlockPos(6, 120, 6)).permanent()), "inside a plate it forms the array and keeps it");
        // Meditation goes faster.
        set("path cultivation:spell");
        server.runCommand("tp @p 0 120 4 180 0");
        context.waitTicks(3);
        int had = progress().cultivation();
        press(CultivationClient.MEDITATE);
        context.waitTicks(65);
        int gained = progress().cultivation() - had;
        press(CultivationClient.MEDITATE);
        int each = (int) Math.round(dev.alan.cultivation.spell.Meditation.gain(progress().realm()) * 1.5);
        check(gained == each * 3 || gained == each * 4, "meditation next to it goes 1.5 times as fast (" + gained + ", " + each + " a second)");
        noArrays();
    }

    private Vec3 where(EntityType<?> type) { return server.computeOnServer(s -> s.overworld().getEntities(type, e -> !e.isRemoved()).stream().findFirst().map(net.minecraft.world.entity.Entity::position).orElse(null)); }

    private void walls() {
        place();
        array(PLATE, ArrayType.DEFENSE, 1);
        server.runCommand("summon minecraft:zombie 0 120 -12 {IsBaby:0b,equipment:{head:{id:\"minecraft:stone_button\"}}}");
        context.waitTicks(160);
        Vec3 zombie = where(EntityTypes.ZOMBIE);
        check(zombie != null && zombie.horizontalDistance() > 7.3 && zombie.horizontalDistance() < 11, "a zombie comes as far as the wall (" + zombie + ")");
        context.getInput().lookAt(180, 15);
        context.waitTicks(3);
        context.takeScreenshot("cultivation-array-defense");
        clear();
        Runnable arrow = () -> {
            server.runCommand("summon minecraft:skeleton 0 120 -14 {NoAI:1b,equipment:{head:{id:\"minecraft:stone_button\"}}}");
            context.waitTicks(3);
            server.runOnServer(s -> {
                var shooter = s.overworld().getEntities(EntityTypes.SKELETON, LivingEntity::isAlive).getFirst();
                var shot = new net.minecraft.world.entity.projectile.arrow.Arrow(s.overworld(), shooter, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
                shot.setPos(0, 121.2, -13);
                shot.shoot(0, 0.05, 1, 2.5f, 0);
                s.overworld().addFreshEntity(shot);
            });
            context.waitTicks(20);
        };
        server.runOnServer(s -> player(s).setHealth(20));
        arrow.run();
        float hit = server.computeOnServer(s -> player(s).getHealth());
        clear();
        array(PLATE, ArrayType.DEFENSE, 2);
        server.runCommand("tp @p 0 120 0");
        server.runOnServer(s -> player(s).setHealth(20));
        // Two stars reach 16 blocks, further than the archer stands: bring the wall back in.
        server.runCommand("setblock 0 120 0 minecraft:air");
        array(new BlockPos(0, 120, 8), ArrayType.DEFENSE, 2);
        arrow.run();
        float safe = server.computeOnServer(s -> player(s).getHealth());
        check(hit < 20 && safe == 20, "one star lets arrows through, two stop them (" + hit + ", " + safe + ")");
        clear();
        noArrays();
        // Explosions: one that a monster sets off outside.
        for (int star = 2; star <= 3; star++) {
            array(PLATE, ArrayType.DEFENSE, star);
            int r = ArrayType.radius(star);
            server.runCommand("fill 0 120 " + -(r - 1) + " 0 121 " + -(r - 1) + " minecraft:dirt");
            server.runOnServer(s -> s.overworld().explode(null, 0.5, 120.5, -r - 1.5, 4, net.minecraft.world.level.Level.ExplosionInteraction.BLOCK));
            context.waitTicks(3);
            boolean stands = server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(0, 120, -(r - 1))).is(Blocks.DIRT));
            check(stands == (star == 3), star + " stars " + (star == 3 ? "stop" : "do not stop") + " explosions");
            noArrays();
        }
        // Trapped: with four stars nothing gets out.
        server.runCommand("tp @p 0 120 0");
        server.runCommand("gamemode spectator @p");
        BlockPos far = new BlockPos(0, 120, 20);
        array(far, ArrayType.TRAPPING, 4);
        server.runCommand("summon minecraft:husk 0 120 -8");
        double furthest = 0;
        for (int i = 0; i < 150; i++) {
            server.runOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, LivingEntity::isAlive).forEach(h -> h.getNavigation().moveTo(0, 120, -20, 1.5)));
            context.waitTicks(1);
            furthest = Math.max(furthest, 20.5 - where(EntityTypes.HUSK).z);
        }
        check(furthest > 30 && furthest < 32.8, "nothing walks out of a four-star trap (" + furthest + " of 32)");
        server.runCommand("gamemode survival @p");
        noArrays();
    }

    private void shelter() {
        var strikes = Collections.synchronizedList(new ArrayList<Float>());
        var id = CultivationMod.id("test_watch");
        // Registered last, so it sees what the others have left of a strike, and takes the rest away.
        server.runOnServer(s -> TribulationDefense.register(id, new TribulationDefense() {
            @Override public void onStart(Tribulation t) { t.strikes = 1; }
            @Override public float modifyDamage(Tribulation t, float damage) { strikes.add(damage); return 0; }
            @Override public boolean judge(Tribulation t, boolean success) { return false; }
        }));
        set("path cultivation:sword");
        server.runCommand("clear @p");
        for (int star : new int[] {3, 4}) {
            noArrays();
            array(new BlockPos(3, 120, 0), ArrayType.DEFENSE, star);
            place();
            server.runOnServer(s -> check(Tribulations.start(player(s)), "a tribulation starts inside an array"));
            waitForEnd();
        }
        server.runOnServer(s -> TribulationDefense.unregister(id));
        check(strikes.size() == 2 && near(strikes.get(0), strikes.get(1) * 2), "four stars of defense halve heavenly lightning, three do not " + strikes);
        check(server.computeOnServer(s -> {
            var zombie = EntityTypes.ZOMBIE.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.NATURAL);
            zombie.snapTo(8, 120, 8);
            boolean inside = Arrays.barsSpawning(zombie);
            zombie.snapTo(60, 120, 8);
            return inside && !Arrays.barsSpawning(zombie);
        }), "monsters appear only outside of a defensive array");
        noArrays();
    }

    private void killing() {
        server.runCommand("tp @p 0 120 6 180 15");
        array(PLATE, ArrayType.KILLING, 1);
        server.runCommand("summon minecraft:ravager 4 120 -3 {NoAI:1b}");
        server.runCommand("summon minecraft:cow -3 120 -3 {NoAI:1b}");
        context.waitTicks(2);
        float before = health(EntityTypes.RAVAGER);
        context.waitTicks(60);
        float lost = before - health(EntityTypes.RAVAGER);
        check(lost >= 8 && lost <= 16, "one star cuts for 4 a second (" + lost + " in three seconds)");
        check(near(health(EntityTypes.COW), 10), "animals are left alone");
        clear();
        array(PLATE, ArrayType.KILLING, 5);
        for (int i = 0; i < 5; i++) server.runCommand("summon minecraft:zombie " + (i * 2 - 4) + " 120 -4 {NoAI:1b,equipment:{head:{id:\"minecraft:stone_button\"}}}");
        context.waitTicks(16);
        context.takeScreenshot("cultivation-array-killing");
        context.waitTicks(30);
        check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.ZOMBIE, LivingEntity::isAlive).isEmpty()), "five stars finish a crowd in a second or two");
        check(server.computeOnServer(s -> !s.overworld().getEntities(EntityTypes.EXPERIENCE_ORB, e -> true).isEmpty() || player(s).totalExperience > 0), "the kills count for the owner");
        // A treasure in the eye adds to it.
        clear();
        ArrayEye eye = new ArrayEye() {
            @Override public float modifyDamage(ArrayBlockEntity array, net.minecraft.world.item.ItemStack stack, LivingEntity victim, float damage) { return damage * 3; }
        };
        ArrayEye.register(net.minecraft.world.item.Items.HEART_OF_THE_SEA, eye);
        array(PLATE, ArrayType.KILLING, 1);
        server.runOnServer(s -> array(s, PLATE).items().setItem(ArrayBlockEntity.EYE, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.HEART_OF_THE_SEA)));
        server.runCommand("summon minecraft:ravager 4 120 -3 {NoAI:1b}");
        context.waitTicks(2);
        float whole = health(EntityTypes.RAVAGER);
        context.waitTicks(60);
        float more = whole - health(EntityTypes.RAVAGER);
        ArrayEye.unregister(net.minecraft.world.item.Items.HEART_OF_THE_SEA);
        check(more >= 24 && more <= 48, "a treasure in the eye changes the array (" + more + ")");
        noArrays();
    }

    private void minds() {
        server.runCommand("tp @p 0 120 4 180 10");
        server.runCommand("setblock 0 120 0 minecraft:air");
        server.runCommand("summon minecraft:husk 0 120 -5");
        server.waitFor(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> h.getTarget() != null).size() == 1, 200);
        array(PLATE, ArrayType.ILLUSION, 1);
        server.runOnServer(s -> player(s).setHealth(20));
        context.waitTicks(80);
        check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> h.getTarget() == null).size() == 1 && player(s).getHealth() == 20), "an illusion makes a monster lose the player");
        clear();
        array(PLATE, ArrayType.ILLUSION, 4);
        for (int i = 0; i < 4; i++) server.runCommand("summon minecraft:husk " + (i * 2 - 3) + " 120 -5");
        context.waitTicks(200);
        context.takeScreenshot("cultivation-array-illusion");
        float left = server.computeOnServer(s -> (float) s.overworld().getEntities(EntityTypes.HUSK, LivingEntity::isAlive).stream().mapToDouble(LivingEntity::getHealth).sum());
        check(left < 80 && server.computeOnServer(s -> player(s).getHealth() == 20), "at four stars they fight each other (" + left + " of 80 health left)");
        noArrays();
    }

    private void growth() {
        // Ten times the random ticks for a tenth of the time.
        server.runCommand("gamerule random_tick_speed 30");
        server.runCommand("fill -7 119 -7 7 119 7 minecraft:farmland[moisture=7]");
        server.runCommand("fill -7 120 -7 7 120 7 minecraft:wheat[age=0]");
        array(PLATE, ArrayType.GATHERING, 5);
        server.runCommand("tp @p 0 124 10 180 30");
        context.waitTicks(120);
        int fast = ages();
        noArrays();
        server.runCommand("fill -7 119 -7 7 119 7 minecraft:farmland[moisture=7]");
        server.runCommand("fill -7 120 -7 7 120 7 minecraft:wheat[age=0]");
        server.runCommand("setblock 0 120 0 minecraft:air");
        context.waitTicks(120);
        int slow = ages();
        check(fast > slow * 2.5 && fast < slow * 9, "wheat grows about five times as fast (" + fast + " against " + slow + ")");
        server.runCommand("gamerule random_tick_speed 3");
        noArrays();
    }

    private int ages() {
        return server.computeOnServer(s -> BlockPos.betweenClosedStream(-7, 120, -7, 7, 120, 7).map(p -> s.overworld().getBlockState(p)).filter(b -> b.is(Blocks.WHEAT)).mapToInt(b -> b.getValue(net.minecraft.world.level.block.CropBlock.AGE)).sum());
    }

    private void travel() {
        BlockPos other = new BlockPos(12, 120, -12);
        server.runCommand("tp @p 0 120 4 180 45");
        array(PLATE, ArrayType.TELEPORT, 1);
        array(other, ArrayType.TELEPORT, 1);
        context.waitTicks(25);
        openPlate();
        check(context.computeOnClient(mc -> mc.player.containerMenu instanceof ArrayMenu menu && menu.places().size() == 1 && menu.places().getFirst().pos().pos().equals(other)), "the plate lists the other array");
        server.runOnServer(s -> player(s).containerMenu.clickMenuButton(player(s), ArrayMenu.PLACE));
        context.waitTicks(5);
        context.takeScreenshot("cultivation-array-screen-teleport");
        closeScreen();
        check(server.computeOnServer(s -> array(s, other).target() != null && array(s, other).target().pos().equals(PLATE)), "choosing joins both ends");
        server.runCommand("tp @p 0.5 120.2 0.5");
        context.waitTicks(10);
        check(server.computeOnServer(s -> player(s).blockPosition().distManhattan(other) <= 1), "stepping on goes to the other side (" + server.computeOnServer(s -> player(s).position()) + ")");
        context.waitTicks(20);
        check(server.computeOnServer(s -> player(s).blockPosition().distManhattan(other) <= 1), "and does not send straight back");
        server.runCommand("tp @p 12 120 -8");
        context.waitTicks(10);
        server.runCommand("tp @p 12.5 120.2 -11.5");
        context.waitTicks(10);
        check(server.computeOnServer(s -> player(s).blockPosition().distManhattan(PLATE) <= 1), "stepping on again goes back");
        // Another dimension takes four stars at both ends.
        server.runCommand("tp @p 0 120 4 180 45");
        server.runCommand("execute in minecraft:the_nether run forceload add 0 0");
        server.runCommand("execute in minecraft:the_nether run fill -2 99 -2 2 99 2 minecraft:stone");
        server.runCommand("execute in minecraft:the_nether run fill -2 100 -2 2 103 2 minecraft:air");
        server.runCommand("execute in minecraft:the_nether run setblock 0 100 0 cultivation:array_plate");
        for (int star = 3; star <= 5; star++) {
            int stars = star;
            server.runOnServer(s -> {
                array(s, PLATE).setState(new ArrayState(stars, ArrayState.FULL, 0, 0));
                var nether = (ArrayBlockEntity) s.getLevel(net.minecraft.world.level.Level.NETHER).getBlockEntity(new BlockPos(0, 100, 0));
                nether.setType(ArrayType.TELEPORT);
                nether.setState(new ArrayState(stars, ArrayState.FULL, 0, 0));
            });
            context.waitTicks(25);
            openPlate();
            int places = context.computeOnClient(mc -> mc.player.containerMenu instanceof ArrayMenu menu ? menu.places().size() : -1);
            check(places == (stars == 3 ? 1 : 2), stars + " stars see " + (stars == 3 ? "one dimension" : "all dimensions") + " (" + places + ")");
            closeScreen();
        }
        server.runCommand("tp @p 0.5 120.2 0.5");
        context.waitTicks(10);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof ArrayScreen), "stepping on five stars asks where to go");
        context.takeScreenshot("cultivation-array-screen-choose");
        clickAt(ArrayMenu.WIDTH, ArrayMenu.HEIGHT, 12 + 30, 118 + 11 + 5);
        context.waitTicks(60);
        check(server.computeOnServer(s -> player(s).level().dimension() == net.minecraft.world.level.Level.NETHER && Math.abs(player(s).getY() - 100) < 1), "and goes there, even to the nether");
        server.runCommand("execute in minecraft:the_nether run setblock 0 100 0 minecraft:air");
        server.runCommand("execute in minecraft:the_nether run forceload remove 0 0");
        server.runCommand("execute in minecraft:overworld run tp @p 0 120 4 180 0");
        context.waitTicks(60);
        noArrays();
    }

    private void seals() {
        server.runCommand("tp @p 0 120 4 180 10");
        array(PLATE, ArrayType.SEALING, 1);
        server.runCommand("summon minecraft:husk -2 120 -4");
        server.runCommand("summon minecraft:husk 2 120 -4");
        server.runOnServer(s -> player(s).setHealth(20));
        context.waitTicks(30);
        check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, Arrays::sealed).size()) == 1, "one star holds one monster");
        clear();
        for (int star = 3; star <= 5; star++) {
            array(PLATE, ArrayType.SEALING, star);
            server.runCommand("summon minecraft:ravager 0 120 -6");
            server.runCommand("summon minecraft:wither 6 121 -8 {Health:300f}");
            context.waitTicks(5);
            Vec3 stood = where(EntityTypes.WITHER);
            boolean ravager = server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, Arrays::sealed).size() == 1), wither = server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.WITHER, Arrays::sealed).size() == 1);
            check(ravager == (star >= 4) && wither == (star == 5), star + " stars hold what they should (ravager " + ravager + ", wither " + wither + ")");
            if (star == 5) {
                context.waitTicks(60);
                float health = server.computeOnServer(s -> player(s).getHealth());
                check(where(EntityTypes.WITHER).distanceTo(stood) < 0.5 && health == 20, "a sealed wither neither moves nor hurts (from " + stood + " to " + where(EntityTypes.WITHER) + ", " + health + ")");
                context.takeScreenshot("cultivation-array-sealing");
            }
            server.runCommand("kill @e[type=!minecraft:player]");
            server.runOnServer(s -> player(s).setHealth(20));
            context.waitTicks(25);
        }
        noArrays();
        // Containers open for the owner only.
        array(new BlockPos(5, 120, 5), ArrayType.SEALING, 1);
        server.runCommand("setblock 0 120 0 minecraft:chest");
        server.runCommand("tp @p 0.5 120 2.6 180 35");
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.gui.screen()) != null, "the owner opens chests as always");
        closeScreen();
        server.runOnServer(s -> array(s, new BlockPos(5, 120, 5)).setOwner(new java.util.UUID(1, 2)));
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.gui.screen()) == null, "a stranger's seal keeps them shut");
        check(server.computeOnServer(s -> !player(s).gameMode.destroyBlock(PLATE)), "and unbroken");
        noArrays();
        // Five stars, for a picture of the pattern.
        for (ArrayType type : new ArrayType[] {ArrayType.TELEPORT, ArrayType.DEFENSE}) {
            array(PLATE, type, 5);
            server.runCommand("tp @p 0 124 5 180 50");
            context.waitTicks(25);
            context.takeScreenshot("cultivation-array-pattern-" + type.key);
        }
        noArrays();
    }

    private void reopened() {
        context.waitTicks(20);
        check(server.computeOnServer(s -> DemonArts.is(player(s)) && Avatar.made(player(s))) && progress().realm() == 4, "the demon and its avatar are saved (" + progress() + ")");
        check(server.computeOnServer(s -> Avatar.cultivation(player(s)).on(CultivationMod.id("sword")).realm()) == 3, "with everything the avatar reached");
        check(server.computeOnServer(s -> bodies(s)) == 1, "and it sits there again, once");
    }

    private void demonEnds() {
        press(CultivationClient.ARTS[DemonArts.DESCENT]);
        server.runCommand("kill @p");
        context.waitTicks(20);
        check(server.computeOnServer(s -> DemonArts.is(player(s)) && Avatar.made(player(s)) && !player(s).hasAttached(DemonContent.FORM)), "death ends the form and keeps both bodies");
        check(server.computeOnServer(s -> bodies(s)) <= 1, "there is never more than one likeness");
        set("path cultivation:sword");
        context.waitTicks(15);
        check(server.computeOnServer(s -> Cultivations.path(player(s)) == CultivationMod.SWORD && !Avatar.made(player(s)) && bodies(s) == 0), "the command undoes everything");
    }

    // --- storage bags

    private static net.minecraft.world.item.ItemStack bagIn(ServerPlayer player) {
        for (int i = 0; i < 41; i++) if (player.getInventory().getItem(i).getItem() instanceof StorageBagItem) return player.getInventory().getItem(i);
        return net.minecraft.world.item.ItemStack.EMPTY;
    }

    private static BagStore.Contents inside(net.minecraft.server.MinecraftServer s) { return BagStore.get(s, bagIn(player(s)).get(BagContent.MARK).id()); }

    private int stored(String item) { return server.computeOnServer(s -> inside(s).count(stack -> id(stack).equals(item), BagTier.MAX_SIZE)); }

    private String inHand() { return server.computeOnServer(s -> id(player(s).getMainHandItem()) + " " + player(s).getMainHandItem().getCount()); }

    /** What the client believes it holds. */
    private String seenInHand() { return context.computeOnClient(mc -> id(mc.player.getMainHandItem()) + " " + mc.player.getMainHandItem().getCount()); }

    /** Fills the bag with nothing but these stacks. */
    private void fillBag(java.util.function.Supplier<List<net.minecraft.world.item.ItemStack>> stacks) {
        server.runOnServer(s -> {
            inside(s).clearContent();
            for (var stack : stacks.get()) inside(s).insert(stack, BagTier.MAX_SIZE);
        });
    }

    private void handHolds(String item) {
        hold(0);
        server.runCommand("item replace entity @p hotbar.0 with " + item);
        context.waitTicks(3);
    }

    private boolean bagOpen() { return context.computeOnClient(mc -> mc.gui.screen() instanceof StorageBagScreen) && server.computeOnServer(s -> player(s).containerMenu instanceof BagMenu); }

    private void clickSlot(int index, boolean shift) {
        double[] at = context.computeOnClient(mc -> {
            var slot = mc.player.containerMenu.slots.get(index);
            check(slot.isActive(), "slot " + index + " is on the screen");
            var tier = ((BagMenu) mc.player.containerMenu).tier;
            double left = (mc.gui.screen().width - BagMenu.WIDTH) / 2, top = (mc.gui.screen().height - BagMenu.height(tier)) / 2;
            return new double[] {(left + slot.x + 8) * mc.getWindow().getGuiScale(), (top + slot.y + 8) * mc.getWindow().getGuiScale()};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(1);
        // Simulated clicks carry no modifier keys, so a shift-click is sent the way the screen would.
        if (shift) context.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, index, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, mc.player));
        else context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
    }

    private void bagOpening() {
        press(CultivationClient.BAG);
        check(!context.computeOnClient(mc -> mc.gui.screen() instanceof StorageBagScreen), "without a bag the key opens nothing");
        server.runCommand("item replace entity @p container.20 with cultivation:low_storage_bag");
        server.runCommand("item replace entity @p container.21 with minecraft:cobblestone 40");
        context.waitTicks(3);
        press(CultivationClient.BAG);
        check(bagOpen(), "the key opens a bag that is not in the hand");
        check(server.computeOnServer(s -> bagIn(player(s)).get(BagContent.MARK).owner().equals(player(s).getUUID())), "opening it binds it");
        // The bag's 27 places come first, then the inventory from container slot 9 on.
        clickSlot(27 + 12, true);
        check(stored("minecraft:cobblestone") == 40 && count("minecraft:cobblestone") == 0, "shift-click puts things in");
        clickSlot(27 + 11, true);
        check(count("cultivation:low_storage_bag") == 1, "a bag does not go into itself");
        context.runOnClient(mc -> mc.gui.toastManager().clear());
        context.waitTicks(1);
        context.takeScreenshot("cultivation-bag-low");
        press(CultivationClient.BAG);
        check(!bagOpen() && context.computeOnClient(mc -> mc.gui.screen() == null), "the key closes it again");
        check(server.computeOnServer(s -> {
            var box = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHULKER_BOX);
            boolean empty = Bags.fits(box);
            box.set(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT))));
            return empty && !Bags.fits(box);
        }), "only empty boxes fit");
        // Someone else's bag stays shut.
        server.runOnServer(s -> player(s).getInventory().setItem(0, foreignBag()));
        hold(0);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.gui.screen() == null), "nobody opens the bag of another");
        press(CultivationClient.BAG);
        check(bagOpen() && server.computeOnServer(s -> player(s).containerMenu.slots.get(0).getItem().getCount()) == 40, "and the key looks past it");
        closeScreen();
        server.runCommand("item replace entity @p hotbar.0 with minecraft:air");
    }

    private static net.minecraft.world.item.ItemStack foreignBag() {
        var bag = new net.minecraft.world.item.ItemStack(BagContent.BAGS.get(BagTier.LOW));
        bag.set(BagContent.MARK, new BagMark(java.util.UUID.randomUUID(), java.util.UUID.randomUUID(), "Han Li"));
        return bag;
    }

    private void bagRefill() {
        // The last block placed, looking at the ground two blocks ahead.
        fillBag(() -> List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 64), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 36)));
        handHolds("minecraft:stone 1");
        server.runCommand("tp @p 0 120 0 180 40");
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        check(inHand().equals("minecraft:stone 64") && seenInHand().equals("minecraft:stone 64") && stored("minecraft:stone") == 36, "placing the last block brings a stack (" + inHand() + ", " + seenInHand() + ")");
        context.takeScreenshot("cultivation-bag-refill");
        server.runCommand("fill -4 120 -8 4 124 4 minecraft:air");

        // One for one: the server sees no difference, the client has to be told.
        fillBag(() -> List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE)));
        handHolds("minecraft:stone 1");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        check(inHand().equals("minecraft:stone 1") && seenInHand().equals("minecraft:stone 1") && stored("minecraft:stone") == 0, "one for one reaches the client (" + seenInHand() + ")");
        server.runCommand("fill -4 120 -8 4 124 4 minecraft:air");
        place();

        fillBag(() -> List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENDER_PEARL, 16)));
        handHolds("minecraft:ender_pearl 1");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        check(inHand().equals("minecraft:ender_pearl 16"), "throwing the last pearl brings more (" + inHand() + ")");
        clear();
        place();

        fillBag(() -> List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE, 5)));
        handHolds("minecraft:golden_apple 1");
        context.getInput().holdKeyFor(o -> o.keyUse, 40);
        context.waitTicks(4);
        check(inHand().equals("minecraft:golden_apple 5"), "eating the last apple brings more (" + inHand() + ")");

        // A worn-out tool is replaced by one with other enchantments.
        server.runOnServer(s -> {
            inside(s).clearContent();
            var pick = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
            pick.enchant(s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 5);
            inside(s).insert(pick, 27);
        });
        handHolds("minecraft:diamond_pickaxe[damage=1560]");
        server.runOnServer(s -> {
            s.overworld().setBlockAndUpdate(new BlockPos(0, 120, -2), Blocks.STONE.defaultBlockState());
            player(s).gameMode.destroyBlock(new BlockPos(0, 120, -2));
        });
        context.waitTicks(4);
        check(server.computeOnServer(s -> player(s).getMainHandItem().is(net.minecraft.world.item.Items.DIAMOND_PICKAXE) && player(s).getMainHandItem().isEnchanted() && player(s).getMainHandItem().getDamageValue() == 0), "a broken pickaxe is replaced (" + inHand() + ")");

        // What the pickaxe broke lies near by and would be picked up into the empty hand.
        server.runCommand("kill @e[type=minecraft:item]");
        // Thrown away on purpose, or switched off: nothing comes.
        fillBag(() -> List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 64)));
        handHolds("minecraft:stone 1");
        context.getInput().pressKey(o -> o.keyDrop);
        context.waitTicks(4);
        check(inHand().startsWith("minecraft:air") && stored("minecraft:stone") == 64, "dropping something brings nothing (" + inHand() + ")");
        press(CultivationClient.BAG);
        click("cultivation.bag.refill.on");
        context.waitTicks(4);
        closeScreen();
        handHolds("minecraft:stone 1");
        server.runCommand("tp @p 0 120 0 180 40");
        context.waitTicks(5);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        check(inHand().startsWith("minecraft:air") && stored("minecraft:stone") == 64, "switched off it brings nothing (" + inHand() + ")");
        server.runOnServer(s -> inside(s).setRefill(true));

        // Armour that is put on has not been used up.
        fillBag(() -> List.of(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET)));
        handHolds("minecraft:iron_helmet");
        server.runCommand("tp @p 0 120 0 180 -60");
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        check(inHand().startsWith("minecraft:air") && stored("minecraft:iron_helmet") == 1, "putting on a helmet brings no second one (" + inHand() + ")");
        server.runCommand("item replace entity @p armor.head with minecraft:air");
        server.runCommand("fill -4 120 -8 4 124 4 minecraft:air");
        clear();
        place();
    }

    private void bagCollect() {
        fillBag(List::of);
        server.runOnServer(s -> {
            var bag = bagIn(player(s)).copy();
            player(s).getInventory().clearContent();
            player(s).getInventory().setItem(0, bag);
        });
        hold(0);
        server.runCommand("summon minecraft:item 5 120 5 {Item:{id:\"minecraft:emerald\",count:30}}");
        server.runCommand("summon minecraft:item -6 120 3 {Item:{id:\"minecraft:diamond\",count:7}}");
        server.runCommand("summon minecraft:item 14 120 0 {Item:{id:\"minecraft:gold_ingot\",count:9}}");
        context.waitTicks(10);
        server.runCommand("tp @p 0 120 0 180 -60");
        context.getInput().holdKey(o -> o.keyShift);
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        context.getInput().releaseKey(o -> o.keyShift);
        context.waitTicks(3);
        check(stored("minecraft:emerald") == 30 && stored("minecraft:diamond") == 7, "sneaking and using draws in what lies around");
        check(stored("minecraft:gold_ingot") == 0, "but not from afar");
        clear();
    }

    private void bagUpgrade() {
        int[] stones = {0, 4, 4, 2, 1};
        for (int i = 1; i < stones.length; i++) {
            int tier = i;
            check(server.computeOnServer(s -> {
                var items = new ArrayList<net.minecraft.world.item.ItemStack>();
                items.add(bagIn(player(s)).copy());
                for (int n = 0; n < stones[tier]; n++) items.add(new net.minecraft.world.item.ItemStack(ArrayContent.STONES.get(BagTier.values()[tier].stone())));
                while (items.size() < 9) items.add(net.minecraft.world.item.ItemStack.EMPTY);
                var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, items);
                var recipe = s.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, s.overworld());
                if (recipe.isEmpty()) return false;
                var result = recipe.get().value().assemble(input);
                boolean same = result.is(BagContent.BAGS.get(BagTier.values()[tier])) && result.get(BagContent.MARK).equals(items.get(0).get(BagContent.MARK));
                player(s).getInventory().setItem(0, result);
                return same;
            }), BagTier.values()[i].key() + " is made from the one before and stays the same bag");
        }
        check(stored("minecraft:emerald") == 30 && stored("minecraft:diamond") == 7, "the contents stay");
    }

    private void bagScreen() {
        // Something else in every place, so that a wrong slot would show; stone lies scattered.
        server.runOnServer(s -> {
            inside(s).clearContent();
            var items = net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().filter(i -> i != net.minecraft.world.item.Items.AIR && i != net.minecraft.world.item.Items.STONE).limit(BagTier.MAX_SIZE).toList();
            for (int i = 0; i < items.size() - 5; i++) inside(s).setItem(i, new net.minecraft.world.item.ItemStack(i % 100 == 50 ? net.minecraft.world.item.Items.STONE : items.get(i)));
        });
        press(CultivationClient.BAG);
        check(bagOpen() && context.computeOnClient(mc -> mc.player.containerMenu.slots.size()) == 432 + 36, "the best bag has 432 places");
        context.takeScreenshot("cultivation-bag-immortal");
        var cursor = context.computeOnClient(mc -> new double[] {mc.getWindow().getWidth() / 2.0, mc.getWindow().getHeight() / 2.0 - 40});
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        for (int i = 0; i < 20; i++) context.getInput().scroll(-1);
        context.waitTicks(3);
        context.takeScreenshot("cultivation-bag-scrolled");
        String there = server.computeOnServer(s -> id(inside(s).getItem(200)));
        clickSlot(200, true);
        check(count(there) == 1 && server.computeOnServer(s -> inside(s).getItem(200).isEmpty()), "after scrolling a click takes what it points at (" + there + ")");

        // The bottom of the scroll bar shows the last row.
        double[] bar = context.computeOnClient(mc -> new double[] {((mc.gui.screen().width - BagMenu.WIDTH) / 2 + BagMenu.LEFT + 9 * 18 + 6.0) * mc.getWindow().getGuiScale(),
            ((mc.gui.screen().height - BagMenu.height(BagTier.IMMORTAL)) / 2 + BagMenu.TOP + 6 * 18 - 2.0) * mc.getWindow().getGuiScale()});
        context.getInput().setCursorPos(bar[0], bar[1]);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        check(context.computeOnClient(mc -> mc.player.containerMenu.slots.get(431).isActive() && !mc.player.containerMenu.slots.get(0).isActive()), "the scroll bar reaches the end");

        // Search for something only by typing.
        context.runOnClient(mc -> mc.gui.screen().children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst().ifPresent(c -> ((net.minecraft.client.gui.components.EditBox) c).setValue("cobblestone_stairs")));
        context.waitTicks(3);
        context.takeScreenshot("cultivation-bag-search");
        check(context.computeOnClient(mc -> {
            var shown = mc.player.containerMenu.slots.stream().limit(432).filter(net.minecraft.world.inventory.Slot::isActive).toList();
            return !shown.isEmpty() && shown.stream().allMatch(slot -> id(slot.getItem()).contains("cobblestone_stairs"));
        }), "searching shows only what matches");
        context.runOnClient(mc -> mc.gui.screen().children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox).findFirst().ifPresent(c -> ((net.minecraft.client.gui.components.EditBox) c).setValue("")));

        int before = server.computeOnServer(s -> inside(s).count(stack -> !stack.isEmpty(), 432));
        int stone = stored("minecraft:stone");
        click("cultivation.bag.sort");
        context.waitTicks(5);
        check(server.computeOnServer(s -> inside(s).count(stack -> !stack.isEmpty(), 432)) == before, "tidying up loses nothing");
        check(stone > 1 && server.computeOnServer(s -> {
            int stacks = 0;
            for (int i = 0; i < 432; i++) if (inside(s).getItem(i).is(net.minecraft.world.item.Items.STONE)) stacks++;
            return stacks == 1;
        }), "and joins what belongs together");
        closeScreen();
    }

    private void bagDeath() {
        server.runCommand("gamerule keep_inventory false");
        server.runCommand("item replace entity @p container.20 with cultivation:mid_storage_bag");
        server.runCommand("item replace entity @p container.22 with minecraft:dirt 5");
        server.runOnServer(s -> {
            // A bag that was never opened belongs to nobody and falls like anything else.
            var inventory = player(s).getInventory();
            inventory.setItem(30, inventory.removeItemNoUpdate(0));
        });
        server.runCommand("kill @p");
        context.waitTicks(30);
        check(server.computeOnServer(s -> player(s).isAlive() && player(s).getInventory().getItem(30).getItem() instanceof StorageBagItem bag && bag.tier == BagTier.IMMORTAL), "a bound bag is back in its place after death");
        check(count("minecraft:dirt") == 0 && count("cultivation:mid_storage_bag") == 0 && server.computeOnServer(s -> !player(s).hasAttached(BagContent.KEPT)), "everything else was dropped");
        server.runCommand("gamerule keep_inventory true");
        clear();
        place();

        server.runCommand("setblock 3 120 -3 minecraft:lava");
        server.runCommand("summon minecraft:item 3.5 120.5 -2.5 {Item:{id:\"cultivation:low_storage_bag\",count:1}}");
        context.waitTicks(40);
        check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.ITEM, e -> e.isAlive()).size()) == 1, "lava does not burn a bag");
        server.runCommand("setblock 3 120 -3 minecraft:air");
        clear();

        // For the next visit: something whose data needs the registries.
        server.runOnServer(s -> {
            inside(s).clearContent();
            var sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
            sword.enchant(s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 5);
            inside(s).setItem(400, sword);
            inside(s).setRefill(false);
        });
    }

    private void bagReopened() {
        context.waitTicks(20);
        check(server.computeOnServer(s -> inside(s).getItem(400).is(net.minecraft.world.item.Items.DIAMOND_SWORD) && inside(s).getItem(400).isEnchanted() && !inside(s).refills()), "bags are saved with the world");
        press(CultivationClient.BAG);
        check(bagOpen(), "and open again");
        closeScreen();
    }

    // --- the grotto

    private boolean inGrotto() { return server.computeOnServer(s -> Grottos.in(player(s).level())); }
    private int half() { return server.computeOnServer(s -> Grottos.plot(player(s)) == null ? 0 : Grottos.plot(player(s)).half()); }
    private Vec3 at() { return server.computeOnServer(s -> player(s).position()); }
    private net.minecraft.world.level.block.state.BlockState grottoBlock(int x, int y, int z) {
        return server.computeOnServer(s -> s.getLevel(Grottos.DIMENSION).getBlockState(new BlockPos(x, y, z)));
    }
    private void grottoCommand(String command) { server.runCommand("execute in cultivation:grotto run " + command); }

    /** The key, and time for the other world to load. */
    private void grottoKey() {
        press(CultivationClient.GROTTO);
        context.waitTicks(40);
    }

    private void grotto() {
        net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            for (String command : new String[] {"gamerule spawn_mobs false", "gamerule advance_time false", "gamerule keep_inventory true", "gamerule immediate_respawn true",
                "time set noon", "weather clear", "gamemode survival @p", "setworldspawn 0 120 0", "fill -24 119 -24 24 119 24 minecraft:grass_block"}) server.runCommand(command);
            place();
            check(server.computeOnServer(s -> s.getWorldData().worldGenSettingsLifecycle() == com.mojang.serialization.Lifecycle.stable()), "the extra dimension does not make the world experimental");
            grottoOpening();
            grottoBorder();
            grottoGrowing();
            grottoArrays();
            grottoLocator();
            grottoCrops();
            server.runCommand("tp @p 3.5 120 4.5 90 10");
            context.waitTicks(20);
            grottoKey();
            check(inGrotto(), "in the grotto when the world is closed");
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            check(inGrotto() && half() == 128, "and still there after opening it again (" + half() + ")");
            grottoKey();
            check(!inGrotto() && at().distanceTo(new Vec3(3.5, 120, 4.5)) < 0.5, "the way back is saved as well (" + at() + ")");
        }
    }

    private void grottoOpening() {
        grottoKey();
        check(!inGrotto(), "a mortal has no grotto");
        set("path cultivation:sword");
        grottoKey();
        check(!inGrotto() && half() == 0, "neither has someone below foundation");
        set("realm 1");
        server.runCommand("tp @p 5.5 120 6.5 90 10");
        context.waitTicks(5);
        grottoKey();
        check(inGrotto() && half() == 16, "foundation opens the grotto");
        check(Math.abs(at().y - Plot.GROUND - 1) < 0.1 && at().horizontalDistance() < 2, "one arrives in the middle (" + at() + ")");
        check(grottoBlock(-16, 96, -16).is(Blocks.GRASS_BLOCK) && grottoBlock(15, 96, 15).is(Blocks.GRASS_BLOCK) && grottoBlock(16, 96, 0).isAir() && grottoBlock(-17, 96, 0).isAir(), "the island is 32 by 32");
        check(grottoBlock(-8, 96, -7).is(Blocks.WATER) && grottoBlock(7, 97, -8).is(Blocks.CHERRY_LOG), "with a pond and a tree");
        check(server.computeOnServer(s -> s.getLevel(Grottos.DIMENSION).getMaxLocalRawBrightness(new BlockPos(0, 97, 0))) == 15, "in full daylight");
        grottoCommand("tp @p -14 106 14 -135 25");
        server.runCommand("gamemode spectator @p");
        context.waitTicks(40);
        context.takeScreenshot("cultivation-grotto");
        server.runCommand("gamemode survival @p");
        context.waitTicks(30);
        grottoKey();
        check(!inGrotto() && at().distanceTo(new Vec3(5.5, 120, 6.5)) < 0.5, "the key leads back to the same spot (" + at() + ")");
        // Under the lightning nobody slips away.
        set("progress 5000");
        server.runCommand("effect give @p minecraft:resistance 60 4 true");
        set("tribulation");
        press(CultivationClient.GROTTO);
        check(server.computeOnServer(s -> Tribulations.active(player(s))) && !inGrotto(), "no way in during a tribulation");
        server.runOnServer(s -> Tribulations.abandon(player(s)));
        server.runCommand("effect clear @p");
        context.waitTicks(20);
    }

    private void grottoBorder() {
        grottoKey();
        server.runCommand("gamemode creative @p");
        server.runOnServer(s -> { player(s).getAbilities().flying = true; player(s).onUpdateAbilities(); });
        grottoCommand("tp @p 40 100 0");
        context.waitTicks(5);
        check(at().x <= 24.01 && at().x > 20, "whoever flies too far is pushed back (" + at() + ")");
        grottoCommand("tp @p 0 100 -23 180 0");
        context.getInput().holdKeyFor(options -> options.keyUp, 30);
        check(at().z >= -24.7 && at().z < -20, "flying against the border leads nowhere (" + at() + ")");
        server.runCommand("gamemode survival @p");
        float before = server.computeOnServer(s -> player(s).getHealth());
        grottoCommand("tp @p 20 90 0");
        context.waitTicks(130);
        check(server.computeOnServer(s -> player(s).isAlive() && player(s).getHealth() >= before) && at().horizontalDistance() < 2 && Math.abs(at().y - 97) < 0.1, "falling into the void ends in the middle, unhurt (" + at() + ")");
        // Somebody else's land: an operator may look, others are brought home.
        server.runCommand("gamemode creative @p");
        server.runOnServer(s -> { player(s).getAbilities().flying = true; player(s).onUpdateAbilities(); });
        server.runOnServer(s -> s.getWorldData().setAllowCommands(true));
        grottoCommand("tp @p 4096 110 0");
        context.waitTicks(20);
        check(at().x > 4000, "an operator may visit (" + at() + ")");
        server.runOnServer(s -> s.getWorldData().setAllowCommands(false));
        context.waitTicks(20);
        check(inGrotto() && at().horizontalDistance() < 2, "anybody else is sent home (" + at() + ")");
        server.runOnServer(s -> s.getWorldData().setAllowCommands(true));
        server.runCommand("gamemode survival @p");
        context.waitTicks(10);
        // A sealed middle does not swallow anybody.
        grottoKey();
        grottoCommand("forceload add 0 0");
        grottoCommand("fill -1 97 -1 0 99 0 minecraft:stone");
        grottoKey();
        check(inGrotto() && server.computeOnServer(s -> !player(s).isInWall()), "a blocked middle is avoided (" + at() + ")");
        grottoCommand("fill -1 97 -1 0 99 0 minecraft:air");
        grottoCommand("forceload remove 0 0");
    }

    private void grottoGrowing() {
        grottoCommand("setblock 17 96 0 minecraft:chest");
        grottoCommand("setblock 18 95 0 minecraft:cobblestone");
        grottoCommand("setblock 5 96 5 minecraft:gold_block");
        set("realm 2");
        context.waitTicks(16 * 4 + 20);
        check(half() == 32 && grottoBlock(31, 96, 31).is(Blocks.GRASS_BLOCK) && grottoBlock(32, 96, 0).isAir(), "golden core makes it 64 by 64 (" + half() + ")");
        check(grottoBlock(17, 96, 0).is(Blocks.CHEST) && grottoBlock(18, 95, 0).is(Blocks.COBBLESTONE) && grottoBlock(5, 96, 5).is(Blocks.GOLD_BLOCK), "and leaves what was built alone");
        set("realm 0");
        context.waitTicks(20);
        grottoKey();
        grottoKey();
        check(inGrotto() && half() == 32, "a lower realm does not shrink it");
        set("realm 4");
        long started = System.nanoTime();
        context.waitTicks(96 * 4 + 40);
        System.out.println("[cultivation] growing to 256 took " + (System.nanoTime() - started) / 1_000_000 + " ms, average tick " + server.computeOnServer(s -> s.getAverageTickTimeNanos()) / 1_000_000.0 + " ms");
        check(half() == 128 && grottoBlock(127, 96, 127).is(Blocks.GRASS_BLOCK), "deity makes it 256 by 256 (" + half() + ")");
        grottoCommand("tp @p 0 135 60 180 40");
        server.runCommand("gamemode spectator @p");
        context.waitTicks(60);
        context.takeScreenshot("cultivation-grotto-large");
        server.runCommand("gamemode survival @p");
        grottoCommand("tp @p 0 97 0");
        context.waitTicks(20);
    }

    private void grottoPlate(int x, int star) {
        grottoCommand("setblock " + x + " 97 3 cultivation:array_plate");
        server.runOnServer(s -> {
            var plate = (ArrayBlockEntity) s.getLevel(Grottos.DIMENSION).getBlockEntity(new BlockPos(x, 97, 3));
            plate.setType(ArrayType.TELEPORT);
            plate.setState(new ArrayState(star, ArrayState.FULL, 0, 0));
        });
    }

    private void grottoArrays() {
        grottoPlate(6, 4);
        grottoCommand("forceload add 4096 0");
        context.waitTicks(20);
        grottoPlate(4096 + 6, 4);
        context.waitTicks(25);
        grottoKey();
        array(PLATE, ArrayType.TELEPORT, 4);
        server.runCommand("tp @p 0 120 4 180 45");
        context.waitTicks(25);
        openPlate();
        check(context.computeOnClient(mc -> mc.player.containerMenu instanceof ArrayMenu menu && menu.places().size() == 1 && menu.places().getFirst().pos().pos().equals(new BlockPos(6, 97, 3))), "only the array on one's own island is listed");
        server.runOnServer(s -> player(s).containerMenu.clickMenuButton(player(s), ArrayMenu.PLACE));
        closeScreen();
        check(server.computeOnServer(s -> {
            var stranger = net.fabricmc.fabric.api.entity.FakePlayer.get(s.overworld());
            return !Grottos.reachable(stranger, net.minecraft.core.GlobalPos.of(Grottos.DIMENSION, new BlockPos(6, 97, 3))) && Grottos.reachable(stranger, net.minecraft.core.GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, PLATE));
        }), "a stranger reaches arrays outside but not on the island");
        server.runCommand("tp @p 0.5 120.2 0.5");
        context.waitTicks(60);
        check(inGrotto() && at().distanceTo(new Vec3(6.5, 97, 3.5)) < 1, "stepping on leads home (" + at() + ")");
        grottoKey();
        check(!inGrotto() && at().distanceTo(new Vec3(0.5, 120, 0.5)) < 1, "the key leads back onto the plate, which does not send one in again (" + at() + ")");
        // An array that was joined to somebody else's island does not answer.
        server.runCommand("tp @p 0 120 6");
        context.waitTicks(10);
        server.runOnServer(s -> array(s, PLATE).setTarget(net.minecraft.core.GlobalPos.of(Grottos.DIMENSION, new BlockPos(4096 + 6, 97, 3))));
        server.runCommand("tp @p 0.5 120.2 0.5");
        context.waitTicks(20);
        check(!inGrotto(), "a joined array takes nobody to a foreign island");
        noArrays();
        grottoCommand("forceload remove 4096 0");
    }

    private void grottoLocator() {
        String zombie = "summon minecraft:zombie 0 %d 10 {NoAI:1b,Invulnerable:1b,attributes:[{id:\"minecraft:waypoint_transmit_range\",base:1000.0}]}";
        place();
        server.runCommand(zombie.formatted(120));
        context.waitTicks(20);
        check(context.computeOnClient(mc -> mc.player.connection.getWaypointManager().hasWaypoints()), "outside the locator bar works");
        clear();
        grottoKey();
        grottoCommand(zombie.formatted(97));
        context.waitTicks(20);
        check(server.computeOnServer(s -> !s.getLevel(Grottos.DIMENSION).getEntities(EntityTypes.ZOMBIE, LivingEntity::isAlive).isEmpty())
            && !context.computeOnClient(mc -> mc.player.connection.getWaypointManager().hasWaypoints()), "in the grotto it shows nothing");
        clear();
    }

    private void grottoCrops() {
        double[] rates = new double[2];
        server.runCommand("gamerule random_tick_speed 30");
        for (boolean home : new boolean[] {true, false}) {
            int y = home ? 96 : 119;
            if (!home) grottoKey();
            String in = "execute in " + (home ? "cultivation:grotto" : "minecraft:overworld") + " run ";
            server.runCommand(in + "tp @p 0 " + (y + 1) + " 6");
            context.waitTicks(20);
            server.runCommand(in + "fill -7 " + y + " 10 7 " + y + " 24 minecraft:farmland[moisture=7]");
            server.runCommand(in + "fill -7 " + (y + 1) + " 10 7 " + (y + 1) + " 24 minecraft:wheat[age=0]");
            context.waitTicks(400);
            // Dry farmland loses one moisture per random tick, whatever grows on it: that tells how many ticks there really were.
            double[] grown = server.computeOnServer(s -> {
                var level = home ? s.getLevel(Grottos.DIMENSION) : s.overworld();
                double ages = 0, ticks = 0;
                for (var pos : BlockPos.betweenClosed(-7, y + 1, 10, 7, y + 1, 24)) {
                    ages += level.getBlockState(pos).getValueOrElse(net.minecraft.world.level.block.CropBlock.AGE, 0);
                    ticks += 7 - level.getBlockState(pos.below()).getValueOrElse(net.minecraft.world.level.block.FarmlandBlock.MOISTURE, 7);
                }
                return new double[] {ages, ticks};
            });
            System.out.println("[cultivation] wheat " + (home ? "in the grotto" : "outside") + ": " + grown[0] + " stages in " + grown[1] + " random ticks");
            rates[home ? 0 : 1] = grown[0] / grown[1];
        }
        check(rates[0] > rates[1] * 2 && rates[0] < rates[1] * 4, "wheat grows about three times as fast in the grotto (" + rates[0] / rates[1] + ")");
        server.runCommand("gamerule random_tick_speed 3");
    }

    // --- treasures

    private static final BlockPos FORGE = new BlockPos(0, 120, -2);

    private int quality(Treasure treasure) {
        return server.computeOnServer(s -> {
            var inventory = player(s).getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i).is(TreasureContent.ITEMS.get(treasure))) return treasure.graded ? TreasureItem.quality(inventory.getItem(i)) : 1;
            return 0;
        });
    }

    private void giveTreasure(Treasure treasure, int quality) {
        server.runCommand("clear @p");
        server.runOnServer(s -> player(s).getInventory().setItem(0, TreasureItem.stack(treasure, quality)));
        hold(0);
        // Raising an item takes a moment, and so does lowering the old one.
        context.waitTicks(5);
    }

    private void use() {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
    }

    private void openForge(String... items) {
        noArrays();
        server.runCommand("clear @p");
        for (String item : items) server.runCommand("give @p " + item);
        server.runCommand("setblock 0 120 -2 cultivation:refining_forge");
        server.runCommand("tp @p 0.5 120 0.5 180 40");
        context.waitTicks(5);
        use();
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof ForgeScreen), "using the refining forge opens it");
        for (String item : items) shiftClick(item.split(" ")[0]);
    }

    private int forge(java.util.function.ToIntFunction<ForgeMenu> value) { return server.computeOnServer(s -> player(s).containerMenu instanceof ForgeMenu menu ? value.applyAsInt(menu) : -1); }

    /** Waits for the ring to fit and strikes the spot with the real mouse. */
    private void strike(int star) {
        for (int i = 0; i < 200; i++) {
            int[] at = context.computeOnClient(mc -> mc.gui.screen() instanceof ForgeScreen screen && screen.lit() && screen.age() >= Forging.closing(star) - 1 ? new int[] {screen.spotX(), screen.spotY()} : null);
            if (at != null) {
                clickAt(ForgeMenu.WIDTH, ForgeMenu.HEIGHT, at[0], at[1]);
                return;
            }
            context.waitTick();
        }
        throw new AssertionError("no spot lit up");
    }

    private void hammering() {
        for (String recipe : new String[] {"refining_forge"})
            check(server.computeOnServer(s -> s.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, CultivationMod.id(recipe))).isPresent()), "there is a recipe for " + recipe);
        openForge("minecraft:bell 2", "minecraft:echo_shard 5", "cultivation:high_grade_spirit_stone 2");
        context.takeScreenshot("cultivation-forge");
        click("cultivation.forge.start");
        context.waitTicks(3);
        check(forge(m -> m.work() == Treasure.BELL ? 1 : 0) == 1 && forge(m -> m.item(ForgeMenu.MAIN).getCount()) == 1 && forge(m -> m.item(ForgeMenu.SIDE).getCount()) == 3 && forge(m -> m.item(ForgeMenu.STONE).getCount()) == 1, "lighting the fire takes one bell, two shards and one stone");
        for (int i = 0; i < Forging.BLOWS; i++) {
            strike(3);
            if (i == 4) {
                context.waitTicks(22);
                context.takeScreenshot("cultivation-forge-blows");
            }
        }
        context.waitTicks(3);
        int points = forge(ForgeMenu::points);
        check(forge(ForgeMenu::blows) == 8 && points >= Forging.FULL, "eight blows in time are worth " + points + " points");
        check(server.computeOnServer(s -> player(s).containerMenu.getSlot(ForgeMenu.RESULT).getItem().is(TreasureContent.ITEMS.get(Treasure.BELL)) && TreasureItem.quality(player(s).containerMenu.getSlot(ForgeMenu.RESULT).getItem()) == 3), "a high-grade stone well hammered makes a high-grade bell");
        check(forge(m -> m.ready() ? 1 : 0) == 0, "no new work while something lies in the result slot");
        context.takeScreenshot("cultivation-forge-done");
        closeScreen();
        check(quality(Treasure.BELL) == 3 && count("minecraft:bell") == 1 && count("minecraft:echo_shard") == 3 && count("cultivation:high_grade_spirit_stone") == 1, "closing gives back the bell and what is left");
    }

    private void hammeringAgain() {
        // Nobody strikes: every ring that passes is a miss.
        openForge("minecraft:anvil", "minecraft:obsidian 8", "cultivation:supreme_spirit_stone");
        click("cultivation.forge.start");
        context.waitTicks(80);
        int blows = forge(ForgeMenu::blows);
        check(blows >= 1 && forge(ForgeMenu::points) == 0, "rings that pass count as missed (" + blows + ")");
        closeScreen();
        check(quality(Treasure.SEAL) == 2 && count("minecraft:obsidian") == 0, "leaving early still makes a seal, two grades lower (" + quality(Treasure.SEAL) + ")");
        for (int[] attempt : new int[][] {{1, 2}, {5, 3}}) {
            openForge();
            server.runOnServer(s -> {
                player(s).getInventory().setItem(0, TreasureItem.stack(Treasure.SEAL, 2));
                player(s).getInventory().setItem(1, new net.minecraft.world.item.ItemStack(ArrayContent.STONES.get(SpiritStone.ofStar(attempt[0]))));
            });
            shiftClick("cultivation:heaven_seal");
            shiftClick("cultivation:" + SpiritStone.ofStar(attempt[0]).key);
            click("cultivation.forge.again");
            context.waitTicks(3);
            closeScreen();
            check(quality(Treasure.SEAL) == attempt[1] && count("cultivation:" + SpiritStone.ofStar(attempt[0]).key) == 0, "hammering a mid-grade seal again with " + attempt[0] + " stars and no blow gives " + attempt[1] + " (" + quality(Treasure.SEAL) + ")");
        }
    }

    private void plainBoat() {
        openForge("minecraft:cherry_boat", "minecraft:phantom_membrane 4", "cultivation:mid_grade_spirit_stone");
        check(forge(m -> m.plan() == Treasure.BOAT && !m.ready() ? 1 : 0) == 1, "a flying boat takes no better stone than low-grade");
        closeScreen();
        openForge("minecraft:cherry_boat", "minecraft:phantom_membrane 4", "cultivation:low_grade_spirit_stone");
        click("cultivation.forge.start");
        context.waitTicks(3);
        check(forge(m -> m.work() == null && m.item(ForgeMenu.RESULT).is(TreasureContent.ITEMS.get(Treasure.BOAT)) ? 1 : 0) == 1, "and is finished at once");
        closeScreen();
        check(quality(Treasure.BOAT) == 1 && count("minecraft:cherry_boat") == 0, "the boat is in the inventory");
        openForge();
        server.runOnServer(s -> player(s).getInventory().setItem(0, TreasureItem.stack(Treasure.BOAT, 1)));
        shiftClick("cultivation:flying_boat");
        check(forge(m -> m.item(ForgeMenu.MAIN).isEmpty() ? 1 : 0) == 1, "it cannot be hammered again");
        closeScreen();
        noArrays();
        server.runCommand("clear @p");
    }

    private Vec3 standing(EntityType<? extends LivingEntity> type) {
        return server.computeOnServer(s -> s.overworld().getEntities(type, LivingEntity::isAlive).stream().findFirst().map(LivingEntity::position).orElse(Vec3.ZERO));
    }

    private void soulBell() {
        set("path cultivation:sword");
        giveTreasure(Treasure.BELL, 5);
        place();
        server.runCommand("summon minecraft:husk 0 120 -4");
        server.runCommand("summon minecraft:wither 0 122 10 {NoAI:1b}");
        server.runCommand("summon minecraft:cow 3 120 0 {NoAI:0b}");
        server.waitFor(s -> s.overworld().getEntities(EntityTypes.HUSK, h -> h.getTarget() != null).size() == 1, 200);
        Vec3 before = standing(EntityTypes.HUSK), wither = standing(EntityTypes.WITHER);
        use();
        context.takeScreenshot("cultivation-soul-bell");
        context.waitTicks(12);
        Vec3 pushed = standing(EntityTypes.HUSK);
        check(pushed.horizontalDistance() > before.horizontalDistance() + 1, "the bell throws enemies back (" + before + " to " + pushed + ")");
        context.waitTicks(25);
        check(standing(EntityTypes.HUSK).distanceTo(pushed) < 0.6, "and holds them (" + pushed + " to " + standing(EntityTypes.HUSK) + ")");
        check(standing(EntityTypes.WITHER).distanceTo(wither) < 0.1 && server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.WITHER, Arrays::sealed).isEmpty()), "bosses are not moved by it");
        context.waitTicks(70);
        check(standing(EntityTypes.HUSK).horizontalDistance() < pushed.horizontalDistance() - 1, "three seconds later they come back (" + standing(EntityTypes.HUSK) + ")");
        clear();
        giveTreasure(Treasure.BELL, 1);
        place();
        server.runCommand("summon minecraft:husk 0 120 -9 {NoAI:1b}");
        context.waitTicks(3);
        use();
        check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.HUSK, Arrays::sealed).isEmpty()), "a low-grade bell reaches six blocks");
        clear();
    }

    private int fallingSeals() { return server.computeOnServer(s -> s.overworld().getEntities(TreasureContent.SEAL_ENTITY, e -> !e.isRemoved()).size()); }

    private void heavenSeal() {
        giveTreasure(Treasure.SEAL, 1);
        place();
        for (int x : new int[] {0, 2, 7}) server.runCommand("summon minecraft:ravager " + x + " 120 -9 {NoAI:1b,Tags:[\"at" + x + "\"]}");
        server.runCommand("summon minecraft:cow -2 120 -9 {NoAI:1b}");
        context.waitTicks(3);
        double bonus = server.computeOnServer(s -> Cultivations.attackBonus(player(s)));
        float[] before = ravagers();
        use();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(2);
        check(fallingSeals() == 1, "the next seal waits until this one has landed (" + fallingSeals() + ")");
        check(ravagers()[0] == before[0], "nothing is hurt before it lands");
        context.takeScreenshot("cultivation-heaven-seal-falling");
        context.waitTicks(7);
        context.takeScreenshot("cultivation-heaven-seal");
        float[] after = ravagers();
        check(near(before[0] - after[0], 12 + (float) bonus) && near(before[1] - after[1], 12 + (float) bonus), "it crushes what is under it for 12 and the realm's attack (" + (before[0] - after[0]) + ", " + (before[1] - after[1]) + ", bonus " + bonus + ")");
        check(before[2] == after[2] && near(health(EntityTypes.COW), 10), "but nothing outside three blocks, and no animals");
        context.waitTicks(20);
        check(fallingSeals() == 0, "then it is gone");
        clear();
        server.runCommand("summon minecraft:wither 0 120 -9 {NoAI:1b}");
        context.waitTicks(3);
        float boss = health(EntityTypes.WITHER);
        use();
        context.waitTicks(15);
        check(health(EntityTypes.WITHER) < boss, "bosses are hurt as well (" + (boss - health(EntityTypes.WITHER)) + ")");
        clear();
    }

    /** Health of the ravagers summoned with the tags at0, at2 and at7. */
    private float[] ravagers() {
        return server.computeOnServer(s -> {
            float[] out = new float[3];
            for (var r : s.overworld().getEntities(EntityTypes.RAVAGER, LivingEntity::isAlive)) out[r.entityTags().contains("at0") ? 0 : r.entityTags().contains("at2") ? 1 : 2] = r.getHealth();
            return out;
        });
    }

    private boolean aboard() { return server.computeOnServer(s -> player(s).getVehicle() instanceof FlyingBoat); }

    private int boats() { return server.computeOnServer(s -> s.overworld().getEntities(TreasureContent.BOAT_ENTITY, e -> !e.isRemoved()).size()); }

    private double cameraDistance() { return context.computeOnClient(mc -> mc.player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.CAMERA_DISTANCE)); }

    private Vec3 here() { return server.computeOnServer(s -> player(s).position()); }

    private void flyingBoat() {
        noArrays();
        giveTreasure(Treasure.BOAT, 1);
        server.runCommand("tp @p 0 120 15 180 10");
        context.waitTicks(5);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        use();
        context.waitTicks(5);
        check(aboard() && boats() == 1, "using the flying boat boards it");
        check(camera() == CameraType.THIRD_PERSON_BACK && cameraDistance() == 8, "seen from behind and from further away (" + cameraDistance() + ")");
        context.getInput().holdKeyFor(o -> o.keyJump, 12);
        // It glides on for a moment.
        context.waitTicks(15);
        double height = here().y;
        check(height > 124, "jumping lifts it (" + height + ")");
        context.waitTicks(20);
        check(Math.abs(here().y - height) < 0.1 && aboard(), "it stays up there (" + here().y + ")");
        context.takeScreenshot("cultivation-flying-boat");
        // Full speed first, then one second by the clock.
        context.getInput().holdKey(o -> o.keyUp);
        context.waitTicks(30);
        Vec3 from = here();
        context.waitTicks(20);
        double speed = here().subtract(from).horizontalDistance();
        context.getInput().releaseKey(o -> o.keyUp);
        check(speed > 19 && speed < 24, "twice as fast as creative flight, which does about 11 blocks a second (" + speed + ")");
        context.getInput().pressKey(o -> o.keyTogglePerspective);
        context.waitTicks(10);
        check(camera() != CameraType.THIRD_PERSON_BACK, "the view can be changed on the way");
        context.getInput().pressKey(o -> o.keyTogglePerspective);
        context.getInput().pressKey(o -> o.keyTogglePerspective);
        server.runCommand("tp @p 0 120 15 180 10");
        context.waitTicks(10);
        if (!aboard()) {
            check(boats() == 0, "being teleported out of the boat puts it away");
            use();
            context.waitTicks(10);
        }
        context.getInput().holdKeyFor(o -> o.keyJump, 15);
        context.waitTicks(5);
        double top = here().y;
        context.getInput().holdKeyFor(o -> o.keyShift, 5);
        check(aboard() && here().y < top - 1, "sneaking lowers it instead of getting off (" + top + " to " + here().y + ")");
        context.getInput().holdKeyFor(o -> o.keyShift, 40);
        context.waitTicks(5);
        check(!aboard() && boats() == 0 && here().y < 120.6, "until it stands on the ground (" + here().y + ")");
        check(camera() == CameraType.FIRST_PERSON && cameraDistance() == 4, "the old view is back (" + camera() + ", " + cameraDistance() + ")");
        // Put away high up.
        server.runCommand("tp @p 0 120 15 180 10");
        context.waitTicks(10);
        use();
        context.waitTicks(10);
        context.getInput().holdKeyFor(o -> o.keyJump, 25);
        height = here().y;
        float health = server.computeOnServer(s -> player(s).getHealth());
        use();
        check(!aboard() && boats() == 0 && height > 130, "using it again puts it away (" + height + ")");
        context.waitTicks(60);
        check(here().y < 121 && server.computeOnServer(s -> player(s).getHealth()) == health, "and the fall does not hurt");
        // Room for two.
        use();
        context.waitTicks(10);
        check(server.computeOnServer(s -> {
            // Fabric's own stand-in never rides anything.
            var guest = new net.minecraft.world.entity.player.Player(s.overworld(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Guest")) {
                @Override public GameType gameMode() { return GameType.SURVIVAL; }
            };
            var boat = player(s).getVehicle();
            boolean on = guest.startRiding(boat, true, false) && boat.getPassengers().size() == 2 && boat.getControllingPassenger() == player(s);
            var cow = EntityTypes.COW.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            return on && !cow.startRiding(boat, false, false);
        }), "one more player fits in, and nobody else");
        context.waitTicks(8);
        use();
        check(!aboard() && boats() == 0, "it can be put away with a guest");
        context.waitTicks(20);
    }

    private void eye(Treasure treasure, int quality) {
        server.runOnServer(s -> array(s, PLATE).items().setItem(ArrayBlockEntity.EYE, TreasureItem.stack(treasure, quality)));
    }

    private void treasureEyes() {
        noArrays();
        server.runCommand("clear @p");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        // A defensive array hurts nobody, so everything here is the treasure's doing.
        array(PLATE, ArrayType.DEFENSE, 1);
        server.runCommand("tp @p 0 120 4 180 30");
        openPlate();
        check(context.computeOnClient(mc -> mc.player.containerMenu.getSlot(ArrayBlockEntity.EYE).mayPlace(TreasureItem.stack(Treasure.BELL, 1))), "treasures fit into the eye");
        closeScreen();
        server.runCommand("summon minecraft:ravager 0 120 -4 {NoAI:1b,Tags:[\"at0\"]}");
        server.runCommand("summon minecraft:ravager 0 120 -20 {NoAI:1b,Tags:[\"at7\"]}");
        eye(Treasure.BELL, 5);
        // Until the first toll is over, the rhythm is not known.
        context.waitTicks(230);
        int held = 0;
        for (int i = 0; i < 160; i++) {
            context.waitTick();
            if (server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, Arrays::sealed).size() == 1)) held++;
        }
        check(held >= 55 && held <= 66, "a bell in the eye holds enemies inside for three of eight seconds (" + held + " ticks)");
        float[] before = ravagers();
        eye(Treasure.SEAL, 3);
        context.waitTicks(225);
        float[] after = ravagers();
        check((near(before[0] - after[0], 44) || near(before[0] - after[0], 66)) && before[2] == after[2], "a seal falls every five seconds for 22 (" + (before[0] - after[0]) + " in eleven seconds)");
        clear();
        // Free flight.
        eye(Treasure.BOAT, 1);
        context.waitTicks(5);
        check(server.computeOnServer(s -> player(s).getAbilities().mayfly && near(player(s).getAbilities().getFlyingSpeed(), 0.1f)) && camera() == CameraType.FIRST_PERSON, "a boat in the eye lets players fly, without a change of view");
        server.runOnServer(s -> { player(s).getAbilities().flying = true; player(s).onUpdateAbilities(); });
        server.runCommand("tp @p 0 127 4");
        context.waitTicks(10);
        check(here().y > 126, "one hovers inside (" + here().y + ")");
        float health = server.computeOnServer(s -> player(s).getHealth());
        server.runCommand("tp @p 0 130 14");
        context.waitTicks(5);
        check(server.computeOnServer(s -> !player(s).getAbilities().mayfly && near(player(s).getAbilities().getFlyingSpeed(), 0.05f)), "outside it is over");
        context.waitTicks(50);
        check(here().y < 121 && server.computeOnServer(s -> player(s).getHealth()) == health, "and the fall does not hurt");
        // Sword flight inside and out of the array still belongs to the sword.
        server.runCommand("give @p minecraft:diamond_sword");
        hold("minecraft:diamond_sword");
        set("realm 2");
        intent(SwordIntent.SWORD_FLIGHT.need);
        server.runCommand("tp @p 0 120 4");
        context.waitTicks(5);
        press(CultivationClient.ARTS[0]);
        context.waitTicks(15);
        server.runCommand("tp @p 0 130 14");
        context.waitTicks(5);
        check(riding(), "leaving the array on a sword does not end the sword flight");
        press(CultivationClient.ARTS[0]);
        context.waitTicks(50);
        check(server.computeOnServer(s -> !player(s).getAbilities().mayfly), "ending it does");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        noArrays();
        server.runCommand("clear @p");
    }

    private void heal(float health) { server.runOnServer(s -> player(s).setHealth(health)); }

    private float health() { return server.computeOnServer(s -> player(s).getHealth()); }

    private String block(int x, int y, int z) { return server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(x, y, z)).toString()); }

    private void jadeVase() {
        noArrays();
        giveTreasure(Treasure.VASE, 1);
        place();
        server.runCommand("setblock 3 119 0 minecraft:farmland[moisture=7]");
        server.runCommand("setblock 3 120 0 minecraft:wheat");
        server.runCommand("setblock 4 120 0 minecraft:oak_sapling");
        server.runCommand("setblock 5 119 0 minecraft:soul_sand");
        server.runCommand("setblock 5 120 0 minecraft:nether_wart");
        server.runCommand("summon minecraft:ravager 0 120 -5 {NoAI:1b,Health:50f}");
        server.runOnServer(s -> {
            var wolf = EntityTypes.WOLF.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            wolf.snapTo(-3, 120, 0);
            wolf.tame(player(s));
            wolf.setHealth(5);
            s.overworld().addFreshEntity(wolf);
        });
        heal(10);
        use();
        context.takeScreenshot("cultivation-jade-vase");
        check(near(health(), 14) && near(health(EntityTypes.WOLF), 9), "the vase heals its owner and pets by 4 (" + health() + ", " + health(EntityTypes.WOLF) + ")");
        check(near(health(EntityTypes.RAVAGER), 50), "but no enemies");
        check(!block(3, 120, 0).contains("age=0"), "wheat grows at once (" + block(3, 120, 0) + ")");
        for (int i = 0; i < 12; i++) {
            use();
            context.waitTicks(3);
        }
        check(block(3, 120, 0).contains("age=7") && block(5, 120, 0).contains("age=3"), "until it is ripe, and nether wart too (" + block(3, 120, 0) + ", " + block(5, 120, 0) + ")");
        check(block(4, 120, 0).contains("oak_sapling") && block(4, 120, 0).contains("stage=0"), "saplings stay saplings (" + block(4, 120, 0) + ")");
        clear();
        // In the eye.
        noArrays();
        array(PLATE, ArrayType.DEFENSE, 1);
        eye(Treasure.VASE, 5);
        server.runCommand("tp @p 0 120 4 180 30");
        server.runCommand("effect give @p minecraft:weakness 60");
        server.runCommand("effect give @p minecraft:speed 60");
        heal(4);
        context.waitTicks(45);
        float healed = health();
        check(healed >= 12 && healed <= 16, "in the eye it heals 4 a second (" + healed + ")");
        check(server.computeOnServer(s -> player(s).getActiveEffects().size() == 1), "and lifts harmful effects only");
        server.runCommand("effect clear @p");
        heal(20);
    }

    /** Stands where it is put, but can be pushed about. */
    private void dummy(String kind, double x, double z) {
        server.runCommand("summon " + kind + " " + x + " 120 " + z + " {attributes:[{id:\"minecraft:movement_speed\",base:0}],equipment:{head:{id:\"minecraft:stone_button\"}}}");
    }

    private void plantainFan() {
        for (int quality : new int[] {1, 3}) {
            noArrays();
            giveTreasure(Treasure.FAN, quality);
            place();
            dummy("minecraft:husk", 0.5, -3);
            dummy("minecraft:cow", 0.5, 4);
            context.waitTicks(10);
            Vec3 before = standing(EntityTypes.HUSK), cow = standing(EntityTypes.COW);
            use();
            if (quality == 1) context.takeScreenshot("cultivation-plantain-fan");
            context.waitTicks(40);
            double flown = standing(EntityTypes.HUSK).subtract(before).horizontalDistance(), wanted = Treasure.fanDistance(quality);
            check(flown > wanted * 0.8 && flown < wanted * 1.2, "a fan of quality " + quality + " blows a husk " + wanted + " blocks away (" + flown + ")");
            check(standing(EntityTypes.COW).distanceTo(cow) < 0.5, "and nothing behind the player");
        }
        clear();
        dummy("minecraft:warden", 0.5, -4);
        context.waitTicks(10);
        Vec3 boss = standing(EntityTypes.WARDEN);
        use();
        context.waitTicks(20);
        check(standing(EntityTypes.WARDEN).distanceTo(boss) < 0.5, "bosses stand firm");
        noArrays();
        server.runCommand("tp @p 0 120 6 180 15");
        array(PLATE, ArrayType.DEFENSE, 1);
        eye(Treasure.FAN, 4);
        dummy("minecraft:husk", 0.5, -3);
        context.waitTicks(100);
        double out = standing(EntityTypes.HUSK).horizontalDistance();
        check(out > 8 && out < 22, "in the eye it blows enemies out of the array (" + out + ")");
        noArrays();
    }

    /** Items of a kind on the ground within so many blocks of a place. */
    private int lying(String item, double x, double z, double within) {
        return server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.ITEM, e -> e.isAlive() && id(e.getItem()).equals(item) && e.position().subtract(x, 120, z).horizontalDistance() <= within)
            .stream().mapToInt(e -> e.getItem().getCount()).sum());
    }

    private void treasureBasin() {
        noArrays();
        giveTreasure(Treasure.BASIN, 1);
        place();
        server.runCommand("fill -12 120 -6 12 123 -6 minecraft:stone");
        server.runCommand("summon minecraft:item 0 120 -10 {Item:{id:\"minecraft:emerald\",count:7}}");
        server.runCommand("summon minecraft:item 0 120 -15 {Item:{id:\"minecraft:lapis_lazuli\",count:7}}");
        server.runCommand("summon minecraft:experience_orb 5 120 -8 {Value:5}");
        int xp = server.computeOnServer(s -> player(s).totalExperience);
        use();
        context.waitTicks(40);
        check(count("minecraft:emerald") == 7 && count("minecraft:lapis_lazuli") == 0, "the basin draws in what lies within 12 blocks, through walls (" + count("minecraft:emerald") + ", " + count("minecraft:lapis_lazuli") + ")");
        check(server.computeOnServer(s -> player(s).totalExperience) > xp, "and experience");
        // In the eye.
        noArrays();
        array(PLATE, ArrayType.DEFENSE, 1);
        eye(Treasure.BASIN, 5);
        server.runCommand("tp @p 0 120 14 180 15");
        String loot = "NoAI:1b,DeathLootTable:\"minecraft:blocks/diamond_block\"";
        server.runCommand("summon minecraft:husk 4 120 -4 {" + loot + ",equipment:{mainhand:{id:\"minecraft:golden_hoe\"}},drop_chances:{mainhand:2f}}");
        server.runCommand("summon minecraft:warden -4 120 -4 {" + loot.replace("diamond_block", "emerald_block") + "}");
        server.runCommand("summon minecraft:cow -14 120 -14 {" + loot.replace("diamond_block", "iron_block") + "}");
        context.waitTicks(5);
        server.runCommand("kill @e[type=!minecraft:player,type=!minecraft:item]");
        context.waitTicks(50);
        check(lying("minecraft:diamond_block", 0.5, 0.5, 2.5) == 2, "in the eye everything drops twice, beside the plate (" + lying("minecraft:diamond_block", 0.5, 0.5, 2.5) + ")");
        check(lying("minecraft:golden_hoe", 0.5, 0.5, 2.5) == 1, "but not what the creature carried (" + lying("minecraft:golden_hoe", 0.5, 0.5, 2.5) + ")");
        check(lying("minecraft:emerald_block", 0.5, 0.5, 2.5) == 1, "bosses drop no more than usual (" + lying("minecraft:emerald_block", 0.5, 0.5, 2.5) + ")");
        check(lying("minecraft:iron_block", -14, -14, 2.5) == 1, "outside nothing changes (" + lying("minecraft:iron_block", -14, -14, 2.5) + ")");
        context.takeScreenshot("cultivation-treasure-basin");
        noArrays();
    }

    private double attribute(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) { return server.computeOnServer(s -> player(s).getAttributeValue(attribute)); }

    private void windFireWheels() {
        var speed = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
        noArrays();
        giveTreasure(Treasure.WHEELS, 5);
        server.runCommand("tp @p 0 120 15 180 10");
        context.waitTicks(5);
        double plain = attribute(speed);
        use();
        context.waitTicks(3);
        check(Math.abs(attribute(speed) - plain * 2.5) < 1e-3, "the wheels make their owner 150% faster (" + plain + " to " + attribute(speed) + ")");
        hold(3);
        context.waitTicks(5);
        check(attribute(speed) > plain * 2, "also with something else in the hand");
        server.runCommand("fill -2 120 8 2 120 8 minecraft:stone");
        context.waitTicks(3);
        context.getInput().holdKeyFor(o -> o.keyUp, 20);
        check(here().z < 7.7, "they walk straight over a block (" + here() + ")");
        double top = 0;
        context.getInput().holdKey(o -> o.keyJump);
        for (int i = 0; i < 9; i++) {
            context.waitTick();
            top = Math.max(top, here().y);
        }
        context.getInput().releaseKey(o -> o.keyJump);
        check(top > 122 && top < 123, "and jump two blocks high (" + (top - 120) + ")");
        context.waitTicks(20);
        hold(0);
        context.waitTicks(10);
        use();
        context.waitTicks(3);
        check(Math.abs(attribute(speed) - plain) < 1e-6, "using them again ends it (" + attribute(speed) + ")");
        context.waitTicks(10);
        use();
        context.waitTicks(3);
        server.runCommand("clear @p");
        context.waitTicks(3);
        check(Math.abs(attribute(speed) - plain) < 1e-6, "so does losing them (" + attribute(speed) + ")");
        array(PLATE, ArrayType.DEFENSE, 1);
        eye(Treasure.WHEELS, 1);
        server.runCommand("tp @p 0 120 4");
        context.waitTicks(5);
        check(Math.abs(attribute(speed) - plain * 1.3) < 1e-3, "in the eye they hurry everyone inside (" + attribute(speed) + ")");
        server.runCommand("tp @p 0 120 15");
        context.waitTicks(5);
        check(Math.abs(attribute(speed) - plain) < 1e-6, "and nobody outside");
        noArrays();
    }

    private void godWhip() {
        noArrays();
        giveTreasure(Treasure.WHIP, 1);
        place();
        for (int[] at : new int[][] {{0, -4}, {2, -4}, {7, 5}}) server.runCommand("summon minecraft:ravager " + at[0] + " 120 " + at[1] + " {NoAI:1b,Tags:[\"at" + at[0] + "\"]}");
        context.waitTicks(15);
        float bonus = server.computeOnServer(s -> (float) Cultivations.attackBonus(player(s)));
        float[] before = ravagers();
        use();
        context.takeScreenshot("cultivation-god-whip");
        float[] after = ravagers();
        check(near(before[0] - after[0], 8 + bonus) && near(before[1] - after[1], 8 + bonus) && before[2] == after[2], "the whip sweeps everything ahead for 8 and the realm's attack (" + (before[0] - after[0]) + ", " + (before[1] - after[1]) + ", bonus " + bonus + ")");
        clear();
        for (String kind : new String[] {"ravager", "warden"}) {
            server.runCommand("summon minecraft:" + kind + " 0 120 -3 {NoAI:1b}");
            context.waitTicks(20);
            var type = kind.equals("warden") ? EntityTypes.WARDEN : EntityTypes.RAVAGER;
            float times = kind.equals("warden") ? 1.5f : 1, whole = health(type);
            swing();
            float struck = whole - health(type);
            check(near(struck, (8 + bonus) * times), "a blow at a " + kind + " does " + (8 + bonus) * times + " (" + struck + ")");
            context.waitTicks(20);
            whole = health(type);
            use();
            float swept = whole - health(type);
            check(near(swept, (8 + bonus) * times), "and a sweep as well (" + swept + ")");
            clear();
        }
        noArrays();
        server.runCommand("tp @p 0 120 6 180 15");
        array(PLATE, ArrayType.KILLING, 1);
        eye(Treasure.WHIP, 5);
        server.runCommand("summon minecraft:ravager 3 120 -3 {NoAI:1b}");
        server.runCommand("summon minecraft:warden -3 120 -3 {NoAI:1b}");
        context.waitTicks(2);
        float ravager = health(EntityTypes.RAVAGER), warden = health(EntityTypes.WARDEN);
        context.waitTicks(100);
        ravager -= health(EntityTypes.RAVAGER);
        warden -= health(EntityTypes.WARDEN);
        check(ravager > 28 && ravager < 44, "a killing array with it cuts for 7.2 a second instead of 4 (" + ravager + " in five seconds)");
        check(Math.abs(warden / ravager - 1.5) < 0.02, "and half as much again at bosses (" + warden + ")");
        noArrays();
    }

    private int rings() { return server.computeOnServer(s -> s.overworld().getEntities(TreasureContent.RING_ENTITY, e -> !e.isRemoved()).size()); }

    private void cosmosRing() {
        noArrays();
        place();
        for (int quality : new int[] {1, 2}) {
            giveTreasure(Treasure.RING, quality);
            for (int x : new int[] {0, 2, 7}) server.runCommand("summon minecraft:ravager " + x + " 120 -9 {NoAI:1b,Tags:[\"at" + x + "\"]}");
            server.runCommand("summon minecraft:cow -3 120 -9 {NoAI:1b}");
            context.waitTicks(5);
            float hurt = Treasure.ringDamage(quality) + server.computeOnServer(s -> (float) Cultivations.attackBonus(player(s)));
            float[] before = ravagers();
            use();
            if (quality == 1) {
                context.takeScreenshot("cultivation-cosmos-ring");
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                context.waitTicks(1);
                check(rings() == 1, "there is only one ring to throw (" + rings() + ")");
            }
            context.waitTicks(40);
            float[] after = ravagers();
            check(near(before[0] - after[0], hurt) && near(before[1] - after[1], hurt) && near(before[2] - after[2], quality == 1 ? 0 : hurt),
                "a ring of quality " + quality + " strikes " + (quality + 1) + " enemies for " + hurt + " (" + (before[0] - after[0]) + ", " + (before[1] - after[1]) + ", " + (before[2] - after[2]) + ")");
            check(near(health(EntityTypes.COW), 10) && rings() == 0, "leaves animals alone and comes back");
            clear();
        }
        // Nothing to hit.
        use();
        context.waitTicks(4);
        check(rings() == 1, "it can be thrown again");
        context.waitTicks(60);
        check(rings() == 0, "and returns from an empty throw");
        server.runCommand("tp @p 0 120 6 180 15");
        array(PLATE, ArrayType.KILLING, 1);
        eye(Treasure.RING, 5);
        for (int x : new int[] {0, 2, 7}) server.runCommand("summon minecraft:ravager " + (x == 7 ? -3 : x) + " 120 -4 {NoAI:1b,Tags:[\"at" + x + "\"]}");
        context.waitTicks(2);
        float[] before = ravagers();
        context.waitTicks(100);
        float lost = before[0] - ravagers()[0];
        check(lost >= 32 && lost <= 48, "in a killing array every strike leaps on: 4 and twice 2 a second (" + lost + " in five seconds)");
        noArrays();
        server.runCommand("clear @p");
    }

    // --- cores set into treasures

    private static final Treasure[] TAKING = {Treasure.SEAL, Treasure.WHIP, Treasure.RING};

    private static net.minecraft.world.item.ItemStack inlaid(Treasure treasure, int quality, Inlay inlay) {
        var stack = TreasureItem.stack(treasure, quality);
        stack.set(TreasureContent.INLAY, inlay);
        return stack;
    }

    private void giveInlaid(Treasure treasure, int quality, Inlay inlay) {
        server.runCommand("clear @p");
        server.runOnServer(s -> player(s).getInventory().setItem(0, inlaid(treasure, quality, inlay)));
        hold(0);
        context.waitTicks(5);
    }

    private Inlay inlayOf(Treasure treasure) {
        return server.computeOnServer(s -> {
            for (var stack : player(s).getInventory().getNonEquipmentItems()) if (stack.is(TreasureContent.ITEMS.get(treasure))) return Inlay.of(stack);
            return null;
        });
    }

    /** Puts these into the forge by shift-clicking them one after another. */
    private void fillForge(net.minecraft.world.item.ItemStack... items) {
        openForge();
        for (var item : items) {
            server.runOnServer(s -> player(s).getInventory().setItem(9, item.copy()));
            shiftClick(id(item));
        }
        context.waitTicks(2);
    }

    private boolean forgeButton(String key) {
        String text = context.computeOnClient(mc -> net.minecraft.network.chat.Component.translatable(key).getString());
        return context.computeOnClient(mc -> mc.gui.screen().children().stream().anyMatch(c -> c instanceof net.minecraft.client.gui.components.Button b && b.visible && b.active && b.getMessage().getString().equals(text)));
    }

    private void inlaying() {
        var stones = new net.minecraft.world.item.ItemStack(ArrayContent.STONES.get(SpiritStone.LOW), 2);
        fillForge(TreasureItem.stack(Treasure.WHIP, 2), InnerCoreItem.stack(Element.FIRE, 3, 3), stones);
        check(forgeButton("cultivation.forge.inlay"), "a treasure and a core offer to set the core");
        context.takeScreenshot("cultivation-inlay");
        click("cultivation.forge.inlay");
        context.waitTicks(3);
        check(forge(m -> m.item(ForgeMenu.RESULT).is(TreasureContent.ITEMS.get(Treasure.WHIP)) && new Inlay(Element.FIRE, 3).equals(Inlay.of(m.item(ForgeMenu.RESULT))) && TreasureItem.quality(m.item(ForgeMenu.RESULT)) == 2 ? 1 : 0) == 1, "the core is in the whip, whose quality stays");
        check(forge(m -> m.work() == null && m.item(ForgeMenu.MAIN).isEmpty() ? 1 : 0) == 1 && forge(m -> m.item(ForgeMenu.SIDE).getCount()) == 2 && forge(m -> m.item(ForgeMenu.STONE).getCount()) == 2, "it takes one core, no stone and no hammering");
        closeScreen();
        check(inlayOf(Treasure.WHIP) != null && coreCount(Element.FIRE, 3) == 2 && count("cultivation:low_grade_spirit_stone") == 2, "closing gives everything back");
        check(server.computeOnServer(s -> {
            var ops = s.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            var saved = net.minecraft.world.item.ItemStack.CODEC.encodeStart(ops, inlaid(Treasure.RING, 4, new Inlay(Element.WATER, 5))).getOrThrow();
            return new Inlay(Element.WATER, 5).equals(Inlay.of(net.minecraft.world.item.ItemStack.CODEC.parse(ops, saved).getOrThrow()));
        }), "a core survives saving");
        // Another core: the old one comes back.
        fillForge(inlaid(Treasure.WHIP, 2, new Inlay(Element.FIRE, 3)), InnerCoreItem.stack(Element.WATER, 5, 1));
        context.takeScreenshot("cultivation-inlay-swap");
        click("cultivation.forge.inlay");
        context.waitTicks(3);
        check(coreCount(Element.FIRE, 3) == 1 && forge(m -> m.item(ForgeMenu.SIDE).isEmpty() ? 1 : 0) == 1, "the old core goes back into the inventory");
        closeScreen();
        check(new Inlay(Element.WATER, 5).equals(inlayOf(Treasure.WHIP)), "and the new one is in its place");
        // Nowhere to put it.
        fillForge(inlaid(Treasure.SEAL, 1, new Inlay(Element.WOOD, 2)), InnerCoreItem.stack(Element.METAL, 1, 1));
        server.runOnServer(s -> {
            var inventory = player(s).getInventory();
            for (int i = 0; i < 36; i++) inventory.setItem(i, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 64));
        });
        click("cultivation.forge.inlay");
        context.waitTicks(3);
        check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.ITEM, e -> e.isAlive() && e.getItem().is(BeastContent.CORE) && InnerCoreItem.element(e.getItem()) == Element.WOOD && InnerCoreItem.grade(e.getItem()) == 2
            && e.distanceTo(player(s)) < 4).size()) == 1, "with a full inventory the old core lies at the feet");
        server.runCommand("clear @p minecraft:dirt");
        closeScreen();
        // Those that hurt nobody.
        for (Treasure treasure : Treasure.values()) {
            if (treasure.inlayable()) continue;
            fillForge(InnerCoreItem.stack(Element.FIRE, 1, 1), TreasureItem.stack(treasure, 1));
            check(forge(m -> m.inlaying() == treasure && !m.ready() ? 1 : 0) == 1 && !forgeButton("cultivation.forge.inlay"), "no core goes into the " + treasure.key);
            server.runOnServer(s -> player(s).containerMenu.clickMenuButton(player(s), ForgeMenu.START));
            check(forge(m -> m.item(ForgeMenu.RESULT).isEmpty() && m.item(ForgeMenu.SIDE).getCount() == 1 ? 1 : 0) == 1, "not even when asked behind the screen's back");
            if (treasure == Treasure.BELL) context.takeScreenshot("cultivation-inlay-never");
            closeScreen();
        }
        // Hammering keeps the core.
        fillForge(inlaid(Treasure.SEAL, 1, new Inlay(Element.EARTH, 4)), new net.minecraft.world.item.ItemStack(ArrayContent.STONES.get(SpiritStone.ofStar(5))));
        click("cultivation.forge.again");
        context.waitTicks(3);
        closeScreen();
        check(quality(Treasure.SEAL) == 3 && new Inlay(Element.EARTH, 4).equals(inlayOf(Treasure.SEAL)), "hammering again for a better quality keeps the core (" + quality(Treasure.SEAL) + ", " + inlayOf(Treasure.SEAL) + ")");
        // How it looks.
        noArrays();
        server.runCommand("clear @p");
        server.runOnServer(s -> {
            int slot = 9;
            for (Treasure treasure : TAKING) {
                player(s).getInventory().setItem(slot, TreasureItem.stack(treasure, 3));
                for (Element element : Element.values()) player(s).getInventory().setItem(slot + 1 + element.ordinal(), inlaid(treasure, 3, new Inlay(element, 5)));
                slot += 9;
            }
        });
        context.waitTicks(3);
        check(context.computeOnClient(mc -> {
            for (int slot = 0; slot < 3; slot++) for (Element element : Element.values()) {
                var stack = mc.player.getInventory().getItem(9 + slot * 9 + 1 + element.ordinal());
                var lines = stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, net.minecraft.world.item.TooltipFlag.NORMAL).stream().map(net.minecraft.network.chat.Component::getString).toList();
                var inlay = new Inlay(element, 5);
                if (lines.stream().noneMatch(l -> l.contains(inlay.core().getHoverName().getString()) && l.contains(inlay.description().getString()))) return false;
            }
            return true;
        }), "the tooltip names the core and what it does");
        context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        context.getInput().setCursorPos(2, 2);
        context.waitTicks(3);
        context.takeScreenshot("cultivation-inlay-icons");
        int[] corner = context.computeOnClient(mc -> new int[] {(mc.gui.screen().width - 176) / 2 + 8 + 2 * 18 + 8, (mc.gui.screen().height - 166) / 2 + 84 + 18 + 8, mc.getWindow().getGuiScale()});
        context.getInput().setCursorPos(corner[0] * corner[2], corner[1] * corner[2]);
        context.waitTicks(2);
        context.takeScreenshot("cultivation-inlay-items");
        context.setScreen(() -> null);
        server.runCommand("clear @p");
    }

    /** What one hit did to the only creature of a kind: health lost, ticks of slowness (0 unless of the second level), ticks on fire, whether it is held, and the player's gain. */
    private record Hit(float lost, int slow, int fire, boolean held, float gained) {}

    /** Does something and looks again as soon as the creature is hurt, or after a second. */
    private Hit hit(EntityType<? extends LivingEntity> type, Runnable deed) {
        server.runOnServer(s -> player(s).setHealth(5));
        float before = health(type);
        deed.run();
        for (int i = 0; i < 20 && health(type) == before; i++) context.waitTick();
        return look(type, before);
    }

    private Hit look(EntityType<? extends LivingEntity> type, float before) {
        return server.computeOnServer(s -> {
            float gained = player(s).getHealth() - 5;
            var victim = s.overworld().getEntities(type, LivingEntity::isAlive).stream().findFirst().orElse(null);
            if (victim == null) return new Hit(before, 0, 0, false, gained);
            var slow = victim.getEffect(net.minecraft.world.effect.MobEffects.SLOWNESS);
            return new Hit(before - victim.getHealth(), slow == null || slow.getAmplifier() != 1 ? 0 : slow.getDuration(), Math.max(0, victim.getRemainingFireTicks()), Arrays.sealed(victim), gained);
        });
    }

    /** Whether a hit did what this core promises and nothing else. The effects may have run for a few ticks. */
    private static boolean fits(Hit hit, Inlay inlay, float damage) {
        int power = inlay.power(), late = 8;
        return near(hit.lost, damage * Inlay.factor(inlay))
            && near(hit.gained, inlay.element() == Element.WOOD ? hit.lost * power / 100 : 0)
            && (inlay.element() == Element.WATER ? hit.slow <= power && hit.slow >= power - late : hit.slow == 0)
            && (inlay.element() == Element.FIRE ? hit.fire <= power && hit.fire >= power - late : hit.fire == 0)
            && hit.held == (inlay.element() == Element.EARTH);
    }

    private static final Inlay[] INLAYS = {new Inlay(Element.METAL, 5), new Inlay(Element.WOOD, 4), new Inlay(Element.WATER, 1), new Inlay(Element.FIRE, 3), new Inlay(Element.EARTH, 5)};

    private void inlaidHands() {
        // A mortal: no attack of a realm, and nothing that heals on its own.
        set("reset");
        noArrays();
        for (Treasure treasure : TAKING) for (Inlay inlay : INLAYS) for (boolean left : treasure == Treasure.WHIP ? new boolean[] {true, false} : new boolean[] {false}) {
            giveInlaid(treasure, 1, inlay);
            place();
            server.runCommand("summon minecraft:ravager 0 120 -3 {NoAI:1b}");
            context.waitTicks(20);
            Hit hit = hit(EntityTypes.RAVAGER, () -> context.getInput().pressMouse(left ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT));
            float damage = treasure == Treasure.SEAL ? 12 : treasure == Treasure.WHIP ? 8 : 6;
            check(fits(hit, inlay, damage), treasure.key + (left ? " (blow)" : "") + " with " + inlay + ": " + hit);
            if (left) {
                context.waitTicks(3);
                context.takeScreenshot("cultivation-inlaid-hit-" + inlay.element().getSerializedName());
            }
            if (inlay.element() == Element.EARTH) {
                context.waitTicks(40);
                check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, Arrays::sealed).isEmpty()), "and it is free again soon");
            }
            if (treasure == Treasure.RING) context.waitTicks(30);
            clear();
        }
        // Every enemy the ring reaches, not only the first.
        giveInlaid(Treasure.RING, 5, new Inlay(Element.WATER, 5));
        place();
        for (int x : new int[] {0, 3, 6}) server.runCommand("summon minecraft:ravager " + x + " 120 -7 {NoAI:1b}");
        context.waitTicks(5);
        use();
        context.takeScreenshot("cultivation-inlaid-ring");
        context.waitTicks(20);
        check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, r -> r.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS)).size()) == 3, "every leap of the ring counts");
        context.waitTicks(30);
        clear();
        // What was thrown stays what it was.
        giveInlaid(Treasure.SEAL, 1, new Inlay(Element.FIRE, 1));
        place();
        context.waitTicks(20);
        server.runCommand("summon minecraft:ravager 0 120 -7 {NoAI:1b}");
        context.waitTicks(5);
        Hit thrown = hit(EntityTypes.RAVAGER, () -> {
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(3);
            server.runOnServer(s -> player(s).getInventory().setItem(0, inlaid(Treasure.SEAL, 5, new Inlay(Element.METAL, 5))));
            context.waitTicks(2);
            check(context.computeOnClient(mc -> {
                for (var entity : mc.level.entitiesForRendering()) if (entity instanceof dev.alan.cultivation.treasure.SealEntity seal) return seal.core() == Element.FIRE;
                return false;
            }), "the falling seal shows its fire core");
            context.takeScreenshot("cultivation-inlaid-seal");
        });
        check(fits(thrown, new Inlay(Element.FIRE, 1), 12), "a seal keeps the core it was thrown with: " + thrown);
        context.takeScreenshot("cultivation-inlaid-seal-hit");
        // From further away, for the lights on its sides.
        giveInlaid(Treasure.SEAL, 5, new Inlay(Element.WOOD, 5));
        server.runCommand("tp @e[type=minecraft:ravager] 0 120 -16");
        context.waitTicks(15);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(10);
        context.takeScreenshot("cultivation-inlaid-seal-far");
        context.waitTicks(1);
        context.takeScreenshot("cultivation-inlaid-seal-down");
        context.waitTicks(20);
        // A longer fire goes on.
        server.runOnServer(s -> s.overworld().getEntities(EntityTypes.RAVAGER, r -> true).getFirst().setRemainingFireTicks(400));
        giveInlaid(Treasure.WHIP, 1, new Inlay(Element.FIRE, 1));
        server.runCommand("tp @e[type=minecraft:ravager] 0 120 -3");
        context.waitTicks(15);
        use();
        check(look(EntityTypes.RAVAGER, 0).fire > 300, "a longer fire is not cut short (" + look(EntityTypes.RAVAGER, 0) + ")");
        clear();
        // More than there was to lose.
        giveInlaid(Treasure.WHIP, 5, new Inlay(Element.WOOD, 5));
        for (boolean left : new boolean[] {true, false}) {
            place();
            server.runCommand("summon minecraft:ravager 0 120 -3 {NoAI:1b,Health:3f}");
            context.waitTicks(20);
            Hit last = hit(EntityTypes.RAVAGER, () -> context.getInput().pressMouse(left ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT));
            check(near(last.gained, 0.6f), "wood drinks only the three hearts' worth that were left: " + last);
            clear();
        }
        // Nothing done, nothing added.
        for (Inlay inlay : INLAYS) for (boolean left : new boolean[] {true, false}) {
            giveInlaid(Treasure.WHIP, 5, inlay);
            place();
            server.runCommand("summon minecraft:ravager 0 120 -3 {NoAI:1b,Invulnerable:1b}");
            context.waitTicks(20);
            Hit none = hit(EntityTypes.RAVAGER, () -> context.getInput().pressMouse(left ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT));
            check(none.equals(new Hit(0, 0, 0, false, 0)), "a hit that does no harm adds nothing (" + inlay + "): " + none);
            clear();
        }
        // Bosses.
        for (boolean left : new boolean[] {true, false}) {
            for (Inlay inlay : new Inlay[] {new Inlay(Element.METAL, 5), new Inlay(Element.EARTH, 5)}) {
                giveInlaid(Treasure.WHIP, 1, inlay);
                place();
                server.runCommand("summon minecraft:warden 0 120 -3 {NoAI:1b}");
                context.waitTicks(20);
                Hit boss = hit(EntityTypes.WARDEN, () -> context.getInput().pressMouse(left ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT));
                check(near(boss.lost, 8 * 1.5f * Inlay.factor(inlay)) && !boss.held, "bosses take half as much again on top, and are never held (" + inlay + "): " + boss);
                clear();
            }
        }
        for (Inlay inlay : new Inlay[] {new Inlay(Element.METAL, 5), new Inlay(Element.WOOD, 5), new Inlay(Element.EARTH, 5)}) for (boolean left : new boolean[] {true, false}) {
            giveInlaid(Treasure.WHIP, 5, inlay);
            place();
            set("king mountain_bear 3");
            server.runOnServer(s -> beastList(s).forEach(b -> {
                b.setNoAi(true);
                b.snapTo(0.5, 120, -3.5);
            }));
            context.waitTicks(20);
            Hit king = hit(BeastContent.TYPES.get(BeastKind.MOUNTAIN_BEAR), () -> context.getInput().pressMouse(left ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT));
            check(near(king.lost, 15) && !king.held && near(king.gained, inlay.element() == Element.WOOD ? 3 : 0), "a beast king still loses 15 at most and is never held (" + inlay + "): " + king);
            clear();
        }
        server.runCommand("clear @p");
        set("reset");
    }

    private void inlaidEye(Treasure treasure, Inlay inlay) { server.runOnServer(s -> array(s, PLATE).items().setItem(ArrayBlockEntity.EYE, inlay == null ? net.minecraft.world.item.ItemStack.EMPTY : inlaid(treasure, 1, inlay))); }

    private void inlaidEyes() {
        noArrays();
        server.runCommand("clear @p");
        for (Treasure treasure : TAKING) {
            // Only the seal does anything in an array that does not kill.
            array(PLATE, treasure == Treasure.SEAL ? ArrayType.DEFENSE : ArrayType.KILLING, 1);
            // Four a second; the whip makes it a fifth more, the ring passes half of it on.
            float damage = treasure == Treasure.SEAL ? 10 : treasure == Treasure.WHIP ? 4 * 1.2f : 2;
            for (Inlay inlay : INLAYS) for (boolean inside : inlay.element() == Element.WOOD ? new boolean[] {true, false} : new boolean[] {true}) {
                server.runCommand(inside ? "tp @p 0 120 6 180 15" : "tp @p 0 120 14 180 15");
                server.runOnServer(s -> player(s).setHealth(5));
                inlaidEye(treasure, null);
                // One tick after a strike, so that the next one is a second away.
                server.runCommand("summon minecraft:ravager 0 120 -4 {NoAI:1b,Tags:[\"at0\"]}");
                if (treasure == Treasure.RING) server.runCommand("summon minecraft:ravager 4 120 -3 {NoAI:1b,Tags:[\"at2\"]}");
                context.waitTicks(2);
                inlaidEye(treasure, inlay);
                float[] before = ravagers();
                int waited = 0;
                while (ravagers()[0] == before[0] && waited++ < 220) context.waitTick();
                float lost = before[0] - ravagers()[0];
                Hit hit = look(EntityTypes.RAVAGER, before[0]);
                // The ring: struck once itself, and once by the leap from its neighbour.
                float expected = treasure == Treasure.RING ? 4 + damage * Inlay.factor(inlay) : damage * Inlay.factor(inlay);
                float drunk = inlay.element() != Element.WOOD || !inside ? 0 : damage * (treasure == Treasure.RING ? 2 : 1) * inlay.power() / 100;
                boolean others = (inlay.element() == Element.WATER) == hit.slow > 0 && (inlay.element() == Element.FIRE) == hit.fire > 0 && (inlay.element() == Element.EARTH) == hit.held;
                check(near(lost, expected) && near(hit.gained, drunk) && others, treasure.key + " in the eye with " + inlay + (inside ? "" : ", its master outside") + ": " + hit + ", expected " + expected + " and " + drunk);
                inlaidEye(treasure, null);
                clear();
            }
            if (treasure == Treasure.RING) {
                server.runCommand("summon minecraft:ravager 0 120 -4 {NoAI:1b}");
                inlaidEye(treasure, new Inlay(Element.WATER, 5));
                context.waitTicks(45);
                Hit alone = look(EntityTypes.RAVAGER, 100);
                check(alone.lost >= 8 && alone.slow == 0, "the strikes of the array itself are not the ring's (" + alone + ")");
                clear();
            }
            if (treasure == Treasure.WHIP) {
                server.runCommand("summon minecraft:warden 0 120 -4 {NoAI:1b}");
                context.waitTicks(1);
                float whole = health(EntityTypes.WARDEN);
                inlaidEye(treasure, new Inlay(Element.METAL, 5));
                for (int i = 0; i < 25 && health(EntityTypes.WARDEN) == whole; i++) context.waitTick();
                check(near(whole - health(EntityTypes.WARDEN), 4.8f * 1.5f * 1.4f), "bosses in it take half as much again on top (" + (whole - health(EntityTypes.WARDEN)) + ")");
                clear();
                server.runCommand("summon minecraft:ravager 0 120 -4 {NoAI:1b,Invulnerable:1b}");
                inlaidEye(treasure, new Inlay(Element.WATER, 5));
                context.waitTicks(45);
                check(look(EntityTypes.RAVAGER, 100).slow == 0, "strikes that do no harm add nothing in an array either");
                clear();
            }
            noArrays();
        }
        server.runCommand("clear @p");
        fullHealth();
    }

    /** One blow of the player's own that kills whatever is summoned. */
    private void slay(String kind) {
        place();
        // Something on the head: at noon the sun could kill a bare zombie before the player does.
        server.runCommand("summon " + kind + " 0 120 -2 {NoAI:1b,Health:1f,equipment:{head:{id:\"minecraft:stone_button\"}},drop_chances:{head:0f}}");
        context.waitTicks(3);
        server.runOnServer(s -> {
            for (var e : s.overworld().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, player(s).getBoundingBox().inflate(4))) e.hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 100);
        });
        context.waitTicks(25);
    }

    private SoulStore souls() { return server.computeOnServer(s -> SoulArts.store(player(s))); }

    private int ghosts(SoulEntity.Role role) { return server.computeOnServer(s -> (int) SoulArts.out(player(s)).stream().filter(e -> e.role() == role).count()); }

    private void order(SoulArts.Order order, String kind) {
        server.runOnServer(s -> SoulArts.order(player(s), order, net.minecraft.resources.Identifier.withDefaultNamespace(kind)));
        context.waitTicks(4);
    }

    private void possess(String kind) { order(SoulArts.Order.VESSEL, kind); }

    // --- spirit beasts and their cores

    private void beasts() {
        for (String command : new String[] {
            "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule natural_health_regeneration false", "gamerule keep_inventory true",
            "gamerule immediate_respawn true", "difficulty normal", "time set noon", "weather clear", "gamemode survival @p", "setworldspawn 0 120 0",
            // Wide enough for beasts that appear 48 blocks away.
            "fill -52 119 -52 52 119 52 minecraft:grass_block", "fill -24 120 -24 24 130 24 minecraft:air",
        }) server.runCommand(command);
        place();
        beastGrades();
        beastMoves();
        beastSpawns();
        coresSwallowed();
        coresBrewed();
        beastCaptured();
        beastSouls();
        demonCores();
    }

    private static List<Beast> beastList(net.minecraft.server.MinecraftServer s) {
        var found = new ArrayList<Beast>();
        for (var type : BeastContent.TYPES.values()) found.addAll(s.overworld().getEntities(type, LivingEntity::isAlive));
        return found;
    }

    private <T> T beast(java.util.function.Function<Beast, T> value) { return server.computeOnServer(s -> value.apply(beastList(s).getFirst())); }

    private void fullHealth() { server.runOnServer(s -> player(s).setHealth(player(s).getMaxHealth())); }

    private int coreCount(Element element, int grade) {
        return server.computeOnServer(s -> {
            int count = 0;
            for (var stack : player(s).getInventory().getNonEquipmentItems())
                if (stack.is(BeastContent.CORE) && InnerCoreItem.element(stack) == element && InnerCoreItem.grade(stack) == grade) count += stack.getCount();
            return count;
        });
    }

    private void beastGrades() {
        for (int grade = 1; grade <= BeastGrade.MAX; grade++) {
            int wanted = grade;
            set("beast mountain_bear " + grade);
            check(beast(b -> b.grade() == wanted && b.getMaxHealth() == BeastGrade.health(wanted) && b.getHealth() == b.getMaxHealth()
                && b.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) == BeastGrade.attack(wanted)), "the command summons a bear of grade " + grade);
            clear();
        }
        check(server.computeOnServer(s -> BeastContent.TYPES.values().stream().allMatch(t -> dev.alan.cultivation.soul.SoulKind.health(t) == 150)), "by its kind every beast has 150 health");
        // All five side by side, in all five grades.
        int x = -8;
        for (BeastKind kind : BeastKind.values()) {
            server.runCommand("summon cultivation:" + kind.key() + " " + x + " 120 -9 {NoAI:1b,grade:" + (kind.ordinal() + 1) + "}");
            x += 4;
        }
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(10);
        check(server.computeOnServer(s -> beastList(s).size() == 5 && beastList(s).stream().allMatch(b -> b.grade() == b.kind().ordinal() + 1 && b.getHealth() == BeastGrade.health(b.grade()))), "summon with a grade gives full health of that grade");
        check(context.computeOnClient(mc -> {
            int named = 0;
            for (var entity : mc.level.entitiesForRendering()) if (entity instanceof Beast b && b.grade() == b.kind().ordinal() + 1 && b.shouldShowName()
                && b.getDisplayName().getString().contains(BeastGrade.name(b.grade()).getString())) named++;
            return named;
        }) == 5, "the client knows their grades and shows them in the name");
        context.takeScreenshot("cultivation-beasts-day");
        server.runCommand("time set midnight");
        context.waitTicks(10);
        context.takeScreenshot("cultivation-beasts-night");
        server.runCommand("time set noon");
        // Saving and loading, as data does with the whole creature.
        server.runCommand("data merge entity @e[type=cultivation:mountain_bear,limit=1] {Health:123f}");
        check(server.computeOnServer(s -> beastList(s).stream().anyMatch(b -> b.kind() == BeastKind.MOUNTAIN_BEAR && b.grade() == 5 && b.getHealth() == 123 && b.getMaxHealth() == 500)), "grade and wounds survive saving");
        server.runCommand("data merge entity @e[type=cultivation:mountain_bear,limit=1] {grade:2}");
        check(server.computeOnServer(s -> beastList(s).stream().anyMatch(b -> b.kind() == BeastKind.MOUNTAIN_BEAR && b.grade() == 2 && b.getHealth() == 70 && b.getMaxHealth() == 70)), "a changed grade changes everything that goes with it");
        clear();
        // Every kind leaves its core, whatever killed it.
        server.runCommand("clear @p");
        for (BeastKind kind : BeastKind.values()) {
            int grade = kind.ordinal() + 1;
            server.runCommand("summon cultivation:" + kind.key() + " 0 120 -2 {NoAI:1b,grade:" + grade + "}");
            context.waitTicks(2);
            server.runOnServer(s -> beastList(s).forEach(b -> {
                if (grade % 2 == 0) b.hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 10000);
                else b.kill(s.overworld());
            }));
            context.waitTicks(3);
            var all = server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.ITEM, e -> e.isAlive()).stream().map(e -> e.getItem().copy()).toList());
            // With luck also a seed of its own element, and nothing else.
            var seed = dev.alan.cultivation.garden.SeedSources.carried(kind);
            var drops = all.stream().filter(stack -> seed == null || !stack.is(dev.alan.cultivation.garden.GardenContent.SEEDS.get(seed))).toList();
            check(all.size() <= 2, kind.key() + " leaves one seed at most");
            check(drops.size() == 1 && drops.getFirst().is(BeastContent.CORE) && drops.getFirst().getCount() == 1 && InnerCoreItem.element(drops.getFirst()) == kind.element && InnerCoreItem.grade(drops.getFirst()) == grade,
                kind.key() + " leaves one core of its element and grade (" + drops + ")");
            clear();
        }
        check(server.computeOnServer(s -> player(s).getAttachedOrElse(ShapeshiftMod.UNLOCKS, dev.alan.shapeshift.Unlocks.EMPTY).ids().stream().noneMatch(id -> id.startsWith("cultivation:"))), "killing them unlocks no form");
        // The egg.
        server.runCommand("give @p cultivation:flame_fox_spawn_egg");
        hold("cultivation:flame_fox_spawn_egg");
        context.getInput().lookAt(180, 45);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        check(server.computeOnServer(s -> beastList(s).size() == 1 && beastList(s).getFirst().kind() == BeastKind.FLAME_FOX && beastList(s).getFirst().grade() == 1 && beastList(s).getFirst().getHealth() == 30), "a spawn egg hatches the first grade");
        clear();
        server.runCommand("clear @p");
    }

    /** Lets one beast use its move on the player. @return the first loss of health, with a picture taken when it happens */
    private float suffer(BeastKind kind, int distance) {
        clear();
        place();
        fullHealth();
        float before = health();
        server.runCommand("summon cultivation:" + kind.key() + " 0 120 " + -distance);
        boolean pictured = false;
        for (int i = 0; i < 200; i++) {
            context.waitTicks(1);
            if (!pictured && server.computeOnServer(s -> !beastList(s).isEmpty() && beastList(s).getFirst().readying())) {
                context.waitTicks(kind == BeastKind.MOUNTAIN_BEAR || kind == BeastKind.DARKWATER_TURTLE ? 8 : 0);
                context.takeScreenshot("cultivation-beast-" + kind.key().replace('_', '-') + "-ready");
                pictured = true;
            }
            if (health() < before) {
                context.takeScreenshot("cultivation-beast-" + kind.key().replace('_', '-'));
                check(pictured, kind.key() + " gives a warning before its move");
                return before - health();
            }
        }
        return 0;
    }

    private void beastMoves() {
        // A path that neither mends nor wards by itself.
        set("path cultivation:sword");
        set("realm 4");
        float wolf = suffer(BeastKind.GOLDREND_WOLF, 7);
        check(near(wolf, 4), "the wolf pounces for its attack (" + wolf + ")");
        float spider = suffer(BeastKind.VINE_SPIDER, 9);
        check(near(spider, 4), "the spider's vine hits (" + spider + ")");
        check(attribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == 0, "and holds");
        server.runCommand("kill @e[type=cultivation:vine_spider]");
        context.waitTicks(45);
        check(attribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) > 0, "for two seconds");
        float turtle = suffer(BeastKind.DARKWATER_TURTLE, 6);
        check(near(turtle, 5), "the turtle's wave does 125% (" + turtle + ")");
        float fox = suffer(BeastKind.FLAME_FOX, 12);
        check(near(fox, 4) && server.computeOnServer(s -> player(s).getLastDamageSource() != null && player(s).getLastDamageSource().is(net.minecraft.world.damagesource.DamageTypes.FIREBALL)), "fox fire burns (" + fox + ")");
        check(blocks(Blocks.FIRE) == 0 && server.computeOnServer(s -> player(s).getRemainingFireTicks()) <= 0, "but sets nothing on fire");
        float bear = suffer(BeastKind.MOUNTAIN_BEAR, 7);
        check(near(bear, 6), "the bear's spikes do 150% (" + bear + ")");
        clear();
        check(server.computeOnServer(s -> {
            for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++)
                if (s.overworld().getBlockState(new BlockPos(x, 119, z)).isAir() || !s.overworld().getBlockState(new BlockPos(x, 120, z)).isAir()) return false;
            return true;
        }), "none of them changes a block");
        // In its shell.
        place();
        server.runCommand("summon cultivation:darkwater_turtle 0 120 -6 {grade:5}");
        for (int i = 0; i < 60 && !beast(Beast::readying); i++) context.waitTicks(1);
        server.runOnServer(s -> beastList(s).getFirst().hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 100));
        check(near(beast(LivingEntity::getHealth), 470), "the shell keeps 70% off (" + beast(LivingEntity::getHealth) + ")");
        clear();
        // Bystanders.
        server.runCommand("gamemode creative @p");
        place();
        server.runCommand("summon minecraft:villager 0 120 -7 {NoAI:1b}");
        server.runCommand("summon minecraft:cow 2 120 -7 {NoAI:1b}");
        server.runCommand("summon cultivation:goldrend_wolf 0 120 -9");
        context.waitTicks(120);
        check(health(EntityTypes.VILLAGER) == 20 && health(EntityTypes.COW) == 10 && beast(b -> b.getTarget() == null), "villagers, animals and players in creative mode are left alone");
        server.runCommand("gamemode survival @p");
        clear();
        // Noticed from 16 blocks, not from further away.
        server.runCommand("summon cultivation:mountain_bear 0 120 -22 {NoAI:1b}");
        server.runCommand("data merge entity @e[type=cultivation:mountain_bear,limit=1] {NoAI:0b}");
        context.waitTicks(20);
        check(beast(b -> b.getTarget() == null || b.distanceTo(b.getTarget()) <= 16), "nobody is noticed from 22 blocks");
        clear();
        fullHealth();
    }

    private void beastSpawns() {
        set("reset");
        var mortal = wildBeasts(40);
        check(mortal.size() == 40 && mortal.stream().allMatch(b -> b[0] == 1), "near a mortal only the first grade appears (" + mortal.size() + ")");
        check(mortal.stream().allMatch(b -> b[1] >= 22 && b[1] <= 50), "24 to 48 blocks away");
        check(mortal.stream().map(b -> b[2]).distinct().count() >= 4, "of different kinds");
        set("path cultivation:sword");
        var cultivator = wildBeasts(60);
        check(cultivator.stream().anyMatch(b -> b[0] > 1) && cultivator.stream().allMatch(b -> b[0] <= 3), "a cultivator also meets better ones, up to the third grade in the overworld");
        check(server.computeOnServer(s -> BeastSpawner.spawnNear(player(s)) == null), "none appear without the game rule");
        server.runCommand("gamerule spawn_mobs true");
        check(server.computeOnServer(s -> {
            Beast first = null;
            for (int i = 0; i < 20 && first == null; i++) first = BeastSpawner.spawnNear(player(s));
            boolean alone = first != null;
            for (int i = 0; i < 20; i++) alone &= BeastSpawner.spawnNear(player(s)) == null;
            return alone;
        }), "never two at the same time");
        server.runCommand("gamerule spawn_mobs false");
        clear();
    }

    /** Lets this many appear one after the other: grade, distance and kind of each. */
    private List<int[]> wildBeasts(int count) {
        place();
        server.runCommand("gamerule spawn_mobs true");
        var found = server.computeOnServer(s -> {
            var list = new ArrayList<int[]>();
            for (int i = 0; i < count * 5 && list.size() < count; i++) {
                Beast beast = BeastSpawner.spawnNear(player(s));
                if (beast == null) continue;
                list.add(new int[] {beast.grade(), (int) Math.sqrt(beast.position().multiply(1, 0, 1).distanceToSqr(player(s).position().multiply(1, 0, 1))), beast.kind().ordinal()});
                beast.discard();
            }
            return list;
        });
        server.runCommand("gamerule spawn_mobs false");
        clear();
        return found;
    }

    private void giveCore(Element element, int grade, int count) {
        server.runCommand("clear @p cultivation:inner_core");
        server.runOnServer(s -> player(s).getInventory().setItem(player(s).getInventory().getSelectedSlot(), InnerCoreItem.stack(element, grade, count)));
        context.waitTicks(3);
    }

    /** Eats while sneaking. */
    private void eatAll() {
        context.getInput().holdKey(mc -> mc.keyShift);
        context.waitTicks(3);
        eat();
        context.getInput().releaseKey(mc -> mc.keyShift);
        context.waitTicks(3);
    }

    private void walk(String path, int realm) {
        set("path cultivation:" + path);
        set("realm " + realm);
        set("mastery 0");
        fullHealth();
    }

    private void coresSwallowed() {
        server.runCommand("clear @p");
        place();
        hold(0);
        set("reset");
        giveCore(Element.FIRE, 1, 2);
        eat();
        check(coreCount(Element.FIRE, 1) == 2, "a mortal cannot use a core");

        walk("spell", 0);
        set("energy 0");
        eat();
        check(progress().cultivation() == 50 && energy(Element.FIRE) == 20 && energy(Element.WOOD) == 0 && coreCount(Element.FIRE, 1) == 1, "spell path: 50 cultivation and 20 fire energy (" + progress() + ", " + energy(Element.FIRE) + ")");
        giveCore(Element.METAL, 1, 20);
        eatAll();
        check(progress().cultivation() == 500 && energy(Element.METAL) == 180 && coreCount(Element.METAL, 1) == 11, "sneaking swallows until nothing is left to gain (" + progress() + ", " + energy(Element.METAL) + ", " + coreCount(Element.METAL, 1) + ")");
        eat();
        check(coreCount(Element.METAL, 1) == 11, "at the peak a core is not wasted");
        giveCore(Element.WATER, 5, 1);
        eat();
        check(progress().cultivation() == 500 && server.computeOnServer(s -> SpellArts.book(player(s)).gathered(Element.WATER)), "unless there is energy to gain: grade 5 is enough for the spell");

        walk("sword", 1);
        giveCore(Element.METAL, 2, 2);
        eatAll();
        check(progress().equals(new PathProgress(1, 300, 300)), "sword path: as much sword intent as cultivation (" + progress() + ")");

        walk("body", 2);
        set("tempering 0");
        giveCore(Element.EARTH, 3, 1);
        eat();
        check(progress().cultivation() == 400 && tempering().points(Element.EARTH) == 100 && tempering().points(Element.METAL) == 0, "body path: 100 points of earth tempering (" + tempering() + ")");

        walk("soul", 3);
        giveCore(Element.FIRE, 4, 1);
        eat();
        check(progress().cultivation() == 1000 && souls().total() == 0, "soul path: cultivation only without a banner (" + progress() + ")");
        server.runCommand("item replace entity @p weapon.offhand with cultivation:soul_banner");
        giveCore(Element.FIRE, 4, 1);
        eat();
        check(progress().cultivation() == 2000 && souls().count(CultivationMod.id("flame_fox")) == 4 && souls().pending() == 0, "with one four fox souls as well (" + souls() + ")");

        walk("pill", 0);
        giveCore(Element.WOOD, 1, 1);
        int before = progress().cultivation();
        eat();
        check(coreCount(Element.WOOD, 1) == 1 && progress().cultivation() == before, "alchemists do not swallow cores");
        server.runCommand("clear @p");
        for (Element element : Element.values()) for (int grade = 1; grade <= 5; grade++) {
            var stack = InnerCoreItem.stack(element, grade, grade);
            server.runOnServer(s -> player(s).getInventory().add(stack.copy()));
        }
        for (BeastKind kind : BeastKind.values()) server.runCommand("give @p cultivation:" + kind.key() + "_spawn_egg");
        context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(3);
        context.takeScreenshot("cultivation-core-items");
        context.setScreen(() -> null);
        server.runCommand("clear @p");
    }

    private void coresBrewed() {
        set("alchemist 9");
        set("realm 8");
        set("elements 5000");
        set("core fire 1 4");
        set("core fire 5 2");
        check(coreCount(Element.FIRE, 1) == 4 && coreCount(Element.FIRE, 5) == 2, "the command hands out cores");
        server.runCommand("give @p cultivation:spirit_grass 2");
        press(CultivationClient.ARTS[PillArts.OPEN]);
        context.waitTicks(3);
        clickAlchemy(147, 34);
        context.takeScreenshot("cultivation-alchemy-cores");
        // Fire is the second row; the first grade the first cell.
        clickAlchemy(70, 73);
        check(chosen("catalyst") == Catalyst.core(Element.FIRE, 1), "a click picks a core (" + chosen("catalyst") + ")");
        clickAlchemy(12 + 4 * 22, 34);
        context.waitTicks(2);
        context.takeScreenshot("cultivation-alchemy-core-brew");
        long fire = elements(Element.FIRE), metal = elements(Element.METAL), wood = elements(Element.WOOD);
        click("cultivation.alchemy.start", 1);
        context.waitTicks(5);
        check(pillCount(Pill.TRIBULATION, 1) >= 9 && coreCount(Element.FIRE, 1) == 3 && coreCount(Element.FIRE, 5) == 2, "it takes that one core");
        check(elements(Element.FIRE) == fire && elements(Element.METAL) == metal - 4 && elements(Element.WOOD) == wood, "and no fire");
        check(!order(Pill.TRIBULATION, Catalyst.core(Element.FIRE, 1), 4, 1), "a first grade core only reaches grade 3");
        check(order(Pill.TRIBULATION, Catalyst.core(Element.FIRE, 5), 9, 2) && pillCount(Pill.TRIBULATION, 9) >= 18 && coreCount(Element.FIRE, 5) == 0, "a fifth grade core reaches grade 9");
        check(!order(Pill.TRIBULATION, Catalyst.core(Element.FIRE, 5), 9, 1), "no core, no pill");
        check(order(Pill.VAJRA, Herb.SPIRIT_GRASS, 3, 2) && count("cultivation:spirit_grass") == 0, "herbs work as before");
        fire = elements(Element.FIRE);
        shiftClick("cultivation:inner_core");
        check(coreCount(Element.FIRE, 1) == 0 && elements(Element.FIRE) == fire + 3 * 16, "cores dissolve into their own element (" + (elements(Element.FIRE) - fire) + ")");
        clickAlchemy(172, 34);
        clickAlchemy(12, 34);
        context.setScreen(() -> null);
        set("path cultivation:spell");
        check(server.computeOnServer(s -> {
            player(s).getInventory().add(InnerCoreItem.stack(Element.FIRE, 5, 3));
            return dev.alan.cultivation.alchemy.Brewing.possible(player(s), Pill.VAJRA, Catalyst.core(Element.FIRE, 5), 4, false) == 0
                && dev.alan.cultivation.alchemy.Brewing.possible(player(s), Pill.VAJRA, Catalyst.core(Element.FIRE, 5), 3, false) == 3;
        }), "other paths still brew up to grade 3");
        server.runCommand("clear @p");
    }

    private void beastCaptured() {
        set("path cultivation:pill");
        clear();
        long earth = elements(Element.EARTH), metal = elements(Element.METAL);
        skill(CauldronSkill.CAPTURE, "cultivation:mountain_bear 0 120 -5 {NoAI:1b,grade:2}", 1);
        context.waitTicks(3);
        check(health(BeastContent.TYPES.get(BeastKind.MOUNTAIN_BEAR)) == 0 && elements(Element.EARTH) == earth + 70 && elements(Element.METAL) == metal, "a captured beast becomes its own element (" + (elements(Element.EARTH) - earth) + ")");
        check(coreCount(Element.EARTH, 2) == 1, "and leaves its core");
        clear();
        skill(CauldronSkill.CAPTURE, "cultivation:mountain_bear 0 120 -5 {NoAI:1b,grade:5}", 1);
        context.waitTicks(3);
        check(health(BeastContent.TYPES.get(BeastKind.MOUNTAIN_BEAR)) == 500 && coreCount(Element.EARTH, 5) == 0, "a strong one has to be weakened first");
        clear();
        server.runCommand("clear @p");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private void beastSouls() {
        set("path cultivation:soul");
        set("realm 2");
        server.runCommand("give @p cultivation:soul_banner");
        int before = souls().pending();
        server.runCommand("summon cultivation:vine_spider 0 120 -2 {NoAI:1b,grade:2}");
        context.waitTicks(3);
        server.runOnServer(s -> beastList(s).getFirst().hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 1000));
        context.waitTicks(25);
        check(souls().count(CultivationMod.id("vine_spider")) == 1 && souls().pending() == before + 70, "a beast's soul brings power by its own health (" + (souls().pending() - before) + ")");
        server.runOnServer(s -> SoulArts.order(player(s), SoulArts.Order.MAIN, CultivationMod.id("vine_spider")));
        context.waitTicks(4);
        check(souls().mains().contains(CultivationMod.id("vine_spider")), "one soul is enough for a main soul (" + souls() + ")");
        place();
        press(CultivationClient.ARTS[SoulArts.WAVE]);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(20);
        check(ghosts(SoulEntity.Role.MAIN) == 1, "which comes when called");
        context.takeScreenshot("cultivation-beast-soul");
        press(CultivationClient.ARTS[SoulArts.WAVE]);
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        clear();
        server.runCommand("clear @p");
    }

    private void demonCores() {
        // Without a past there is no nourishment to fill this realm by itself.
        set("reset");
        set("path cultivation:demon");
        set("realm 0");
        hold(0);
        giveCore(Element.WOOD, 1, 2);
        int before = progress().cultivation();
        eat();
        check(progress().cultivation() == before + 50 && coreCount(Element.WOOD, 1) == 1, "demonic path: a core counts as a pill (" + progress() + ")");
        set("realm 3");
        set("avatar");
        press(CultivationClient.SWAP);
        context.waitTicks(15);
        set("path cultivation:spell");
        set("energy 0");
        giveCore(Element.WOOD, 1, 1);
        eat();
        check(server.computeOnServer(s -> Avatar.active(player(s))) && progress().cultivation() == 100 && energy(Element.WOOD) == 40, "an avatar gains twice as much (" + progress() + ", " + energy(Element.WOOD) + ")");
        press(CultivationClient.SWAP);
        context.waitTicks(15);
        set("realm 4");
        giveCore(Element.WOOD, 5, 1);
        eat();
        check(coreCount(Element.WOOD, 5) == 1 && progress().cultivation() == 0, "a heavenly demon gains nothing and keeps the core (" + progress() + ")");
        set("reset");
    }

    // --- helpers

    private void waitForEnd() {
        for (int i = 0; i < 400; i++) {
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
        // What the killed ones dropped.
        server.runCommand("kill @e[type=minecraft:item]");
        context.waitTicks(1);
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
