package dev.alan.cultivation.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.client.CultivationClient;
import dev.alan.cultivation.client.PetScreen;
import dev.alan.cultivation.pet.Pet;
import dev.alan.cultivation.pet.PetContent;
import dev.alan.cultivation.pet.PetLevel;
import dev.alan.cultivation.pet.PetOrder;
import dev.alan.cultivation.pet.PetRoster;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.pet.SpiritPet;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.soul.SoulContent;
import dev.alan.cultivation.soul.SoulEntity;
import dev.alan.cultivation.spell.Meditation;
import dev.alan.cultivation.spell.TreeSpirit;
import dev.alan.cultivation.sword.SwordFlight;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Spirit pets. CULTIVATION_PART=pet runs all of it, pet_tame, pet_fight, pet_ride, pet_walls, pet_look, pet_travel, pet_fly, pet_land, pet_grow, pet_guard, pet_moves, pet_sky or pet_king one group only, so that they can run at the same time. */
final class PetTests {
    final ClientGameTestContext context;
    private final List<String> failures;
    TestServerContext server;
    private String only;

    PetTests(ClientGameTestContext context, List<String> failures) {
        this.context = context;
        this.failures = failures;
    }

    void check(boolean ok, String what) {
        if (!ok) failures.add(what);
        System.out.println((ok ? "[cultivation] ok: " : "[cultivation] FAILED: ") + what);
    }

    static ServerPlayer player(MinecraftServer s) { return s.getPlayerList().getPlayers().get(0); }
    void commands(String... commands) { for (String command : commands) server.runCommand(command.startsWith("cultivation ") ? "execute as @p at @s run " + command : command); }

    private boolean group(String name) { return only == null || only.equals("pet") || only.equals("pet_" + name); }

