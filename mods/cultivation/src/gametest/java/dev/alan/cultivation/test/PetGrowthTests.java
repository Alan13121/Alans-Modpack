package dev.alan.cultivation.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.pet.PetContent;
import dev.alan.cultivation.pet.PetLevel;
import dev.alan.cultivation.pet.PetOrder;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.pet.SpiritPet;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What pets learn as they grow: flying, eating, looking after their owner, stronger moves and the form of a king. */
final class PetGrowthTests {
    private final PetTests t;
    private final ClientGameTestContext context;

    PetGrowthTests(PetTests tests) {
        t = tests;
        context = tests.context;
    }

    private static ServerPlayer player(MinecraftServer s) { return PetTests.player(s); }
    private <T> T ask(Function<MinecraftServer, T> question) { return t.server.computeOnServer(question::apply); }
    private void check(boolean ok, String what) { t.check(ok, what); }

    // --- treading on air

    private boolean flies() { return context.computeOnClient(mc -> mc.player.getVehicle() instanceof SpiritPet pet && pet.flying()); }
    private boolean serverFlies() { return ask(s -> Pets.body(player(s)) != null && Pets.body(player(s)).flying()); }

    private void twice() {
        context.getInput().holdKeyFor(o -> o.keyJump, 2);
        context.waitTicks(2);
        context.getInput().holdKeyFor(o -> o.keyJump, 2);
        context.waitTicks(3);
    }

    private void up(int ticks) {
        context.getInput().holdKeyFor(o -> o.keyJump, ticks);
        context.waitTicks(12);
    }

    /** Blocks per second once it has gathered speed, which takes much longer than on the ground. */
    private double cruise(boolean sprint) {
        var input = context.getInput();
        input.holdKey(o -> o.keyUp);
        if (sprint) input.holdKey(o -> o.keySprint);
        context.waitTicks(45);
        Vec3 from = t.pet();
        context.waitTicks(10);
        double way = t.pet().subtract(from).horizontalDistance() * 2;
        input.releaseKey(o -> o.keyUp);
        if (sprint) input.releaseKey(o -> o.keySprint);
        context.waitTicks(10);
        return way;
    }

    void fly() {
        var input = context.getInput();
        t.place(0.5, 120, 8.5);
        t.giveLevel(BeastKind.GOLDREND_WOLF, 40);
        t.mount();
        twice();
        check(!flies() && !serverFlies(), "a pet of level 40 cannot fly");
        context.waitTicks(20);
        for (BeastKind kind : BeastKind.values()) {
            t.place(0.5, 120, 20.5);
            t.mount(kind, 5);
            twice();
            check(flies() && serverFlies(), "jumping twice makes a " + kind.key() + " fly");
            up(8);
            Vec3 high = t.pet();
            context.waitTicks(30);
            check(high.y > 124 && Math.abs(t.pet().y - high.y) < 0.05 && t.pet().distanceTo(t.seen()) < 0.3, "jump rises, and it stays up there (" + high + ", " + t.pet() + ")");
            input.lookAt(180, 0);
            double pace = cruise(false);
            check(Math.abs(pace - 21.8) < 1, "it flies as fast as a sword (" + pace + ")");
            input.lookAt(0, 0);
            double sprint = cruise(true);
            check(Math.abs(sprint - 43.6) < 2, "and sprints twice as fast (" + sprint + ")");
            input.holdKeyFor(o -> o.keyShift, 4);
            context.waitTicks(10);
            check(t.riding() && flies() && t.pet().y < high.y - 1, "sneaking sinks and does not get off (" + t.pet() + ")");
            if (kind == BeastKind.GOLDREND_WOLF) context.takeScreenshot("pet-fly");
            double before = t.pet().y;
            twice();
            context.waitTicks(4);
            check(!flies() && !serverFlies() && t.pet().y < before, "jumping twice again ends it (" + before + ", " + t.pet().y + ")");
            context.waitTicks(40);
        }
    }

    void land() {
        var input = context.getInput();
        // Down to the ground with the sneak key.
        t.place(0.5, 120, 0.5);
        t.mount(BeastKind.MOUNTAIN_BEAR, 5);
        twice();
        up(5);
        input.holdKey(o -> o.keyShift);
        for (int i = 0; i < 40 && t.riding(); i++) context.waitTick();
        input.releaseKey(o -> o.keyShift);
        context.waitTicks(5);
        check(!t.riding() && Math.abs(t.me().y - 120) < 0.2, "sneaking all the way down lands, and then gets off (" + t.me() + ")");
        t.mount();
        twice();
        up(5);
        input.holdKeyFor(o -> o.keyShift, 1);
        for (int i = 0; i < 80 && flies(); i++) {
            input.holdKeyFor(o -> o.keyShift, 1);
            context.waitTicks(1);
        }
        check(!flies() && t.pet().y < 120.1, "landing ends the flight (" + t.pet() + ")");
        keys();
        leaving();
    }

