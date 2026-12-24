package dev.alan.cultivation.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.PathProgress;
import dev.alan.cultivation.client.CultivationClient;
import dev.alan.cultivation.client.CultivationScreen;
import dev.alan.cultivation.sword.SwordEntity;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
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
            paths();
            practice();
            qi();
            flight();
            myriad();
            domain();
            tribulations();
            if (!FAILURES.isEmpty()) throw new AssertionError("Failed: " + String.join("; ", FAILURES));
        }
    }

    private void paths() {
        check(!server.computeOnServer(s -> Tribulations.start(player(s))), "a mortal cannot start a tribulation");
        press(CultivationClient.MENU);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof CultivationScreen), "the menu key opens the screen");
        context.takeScreenshot("cultivation-screen-mortal");
        check(!server.computeOnServer(s -> Cultivations.select(player(s), CultivationMod.id("spell"))), "closed paths cannot be walked");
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
        press(CultivationClient.ARTS[0]);
        context.waitTicks(15);
        double height = server.computeOnServer(s -> player(s).getY());
        check(server.computeOnServer(s -> player(s).getAbilities().flying) && height > 120.5, "the sword lifts off (y " + height + ")");
        check(swords(SwordEntity.Role.MOUNT) == 1, "there is a sword under the feet");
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
