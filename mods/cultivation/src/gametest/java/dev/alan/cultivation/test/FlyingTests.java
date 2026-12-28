package dev.alan.cultivation.test;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.alchemy.CauldronSkill;
import dev.alan.cultivation.alchemy.PillArts;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.client.CultivationClient;
import dev.alan.cultivation.client.CultivationScreen;
import dev.alan.cultivation.client.NativeSwordScreen;
import dev.alan.cultivation.client.SoulBannerScreen;
import dev.alan.cultivation.client.StorageBagScreen;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonMove;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.spell.SoulWalk;
import dev.alan.cultivation.spell.Spell;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.sword.NativeSwordMenu;
import dev.alan.cultivation.sword.NativeSwords;
import dev.alan.cultivation.sword.SwordEntity;
import dev.alan.cultivation.sword.SwordFlight;
import dev.alan.shapeshift.ShapeshiftMod;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/** The native sword. CULTIVATION_PART=flying runs all of it, flying_steer, _strike, _break, _screen, _guard, _look, _toggles1 to _toggles5 or _attacks one group only, so that they can run at the same time. */
final class FlyingTests {
    private static final KeyMapping KEY = CultivationClient.ARTS[3];
    private final ClientGameTestContext context;
    private final List<String> failures;
    private TestServerContext server;

    FlyingTests(ClientGameTestContext context, List<String> failures) {
        this.context = context;
        this.failures = failures;
    }

    private void check(boolean ok, String what) {
        if (!ok) failures.add(what);
        System.out.println((ok ? "[cultivation] ok: " : "[cultivation] FAILED: ") + what);
    }

    void run(String part) {
        boolean all = part == null || part.equals("flying");
        if (all || part.equals("flying_steer")) world(() -> {
            trading();
            steering();
            holding();
        });
        if (all || part.equals("flying_strike")) world(() -> {
            guided();
            piercing();
            sparing();
        });
        if (all || part.equals("flying_break")) world(() -> {
            interrupted();
            shared();
        });
        if (all || part.equals("flying_screen")) screen();
        if (all || part.equals("flying_guard")) world(() -> {
            guarding();
            avenging();
            looting();
            strength();
        });
        if (all || part.equals("flying_look")) world(() -> {
            looks();
            riding();
        });
        if (all || part.equals("flying_toggles1")) world(this::toggles);
        if (all || part.equals("flying_toggles2")) world(this::spellToggles);
        if (all || part.equals("flying_toggles3")) world(this::bodyToggles);
        if (all || part.equals("flying_toggles4")) world(this::demonToggles);
        if (all || part.equals("flying_toggles5")) world(this::screenKeys);
        if (all || part.equals("flying_attacks")) world(this::attacks);
    }