    /** The jump key keeps what else it is good for. */
    private void keys() {
        var input = context.getInput();
        t.place(0.5, 120, 8.5);
        t.mount(BeastKind.FLAME_FOX, 5);
        input.holdKey(o -> o.keyJump);
        context.waitTicks(25);
        double y = t.pet().y;
        context.waitTicks(5);
        double glide = (y - t.pet().y) / 5;
        input.releaseKey(o -> o.keyJump);
        check(!flies() && glide > 0.05 && glide < 0.13, "a fox still glides while jump is held (" + glide + ")");
        t.commands("fill -6 120 -10 6 131 -10 minecraft:stone");
        t.place(0.5, 120, -4);
        t.mount(BeastKind.VINE_SPIDER, 5);
        input.lookAt(180, 0);
        input.holdKeyFor(o -> o.keyUp, 24);
        context.waitTicks(5);
        Vec3 held = t.pet();
        input.holdKeyFor(o -> o.keyJump, 2);
        context.waitTicks(20);
        check(held.y > 121.5 && !flies() && t.pet().y < held.y - 1, "one press still lets a spider go of the wall (" + held + ", " + t.pet() + ")");
        t.commands("fill -6 120 -10 6 131 -10 minecraft:air");
        t.commands("fill 8 110 -20 24 119 20 minecraft:stone", "fill 9 111 -19 23 119 19 minecraft:water");
        t.commands("tp @p 16 114 10 180 0");
        context.waitTicks(5);
        t.mount(BeastKind.DARKWATER_TURTLE, 5);
        twice();
        check(!flies(), "a turtle does not fly in the water");
        double deep = t.pet().y;
        input.holdKeyFor(o -> o.keyJump, 6);
        check(t.pet().y > deep + 1, "jump still brings it up (" + deep + ", " + t.pet().y + ")");
        t.place(0.5, 120, 0.5);
        t.mount(BeastKind.DARKWATER_TURTLE, 5);
        twice();
        up(3);
        input.lookAt(-90, 0);
        input.holdKeyFor(o -> o.keyUp, 14);
        context.waitTicks(12);
        input.holdKeyFor(o -> o.keyShift, 14);
        context.waitTicks(5);
        check(!flies() && !serverFlies() && ask(s -> Pets.body(player(s)) != null && Pets.body(player(s)).isInWater()), "diving into it ends its flight (" + t.pet() + ")");
        t.commands("fill 8 110 -20 24 119 20 minecraft:grass_block");
    }

    private void leaving() {
        for (boolean dies : new boolean[] {false, true}) {
            t.place(0.5, 120, 0.5);
            t.mount(BeastKind.GOLDREND_WOLF, 5);
            twice();
            up(30);
            float before = t.health();
            double y = t.me().y;
            if (dies) t.server.runOnServer(s -> Pets.body(player(s)).hurtServer(s.overworld(), s.overworld().damageSources().magic(), 100000));
            else t.tap();
            context.waitTicks(5);
            check(y > 132 && t.bodies() == 0 && !t.riding(), (dies ? "a pet that falls in flight" : "a pet called back in flight") + " is gone (" + y + ")");
            context.waitTicks(90);
            check(t.me().y < 121 && t.health() == before, "and its rider lands unhurt (" + t.me() + ", " + t.health() + ")");
        }
        t.place(0.5, 120, 0.5);
        t.mount(BeastKind.GOLDREND_WOLF, 5);
        twice();
        up(12);
        t.commands("tp @p 10 140 10");
        context.waitTicks(60);
        check(t.riding() && t.pet().distanceTo(t.seen()) < 0.3, "carried off in flight one stays in the saddle (" + t.pet() + ")");
    }

    // --- food and experience

    private String core(String element, int grade) { return "cultivation:inner_core[cultivation:core_element=" + element + ",cultivation:core_grade=" + grade + "]"; }

    /** Called, standing still two blocks in front of the player, who looks at it. */
    private void inFront() {
        t.place(0.5, 120, 0.5);
        if (t.bodies() == 0) t.order(PetOrder.CALL);
        t.server.runOnServer(s -> {
            Pets.body(player(s)).setNoAi(true);
            Pets.body(player(s)).teleportTo(0.5, 120, -1.7);
        });
        context.waitTicks(4);
        context.getInput().lookAt(180, 30);
        context.waitTicks(2);
    }