    void run(String part) {
        only = part;
        TestWorldSave save;
        PetRoster kept;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            commands("gamerule spawn_mobs false", "gamerule advance_time false", "gamerule immediate_respawn true", "gamerule keep_inventory true", "gamerule natural_health_regeneration false",
                "time set noon", "weather clear", "gamemode survival @p", "setworldspawn 0 120 8", "fill -24 119 -24 24 119 24 minecraft:grass_block");
            if (group("tame")) {
                keys();
                taming();
                sparing();
                falling();
                list();
            }
            if (group("fight")) {
                following();
                helping();
                credit();
                fighting();
            }
            if (group("ride")) {
                saddle();
                wolf();
                fox();
                bear();
            }
            if (group("walls")) {
                climbing();
                cliffs();
                swimming();
            }
            if (group("look")) {
                sizes();
                screen();
            }
            var grown = new PetGrowthTests(this);
            if (group("fly")) grown.fly();
            if (group("land")) grown.land();
            if (group("grow")) grown.grow();
            if (group("guard")) grown.guard();
            if (group("moves")) grown.moves();
            if (group("sky")) grown.sky();
            if (group("king")) grown.king();
            if (!group("travel")) return;
            travelling();
            thunder();
            dying();
            give(BeastKind.FLAME_FOX, 3);
            server.runOnServer(s -> {
                Pets.order(player(s), PetOrder.RENAME, favourite(s).id(), "Ember");
                Pets.order(player(s), PetOrder.MOOD, favourite(s).id(), "");
                // A king that borrows from someone else than usual, and one in between.
                var king = Pets.add(player(s), BeastKind.VINE_SPIDER, 50, 777);
                Pets.order(player(s), PetOrder.BORROW, king.id(), "");
                Pets.order(player(s), PetOrder.FEED, favourite(s).id(), "");
                player(s).setAttached(PetContent.ROSTER, Pets.roster(player(s)).add(new Pet(new java.util.UUID(3, 7), BeastKind.MOUNTAIN_BEAR, Optional.empty(), 37, 123, 88, false, false, 0, Optional.empty())).remember(BeastKind.FLAME_FOX));
            });
            var written = server.computeOnServer(s -> Pets.roster(player(s)));
            place(0.5, 120, 0.5);
            mount();
            check(riding(), "it is ridden when the world closes");
            save = world.getWorldSave();
            kept = written;
        }
        try (TestSingleplayerContext world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(10);
            check(server.computeOnServer(s -> favourite(s) != null && favourite(s).grade() == 3 && favourite(s).name().equals(Optional.of("Ember")) && favourite(s).eager()), "pets are saved with their names and orders");
            var now = server.computeOnServer(s -> Pets.roster(player(s)));
            check(now.pets().get(1).equals(kept.pets().get(1).withHealth(now.pets().get(1).health())) && now.pets().get(1).level() == 50 && now.pets().get(1).borrowing() == BeastKind.FLAME_FOX && now.pets().get(1).health() >= 777,
                "so is a king with what it borrows (" + now.pets().get(1) + ")");
            check(now.pets().get(2).level() == 37 && now.pets().get(2).experience() == 123 && now.pets().get(2).health() >= 88 && now.tamed().equals(List.of(BeastKind.FLAME_FOX)), "and level, experience and the kinds ever tamed (" + now.pets().get(2) + ")");
            check(server.computeOnServer(s -> Pets.out(player(s)) == null) && !riding() && bodies() == 0, "after logging in it rests, and there is no second one in the world");
            tap();
            check(bodies() == 1, "and comes when it is called");
        }
    }

    // --- shorthands

    void place(double x, double y, double z) {
        commands("tp @p " + x + " " + y + " " + z + " 180 0");
        context.waitTicks(3);
        context.getInput().lookAt(180, 0);
    }

    static Pet favourite(MinecraftServer s) { return Pets.roster(player(s)).favourite().orElse(null); }
    Pet favourite() { return server.computeOnServer(PetTests::favourite); }

    /** Starts over with just this pet, which is not called yet. */
    void give(BeastKind kind, int grade) { giveLevel(kind, PetLevel.first(grade)); }

    void giveLevel(BeastKind kind, int level) {
        server.runOnServer(s -> {
            var player = player(s);
            Pets.stow(player);
            player.setAttached(PetContent.ROSTER, PetRoster.EMPTY);
            Pets.add(player, kind, level, 10000);
        });
        context.waitTicks(2);
    }

    void order(PetOrder order) {
        server.runOnServer(s -> Pets.order(player(s), order, favourite(s).id(), ""));
        context.waitTicks(3);
    }

    void tap() {
        context.getInput().pressKey(CultivationClient.PET);
        context.waitTicks(4);
    }

    /** Calls it if need be and gets on, the way a click does. */
    void mount() {
        server.runOnServer(s -> {
            if (Pets.body(player(s)) == null) Pets.order(player(s), PetOrder.CALL, null, "");
            // Right where the player stands, so that the ways are the same every time.
            Pets.body(player(s)).teleportTo(player(s).getX(), player(s).getY(), player(s).getZ());
            Pets.body(player(s)).setNoAi(true);
        });
        context.waitTicks(5);
        server.runOnServer(s -> {
            Pets.body(player(s)).setNoAi(false);
            player(s).startRiding(Pets.body(player(s)));
        });
        context.waitTicks(10);
    }

    void mount(BeastKind kind, int grade) {
        give(kind, grade);
        mount();
    }

    boolean riding() { return server.computeOnServer(s -> Pets.body(player(s)) != null && player(s).getVehicle() == Pets.body(player(s))) && context.computeOnClient(mc -> mc.player.getVehicle() instanceof SpiritPet); }
    int bodies() {
        return server.computeOnServer(s -> {
            int sum = 0;
            for (var level : s.getAllLevels()) for (var entity : level.getAllEntities()) if (entity instanceof SpiritPet) sum++;
            return sum;
        });
    }
    double apart() { return server.computeOnServer(s -> Pets.body(player(s)) == null || Pets.body(player(s)).level() != player(s).level() ? 999.0 : Pets.body(player(s)).distanceTo(player(s))); }
    float health() { return server.computeOnServer(s -> player(s).getHealth()); }
    Vec3 me() { return server.computeOnServer(s -> player(s).position()); }

    void hold(String item) {
        commands("item replace entity @p weapon.mainhand with " + item);
        context.waitTicks(2);
    }

    void clear() {
        commands("kill @e[tag=foe]");
        context.waitTicks(3);
        commands("kill @e[type=item]", "kill @e[type=experience_orb]");
        context.waitTicks(2);
    }

    void summon(String type, double x, double z, String more) {
        commands("summon " + type + " " + x + " 120 " + z + " {Tags:[\"foe\"]" + (more.isEmpty() ? "" : "," + more) + "}");
        context.waitTicks(2);
    }

    /** The only creature that was summoned with {@link #summon}, or null when it is gone. */
    static LivingEntity foe(MinecraftServer s) {
        for (var level : s.getAllLevels()) for (var entity : level.getAllEntities()) if (entity instanceof LivingEntity living && living.isAlive() && living.entityTags().contains("foe")) return living;
        return null;
    }
    float left() { return server.computeOnServer(s -> foe(s) == null ? 0 : foe(s).getHealth()); }
    void strike(java.util.function.Function<MinecraftServer, DamageSource> source, float amount) {
        server.runOnServer(s -> {
            foe(s).damageCooldownTime = 0;
            foe(s).hurtServer((ServerLevel) foe(s).level(), source.apply(s), amount);
        });
        context.waitTicks(2);
    }

    // --- taming

    /** What the system sends while a key is held; the test input only sends the first press. */
    private void repeatKey() {
        for (int i = 0; i < 10; i++) {
            context.runOnClient(mc -> {
                if (mc.gui.screen() != null) mc.gui.screen().keyPressed(new net.minecraft.client.input.KeyEvent(CultivationClient.PET.getDefaultKey().getValue(), 0, 0));
            });
            context.waitTick();
        }
    }

    private void keys() {
        tap();
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof PetScreen), "without a pet a tap opens the list");
        context.takeScreenshot("pet-screen-empty");
        context.getInput().pressKey(CultivationClient.PET);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.gui.screen() == null), "the same key closes it");
        give(BeastKind.GOLDREND_WOLF, 1);
        place(0.5, 120, 0.5);
        tap();
        check(bodies() == 1 && apart() < 5 && favourite().id().equals(server.computeOnServer(s -> Pets.out(player(s)))), "a tap calls the chosen one (" + apart() + ")");
        tap();
        check(bodies() == 0 && server.computeOnServer(s -> Pets.out(player(s))) == null, "another one sends it back");
        context.getInput().holdKeyFor(CultivationClient.PET, 14);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof PetScreen) && bodies() == 0, "holding the key opens the list and calls nobody");
        context.setScreen(() -> null);
        context.waitTicks(3);
        context.getInput().holdKey(CultivationClient.PET);
        context.waitTicks(12);
        repeatKey();
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof PetScreen), "holding it for too long does not close the list");
        context.getInput().releaseKey(CultivationClient.PET);
        context.waitTicks(3);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof PetScreen), "nor does letting go");
        context.getInput().holdKey(CultivationClient.PET);
        context.waitTicks(3);
        repeatKey();
        context.getInput().releaseKey(CultivationClient.PET);
        context.waitTicks(12);
        check(context.computeOnClient(mc -> mc.gui.screen() == null) && bodies() == 0, "a new press closes it for good, however long, and calls nobody");
        server.runOnServer(s -> player(s).setAttached(PetContent.ROSTER, PetRoster.EMPTY));
        context.waitTicks(3);
    }

    int pets() { return server.computeOnServer(s -> Pets.roster(player(s)).pets().size()); }
    void click() {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(6);
    }

    private void taming() {
        place(0.5, 120, 0.5);
        hold("cultivation:spirit_pet_ring");
        context.getInput().lookAt(180, 5);
        summon("cultivation:goldrend_wolf", 0.5, -8.5, "NoAI:1b,grade:2");
        server.runOnServer(s -> foe(s).setHealth(22));
        click();
        check(pets() == 0 && foeAlive(), "a beast above 30% health cannot be tamed");
        server.runOnServer(s -> foe(s).setHealth(21));
        place(0.5, 120, 8.5);
        context.getInput().lookAt(180, 3);
        click();
        check(pets() == 0 && foeAlive(), "nor one 17 blocks away");
        place(0.5, 120, 0.5);
        context.getInput().lookAt(180, 5);
        click();
        check(pets() == 1 && !foeAlive() && favourite().kind() == BeastKind.GOLDREND_WOLF && favourite().level() == 11 && favourite().health() >= 21 && favourite().health() < 30,
            "at 30% and nine blocks away it is tamed, keeps its grade and health, and is chosen (" + favourite() + ")");
        check(bodies() == 0 && server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class, player(s).getBoundingBox().inflate(20)).isEmpty()), "it goes to rest and leaves no core");
        summon("cultivation:flame_fox", 0.5, -1.7, "NoAI:1b,grade:1");
        server.runOnServer(s -> foe(s).setHealth(5));
        context.getInput().lookAt(180, 25);
        click();
        check(pets() == 2 && favourite().kind() == BeastKind.GOLDREND_WOLF, "right in front it works as well, and the first one stays chosen (" + pets() + ")");
        for (boolean king : new boolean[] {true, false}) {
            summon("cultivation:goldrend_wolf", 0.5, -8.5, "NoAI:1b,grade:1");
            server.runOnServer(s -> {
                if (king) ((Beast) foe(s)).crown(BeastKind.FLAME_FOX);
                else ((Beast) foe(s)).conjure();
                foe(s).setHealth(1);
            });
            context.getInput().lookAt(180, 5);
            click();
            check(pets() == 2 && foeAlive(), (king ? "a king" : "a beast of a trial") + " cannot be tamed");
            strike(s -> s.overworld().damageSources().playerAttack(player(s)), 100000);
            check(!foeAlive(), "and dies in spite of the ring");
            clear();
        }
    }

    boolean foeAlive() { return server.computeOnServer(s -> foe(s) != null); }

    private void sparing() {
        String wolf = "NoAI:1b,grade:1";
        for (String hand : new String[] {"mainhand", "offhand"}) {
            commands("item replace entity @p weapon.mainhand with minecraft:air", "item replace entity @p weapon." + hand + " with cultivation:spirit_pet_ring");
            summon("cultivation:goldrend_wolf", 0.5, -8.5, wolf);
            strike(s -> s.overworld().damageSources().playerAttack(player(s)), 5000);
            check(left() == 1, "with the ring in the " + hand + " the last blow leaves one health (" + left() + ")");
            strike(s -> s.overworld().damageSources().playerAttack(player(s)), 5000);
            check(left() == 1, "however often it is struck");
            strike(s -> s.overworld().damageSources().arrow(new Arrow(s.overworld(), player(s), new ItemStack(Items.ARROW), null), player(s)), 5000);
            check(left() == 1, "or shot");
            for (String servant : new String[] {"dog", "tree spirit", "ghost"}) {
                strike(s -> s.overworld().damageSources().mobAttack(servant(s, servant)), 5000);
                check(left() == 1, "or bitten by their " + servant);
            }
            if (hand.equals("offhand")) {
                strike(s -> s.overworld().damageSources().fall(), 5000);
                check(!foeAlive(), "a fall still kills it");
                clear();
                summon("cultivation:goldrend_wolf", 0.5, -8.5, wolf);
                strike(s -> s.overworld().damageSources().playerAttack(FakePlayer.get(s.overworld())), 5000);
                check(!foeAlive(), "and so does somebody else");
                clear();
                // What the pet does counts as its owner's doing.
                give(BeastKind.MOUNTAIN_BEAR, 5);
                order(PetOrder.CALL);
                summon("cultivation:goldrend_wolf", 0.5, -8.5, wolf);
                server.runOnServer(s -> Pets.body(player(s)).doHurtTarget(s.overworld(), foe(s)));
                context.waitTicks(2);
                check(left() == 1, "a pet does not kill what its master spares (" + left() + ")");
                server.runOnServer(s -> Pets.stow(player(s)));
                commands("item replace entity @p weapon.offhand with minecraft:air");
                strike(s -> s.overworld().damageSources().playerAttack(player(s)), 5000);
                check(!foeAlive(), "without the ring it dies as always");
                check(server.computeOnServer(s -> !s.overworld().getEntitiesOfClass(ItemEntity.class, player(s).getBoundingBox().inflate(20), e -> e.getItem().getItem() instanceof InnerCoreItem).isEmpty()), "and leaves its core");
            }
            clear();
        }
        commands("item replace entity @p weapon.offhand with minecraft:air");
    }

    /** Something that serves the player, without putting it into the world. */
    private static LivingEntity servant(MinecraftServer s, String which) {
        if (which.equals("dog")) {
            var dog = new net.minecraft.world.entity.animal.wolf.Wolf(EntityTypes.WOLF, s.overworld());
            dog.tame(player(s));
            return dog;
        }
        boolean tree = which.equals("tree spirit");
        LivingEntity made = tree ? new TreeSpirit(CultivationMod.TREE_SPIRIT, s.overworld()) : new SoulEntity(SoulContent.SOUL, s.overworld());
        try {
            var master = (tree ? TreeSpirit.class : SoulEntity.class).getDeclaredField("master");
            master.setAccessible(true);
            master.set(made, player(s));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        return made;
    }

    // --- at one's side

    private void following() {
        for (BeastKind kind : BeastKind.values()) {
            give(kind, 1);
            place(0.5, 120, 20.5);
            order(PetOrder.CALL);
            commands("tp @p 0.5 120 2.5");
            for (int i = 0; i < 60 && apart() > 6; i++) context.waitTicks(3);
            check(apart() < 6.5, "a " + kind.key() + " walks after its owner (" + apart() + ")");
        }
        commands("tp @p 20.5 120 -20.5");
        context.waitTicks(4);
        check(apart() < 8, "from too far away it appears at their side (" + apart() + ")");
        // Behind a wall all around it.
        server.runOnServer(s -> Pets.body(player(s)).teleportTo(4.5, 120, -20.5));
        commands("fill 1 120 -24 8 125 -17 minecraft:glass hollow");
        context.waitTicks(130);
        check(apart() < 8, "and when it cannot get through (" + apart() + ")");
        commands("fill 1 120 -24 8 125 -17 minecraft:air", "fill 1 119 -24 8 119 -17 minecraft:grass_block");
        server.runOnServer(s -> Pets.body(player(s)).teleportTo(20, -100, -20));
        context.waitTicks(5);
        check(bodies() == 1 && apart() < 8, "the void does not keep it (" + apart() + ")");
        commands("execute in minecraft:the_nether run forceload add -16 -16 16 16", "execute in minecraft:the_nether run fill -8 99 -8 8 99 8 minecraft:stone", "execute in minecraft:the_nether run fill -8 100 -8 8 106 8 minecraft:air");
        commands("execute in minecraft:the_nether run tp @p 0 100 0");
        context.waitTicks(40);
        check(bodies() == 1 && apart() < 8, "it comes along to other dimensions (" + apart() + ")");
        commands("execute in minecraft:overworld run tp @p 0.5 120 0.5");
        context.waitTicks(40);
        check(bodies() == 1 && apart() < 8, "and back (" + apart() + ")");
    }

    private void helping() {
        give(BeastKind.GOLDREND_WOLF, 3);
        place(0.5, 120, 8.5);
        order(PetOrder.CALL);
        for (String peaceful : new String[] {"minecraft:cow", "minecraft:villager", "minecraft:iron_golem"}) {
            summon(peaceful, 0.5, 2.5, "NoAI:1b");
            float before = left();
            context.waitTicks(50);
            boolean spared = left() == before;
            order(PetOrder.MOOD);
            context.waitTicks(50);
            check(spared && left() == before, "it leaves a " + peaceful + " alone in either mood");
            order(PetOrder.MOOD);
            clear();
        }
        summon("minecraft:husk", 0.5, 2.5, "NoAI:1b");
        context.waitTicks(60);
        check(left() == 20, "a helper leaves enemies alone that do nothing (" + left() + ")");
        server.runOnServer(s -> player(s).attack(foe(s)));
        for (int i = 0; i < 60 && foeAlive(); i++) context.waitTicks(3);
        check(!foeAlive(), "but joins in when its master strikes");
        clear();
        commands("effect give @p minecraft:resistance infinite 4 true");
        summon("minecraft:husk", 0.5, 2.5, "");
        for (int i = 0; i < 80 && foeAlive(); i++) context.waitTicks(3);
        check(!foeAlive(), "or is attacked");
        clear();
        commands("effect clear @p");
        commands("difficulty peaceful");
        context.waitTicks(10);
        check(bodies() == 1, "it stays in a peaceful world");
        commands("difficulty normal");
        order(PetOrder.MOOD);
        summon("minecraft:husk", 0.5, 0.5, "NoAI:1b");
        for (int i = 0; i < 60 && foeAlive(); i++) context.waitTicks(3);
        check(!foeAlive(), "a hunter goes for enemies by itself");
        clear();
        // Friends: another player, and what serves the same one.
        server.runOnServer(s -> {
            var pet = Pets.body(player(s));
            var stranger = FakePlayer.get(s.overworld());
            check(!pet.mayHit(player(s)) && !pet.mayHit(stranger) && !pet.canAttack(stranger), "it never strikes a player");
            var dog = new net.minecraft.world.entity.animal.wolf.Wolf(EntityTypes.WOLF, s.overworld());
            dog.tame(player(s));
            check(!pet.mayHit(dog) && !Targets.canHit(player(s), pet) && !Targets.isEnemy(player(s), pet), "nor their dog, and arts do not strike it");
            float before = pet.getHealth();
            pet.hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 10);
            check(pet.getHealth() == before, "its owner cannot hurt it");
        });
    }

    private void credit() {
        give(BeastKind.MOUNTAIN_BEAR, 5);
        place(0.5, 120, 8.5);
        order(PetOrder.CALL);
        order(PetOrder.MOOD);
        int before = server.computeOnServer(s -> player(s).getStats().getValue(Stats.CUSTOM.get(Stats.MOB_KILLS)));
        summon("minecraft:husk", 0.5, 2.5, "NoAI:1b");
        for (int i = 0; i < 60 && foeAlive(); i++) context.waitTicks(3);
        check(!foeAlive() && server.computeOnServer(s -> player(s).getStats().getValue(Stats.CUSTOM.get(Stats.MOB_KILLS))) == before + 1, "what it kills counts as its owner's kill");
        clear();
        order(PetOrder.CALL);
        commands("cultivation path cultivation:soul", "give @p cultivation:soul_banner");
        summon("minecraft:husk", 0.5, 2.5, "NoAI:1b");
        order(PetOrder.CALL);
        for (int i = 0; i < 60 && foeAlive(); i++) context.waitTicks(3);
        check(server.computeOnServer(s -> SoulArts.store(player(s)).total()) == 1 && server.computeOnServer(s -> !s.overworld().getEntitiesOfClass(ExperienceOrb.class, player(s).getBoundingBox().inflate(24)).isEmpty() || player(s).totalExperience > 0),
            "its owner gets the soul and the experience");
        commands("cultivation reset", "clear @p");
        clear();
        order(PetOrder.CALL);
        summon("cultivation:flame_fox", 0.5, 2.5, "NoAI:1b,grade:1");
        order(PetOrder.CALL);
        for (int i = 0; i < 60 && foeAlive(); i++) context.waitTicks(3);
        context.waitTicks(3);
        check(!foeAlive() && server.computeOnServer(s -> s.overworld().getEntitiesOfClass(ItemEntity.class, player(s).getBoundingBox().inflate(24), e -> e.getItem().getItem() instanceof InnerCoreItem).size()) + carriedCores() == 1, "and a beast it kills leaves a core");
        clear();
    }

    int carriedCores() {
        return server.computeOnServer(s -> {
            int sum = 0;
            for (var stack : player(s).getInventory()) if (stack.getItem() instanceof InnerCoreItem) sum += stack.getCount();
            return sum;
        });
    }

    private void falling() {
        give(BeastKind.VINE_SPIDER, 1);
        place(0.5, 120, 0.5);
        order(PetOrder.CALL);
        server.runOnServer(s -> Pets.body(player(s)).hurtServer(s.overworld(), s.overworld().damageSources().magic(), 12));
        context.waitTicks(25);
        check(favourite().health() == 18, "what it suffers is written down (" + favourite().health() + ")");
        context.waitTicks(120);
        check(favourite().health() > 18, "it heals once it has peace (" + favourite().health() + ")");
        server.runOnServer(s -> Pets.body(player(s)).hurtServer(s.overworld(), s.overworld().damageSources().magic(), 1000));
        context.waitTicks(3);
        check(bodies() == 0 && favourite().fallen() && server.computeOnServer(s -> Pets.out(player(s))) == null, "without health it leaves, and is not lost");
        tap();
        check(bodies() == 0, "it does not come while it recovers");
        context.waitTicks(130);
        check(favourite().fallen(), "after seven seconds it still does");
        context.waitTicks(80);
        check(!favourite().fallen() && favourite().health() == 30, "after ten it is as good as new (" + favourite() + ")");
        tap();
        check(bodies() == 1, "and can be called");
        order(PetOrder.CALL);
        server.runOnServer(s -> player(s).setAttached(PetContent.ROSTER, Pets.roster(player(s)).update(favourite(s).id(), p -> p.withHealth(3))));
        context.waitTicks(105);
        check(favourite().health() >= 9 && favourite().health() <= 12, "at rest it heals a twentieth a second (" + favourite().health() + ")");
    }

    private void list() {
        give(BeastKind.MOUNTAIN_BEAR, 5);
        place(0.5, 120, 0.5);
        order(PetOrder.CALL);
        double full = server.computeOnServer(s -> Pets.body(player(s)).getBbHeight());
        order(PetOrder.COMPACT);
        double small = server.computeOnServer(s -> Pets.body(player(s)).getBbHeight());
        check(small < full * 0.7 && server.computeOnServer(s -> Pets.body(player(s)).getMaxHealth()) == 500, "small size changes the size only (" + full + " to " + small + ")");
        mount();
        check(Math.abs(server.computeOnServer(s -> Pets.body(player(s)).getBbHeight()) - full) < 0.01, "ridden it has its full size");
        order(PetOrder.CALL);
        server.runOnServer(s -> Pets.order(player(s), PetOrder.RENAME, favourite(s).id(), "  Old \u00a7cBruin with a name that is far too long  "));
        check(favourite().name().orElse("").length() <= Pet.NAME_LENGTH && favourite().name().orElse("").startsWith("Old"), "names are cleaned and cut (" + favourite().name() + ")");
        server.runOnServer(s -> Pets.order(player(s), PetOrder.RENAME, favourite(s).id(), " "));
        check(favourite().name().isEmpty(), "an empty one restores the old one");
        var second = server.computeOnServer(s -> Pets.add(player(s), BeastKind.FLAME_FOX, 1, 30));
        order(PetOrder.CALL);
        server.runOnServer(s -> Pets.order(player(s), PetOrder.FIELD, second.id(), ""));
        context.waitTicks(3);
        check(bodies() == 1 && favourite().equals(second) && server.computeOnServer(s -> Pets.body(player(s)).kind()) == BeastKind.FLAME_FOX, "calling another one swaps them");
        int before = carriedCores();
        order(PetOrder.RELEASE);
        check(pets() == 1 && bodies() == 0 && carriedCores() == before + 1 && favourite().kind() == BeastKind.MOUNTAIN_BEAR, "a released one leaves a core, and the next one is chosen");
        server.runOnServer(s -> Pets.order(player(s), PetOrder.RELEASE, second.id(), ""));
        check(pets() == 1 && carriedCores() == before + 1, "it cannot be released twice");
        server.runOnServer(s -> check(!Pets.roster(FakePlayer.get(s.overworld())).equals(Pets.roster(player(s))), "nobody else has it"));
        commands("clear @p", "cultivation pet vine_spider 25");
        context.waitTicks(3);
        check(favourite().kind() == BeastKind.VINE_SPIDER && favourite().grade() == 3 && favourite().level() == 25 && favourite().health() == 210, "the command gives a rested pet of that level (" + favourite() + ")");
    }

    // --- in the saddle

    private void saddle() {
        give(BeastKind.GOLDREND_WOLF, 1);
        place(0.5, 120, 0.5);
        order(PetOrder.CALL);
        server.runOnServer(s -> {
            Pets.body(player(s)).setNoAi(true);
            Pets.body(player(s)).teleportTo(0.5, 120, -1.5);
        });
        context.waitTicks(4);
        context.getInput().lookAt(180, 25);
        click();
        check(riding(), "a click gets on");
        server.runOnServer(s -> {
            Pets.body(player(s)).setNoAi(false);
        });
        context.getInput().holdKeyFor(o -> o.keyShift, 3);
        context.waitTicks(4);
        check(!riding() && bodies() == 1 && apart() < 3, "sneaking gets off, and it stays");
        server.runOnServer(s -> {
            // Not a FakePlayer: those cannot ride anything.
            var guest = new net.minecraft.world.entity.player.Player(s.overworld(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Guest")) {
                @Override public net.minecraft.world.level.GameType gameMode() { return net.minecraft.world.level.GameType.SURVIVAL; }
            };
            guest.setPos(player(s).position());
            var horse = EntityTypes.HORSE.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            horse.setPos(player(s).position());
            check(!guest.startRiding(Pets.body(player(s))) && guest.startRiding(horse), "nobody else can ride it, though they could a horse");
        });
        // Called back high in the air.
        float before = health();
        mount();
        server.runOnServer(s -> Pets.dismount(player(s)));
        commands("tp @p 0.5 150 0.5");
        mountAir();
        tap();
        check(bodies() == 0 && me().y > 130, "the key also sends back what one sits on (" + me() + ")");
        context.waitTicks(80);
        check(me().y < 121 && health() == before, "and the fall does not hurt (" + health() + ")");
        // What cannot be done up there.
        commands("cultivation path cultivation:sword", "cultivation realm 2", "cultivation mastery 100000");
        hold("minecraft:iron_sword");
        mount();
        context.getInput().pressKey(CultivationClient.ARTS[0]);
        context.waitTicks(10);
        check(server.computeOnServer(s -> SwordFlight.active(player(s))) && !riding() && bodies() == 1, "sword flight gets off first");
        server.runOnServer(s -> SwordFlight.end(player(s)));
        place(0.5, 120, 0.5);
        commands("cultivation path cultivation:spell");
        mount();
        context.getInput().pressKey(CultivationClient.MEDITATE);
        context.waitTicks(10);
        check(!riding() && server.computeOnServer(s -> Meditation.active(player(s))), "and so does meditation");
        context.getInput().pressKey(CultivationClient.MEDITATE);
        context.waitTicks(5);
        commands("cultivation reset");
    }

    /** Onto a pet brought up into the air. */
    private void mountAir() {
        server.runOnServer(s -> {
            Pets.order(player(s), PetOrder.CALL, null, "");
            if (Pets.body(player(s)) == null) Pets.order(player(s), PetOrder.CALL, null, "");
            player(s).startRiding(Pets.body(player(s)), true, true);
        });
        context.waitTicks(3);
    }

    /** Under a rider: whom it takes on, and that it does not walk there. */
    private void fighting() {
        for (boolean eager : new boolean[] {false, true}) {
            give(BeastKind.FLAME_FOX, 3);
            if (eager) order(PetOrder.MOOD);
            place(0.5, 120, 8.5);
            mount();
            Vec3 from = pet();
            summon("minecraft:ravager", 0.5, 1.5, "NoAI:1b");
            context.waitTicks(200);
            check(left() < 100 == eager, eager ? "a hunter attacks what is in front of its rider (" + left() + ")" : "a helper waits for its rider (" + left() + ")");
            check(pet().distanceTo(from) < 1, "without walking off (" + from + " to " + pet() + ")");
            float now = left();
            if (!eager) {
                server.runOnServer(s -> player(s).attack(foe(s)));
                now = left();
                for (int i = 0; i < 80 && left() >= now; i++) context.waitTicks(3);
                check(left() < now, "and joins in when they strike (" + now + " to " + left() + ")");
            }
            clear();
        }
        give(BeastKind.GOLDREND_WOLF, 1);
        place(0.5, 120, 8.5);
        mount();
        summon("minecraft:husk", 0.5, 6.5, "NoAI:1b");
        context.getInput().lookAt(180, 45);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        check(left() < 20, "one can strike from the saddle (" + left() + ")");
        clear();
    }

    /** Blocks per second straight ahead, once it runs. */
    double pace(boolean sprint, int ticks) {
        var input = context.getInput();
        input.holdKey(o -> o.keyUp);
        if (sprint) input.holdKey(o -> o.keySprint);
        context.waitTicks(15);
        Vec3 from = pet();
        context.waitTicks(ticks);
        double way = pet().subtract(from).horizontalDistance() * 20 / ticks;
        input.releaseKey(o -> o.keyUp);
        if (sprint) input.releaseKey(o -> o.keySprint);
        context.waitTicks(10);
        return way;
    }

    private void wolf() {
        commands("fill -3 119 -90 3 119 24 minecraft:grass_block");
        for (int grade : new int[] {1, 5}) for (boolean sprint : new boolean[] {false, true}) {
            place(0.5, 120, 20.5);
            mount(BeastKind.GOLDREND_WOLF, grade);
            double pace = pace(sprint, 30), wanted = 14 * (grade == 5 ? 1.5 : 1) * (sprint ? 1.5 : 1);
            check(Math.abs(pace - wanted) < wanted * 0.06, "a wolf of grade " + grade + (sprint ? " sprints " : " runs ") + pace + " blocks a second instead of " + wanted);
            check(pet().distanceTo(seen()) < 0.3, "and the server agrees (" + pet() + ", " + seen() + ")");
        }
    }

    private void fox() {
        place(0.5, 120, 8.5);
        mount(BeastKind.FLAME_FOX, 1);
        var input = context.getInput();
        double top = 0;
        input.holdKey(o -> o.keyJump);
        for (int i = 0; i < 25; i++) {
            top = Math.max(top, pet().y);
            context.waitTick();
        }
        double y = pet().y;
        context.waitTicks(5);
        double glide = (y - pet().y) / 5;
        input.releaseKey(o -> o.keyJump);
        check(top > 124 && top < 124.6, "a fox jumps four blocks high (" + (top - 120) + ")");
        check(glide > 0.05 && glide < 0.13, "and glides while the key is held (" + glide + " per tick)");
        float before = health();
        commands("tp @p 0.5 145 8.5");
        context.waitTicks(80);
        check(me().y < 122 && health() == before && riding(), "a long fall does not hurt its rider (" + me() + ", " + health() + ")");
        // A lake of lava, two deep.
        commands("fill -20 116 -20 -8 118 10 minecraft:stone", "fill -19 118 -19 -9 119 9 minecraft:lava");
        place(-14.5, 121, 7.5);
        context.waitTicks(10);
        if (!riding()) mount();
        input.lookAt(180, 0);
        double pace = pace(false, 20);
        check(pet().y > 119.8 && Math.abs(pace - 12) < 1.2, "it runs on lava (" + pace + " blocks a second at " + pet() + ")");
        context.waitTicks(20);
        check(pet().y > 119.7 && health() == before && !server.computeOnServer(s -> player(s).isOnFire()), "stands on it, and nobody burns (" + pet() + ", " + health() + ")");
        context.takeScreenshot("pet-ride-lava");
        commands("fill -20 119 -20 -8 119 10 minecraft:grass_block", "fill -20 116 -20 -8 118 10 minecraft:stone");
        place(0.5, 120, 0.5);
    }

    private void bear() {
        commands("fill -6 120 -10 6 121 -10 minecraft:stone", "fill -6 120 -24 6 121 -11 minecraft:stone");
        place(0.5, 120, -4.5);
        mount(BeastKind.MOUNTAIN_BEAR, 1);
        pace(false, 10);
        check(pet().y > 121.9 && pet().z < -10, "a bear walks up two blocks (" + pet() + ")");
        commands("fill -6 120 -24 6 121 -10 minecraft:air");
        place(0.5, 120, 14.5);
        mount(BeastKind.MOUNTAIN_BEAR, 1);
        summon("minecraft:ravager", 0.5, 4.5, "");
        server.runOnServer(s -> foe(s).getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0));
        double z = server.computeOnServer(s -> foe(s).getZ());
        pace(true, 25);
        check(left() < 100 && server.computeOnServer(s -> foe(s) == null || foe(s).position().distanceTo(new Vec3(0.5, 120, z)) > 1), "sprinting it hurts and throws aside what is in the way (" + left() + ")");
        clear();
        summon("minecraft:cow", 0.5, 2.5, "");
        place(0.5, 120, 14.5);
        if (!riding()) mount();
        pace(true, 25);
        check(left() == 10, "but not a cow (" + left() + ")");
        clear();
    }

    // --- taken elsewhere

    private boolean inNether() { return server.computeOnServer(s -> player(s).level().dimension() == net.minecraft.world.level.Level.NETHER); }

    private void travelling() {
        commands("forceload add -16 -16 16 16");
        place(0.5, 120, 0.5);
        mount(BeastKind.FLAME_FOX, 2);
        commands("tp @p 15.5 120 15.5");
        context.waitTicks(10);
        check(riding() && me().distanceTo(new Vec3(15.5, 120, 15.5)) < 3 && pet().distanceTo(seen()) < 0.3, "whoever is teleported stays in the saddle (" + me() + ")");
        commands("execute in minecraft:the_nether run tp @p 0 100 0");
        context.waitTicks(60);
        check(inNether() && riding() && bodies() == 1 && pet().distanceTo(seen()) < 0.3, "also into another dimension (" + pet() + ", " + seen() + ")");
        context.getInput().lookAt(180, 0);
        Vec3 from = pet();
        context.getInput().holdKeyFor(o -> o.keyUp, 6);
        context.waitTicks(5);
        check(pet().distanceTo(from) > 1 && pet().distanceTo(seen()) < 0.3, "and it still obeys (" + from + " to " + pet() + ")");
        // Where only the rider fits.
        commands("execute in minecraft:overworld run fill 10 120 10 16 123 16 minecraft:stone", "execute in minecraft:overworld run fill 13 120 13 13 121 13 minecraft:air");
        commands("execute in minecraft:overworld run tp @p 13.5 120 13.5");
        context.waitTicks(60);
        check(!inNether() && !riding() && bodies() == 1 && server.computeOnServer(s -> player(s).isAlive()), "without room for both one arrives on foot (" + apart() + ")");
        commands("execute in minecraft:overworld run fill 10 120 10 16 123 16 minecraft:air");
        // A portal, on its own feet.
        place(0.5, 120, 0.5);
        mount();
        commands("fill 4 120 -6 9 126 -6 minecraft:obsidian", "fill 5 121 -6 8 125 -6 minecraft:nether_portal[axis=x]");
        commands("tp @p 6.5 121 -5.5");
        for (int i = 0; i < 100 && !inNether(); i++) context.waitTicks(5);
        context.waitTicks(40);
        check(inNether() && riding() && bodies() == 1, "a portal takes both (" + me() + ")");
        commands("fill 4 120 -6 9 126 -6 minecraft:air", "execute in minecraft:overworld run tp @p 0.5 120 0.5");
        context.waitTicks(40);
        commands("execute in minecraft:overworld run fill 4 120 -6 9 126 -6 minecraft:air");
        // The grotto.
        commands("cultivation path cultivation:sword", "cultivation realm 1");
        server.runOnServer(s -> Pets.dismount(player(s)));
        place(0.5, 120, 0.5);
        mount();
        commands("cultivation grotto");
        context.waitTicks(60);
        check(server.computeOnServer(s -> dev.alan.cultivation.grotto.Grottos.in(player(s).level())) && riding() && bodies() == 1, "one rides into the grotto (" + me() + ")");
        commands("cultivation grotto");
        context.waitTicks(60);
        check(server.computeOnServer(s -> player(s).level() == s.overworld()) && riding() && bodies() == 1, "and out again (" + me() + ")");
        commands("cultivation reset");
    }

    private void thunder() {
        commands("cultivation path cultivation:sword", "cultivation progress 500", "effect give @p minecraft:resistance infinite 4 true");
        place(0.5, 120, 0.5);
        mount(BeastKind.DARKWATER_TURTLE, 3);
        context.getInput().pressKey(CultivationClient.TRIBULATION);
        context.waitTicks(5);
        check(server.computeOnServer(s -> Tribulations.active(player(s))) && bodies() == 0 && !riding(), "it leaves when a tribulation begins");
        tap();
        check(bodies() == 0, "and cannot be called");
        for (int i = 0; i < 200 && server.computeOnServer(s -> Tribulations.active(player(s))); i++) context.waitTicks(5);
        context.waitTicks(5);
        check(bodies() == 0, "a tap during the thunder has sent it back for good");
        commands("cultivation reset", "cultivation path cultivation:sword", "cultivation progress 500");
        order(PetOrder.CALL);
        context.getInput().pressKey(CultivationClient.TRIBULATION);
        context.waitTicks(5);
        check(bodies() == 0, "again it leaves");
        for (int i = 0; i < 200 && server.computeOnServer(s -> Tribulations.active(player(s))); i++) context.waitTicks(5);
        context.waitTicks(5);
        check(bodies() == 1 && apart() < 8, "left alone it returns afterwards");
        commands("cultivation reset", "effect clear @p");
    }

    private void dying() {
        give(BeastKind.MOUNTAIN_BEAR, 2);
        place(0.5, 120, 0.5);
        mount();
        commands("kill @p");
        context.waitTicks(40);
        check(server.computeOnServer(s -> player(s).isAlive()) && bodies() == 0 && pets() == 1 && favourite().grade() == 2 && !favourite().fallen(), "when its rider dies it goes to rest and is kept");
        tap();
        check(bodies() == 1, "and comes when it is called again");
    }

    // --- pictures

    private void sizes() {
        for (BeastKind kind : BeastKind.values()) {
            for (int grade : new int[] {1, 3, 5, 6}) {
                place(0.5, 120, 8.5);
                giveLevel(kind, grade == 6 ? PetLevel.MAX : PetLevel.first(grade));
                mount();
                context.getInput().lookAt(150, 12);
                context.waitTicks(8);
                context.takeScreenshot("pet-ride-" + kind.key() + "-" + grade);
                context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
                context.waitTicks(3);
                context.takeScreenshot("pet-ride-" + kind.key() + "-" + grade + "-front");
                context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                // From the side: only the picture is turned, and only until the next tick.
                context.runOnClient(mc -> {
                    mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                    for (var e : new LivingEntity[] {mc.player, (LivingEntity) mc.player.getVehicle()}) {
                        e.yBodyRot = e.yBodyRotO = e.yHeadRot = e.yHeadRotO = mc.player.getYRot() + 90;
                    }
                });
                context.takeScreenshot("pet-seat-" + kind.key() + "-" + grade);
                context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            }
            server.runOnServer(s -> Pets.dismount(player(s)));
        }
        for (BeastKind kind : BeastKind.values()) for (int size = 1; size <= 7; size++) {
            if (kind != BeastKind.MOUNTAIN_BEAR && (size == 2 || size == 4 || size == 7)) continue;
            giveLevel(kind, size < 6 ? PetLevel.first(size) : PetLevel.MAX);
            place(0.5, 120, 8.5);
            order(PetOrder.CALL);
            if (size == 7) order(PetOrder.COMPACT);
            server.runOnServer(s -> {
                var body = Pets.body(player(s));
                body.setNoAi(true);
                body.snapTo(0.5, 120, 2, 90, 0);
                body.setYBodyRot(90);
                body.setYHeadRot(90);
            });
            context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            context.waitTicks(8);
            context.takeScreenshot("pet-size-" + kind.key() + "-" + size);
        }
    }

    void language(String code) {
        var reload = context.computeOnClient(mc -> {
            mc.getLanguageManager().setSelected(code);
            mc.options.languageCode = code;
            return mc.reloadResourcePacks();
        });
        context.waitFor(mc -> reload.isDone() && mc.gui.overlay() == null, 2400);
        context.waitTicks(5);
    }

    private void screen() {
        server.runOnServer(s -> {
            var player = player(s);
            Pets.stow(player);
            player.setAttached(PetContent.ROSTER, PetRoster.EMPTY);
            for (int i = 0; i < 8; i++) {
                var kind = BeastKind.values()[i % 5];
                var pet = Pets.add(player, kind, i == 4 ? PetLevel.MAX : PetLevel.first(i % 5 + 1) + i, 20 + 60 * i);
                if (i == 0) player.setAttached(PetContent.ROSTER, Pets.roster(player).update(pet.id(), p -> p.gain(20)));
                if (i == 1) Pets.order(player, PetOrder.RENAME, pet.id(), "Itsy Bitsy the Climber");
                if (i == 3) player.setAttached(PetContent.ROSTER, Pets.roster(player).update(pet.id(), Pet::fall));
            }
            Pets.order(player, PetOrder.CALL, null, "");
        });
        String before = context.computeOnClient(mc -> mc.options.languageCode);
        for (String language : new String[] {"en_us", "zh_tw"}) {
            language(language);
            for (int i = 0; i < 5; i++) {
                int at = i;
                server.runOnServer(s -> Pets.order(player(s), PetOrder.CHOOSE, Pets.roster(player(s)).pets().get(at).id(), ""));
                server.runOnServer(s -> { if (at > 0) player(s).removeAttached(PetContent.OUT); });
                context.waitTicks(3);
                context.getInput().holdKeyFor(CultivationClient.PET, 14);
                context.waitTicks(3);
                context.takeScreenshot("pet-screen-" + language + "-" + BeastKind.values()[i].key());
                if (i == 0) {
                    commands("give @p cultivation:inner_core[cultivation:core_element=metal,cultivation:core_grade=3] 12", "give @p cultivation:inner_core[cultivation:core_element=fire,cultivation:core_grade=5] 2");
                    context.waitTicks(3);
                    context.clickScreenButton("cultivation.pet.feed");
                    context.waitTicks(3);
                    context.takeScreenshot("pet-screen-" + language + "-feeding");
                    commands("clear @p");
                }
                context.setScreen(() -> null);
            }
        }
        language(before);
        server.runOnServer(s -> Pets.stow(player(s)));
        context.waitTicks(3);
    }

    Vec3 pet() { return context.computeOnClient(mc -> mc.player.getVehicle() == null ? Vec3.ZERO : mc.player.getVehicle().position()); }
    Vec3 seen() { return server.computeOnServer(s -> player(s).getVehicle() == null ? Vec3.ZERO : player(s).getVehicle().position()); }

    /** Prints the way tick by tick. */
    private void trace(String what, int ticks) { trace(what, ticks, () -> false); }

    private void trace(String what, int ticks, java.util.function.BooleanSupplier enough) {
        var out = new StringBuilder("[pet-trace] " + what + ":");
        for (int i = 0; i < ticks && !enough.getAsBoolean(); i++) {
            Vec3 at = pet();
            out.append(String.format(java.util.Locale.ROOT, " (%.2f %.2f %.2f)", at.x, at.y, at.z));
            context.waitTick();
        }
        System.out.println(out);
    }

    // --- walls and water

    private void climbing() {
        commands("fill -6 120 -10 6 131 -10 minecraft:stone", "fill -6 131 -16 6 131 -10 minecraft:stone", "tp @p 0.5 120 -4 180 0");
        context.waitTicks(10);
        for (int grade : new int[] {1, 5}) {
            commands("tp @p 0.5 120 -4 180 0");
            context.waitTicks(5);
            mount(BeastKind.VINE_SPIDER, grade);
            var input = context.getInput();
            input.lookAt(180, 0);
            input.holdKey(o -> o.keyUp);
            trace("up " + grade, 22);
            input.releaseKey(o -> o.keyUp);
            context.waitTicks(6);
            Vec3 held = pet();
            trace("hold", 10);
            check(held.y > 121 && pet().distanceTo(held) < 0.05, "it holds on to the wall (" + held + " then " + pet() + ")");
            input.holdKeyFor(o -> o.keyLeft, 10);
            trace("left", 4);
            input.holdKeyFor(o -> o.keyDown, 8);
            check(pet().y < held.y - 1, "backwards goes down (" + pet() + ")");
            input.holdKey(o -> o.keyUp);
            trace("over the top", 200, () -> pet().z < -11);
            input.releaseKey(o -> o.keyUp);
            context.waitTicks(10);
            check(Math.abs(pet().y - 132) < 0.05 && pet().distanceTo(seen()) < 0.2, "and ends up on top (" + pet() + ", server " + seen() + ")");
        }
    }

    /** Nothing in the wild is a flat wall. */
    private void cliffs() {
        commands("fill -24 120 -24 24 132 24 minecraft:air", "fill -24 133 -24 24 145 24 minecraft:air");
        // Bumps, ledges of one block and steps, always the same ones.
        int[] depth = {1, 1, 1, 0, 1, 2, 2, 2, 1, 2, 3, 3, 3, 2, 3, 4};
        for (int y = 0; y < depth.length; y++) for (int x = -6; x <= 6; x++) commands("fill " + x + " " + (120 + y) + " -20 " + x + " " + (120 + y) + " " + (-10 - depth[y] - (x * 7 + y * 3 & 7) / 7) + " minecraft:stone");
        commands("fill 14 120 -10 14 139 -10 minecraft:oak_log", "fill -20 120 -20 -12 132 -10 minecraft:stone", "fill -20 124 -9 -12 124 0 minecraft:stone");
        for (int grade : new int[] {1, 5}) {
            var input = context.getInput();
            commands("tp @p 0.5 120 -4 180 0");
            context.waitTicks(5);
            mount(BeastKind.VINE_SPIDER, grade);
            input.lookAt(180, 0);
            input.holdKey(o -> o.keyUp);
            trace("cliff " + grade, 200, () -> pet().y > 135.9);
            input.releaseKey(o -> o.keyUp);
            check(pet().y > 135.5, "it gets up a rugged cliff of grade " + grade + " (" + pet() + ")");
            commands("tp @p 14.5 120 -4 180 0");
            context.waitTicks(5);
            mount(BeastKind.VINE_SPIDER, grade);
            input.lookAt(180, 0);
            input.holdKeyFor(o -> o.keyUp, 30);
            context.waitTicks(5);
            Vec3 held = pet();
            check(held.y > 122, "and up a tree (" + held + ")");
            input.lookAt(0, 0);
            context.waitTicks(10);
            check(pet().distanceTo(held) < 0.05, "looking around does not let go (" + pet() + ")");
            input.holdKeyFor(o -> o.keyUp, 20);
            context.waitTicks(10);
            check(pet().y < 120.1 && pet().z > held.z + 4, "walking off does (" + pet() + ")");
            commands("tp @p -16 120 -4 180 0");
            context.waitTicks(5);
            mount(BeastKind.VINE_SPIDER, grade);
            input.lookAt(180, 0);
            input.holdKey(o -> o.keyUp);
            trace("under a roof " + grade, 40);
            Vec3 stuck = pet();
            context.waitTicks(10);
            input.releaseKey(o -> o.keyUp);
            check(pet().distanceTo(stuck) < 0.1, "a roof stops it without shaking (" + stuck + ", " + pet() + ")");
            commands("tp @p 0.5 120 -4 180 0");
            context.waitTicks(5);
            mount(BeastKind.VINE_SPIDER, grade);
            input.lookAt(180, 0);
            input.holdKeyFor(o -> o.keyUp, 24);
            input.holdKeyFor(o -> o.keyJump, 3);
            trace("jumping off", 15);
            check(pet().z > -7 && pet().y < 122, "jumping lets go (" + pet() + ")");
        }
        // Whoever flies later would run into the cliff.
        commands("fill -24 120 -24 24 132 24 minecraft:air", "fill -24 133 -24 24 145 24 minecraft:air");
    }

    private void swimming() {
        commands("fill 8 100 -20 24 119 20 minecraft:stone", "fill 9 101 -19 23 119 19 minecraft:water");
        // Straight ahead below the surface.
        commands("tp @p 16 112 17 180 0");
        context.waitTicks(5);
        mount(BeastKind.DARKWATER_TURTLE, 1);
        context.getInput().lookAt(180, 0);
        context.getInput().holdKey(o -> o.keyUp);
        context.waitTicks(12);
        Vec3 from = pet();
        context.waitTicks(20);
        double pace = pet().distanceTo(from);
        context.getInput().releaseKey(o -> o.keyUp);
        check(Math.abs(pace - 16) < 1.2, "a turtle swims 16 blocks a second (" + pace + ")");
        for (int grade : new int[] {1, 5}) {
            commands("tp @p 16 119 16 180 0");
            context.waitTicks(10);
            mount(BeastKind.DARKWATER_TURTLE, grade);
            var input = context.getInput();
            input.lookAt(180, 5);
            trace("float", 10);
            input.holdKey(o -> o.keyUp);
            trace("surface", 15);
            input.lookAt(180, 60);
            trace("dive", 12);
            check(server.computeOnServer(s -> player(s).isUnderWater() && player(s).hasEffect(net.minecraft.world.effect.MobEffects.CONDUIT_POWER)), "under water its rider can breathe");
            input.lookAt(0, 0);
            trace("back", 15);
            input.releaseKey(o -> o.keyUp);
            trace("hover", 15);
            input.lookAt(0, -50);
            input.holdKey(o -> o.keyUp);
            trace("up", 20);
            input.lookAt(90, 0);
            trace("ashore", 35);
            input.releaseKey(o -> o.keyUp);
            context.waitTicks(5);
            check(server.computeOnServer(s -> player(s).getAirSupply() == player(s).getMaxAirSupply()), "with all the air left");
            check(pet().distanceTo(seen()) < 0.2 && pet().y > 119.9, "it climbs ashore (" + pet() + ", server " + seen() + ")");
        }
    }
}