    private void world(Runnable tests) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            begin(world);
            tests.run();
        }
    }

    private void begin(TestSingleplayerContext world) {
        server = world.getServer();
        world.getConnection().waitForChunksRender();
        commands("gamerule spawn_mobs false", "gamerule advance_time false", "gamerule natural_health_regeneration false", "gamerule keep_inventory true", "gamerule immediate_respawn true", "gamerule mob_drops false",
            "time set noon", "weather clear", "gamemode survival @p", "setworldspawn 0 120 0", "fill -30 119 -80 30 119 10 minecraft:grass_block", "cultivation path cultivation:sword");
        commands("cultivation realm 1", "give @p minecraft:diamond_sword", "cultivation sword 0");
        place();
    }

    // --- the tests

    private void trading() {
        server.runOnServer(s -> player(s).removeAttached(NativeSwords.SWORD));
        commands("clear @p");
        press(true);
        check(sword() == null, "without a native sword the key does nothing");
        press(false);
        commands("give @p minecraft:diamond_sword[minecraft:custom_name=\"Frost\",minecraft:enchantments={\"minecraft:sharpness\":3}]", "cultivation sword 5");
        check(server.computeOnServer(s -> player(s).getMainHandItem().isEmpty() && kept(s).getHoverName().getString().equals("Frost") && kept(s).isEnchanted() && NativeSwords.devoured(kept(s)) == 5), "the command binds the sword in the hand");
        commands("cultivation sword 7");
        check(server.computeOnServer(s -> kept(s).getHoverName().getString().equals("Frost") && NativeSwords.devoured(kept(s)) == 7) && swordsCarried() == 0, "and only changes the number when there is none");
        commands("give @p minecraft:diamond_sword", "cultivation sword 0");
        check(server.computeOnServer(s -> !kept(s).isEnchanted()) && swordsCarried() == 1, "the old one comes back when it is replaced");
        // A plain one from here on: 1 + 7 damage and 2 more per hit from the realm where there is any.
        commands("clear @p");
    }

    /** It goes where the crosshair points, as far and as fast as the realm allows, and turns with the view. */
    private void steering() {
        for (int realm = 0; realm < 2; realm++) {
            double range = realm == 0 ? 24 : 64, speed = realm == 0 ? 1 : 2;
            commands("cultivation realm " + realm);
            place();
            context.getInput().lookAt(180, -20);
            press(true);
            double fastest = 0;
            Vec3 last = sword();
            check(last != null, "the sword is out at once (realm " + realm + ")");
            for (int i = 0; i < 50; i++) {
                context.waitTick();
                Vec3 now = sword();
                if (last != null && now != null) fastest = Math.max(fastest, now.distanceTo(last));
                last = now;
            }
            // A client tick may cover two server ticks.
            check(fastest > speed * 0.9 && fastest < speed * 2.1, "it flies " + speed + " blocks per tick (" + fastest + ")");
            check(off(range) < 1.5, "and stays " + range + " blocks away in the sky (off by " + off(range) + ")");
            context.takeScreenshot("cultivation-native-sword-far-" + realm);
            context.getInput().lookAt(230, -20);
            context.waitTicks(3);
            double turning = off(range);
            context.waitTicks(60);
            check(turning > 3 && off(range) < 1.5, "it follows the view (off by " + turning + ", then " + off(range) + ")");
            context.getInput().lookAt(180, 30);
            context.waitTicks(80);
            Vec3 at = sword();
            check(at != null && at.y > 120 && at.y < 121.2 && at.z < -1 && at.z > -4, "and stops in front of the ground (" + at + ")");
            press(false);
            context.waitTicks(20);
            check(sword() == null, "let go of, it comes home");
        }
    }

    /** The system repeats the press of a held key; five seconds of that are still one press. */
    private void holding() {
        place();
        context.getInput().lookAt(180, -10);
        press(true);
        int id = id();
        boolean steady = true;
        for (int i = 0; i < 100; i++) {
            repeat();
            context.waitTick();
            steady &= id() == id && count() == 1;
        }
        check(id >= 0 && steady && off(64) < 1.5, "held for five seconds it stays out, and it is the same one");
        press(false);
        context.waitTicks(3);
        check(count() == 1, "it takes a while to return");
        press(true);
        check(id() == id, "pressed again on its way back, the same sword turns around");
        press(false);
        context.waitTicks(60);
        check(count() == 0, "and it is gone after that");
    }

    /** In the first realm the first enemy stops it. */
    private void guided() {
        commands("cultivation realm 0");
        row();
        press(true);
        context.waitTicks(9);
        check(health("n1") < 100 && health("n2") == 100 && health("n3") == 100, "the first enemy throws it back (" + healths() + ")");
        context.waitTicks(25);
        check(health("n1") <= 100 - 2 * 8 && health("n2") == 100, "and it comes again by itself (" + healths() + ")");
        press(false);
        context.waitTicks(30);
        clear();
    }

    /** From the second on it goes through all of them. */
    private void piercing() {
        commands("cultivation realm 1");
        row();
        press(true);
        context.waitTicks(4);
        context.takeScreenshot("cultivation-native-sword-piercing");
        context.waitTicks(8);
        check(health("n1") < 100 && health("n2") < 100 && health("n3") < 100, "one flight goes through the row (" + healths() + ")");
        float before = health("n1");
        context.waitTicks(9);
        check(before - health("n1") <= 14, "the same enemy is not hit twice within half a second (" + before + " -> " + health("n1") + ")");
        press(false);
        context.waitTicks(30);
        clear();
    }

    private void sparing() {
        commands("summon minecraft:villager 0 120 -5 {NoAI:1b,Tags:[\"villager\"]}", "summon minecraft:husk 0 120 -12 {NoAI:1b,Tags:[\"n1\"],attributes:[{id:\"minecraft:max_health\",base:100}],Health:100f}");
        server.runOnServer(s -> {
            Pets.add(player(s), BeastKind.FLAME_FOX, 10, 10000);
            Pets.order(player(s), dev.alan.cultivation.pet.PetOrder.CALL, null, "");
            Pets.body(player(s)).setNoAi(true);
            Pets.body(player(s)).teleportTo(0.5, 120, -7.5);
            // Full, so that its own healing cannot hide a hit.
            Pets.body(player(s)).setHealth(Pets.body(player(s)).getMaxHealth());
        });
        place();
        context.getInput().lookAt(180, 4);
        context.waitTicks(5);
        press(true);
        context.waitTicks(40);
        check(health("n1") < 100, "it reaches the enemy behind them (" + health("n1") + ")");
        check(health("villager") == 20, "without hurting the villager in between (" + health("villager") + ")");
        check(unhurt(), "or the own spirit pet");
        press(false);
        context.waitTicks(30);
        commands("kill @e[tag=n1]");
        context.waitTicks(25);
        // Sweeping across the villager is not aiming at it.
        press(true);
        for (int i = 0; i < 40; i++) {
            context.getInput().lookAt(i % 8 < 4 ? 150 + i % 4 * 20 : 210 - i % 4 * 20, 8);
            context.waitTick();
        }
        check(health("villager") == 20, "sweeping past a villager does no harm (" + health("villager") + ")");
        context.getInput().lookAt(180, 8);
        context.waitTicks(40);
        check(health("villager") < 20, "aiming right at it does (" + health("villager") + ")");
        commands("kill @e[tag=villager]");
        context.waitTicks(40);
        check(unhurt(), "aiming at the own pet still does nothing");
        press(false);
        context.waitTicks(30);
        server.runOnServer(s -> Pets.stow(player(s)));
        clear();
    }

    /** Whatever gets in between ends the hold, and only a new press begins the next one. */
    private void interrupted() {
        interrupt("a screen", () -> {
            context.setScreen(CultivationScreen::new);
            context.waitTicks(30);
            check(count() == 0, "a screen calls the sword back");
            context.setScreen(() -> null);
        });
        interrupt("another form", () -> {
            commands("execute as @p run shapeshift unlockall");
            server.runOnServer(s -> player(s).setAttached(ShapeshiftMod.FORM, "minecraft:pig"));
            context.waitTicks(3);
            check(count() == 0, "another form calls the sword back");
            server.runOnServer(s -> player(s).removeAttached(ShapeshiftMod.FORM));
        });
        interrupt("another path", () -> {
            commands("cultivation path cultivation:body");
            check(count() == 0, "another path calls the sword back");
            check(!server.computeOnServer(s -> NativeSwords.sword(player(s)).isEmpty()), "and keeps it");
            commands("cultivation path cultivation:sword");
        });
        interrupt("death", () -> {
            commands("kill @p");
            context.waitTicks(10);
        });
        commands("execute in minecraft:the_nether run forceload add 0 0", "execute in minecraft:the_nether run fill -3 99 -3 3 99 3 minecraft:stone", "execute in minecraft:the_nether run fill -3 100 -3 3 103 3 minecraft:air");
        interrupt("another world", () -> {
            commands("execute in minecraft:the_nether run tp @p 0 100 0");
            context.waitTicks(40);
        });
    }

    private void interrupt(String what, Runnable interruption) {
        place();
        context.getInput().lookAt(180, -10);
        press(true);
        context.waitTicks(5);
        check(count() == 1, "out before " + what);
        interruption.run();
        for (int i = 0; i < 20; i++) {
            repeat();
            context.waitTick();
        }
        check(count() == 0, "after " + what + " the held key does not send it out again");
        press(false);
        context.waitTicks(3);
        press(true);
        check(count() == 1, "but a new press does, after " + what);
        press(false);
        context.waitTicks(40);
        check(count() == 0 && server.computeOnServer(s -> NativeSwords.sword(player(s)).is(Items.DIAMOND_SWORD) && !player(s).getInventory().hasAnyMatching(i -> i.is(Items.DIAMOND_SWORD))), "there is still exactly one sword after " + what);
    }

    /** The avatar and the demon have the same sword, but only the sword path can use it. */
    private void shared() {
        commands("execute in minecraft:overworld run tp @p 0 120 0", "cultivation path cultivation:demon", "cultivation realm 3", "cultivation avatar");
        press(true);
        check(count() == 0 && !kept().isEmpty(), "a demon cannot use it, but still has it");
        press(false);
        context.waitTicks(30);
        tap(CultivationClient.SWAP);
        context.waitTicks(15);
        check(server.computeOnServer(s -> Avatar.active(player(s))) && !kept().isEmpty(), "its avatar has it as well");
        commands("cultivation path cultivation:sword", "cultivation realm 1");
        context.getInput().lookAt(180, -10);
        press(true);
        context.waitTicks(5);
        check(count() == 1, "and can use it on the sword path");
        tap(CultivationClient.SWAP);
        context.waitTicks(10);
        check(server.computeOnServer(s -> !Avatar.active(player(s))) && count() == 0 && !kept().isEmpty(), "changing bodies calls the sword back, and there is still one");
        press(false);
        tap(CultivationClient.SWAP);
        context.waitTicks(15);
        press(true);
        check(count() == 1, "back in the avatar a new press sends it out");
        press(false);
        context.waitTicks(40);
    }

    // --- its screen

    private void screen() {
        TestWorldSave save;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            begin(world);
            exchanging();
            devouring();
            safety();
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            check(kept().is(Items.NETHERITE_SWORD) && NativeSwords.devoured(kept()) == 7 && swordsCarried() == 0, "the sword and its growth are saved");
        }
    }

    private void open() {
        context.setScreen(CultivationScreen::new);
        context.waitTicks(2);
        context.clickScreenButton("cultivation.native_sword");
        context.waitTicks(6);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof NativeSwordScreen) && server.computeOnServer(s -> player(s).containerMenu instanceof NativeSwordMenu), "the button opens the screen of the sword");
    }

    private void close() {
        context.runOnClient(mc -> mc.gui.screen().onClose());
        context.waitTicks(4);
    }

    /** Shift-clicks the slot. */
    private void move(int slot) {
        context.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, ContainerInput.QUICK_MOVE, mc.player));
        context.waitTicks(4);
    }

    private void pick(int slot) {
        context.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, 0, ContainerInput.PICKUP, mc.player));
        context.waitTicks(4);
    }

    /** The slot of the first sword in the inventory. */
    private int carried() {
        return context.computeOnClient(mc -> {
            var slots = mc.player.containerMenu.slots;
            for (int i = NativeSwordMenu.SLOTS; i < slots.size(); i++) if (slots.get(i).getItem().is(ItemTags.SWORDS)) return i;
            return -1;
        });
    }

    private void exchanging() {
        commands("clear @p", "cultivation mastery 12000", "cultivation realm 4");
        open();
        context.takeScreenshot("cultivation-native-sword-screen");
        move(NativeSwordMenu.NATIVE);
        check(kept().isEmpty() && swordsCarried() == 1, "it can be taken out");
        context.waitTicks(3);
        check(count() == 0, "and leaves its place at the back");
        context.takeScreenshot("cultivation-native-sword-screen-empty");
        move(carried());
        check(kept().is(Items.DIAMOND_SWORD) && swordsCarried() == 0, "and put back");
        commands("give @p minecraft:diamond_pickaxe");
        move(context.computeOnClient(mc -> mc.player.containerMenu.slots.stream().filter(s -> s.getItem().is(Items.DIAMOND_PICKAXE)).findFirst().orElseThrow().index));
        check(server.computeOnServer(s -> player(s).getInventory().hasAnyMatching(i -> i.is(Items.DIAMOND_PICKAXE))), "nothing but a sword will do");
        commands("clear @p");
        // Full: it stays where it is.
        for (int i = 0; i < 36; i++) commands("give @p minecraft:cobblestone 64");
        move(NativeSwordMenu.NATIVE);
        check(kept().is(Items.DIAMOND_SWORD) && swordsCarried() == 0, "with a full inventory it cannot be taken out");
        // On the cursor and then closed: there is no room, so it lands on the ground, once.
        pick(NativeSwordMenu.NATIVE);
        close();
        check(kept().isEmpty() && swordsCarried() == 0 && dropped() == 1, "held while the screen closes, it is dropped, and only one (" + dropped() + ")");
        commands("clear @p");
        context.waitTicks(30);
        commands("tp @e[type=minecraft:item] @p");
        context.waitTicks(30);
        check(swordsCarried() == 1 && dropped() == 0, "and can be picked up");
        open();
        move(carried());
        close();
    }

    private void feed(String sword) {
        commands("give @p " + sword);
        move(carried());
    }

    private int level(net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> enchantment) {
        return server.computeOnServer(s -> EnchantmentHelper.getItemEnchantmentLevel(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), kept(s)));
    }

    private void devouring() {
        commands("clear @p", "give @p minecraft:iron_sword[minecraft:custom_name=\"Frost\",minecraft:enchantments={\"minecraft:sharpness\":3,\"minecraft:looting\":1}]", "cultivation sword 1", "clear @p");
        open();
        feed("minecraft:wooden_sword");
        context.takeScreenshot("cultivation-native-sword-screen-food");
        context.clickScreenButton("cultivation.native.devour");
        context.waitTicks(5);
        check(kept().is(Items.IRON_SWORD) && NativeSwords.devoured(kept()) == 2 && swordsCarried() == 0 && food().isEmpty(), "a plain weaker sword is devoured at once and changes nothing else");
        feed("minecraft:diamond_sword[minecraft:enchantments={\"minecraft:sharpness\":3,\"minecraft:smite\":4,\"minecraft:vanishing_curse\":1}]");
        context.clickScreenButton("cultivation.native.devour");
        context.waitTicks(3);
        context.takeScreenshot("cultivation-native-sword-screen-ask");
        check(context.computeOnClient(mc -> ((NativeSwordScreen) mc.gui.screen()).asking()) && NativeSwords.devoured(kept()) == 2, "an enchanted one is asked about first");
        context.clickScreenButton("cultivation.native.never");
        context.waitTicks(3);
        check(!food().isEmpty() && NativeSwords.devoured(kept()) == 2, "and kept when the answer is no");
        context.clickScreenButton("cultivation.native.devour");
        context.waitTicks(3);
        context.clickScreenButton("cultivation.native.sure");
        context.waitTicks(5);
        check(kept().is(Items.DIAMOND_SWORD) && kept().getHoverName().getString().equals("Frost") && NativeSwords.devoured(kept()) == 3, "a stronger one passes on its material, the name stays");
        check(level(Enchantments.SHARPNESS) == 4 && level(Enchantments.SMITE) == 4 && level(Enchantments.LOOTING) == 1 && level(Enchantments.VANISHING_CURSE) == 0, "enchantments are learned, equal ones go up, curses are left out");
        feed("minecraft:netherite_sword");
        context.clickScreenButton("cultivation.native.devour");
        context.waitTicks(5);
        check(kept().is(Items.NETHERITE_SWORD) && NativeSwords.devoured(kept()) == 4, "and again");
        // Left in the second slot, it comes back.
        feed("minecraft:stone_sword");
        close();
        check(swordsCarried() == 1 && NativeSwords.devoured(kept()) == 4, "what was not devoured comes back");
        commands("clear @p");
    }

    private void safety() {
        // Another path: only out.
        commands("cultivation path cultivation:body");
        open();
        context.takeScreenshot("cultivation-native-sword-screen-unusable");
        move(NativeSwordMenu.NATIVE);
        check(kept().isEmpty() && swordsCarried() == 1, "on another path it can still be taken out");
        move(carried());
        check(kept().isEmpty() && swordsCarried() == 1, "but not put in");
        close();
        check(server.computeOnServer(s -> NativeSwords.devoured(player(s).getInventory().getItem(0)) == 4 || player(s).getInventory().hasAnyMatching(i -> NativeSwords.devoured(i) == 4)), "what it has grown into stays on it");
        commands("cultivation path cultivation:sword");
        open();
        move(carried());
        check(NativeSwords.devoured(kept()) == 4, "and goes on in the body");
        // Death with the screen open and a sword in the second slot.
        feed("minecraft:stone_sword");
        commands("kill @p");
        context.waitTicks(20);
        check(NativeSwords.devoured(kept()) == 4 && swordsCarried() + dropped() == 1, "death keeps the one in the body, and the other one exists once (" + swordsCarried() + ", " + dropped() + ")");
        commands("kill @e[type=minecraft:item]", "clear @p");
        // On the cursor.
        open();
        pick(NativeSwordMenu.NATIVE);
        commands("kill @p");
        context.waitTicks(20);
        check(kept().isEmpty() && swordsCarried() + dropped() == 1, "a sword on the cursor is not lost in death either, nor doubled (" + swordsCarried() + ", " + dropped() + ")");
        commands("kill @e[type=minecraft:item]", "clear @p", "gamerule keep_inventory false", "cultivation sword 6");
        commands("kill @p");
        context.waitTicks(20);
        check(NativeSwords.devoured(kept()) == 6 && swordsCarried() + dropped() == 0, "without keep_inventory it is not dropped");
        commands("gamerule keep_inventory true");
        open();
        commands("cultivation reset");
        context.waitTicks(4);
        check(kept().isEmpty() && swordsCarried() == 1 && context.computeOnClient(mc -> mc.gui.screen() == null), "a reset hands it back, once, and closes the screen");
        commands("cultivation path cultivation:sword", "cultivation sword 7", "clear @p");
    }

    // --- guarding, loot and strength

    private void guarding() {
        commands("cultivation realm 1");
        context.waitTicks(5);
        check(count() == 0, "below the golden core it does not wait at the back");
        commands("cultivation realm 2");
        context.waitTicks(5);
        check(count() == 1 && back() < 1, "from the golden core on it does (" + back() + ")");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(3);
        context.takeScreenshot("cultivation-native-sword-back");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        heal();
        commands("summon minecraft:skeleton 0 120 -12 {NoAI:1b,Tags:[\"n1\"],equipment:{head:{id:\"minecraft:stone_button\"}}}");
        for (String shot : new String[] {"arrow", "small_fireball", "trident"}) {
            shoot(shot);
            check(health() == full() && shots() == 0, "it knocks down a " + shot + " (" + health() + ")");
        }
        check(back() < 1, "and is back at the back (" + back() + ")");
        // One that nobody hostile has shot.
        server.runOnServer(s -> {
            var arrow = new Arrow(s.overworld(), 0.5, 121, -6, new ItemStack(Items.ARROW), null);
            arrow.setDeltaMovement(0, 0.1, 1.5);
            s.overworld().addFreshEntity(arrow);
        });
        context.waitTicks(15);
        check(health() < full(), "an arrow of nobody's comes through (" + health() + ")");
        heal();
        // While it is steered it cannot guard.
        context.getInput().lookAt(90, -40);
        press(true);
        context.waitTicks(5);
        shoot("arrow");
        check(health() < full(), "neither does it guard while it is steered (" + health() + ")");
        press(false);
        context.waitTicks(40);
        heal();
        open();
        context.clickScreenButton("cultivation.native.guard.on");
        context.waitTicks(4);
        check(count() == 0, "switched off it goes into the body");
        close();
        place();
        shoot("arrow");
        check(health() < full() && health("n1") == 20, "and neither parries nor strikes back (" + health() + ")");
        open();
        context.clickScreenButton("cultivation.native.guard.off");
        context.waitTicks(4);
        close();
        check(count() == 1, "switched on again it is there");
        heal();
        clear();
    }

    private void avenging() {
        place();
        commands("cultivation mastery 0", "summon minecraft:husk 0 120 -10 {NoAI:1b,Tags:[\"n1\"],attributes:[{id:\"minecraft:max_health\",base:100}],Health:100f}", "summon minecraft:husk 3 120 -10 {NoAI:1b,Tags:[\"n2\"],attributes:[{id:\"minecraft:max_health\",base:100}],Health:100f}");
        context.waitTicks(20);
        check(health("n1") == 100, "it does not go looking for enemies");
        int before = mastery();
        commands("damage @p 2 minecraft:mob_attack by @e[tag=n1,limit=1]");
        context.waitTicks(30);
        // 1 + 7 from the sword and 6 from the realm; husks wear 2 armour.
        check(health("n1") < 90 && health("n1") > 80 && health("n2") == 100, "whoever hurts its owner is struck, once, and nobody else (" + healths() + ")");
        // A husk with 100 health teaches 23, a quarter of that is 5.
        check(mastery() - before > 3 && mastery() - before < 8, "for a quarter of the practice (" + (mastery() - before) + ")");
        check(back() < 1, "then it is back (" + back() + ")");
        commands("damage @p 2 minecraft:explosion");
        check(health() < full(), "explosions are not its business");
        heal();
        clear();
    }

    /** Loot has to look at the native sword and not at the hand. */
    private void looting() {
        commands("cultivation realm 1", "gamerule mob_drops true", "clear @p", "give @p minecraft:diamond_sword[minecraft:enchantments={\"minecraft:looting\":200}]", "cultivation sword 0");
        place();
        int with = beef();
        commands("clear @p", "give @p minecraft:diamond_sword", "cultivation sword 0", "clear @p", "give @p minecraft:wooden_sword[minecraft:enchantments={\"minecraft:looting\":200}]");
        int without = beef();
        check(with > 30 && without <= 10, "looting on the native sword counts, and the one in the hand does not (" + with + ", " + without + ")");
        commands("clear @p", "gamerule mob_drops false");
    }

    /** What two husks drop, killed with the native sword. */
    private int beef() {
        commands("cultivation mastery 100000");
        for (int i = 0; i < 2; i++) commands("summon minecraft:husk 0 120 " + (-5 - 2 * i) + " {NoAI:1b}");
        context.getInput().lookAt(180, 5);
        context.waitTicks(3);
        press(true);
        context.waitTicks(15);
        press(false);
        context.waitTicks(40);
        int found = server.computeOnServer(s -> {
            int sum = 0;
            for (var entity : s.overworld().getAllEntities()) if (entity instanceof ItemEntity item && item.getItem().is(Items.ROTTEN_FLESH)) sum += item.getItem().getCount();
            var inventory = player(s).getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i).is(Items.ROTTEN_FLESH)) sum += inventory.getItem(i).getCount();
            return sum;
        });
        commands("kill @e[type=!minecraft:player]");
        return found;
    }

    /** Intent multiplies the native sword and nothing else. */
    private void strength() {
        commands("cultivation realm 4", "clear @p", "give @p minecraft:netherite_sword", "cultivation sword 0", "clear @p");
        int[] intent = {0, 200, 1000, 4000, 12000, 24000};
        double[] factor = {1, 1.25, 1.5, 2, 3, 3.5};
        for (int i = 0; i < intent.length; i++) {
            commands("cultivation mastery " + intent[i], "summon minecraft:zombie 0 120 -6 {NoAI:1b,Tags:[\"n1\"],attributes:[{id:\"minecraft:max_health\",base:1000},{id:\"minecraft:armor\",base:0},{id:\"minecraft:knockback_resistance\",base:1}],Health:1000f,equipment:{head:{id:\"minecraft:stone_button\"}}}");
            place();
            context.getInput().lookAt(180, 5);
            context.waitTicks(3);
            press(true);
            for (int t = 0; t < 20 && health("n1") == 1000; t++) context.waitTick();
            float taken = 1000 - health("n1");
            press(false);
            check(Math.abs(taken - 32 * factor[i]) < 0.6, "intent " + intent[i] + " makes it hit for " + 32 * factor[i] + " (" + taken + ")");
            context.waitTicks(20);
            clear();
        }
    }

    // --- looks

    private void looks() {
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        commands("cultivation realm 2");
        for (int devoured : new int[] {0, 3, 10, 25, 50}) {
            commands("cultivation sword " + devoured);
            place();
            context.waitTicks(10);
            context.takeScreenshot("cultivation-native-sword-look-" + devoured + "-back");
            // Across the picture, a few blocks away.
            commands("setblock 5 120 -6 minecraft:stone", "setblock -5 120 -6 minecraft:stone", "fill 5 121 -6 5 123 -6 minecraft:stone", "fill -5 121 -6 -5 123 -6 minecraft:stone");
            context.getInput().lookAt(140, 0);
            press(true);
            context.waitTicks(15);
            context.getInput().lookAt(220, 0);
            context.waitTicks(2);
            context.getInput().lookAt(200, 0);
            context.waitTick();
            context.takeScreenshot("cultivation-native-sword-look-" + devoured + "-flying");
            check(count() == 1, "it flies after " + devoured);
            press(false);
            context.waitTicks(30);
        }
        commands("fill -5 120 -6 5 123 -6 minecraft:air");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    /** Sword flight on the native sword, with nothing in the hand. */
    private void riding() {
        commands("clear @p", "cultivation mastery 1000", "cultivation realm 2", "cultivation sword 25");
        place();
        tap(CultivationClient.ARTS[0]);
        context.waitTicks(10);
        check(server.computeOnServer(s -> SwordFlight.active(player(s))) && count(SwordEntity.Role.MOUNT) == 1 && count() == 0, "it carries its owner, with empty hands, and is not at the back as well");
        check(server.computeOnServer(s -> swords(s, SwordEntity.Role.MOUNT).getFirst().item().is(Items.DIAMOND_SWORD)), "and it is the native sword");
        context.takeScreenshot("cultivation-native-sword-ridden");
        context.getInput().lookAt(180, 0);
        press(true);
        context.waitTicks(10);
        check(count() == 1 && count(SwordEntity.Role.MOUNT) == 1, "steered in flight, an image of it stays under the feet");
        context.takeScreenshot("cultivation-native-sword-ridden-steering");
        press(false);
        context.waitTicks(40);
        check(count() == 0, "and it goes home into the body");
        tap(CultivationClient.ARTS[0]);
        context.waitTicks(40);
        check(!server.computeOnServer(s -> SwordFlight.active(player(s))) && count() == 1, "back on the ground it waits at the back again");
        server.runOnServer(s -> player(s).removeAttached(NativeSwords.SWORD));
        context.waitTicks(3);
        tap(CultivationClient.ARTS[0]);
        check(!server.computeOnServer(s -> SwordFlight.active(player(s))), "without one there has to be a sword in the hand");
        commands("give @p minecraft:iron_sword");
        tap(CultivationClient.ARTS[0]);
        check(server.computeOnServer(s -> SwordFlight.active(player(s))), "as before");
        tap(CultivationClient.ARTS[0]);
        context.waitTicks(20);
    }

    // --- every key of the mod, held for five seconds

    private interface State { boolean on(ServerPlayer player); }

    private void toggle(String what, KeyMapping key, State state) {
        for (boolean wanted : new boolean[] {true, false}) {
            boolean before = server.computeOnServer(s -> state.on(player(s)));
            context.getInput().holdKey(key);
            context.waitTicks(3);
            // A world or a body may take a moment to change.
            for (int i = 0; i < 20 && server.computeOnServer(s -> state.on(player(s))) != wanted; i++) {
                repeat(key);
                context.waitTick();
            }
            boolean steady = true;
            for (int i = 0; i < 100; i++) {
                repeat(key);
                context.waitTick();
                steady &= server.computeOnServer(s -> state.on(player(s))) == wanted;
            }
            context.getInput().releaseKey(key);
            context.waitTicks(4);
            check(before != wanted && steady && server.computeOnServer(s -> state.on(player(s))) == wanted, what + (wanted ? " goes on once" : " goes off once") + ", however long the key is held");
        }
    }

    private static boolean art(ServerPlayer player, int slot) { return (player.getAttachedOrElse(CultivationMod.ACTIVE_ARTS, 0) >> slot & 1) != 0; }

    private void toggles() {
        KeyMapping[] arts = CultivationClient.ARTS;
        commands("clear @p", "give @p minecraft:diamond_sword", "cultivation realm 4", "cultivation mastery 12000");
        toggle("sword flight", arts[0], SwordFlight::active);
        context.waitTicks(20);
        toggle("myriad swords", arts[1], p -> art(p, 1));
        toggle("the sword domain", arts[2], p -> art(p, 2));
        toggle("the grotto", CultivationClient.GROTTO, p -> Grottos.in(p.level()));
    }

    private void spellToggles() {
        KeyMapping[] arts = CultivationClient.ARTS;
        commands("give @p minecraft:diamond_sword", "cultivation path cultivation:spell", "cultivation realm 4", "cultivation energy 200");
        toggle("meditation", CultivationClient.MEDITATE, ServerPlayer::isPassenger);
        toggle("soul walk", arts[SpellArts.SOUL], SoulWalk::away);
        toggle("the giant form", arts[SpellArts.GIANT], p -> art(p, SpellArts.GIANT));
        context.waitTicks(20);
        toggle("sword flight on the spell path", arts[SpellArts.FLIGHT], SwordFlight::active);
    }

    private void bodyToggles() {
        KeyMapping[] arts = CultivationClient.ARTS;
        commands("clear @p", "cultivation path cultivation:body", "cultivation realm 4");
        toggle("the horse stance", CultivationClient.MEDITATE, BodyArts::stands);
        toggle("the golden body", arts[BodyArts.GOLDEN], BodyArts::shining);
        boolean restrained = server.computeOnServer(s -> BodyArts.tempering(player(s)).restrained());
        toggle("holding back", arts[BodyArts.RESTRAINT], p -> BodyArts.tempering(p).restrained() != restrained);
        commands("cultivation path cultivation:soul", "cultivation realm 4", "give @p cultivation:soul_banner", "cultivation souls minecraft:zombie 100", "cultivation souls minecraft:blaze 50", "cultivation mains");
        toggle("the soul wave", arts[SoulArts.WAVE], SoulArts::waving);
        toggle("the war soul", arts[SoulArts.WAR], p -> art(p, SoulArts.WAR));
        // The parade ends by itself after five seconds. Held for ten, it neither stops early nor begins again.
        context.getInput().holdKey(arts[SoulArts.PARADE]);
        context.waitTicks(3);
        int lasted = 0, begun = 0;
        boolean last = false;
        for (int i = 0; i < 200; i++) {
            repeat(arts[SoulArts.PARADE]);
            context.waitTick();
            boolean on = server.computeOnServer(s -> art(player(s), SoulArts.PARADE));
            if (on) lasted++;
            if (on && !last) begun++;
            last = on;
        }
        context.getInput().releaseKey(arts[SoulArts.PARADE]);
        context.waitTicks(4);
        check(lasted > 80 && begun == 1 && !last, "the night parade passes by once, however long the key is held (" + lasted + ", " + begun + ")");
    }

    private void demonToggles() {
        KeyMapping[] arts = CultivationClient.ARTS;
        commands("clear @p", "cultivation path cultivation:demon", "cultivation realm 4", "cultivation avatar", "cultivation mastery 12000", "give @p minecraft:diamond_sword");
        toggle("the demon's descent", arts[DemonArts.DESCENT], p -> art(p, DemonArts.DESCENT));
        server.runOnServer(s -> DemonArts.select(player(s), DemonMove.MYRIAD_SWORDS));
        toggle("borrowed swords", arts[DemonArts.CAST], p -> art(p, DemonArts.MYRIAD_ON));
        toggle("the other body", CultivationClient.SWAP, Avatar::active);
    }

    /** Opened once, and closed by letting go of the next press. */
    private void screenKeys() {
        commands("give @p cultivation:low_storage_bag");
        screenKey("the storage bag", CultivationClient.BAG, StorageBagScreen.class);
        screenKey("the cultivation screen", CultivationClient.MENU, CultivationScreen.class);
        commands("cultivation path cultivation:soul", "clear @p", "give @p cultivation:soul_banner");
        screenKey("the soul banner", CultivationClient.ARTS[SoulArts.BANNER], SoulBannerScreen.class);
    }

    private void screenKey(String what, KeyMapping key, Class<?> screen) {
        for (boolean wanted : new boolean[] {true, false}) {
            context.getInput().holdKey(key);
            context.waitTicks(8);
            boolean steady = true;
            for (int i = 0; i < 100; i++) {
                repeat(key);
                context.waitTick();
                // It only closes on letting go.
                steady &= context.computeOnClient(mc -> screen.isInstance(mc.gui.screen()));
            }
            context.getInput().releaseKey(key);
            context.waitTicks(6);
            check(steady && context.computeOnClient(mc -> screen.isInstance(mc.gui.screen())) == wanted, what + (wanted ? " opens once and stays" : " closes once and stays closed"));
        }
    }

    /** Blows and spells go on while the key is held, and stop with it. */
    private void attacks() {
        commands("clear @p", "cultivation path cultivation:spell", "cultivation realm 4", "cultivation energy 200");
        server.runOnServer(s -> SpellArts.select(player(s), Spell.GOLDEN_NEEDLES));
        repeats("a spell", CultivationClient.ARTS[SpellArts.CAST]);
        commands("cultivation path cultivation:body", "cultivation realm 4");
        repeats("the void-breaking fist", CultivationClient.ARTS[BodyArts.VOID_FIST]);
        repeats("the earthshaker", CultivationClient.ARTS[BodyArts.QUAKE]);
        commands("cultivation alchemist 9", "cultivation path cultivation:pill", "cultivation realm 8", "cultivation elements 100000");
        server.runOnServer(s -> PillArts.select(player(s), CauldronSkill.SONIC));
        repeats("a cauldron skill", CultivationClient.ARTS[PillArts.CAST]);
        commands("cultivation path cultivation:demon", "cultivation realm 4");
        server.runOnServer(s -> DemonArts.select(player(s), DemonMove.BURST));
        repeats("a demon's blow", CultivationClient.ARTS[DemonArts.CAST]);
    }

    private void repeats(String what, KeyMapping key) {
        place();
        // Never dies, however hard it is hit.
        commands("summon minecraft:husk 0 120 -3 {NoAI:1b,Tags:[\"n1\"],active_effects:[{id:\"minecraft:regeneration\",amplifier:0,duration:1}],attributes:[{id:\"minecraft:max_health\",base:1024},{id:\"minecraft:knockback_resistance\",base:1}],Health:1024f}");
        context.getInput().lookAt(180, 10);
        context.waitTicks(3);
        int blows = 0;
        context.getInput().holdKey(key);
        for (int i = 0; i < 60; i++) {
            context.waitTick();
            if (i % 2 == 0) repeat(key);
            if (health("n1") < 1024) {
                blows++;
                server.runOnServer(s -> { for (var entity : s.overworld().getAllEntities()) if (entity.entityTags().contains("n1")) ((LivingEntity) entity).setHealth(1024); });
            }
        }
        context.getInput().releaseKey(key);
        check(blows >= 3, what + " goes on while the key is held (" + blows + " hits)");
        context.waitTicks(40);
        clear();
    }

    // --- shorthands

    private static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }

    private void commands(String... commands) {
        for (String command : commands) server.runCommand(command.startsWith("cultivation ") ? "execute as @p at @s run " + command : command);
        context.waitTicks(2);
    }

    private void tap(KeyMapping key) {
        context.getInput().pressKey(key);
        context.waitTicks(4);
    }

    /** At the player's chest, from the skeleton. */
    private void shoot(String kind) {
        server.runOnServer(s -> {
            var level = s.overworld();
            LivingEntity shooter = null;
            for (var entity : level.getAllEntities()) if (entity.entityTags().contains("n1")) shooter = (LivingEntity) entity;
            var from = new Vec3(0.5, 121.2, -10);
            net.minecraft.world.entity.projectile.Projectile shot = switch (kind) {
                case "arrow" -> new Arrow(level, shooter, new ItemStack(Items.ARROW), null);
                case "trident" -> new ThrownTrident(level, shooter, new ItemStack(Items.TRIDENT));
                default -> new SmallFireball(level, shooter, new Vec3(0, 0, 1));
            };
            shot.setPos(from);
            shot.setDeltaMovement(0, 0.05, 1.5);
            level.addFreshEntity(shot);
        });
        context.waitTicks(20);
    }

    private int shots() { return server.computeOnServer(s -> s.overworld().getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, player(s).getBoundingBox().inflate(20)).size()); }
    private float health() { return server.computeOnServer(s -> player(s).getHealth()); }
    private float full() { return server.computeOnServer(s -> player(s).getMaxHealth()); }
    private int mastery() { return server.computeOnServer(s -> Cultivations.progress(player(s)).mastery()); }
    private void heal() {
        server.runOnServer(s -> {
            player(s).clearFire();
            player(s).setHealth(player(s).getMaxHealth());
        });
        context.waitTicks(12);
    }

    /** How far the sword is from its place at the back. */
    private double back() {
        return server.computeOnServer(s -> swords(s).stream().findFirst().map(e -> e.position().distanceTo(player(s).position().add(0, 1.25, 0))).orElse(999.0));
    }

    private static ItemStack kept(MinecraftServer s) { return NativeSwords.sword(player(s)); }
    private ItemStack kept() { return server.computeOnServer(s -> kept(s).copy()); }
    private ItemStack food() { return server.computeOnServer(s -> ((NativeSwordMenu) player(s).containerMenu).food().copy()); }
    private int swordsCarried() {
        return server.computeOnServer(s -> {
            int sum = 0;
            var inventory = player(s).getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i).is(ItemTags.SWORDS)) sum++;
            return sum;
        });
    }
    private int dropped() { return server.computeOnServer(s -> { int sum = 0; for (var entity : s.overworld().getAllEntities()) if (entity instanceof ItemEntity item && item.getItem().is(ItemTags.SWORDS)) sum++; return sum; }); }

    private void press(boolean down) {
        if (down) context.getInput().holdKey(KEY);
        else context.getInput().releaseKey(KEY);
        context.waitTicks(3);
    }

    /** What the system sends while a key is held; the test input only sends the first press. */
    private void repeat() { repeat(KEY); }
    private void repeat(KeyMapping key) {
        context.runOnClient(mc -> mc.keyboardHandler.keyPress(mc.getWindow().handle(), -1, new KeyEvent(key.getDefaultKey().getValue(), 0, 0)));
    }

    private void place() {
        commands("execute in minecraft:overworld run tp @p 0 120 0 180 0");
        context.waitTicks(5);
    }

    /** Three husks, one behind the other. */
    private void row() {
        for (int i = 1; i <= 3; i++) commands("summon minecraft:husk 0 120 " + (-3 - 3 * i) + " {NoAI:1b,Tags:[\"n" + i + "\"],attributes:[{id:\"minecraft:max_health\",base:100},{id:\"minecraft:knockback_resistance\",base:1}],Health:100f}");
        place();
        context.getInput().lookAt(180, 5);
        context.waitTicks(5);
    }

    private void clear() {
        commands("kill @e[type=!minecraft:player]");
        context.waitTicks(25);
    }

    private static List<SwordEntity> swords(MinecraftServer s) { return swords(s, SwordEntity.Role.NATIVE); }
    private static List<SwordEntity> swords(MinecraftServer s, SwordEntity.Role role) {
        var found = new ArrayList<SwordEntity>();
        for (var level : s.getAllLevels()) found.addAll(level.getEntities(CultivationMod.FLYING_SWORD, e -> !e.isRemoved() && e.role() == role));
        return found;
    }

    private int count(SwordEntity.Role role) { return server.computeOnServer(s -> swords(s, role).size()); }
    private int count() { return server.computeOnServer(s -> swords(s).size()); }
    private int id() { return server.computeOnServer(s -> swords(s).stream().findFirst().map(Entity::getId).orElse(-1)); }
    private Vec3 sword() { return server.computeOnServer(s -> swords(s).stream().findFirst().map(Entity::position).orElse(null)); }

    /** How far the sword is from the place that many blocks along the view. */
    private double off(double range) {
        return server.computeOnServer(s -> swords(s).stream().findFirst().map(e -> e.position().distanceTo(player(s).getEyePosition().add(player(s).getViewVector(1).scale(range)))).orElse(999.0));
    }

    private float health(String tag) {
        return server.computeOnServer(s -> {
            for (var entity : s.overworld().getAllEntities()) if (entity instanceof LivingEntity living && living.isAlive() && living.entityTags().contains(tag)) return living.getHealth();
            return 0f;
        });
    }

    /** Its health may rise in between: kills of its owner give it levels. */
    private boolean unhurt() { return server.computeOnServer(s -> Pets.body(player(s)).getHealth() == Pets.body(player(s)).getMaxHealth()); }

    private String healths() { return health("n1") + ", " + health("n2") + ", " + health("n3"); }
}