    void grow() {
        eating();
        experience();
        evolving();
    }

    private void eating() {
        t.commands("cultivation path cultivation:sword");
        t.give(BeastKind.GOLDREND_WOLF, 1);
        inFront();
        t.hold(core("fire", 1) + " 2");
        t.server.runOnServer(s -> Pets.body(player(s)).setHealth(10));
        t.click();
        check(t.favourite().level() == 2 && t.favourite().experience() == 0 && t.carriedCores() == 1 && !t.riding(), "a click feeds one core, and does not mount (" + t.favourite() + ")");
        check(ask(s -> Pets.body(player(s)).getHealth()) >= 14 && ask(s -> Pets.body(player(s)).getHealth()) < 16 && ask(s -> Pets.body(player(s)).getMaxHealth()) == 34, "the new level adds its health and no more (" + ask(s -> Pets.body(player(s)).getHealth()) + ")");
        t.hold(core("metal", 1));
        int cultivation = ask(s -> Cultivations.progress(player(s)).cultivation());
        var input = context.getInput();
        input.holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(40);
        check(t.favourite().level() == 4 && !t.riding() && t.carriedCores() == 0, "one of its own element counts twice, and the held button does not mount afterwards (" + t.favourite() + ")");
        input.releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(12);
        t.click();
        check(t.riding(), "a new click does");
        t.server.runOnServer(s -> Pets.dismount(player(s)));
        context.waitTicks(3);
        inFront();
        t.hold(core("wood", 2) + " 5");
        input.holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(6);
        int left = t.carriedCores();
        input.lookAt(180, -80);
        context.waitTicks(40);
        input.releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        check(left < 5 && t.carriedCores() == left && ask(s -> Cultivations.progress(player(s)).cultivation()) == cultivation, "looking away while the button is held swallows nothing (" + left + ", " + t.carriedCores() + ")");
        // The other hand, with something else in the main one.
        t.give(BeastKind.GOLDREND_WOLF, 1);
        inFront();
        t.hold("minecraft:stick");
        t.commands("item replace entity @p weapon.offhand with " + core("metal", 1));
        context.waitTicks(3);
        t.click();
        check(t.favourite().level() == 3 && !t.riding() && t.carriedCores() == 0, "a core in the other hand feeds as well (" + t.favourite() + ")");
        // All at once, up to the last level.
        t.give(BeastKind.GOLDREND_WOLF, 1);
        inFront();
        t.hold(core("metal", 5) + " 30");
        input.holdKey(o -> o.keyShift);
        context.waitTicks(3);
        t.click();
        input.releaseKey(o -> o.keyShift);
        check(t.favourite().level() == 50 && t.favourite().experience() == 0 && t.carriedCores() == 22, "sneaking feeds as many as it needs: eight of thirty (" + t.favourite() + ", " + t.carriedCores() + ")");
        context.waitTicks(12);
        t.click();
        check(t.carriedCores() == 22 && !t.riding() && ask(s -> Cultivations.progress(player(s)).cultivation()) == cultivation, "at the last level it takes none, and neither does its owner (" + t.carriedCores() + ")");
        // From the list, at rest and after a fall.
        t.give(BeastKind.FLAME_FOX, 1);
        t.hold(core("fire", 2) + " 3");
        t.server.runOnServer(s -> Pets.order(player(s), PetOrder.FEED, PetTests.favourite(s).id(), "fire:2"));
        context.waitTicks(2);
        check(t.favourite().level() == 7 && t.carriedCores() == 2 && t.bodies() == 0, "the list feeds one at rest (" + t.favourite() + ")");
        t.server.runOnServer(s -> player(s).setAttached(PetContent.ROSTER, Pets.roster(player(s)).update(PetTests.favourite(s).id(), dev.alan.cultivation.pet.Pet::fall)));
        t.server.runOnServer(s -> Pets.order(player(s), PetOrder.FEED, PetTests.favourite(s).id(), "fire:2:all"));
        check(t.favourite().level() == 7 && t.carriedCores() == 2, "but not while it recovers");
        t.server.runOnServer(s -> player(s).setAttached(PetContent.ROSTER, Pets.roster(player(s)).update(PetTests.favourite(s).id(), p -> new dev.alan.cultivation.pet.Pet(p.id(), p.kind(), p.name(), p.level(), p.experience(), 5, false, false, 0, p.borrowed()))));
        t.server.runOnServer(s -> Pets.order(player(s), PetOrder.FEED, PetTests.favourite(s).id(), "fire:2:all"));
        context.waitTicks(2);
        check(t.favourite().level() == 13 && t.carriedCores() == 0 && t.favourite().health() == 86, "and all of them once it is back; a new grade heals it (" + t.favourite() + ")");
        // With the mouse.
        t.commands("give @p " + core("fire", 2) + " 4");
        context.getInput().holdKeyFor(dev.alan.cultivation.client.CultivationClient.PET, 14);
        context.waitTicks(3);
        context.clickScreenButton("cultivation.pet.feed");
        context.waitTicks(3);
        double[] at = context.computeOnClient(mc -> new double[] {((mc.getWindow().getGuiScaledWidth() - 404) / 2 + 166 + 8) * mc.getWindow().getGuiScale(), (Math.max(2, (mc.getWindow().getGuiScaledHeight() - 234) / 2) + 98 + 14 + 8) * mc.getWindow().getGuiScale()});
        input.setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
        check(t.carriedCores() == 3 && t.favourite().experience() > 0, "a click in the list feeds one (" + t.carriedCores() + ", " + t.favourite() + ")");
        context.setScreen(() -> null);
        t.commands("clear @p", "cultivation reset");
        context.waitTicks(3);
    }

    private int xp() {
        var pet = t.favourite();
        int sum = pet.experience();
        for (int level = 1; level < pet.level(); level++) sum += PetLevel.need(level);
        return sum;
    }

    private void experience() {
        t.give(BeastKind.MOUNTAIN_BEAR, 1);
        t.place(0.5, 120, 8.5);
        t.order(PetOrder.CALL);
        t.server.runOnServer(s -> Pets.body(player(s)).setNoAi(true));
        Function<MinecraftServer, DamageSource> me = s -> s.overworld().damageSources().playerAttack(player(s));
        t.summon("minecraft:husk", 0.5, 2.5, "NoAI:1b");
        t.strike(me, 1000);
        check(xp() == 10, "what its owner defeats gives half its health (" + xp() + ")");
        t.summon("minecraft:cow", 0.5, 2.5, "NoAI:1b");
        t.strike(me, 1000);
        check(xp() == 10, "a cow gives nothing");
        t.summon("minecraft:husk", 0.5, 2.5, "NoAI:1b");
        t.strike(s -> s.overworld().damageSources().mobAttack(Pets.body(player(s))), 1000);
        check(xp() == 20, "what it defeats itself counts (" + xp() + ")");
        t.summon("minecraft:husk", 0.5, 2.5, "NoAI:1b");
        t.strike(s -> {
            var dog = new net.minecraft.world.entity.animal.wolf.Wolf(EntityTypes.WOLF, s.overworld());
            dog.tame(player(s));
            return s.overworld().damageSources().mobAttack(dog);
        }, 1000);
        check(xp() == 30, "and what a summon does (" + xp() + ")");
        t.summon("minecraft:husk", 0.5, 2.5, "NoAI:1b");
        t.strike(s -> s.overworld().damageSources().fall(), 1000);
        check(xp() == 30, "an accident does not (" + xp() + ")");
        t.mount();
        t.summon("minecraft:husk", 0.5, 2.5, "NoAI:1b");
        t.strike(me, 1000);
        check(xp() == 40, "ridden it learns as well (" + xp() + ")");
        t.order(PetOrder.CALL);
        t.summon("minecraft:husk", 0.5, 2.5, "NoAI:1b");
        t.strike(me, 1000);
        check(xp() == 40, "at rest it does not (" + xp() + ")");
        t.clear();
    }

    private double scale() { return ask(s -> Pets.body(player(s)).getAttributeValue(Attributes.SCALE)); }

    private void evolving() {
        t.giveLevel(BeastKind.GOLDREND_WOLF, 20);
        inFront();
        t.server.runOnServer(s -> Pets.body(player(s)).setHealth(5));
        check(scale() == 1.2, "level 20 is still the second grade (" + scale() + ")");
        t.hold(core("metal", 2) + " 2");
        t.click();
        context.waitTicks(4);
        context.takeScreenshot("pet-evolving");
        check(t.favourite().level() == 21 && scale() == 1.4 && ask(s -> Pets.body(player(s)).getHealth()) == 150, "with the third grade it grows and is healed (" + scale() + ", " + t.favourite() + ")");
        context.waitTicks(45);
        t.commands("clear @p");
        // A king needs room.
        t.giveLevel(BeastKind.MOUNTAIN_BEAR, 49);
        t.place(0.5, 120, 0.5);
        t.commands("fill -5 120 -5 5 124 5 minecraft:stone hollow", "fill -4 120 -4 4 122 4 minecraft:air", "fill -5 123 -5 5 123 5 minecraft:glass");
        t.order(PetOrder.CALL);
        t.server.runOnServer(s -> {
            Pets.body(player(s)).setNoAi(true);
            Pets.body(player(s)).teleportTo(0.5, 120, -1.5);
        });
        t.commands("give @p " + core("earth", 5));
        t.server.runOnServer(s -> Pets.order(player(s), PetOrder.FEED, PetTests.favourite(s).id(), "earth:5"));
        context.waitTicks(25);
        check(t.favourite().level() == 50 && scale() == 2, "under a low ceiling a king keeps its size (" + scale() + ")");
        t.commands("fill -5 120 -5 5 124 5 minecraft:air");
        context.waitTicks(15);
        check(scale() == PetLevel.KING_SCALE, "and grows once there is room (" + scale() + ")");
        t.order(PetOrder.CALL);
    }

    // --- looking after its owner

    private float loses(Function<MinecraftServer, DamageSource> source, float amount) {
        return ask(s -> {
            var player = player(s);
            player.setHealth(player.getMaxHealth());
            player.damageCooldownTime = 0;
            player.hurtServer(player.level(), source.apply(s), amount);
            float lost = player.getMaxHealth() - player.getHealth();
            player.setHealth(player.getMaxHealth());
            return lost;
        });
    }

    private void with(BeastKind kind, int grade) {
        t.give(kind, grade);
        t.place(0.5, 120, 8.5);
        t.order(PetOrder.CALL);
        t.server.runOnServer(s -> {
            Pets.body(player(s)).setNoAi(true);
            Pets.body(player(s)).teleportTo(4.5, 120, 8.5);
        });
        context.waitTicks(3);
    }

    /** What a full blow with this in the hand takes off a cow. */
    private float blow(String weapon) {
        t.hold(weapon);
        context.waitTicks(25);
        t.summon("minecraft:cow", 0.5, 6.5, "NoAI:1b");
        t.server.runOnServer(s -> {
            PetTests.foe(s).getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
            PetTests.foe(s).setHealth(500);
            player(s).attack(PetTests.foe(s));
        });
        float lost = 500 - t.left();
        t.clear();
        return lost;
    }

    void guard() {
        with(BeastKind.GOLDREND_WOLF, 1);
        float sword = blow("minecraft:iron_sword"), fist = blow("minecraft:air"), whip = blow("cultivation:god_whip");
        with(BeastKind.GOLDREND_WOLF, 2);
        float sharper = blow("minecraft:iron_sword"), harder = blow("minecraft:air"), longer = blow("cultivation:god_whip");
        check(Math.abs(sharper / sword - 1.15) < 0.01 && Math.abs(harder / fist - 1.15) < 0.01 && Math.abs(longer / whip - 1.15) < 0.01, "a wolf of the second grade adds 15% to a sword, a fist and a whip (" + sword + " to " + sharper + ", " + fist + " to " + harder + ", " + whip + " to " + longer + ")");
        t.hold("minecraft:air");
        t.summon("minecraft:cow", 0.5, 6.5, "NoAI:1b");
        t.strike(s -> s.overworld().damageSources().playerAttack(player(s)), 4);
        check(t.left() == 6, "but nothing to spells and flying swords (" + t.left() + ")");
        t.clear();

        Function<MinecraftServer, Boolean> slowed = s -> PetTests.foe(s).hasEffect(MobEffects.SLOWNESS) && PetTests.foe(s).getEffect(MobEffects.SLOWNESS).getAmplifier() == 1;
        for (int grade : new int[] {1, 2}) {
            with(BeastKind.VINE_SPIDER, grade);
            t.summon("minecraft:cow", 0.5, 2.5, "NoAI:1b");
            t.strike(s -> s.overworld().damageSources().indirectMagic(player(s), player(s)), 1);
            check(ask(slowed) == (grade == 2), "a spider of grade " + grade + (grade == 2 ? " slows down" : " does not slow down") + " what its owner hurts");
            context.waitTicks(45);
            check(!ask(slowed), "for two seconds only");
            t.strike(s -> s.overworld().damageSources().fall(), 1);
            check(!ask(slowed), "and nothing else");
            t.clear();
        }

        Function<MinecraftServer, DamageSource> husk = s -> s.overworld().damageSources().mobAttack(PetTests.foe(s));
        for (int grade : new int[] {1, 2}) {
            with(BeastKind.DARKWATER_TURTLE, grade);
            t.summon("minecraft:husk", 0.5, -20.5, "NoAI:1b");
            float before = ask(s -> Pets.body(player(s)).getHealth()), whole = loses(s -> s.overworld().damageSources().magic(), 10), mine = loses(husk, 10), now = ask(s -> Pets.body(player(s)).getHealth());
            float scaled = grade == 1 ? mine : 10;
            check(grade == 1 ? mine == 10 && now == before : Math.abs(mine - 7) < 0.01 && Math.abs(before - now - 3) < 0.01, "a turtle of grade " + grade + " takes " + (before - now) + " of 10 from an enemy, " + mine + " is left");
            check(whole == 10 && loses(s -> s.overworld().damageSources().lightningBolt(), 10) >= 10 && loses(s -> s.overworld().damageSources().fall(), 10) == 10 && ask(s -> Pets.body(player(s)).getHealth()) == now, "but nothing of falls, magic and lightning");
            if (grade == 2) {
                t.server.runOnServer(s -> Pets.body(player(s)).setHealth(1));
                loses(husk, 10);
                context.waitTicks(3);
                check(t.bodies() == 0 && t.favourite().fallen() && loses(husk, 10) == 10, "once it has fallen everything is one's own again");
            }
            t.clear();
        }

        for (int grade : new int[] {1, 2}) {
            with(BeastKind.FLAME_FOX, grade);
            check((loses(s -> s.overworld().damageSources().lava(), 4) == 0) == (grade == 2) && (loses(s -> s.overworld().damageSources().onFire(), 1) == 0) == (grade == 2), "with a fox of grade " + grade + (grade == 2 ? " fire and lava do nothing" : " one burns"));
            if (grade != 2) continue;
            t.commands("fill -2 119 6 2 119 10 minecraft:lava", "fill -2 118 6 2 118 10 minecraft:stone");
            float before = t.health();
            context.waitTicks(40);
            check(t.health() == before && !ask(s -> player(s).isOnFire()), "one can stand in lava (" + t.health() + ")");
            t.commands("fill -2 119 6 2 119 10 minecraft:grass_block");
        }

        t.commands("effect give @p minecraft:resistance infinite 4 true");
        for (int grade : new int[] {1, 2}) {
            with(BeastKind.MOUNTAIN_BEAR, grade);
            Vec3 from = t.me();
            t.server.runOnServer(s -> player(s).level().explode(null, 0.5, 120.2, 7.5, 2, Level.ExplosionInteraction.NONE));
            context.waitTicks(15);
            double blast = t.me().distanceTo(from);
            t.place(0.5, 120, 8.5);
            from = t.me();
            t.summon("minecraft:husk", 0.5, 6.5, "NoAI:1b");
            t.server.runOnServer(s -> {
                player(s).damageCooldownTime = 0;
                player(s).knockback(1.5, 0, -1, husk.apply(s), 1);
                player(s).syncVelocity = true;
            });
            context.waitTicks(15);
            double hit = t.me().distanceTo(from);
            check(grade == 2 ? blast < 0.05 && hit < 0.05 : blast > 0.3 && hit > 0.3, "with a bear of grade " + grade + " a blast moves one by " + blast + " and a blow by " + hit);
            t.clear();
        }
        t.order(PetOrder.CALL);
        context.waitTicks(2);
        check(ask(s -> player(s).getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)) == 0, "at rest it holds nobody any more");
        t.commands("effect clear @p");
    }

    // --- stronger moves

    /** More targets than {@link PetTests#foe} knows, all with a lot of health. */
    private void dummy(String tag, double x, double y, double z) {
        t.commands("summon minecraft:husk " + x + " " + y + " " + z + " {Tags:[\"foe\",\"" + tag + "\"],NoAI:1b,NoGravity:1b,PersistenceRequired:1b,attributes:[{id:\"minecraft:max_health\",base:1000.0},{id:\"minecraft:armor\",base:0.0}],Health:1000f}");
        context.waitTicks(1);
    }
    private static LivingEntity find(MinecraftServer s, String tag) {
        for (var entity : s.overworld().getAllEntities()) if (entity instanceof LivingEntity living && living.entityTags().contains(tag)) return living;
        throw new AssertionError(tag);
    }
    private float lost(String tag) { return ask(s -> 1000 - find(s, tag).getHealth()); }
    private boolean bound(String tag) { return ask(s -> find(s, tag).getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(CultivationMod.id("bound"))); }
    private void aim(String tag) { t.server.runOnServer(s -> { player(s).setLastHurtMob(find(s, tag)); }); }
    private boolean readying() { return ask(s -> Pets.body(player(s)) != null && Pets.body(player(s)).readying()); }

    /** Lets it make one move at the first target, and waits until all of it is over. */
    private void once() {
        for (int i = 0; i < 100 && !readying(); i++) {
            aim("first");
            context.waitTick();
        }
        for (int i = 0; i < 95; i++) {
            if (i % 40 == 0) aim("first");
            context.waitTick();
        }
    }

    void moves() {
        double share = 0;
        for (int grade : new int[] {2, 3}) {
            boolean honed = grade == 3;
            double attack = PetLevel.attack(PetLevel.first(grade));
            String with = " of grade " + grade;
            // In the saddle, where it does nothing but its move.
            t.place(0.5, 120, 8.5);
            t.mount(BeastKind.GOLDREND_WOLF, grade);
            dummy("first", 0.5, 120, 6);
            once();
            double hits = lost("first") / attack;
            check(Math.abs(hits - (honed ? 7.25 : 4.25)) < 0.1, "a wolf" + with + " strikes for " + hits + " times its attack");
            t.clear();
            t.mount(BeastKind.FLAME_FOX, grade);
            dummy("first", 0.5, 120, 0.5);
            once();
            hits = lost("first") / attack;
            check(Math.abs(hits - (honed ? 6 : 3)) < 0.1, "a fox" + with + " hits with " + hits + " flames");
            t.clear();
            t.mount(BeastKind.VINE_SPIDER, grade);
            dummy("first", 0.5, 120, 2.5);
            dummy("near", 3.5, 120, 1.5);
            dummy("far", 6.5, 120, 2.5);
            for (int i = 0; i < 160 && !bound("first"); i++) {
                aim("first");
                context.waitTick();
            }
            check(bound("first") && bound("near") == honed && !bound("far"), "a spider" + with + " ties down " + (honed ? "whoever stands close as well" : "one only"));
            t.clear();
            t.mount(BeastKind.DARKWATER_TURTLE, grade);
            dummy("first", 0.5, 120, 4.5);
            dummy("behind", 0.5, 120, 13.5);
            dummy("side", 5.5, 120, 8.5);
            once();
            check(lost("first") > 0 && lost("behind") > 0 == honed && lost("side") > 0 == honed, "the wave of a turtle" + with + " runs " + (honed ? "all around" : "ahead") + " (" + lost("first") + ", " + lost("behind") + ", " + lost("side") + ")");
            check(Math.abs(lost("first") - attack * 1.25) < 0.1, "and strikes everyone once (" + lost("first") + ")");
            t.clear();
            t.mount(BeastKind.MOUNTAIN_BEAR, grade);
            dummy("first", 0.5, 120, 1.5);
            dummy("left", 0.5 - 7 * Math.sin(0.45), 120, 8.5 - 7 * Math.cos(0.45));
            dummy("right", 0.5 + 7 * Math.sin(0.45), 120, 8.5 - 7 * Math.cos(0.45));
            once();
            check(Math.abs(lost("first") - attack * 1.5) < 0.1 && lost("left") > 0 == honed && lost("right") > 0 == honed, "a bear" + with + " raises " + (honed ? "three rows" : "one row") + " of spikes (" + lost("first") + ", " + lost("left") + ", " + lost("right") + ")");
            t.clear();
        }
    }

    void sky() {
        rests();
        aloft();
    }

    /** Ticks from the end of one move to the start of the next. */
    private void rests() {
        for (int grade : new int[] {3, 4}) {
            t.place(0.5, 120, 8.5);
            t.mount(BeastKind.FLAME_FOX, grade);
            dummy("first", 0.5, 120, 0.5);
            List<Integer> starts = new ArrayList<>();
            boolean before = false;
            int from = ask(MinecraftServer::getTickCount);
            for (int i = 0; i < 600 && starts.size() < 4; i++) {
                aim("first");
                boolean now = readying();
                if (now && !before) starts.add(ask(MinecraftServer::getTickCount) - from);
                before = now;
                context.waitTick();
            }
            // A honed move of a fox takes 43 ticks. Its flag stays up for all of them.
            int low = 999, high = 0;
            for (int i = 1; i < starts.size(); i++) {
                low = Math.min(low, starts.get(i) - starts.get(i - 1) - 43);
                high = Math.max(high, starts.get(i) - starts.get(i - 1) - 43);
            }
            check(starts.size() == 4 && (grade == 3 ? low > 95 && high < 146 : low > 46 && high < 76), "between two moves of grade " + grade + " lie " + low + " to " + high + " ticks (" + starts + ")");
            t.clear();
        }
    }

    /** What its moves do from up in the air. */
    private void aloft() {
        for (BeastKind kind : BeastKind.values()) {
            double attack = PetLevel.attack(41);
            t.place(0.5, 120, 8.5);
            t.mount(kind, 5);
            twice();
            up(4);
            check(flies() && t.pet().y > 122, "a " + kind.key() + " is up in the air (" + t.pet() + ")");
            boolean near = kind == BeastKind.GOLDREND_WOLF;
            dummy("first", 0.5, near ? 123 : 120, near ? 6 : 4.5);
            once();
            check(lost("first") >= attack * (kind == BeastKind.VINE_SPIDER ? 1 : 1.2), "and strikes the ground from there (" + lost("first") + " with an attack of " + attack + ")");
            t.clear();
            if (kind != BeastKind.DARKWATER_TURTLE && kind != BeastKind.MOUNTAIN_BEAR) continue;
            up(8);
            Vec3 here = t.pet();
            dummy("first", here.x, here.y, here.z - 3);
            once();
            float lost = lost("first");
            check(lost > 0 && Math.abs(lost / attack - Math.round(lost / attack)) < 0.02, "a target in mid-air gets plain strikes (" + lost + ")");
            t.clear();
        }
        t.place(0.5, 120, 8.5);
    }

    // --- kings

    void king() {
        for (BeastKind kind : BeastKind.values()) {
            BeastKind usual = BeastKind.values()[(kind.ordinal() + 1) % 5];
            t.giveLevel(kind, 50);
            t.place(0.5, 120, 8.5);
            t.order(PetOrder.CALL);
            check(Math.abs(ask(s -> Pets.body(player(s)).getBbHeight()) - kind.height * 2.5) < 0.01 && ask(s -> Pets.body(player(s)).getMaxHealth()) == 1000 && ask(s -> Pets.body(player(s)).getAttributeValue(Attributes.ATTACK_DAMAGE)) == 45, "a " + kind.key() + " of level 50 is a king in size and strength");
            t.order(PetOrder.COMPACT);
            check(Math.abs(ask(s -> Pets.body(player(s)).getBbHeight()) - kind.height) < 0.01, "and can still be small");
            t.order(PetOrder.COMPACT);
            t.mount();
            dummy("first", 0.5, 120, 4.5);
            check(used().equals(EnumSet.of(kind, usual)), "it takes turns with the move of a " + usual.key() + " (" + last + ")");
            t.clear();
            if (kind != BeastKind.GOLDREND_WOLF) continue;
            t.order(PetOrder.BORROW);
            t.order(PetOrder.BORROW);
            dummy("first", 0.5, 120, 4.5);
            check(used().equals(EnumSet.of(kind, BeastKind.FLAME_FOX)), "or with another one that was chosen (" + last + ")");
            check(lost("first") > 45 * 6, "borrowed moves are honed as well (" + lost("first") + ")");
            t.order(PetOrder.BORROW);
            t.order(PetOrder.BORROW);
            check(t.favourite().borrowing() == BeastKind.VINE_SPIDER, "the choice goes round without its own kind (" + t.favourite() + ")");
            t.clear();
            check(ask(s -> { Pets.order(player(s), PetOrder.RENAME, PetTests.favourite(s).id(), "Shadow"); return Pets.body(player(s)).getDisplayName().getString(); }).matches("(King |妖王・)Shadow"), "its name says what it is");
            float before = ask(s -> Pets.body(player(s)).getHealth());
            t.server.runOnServer(s -> Pets.body(player(s)).hurtServer(s.overworld(), s.overworld().damageSources().magic(), 300));
            check(before - ask(s -> Pets.body(player(s)).getHealth()) == 300, "one hit may take more than a wild king allows");
        }
        // Side by side with its old self it looks different.
        t.server.runOnServer(s -> Pets.dismount(player(s)));
    }

    private Set<BeastKind> last;

    /** Whose moves it makes during the next three. */
    private Set<BeastKind> used() {
        last = EnumSet.noneOf(BeastKind.class);
        int moves = 0;
        boolean before = readying();
        for (int i = 0; i < 700 && moves < 3; i++) {
            aim("first");
            boolean now = readying();
            if (now && !before) {
                moves++;
                last.add(ask(s -> Pets.body(player(s)).casting()));
            }
            before = now;
            context.waitTick();
        }
        for (int i = 0; i < 90; i++) context.waitTick();
        return last;
    }
}
