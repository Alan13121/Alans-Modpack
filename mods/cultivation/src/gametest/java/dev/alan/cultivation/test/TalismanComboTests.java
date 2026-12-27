package dev.alan.cultivation.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.talisman.Charms;
import dev.alan.cultivation.talisman.Combo;
import dev.alan.cultivation.talisman.StrawMen;
import dev.alan.cultivation.talisman.StuckTalisman;
import dev.alan.cultivation.talisman.Talisman;
import dev.alan.cultivation.talisman.TalismanArts;
import dev.alan.cultivation.talisman.TalismanBook;
import dev.alan.cultivation.talisman.TalismanContent;
import dev.alan.cultivation.talisman.ThrownTalisman;
import dev.alan.cultivation.talisman.Volley;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/** Combinations on enemies and on blocks, volleys, thunder and quelling. Parts: talisman_combo, _combo_trap, _volley, _high and _combo_look. */
final class TalismanComboTests extends TalismanEffectTests {
    TalismanComboTests(ClientGameTestContext context, List<String> failures) { super(context, failures); }

    @Override void run(String part) {
        String only = part == null || "talisman".equals(part) ? null : part.substring("talisman_".length());
        if (only == null || only.equals("combo")) world(this::enemies);
        if (only == null || only.equals("combo_trap")) blocks();
        if (only == null || only.equals("volley")) volleys();
        if (only == null || only.equals("high")) world(this::high);
        if (only == null || only.equals("combo_look")) world(this::looks);
    }

    // --- shorthands

    private boolean stick(String tag, Talisman talisman, int quality) { return server.computeOnServer(s -> TalismanArts.stick(player(s), foe(s, tag), talisman, quality) == null); }

    /** One after the other on the same enemy. */
    private void both(String tag, Talisman one, Talisman other, int quality) {
        check(stick(tag, one, quality) && stick(tag, other, quality), one.key + " and " + other.key + " stick together");
    }

    private boolean knows(Combo combo) { return server.computeOnServer(s -> player(s).getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY).knows(combo)); }
    private boolean charmed(String tag) { return of(tag, Charms::charmed); }
    private boolean sealed(String tag) { return of(tag, e -> e != null && Arrays.sealed(e)); }
    private int count(Class<? extends Entity> type) {
        return server.computeOnServer(s -> {
            int sum = 0;
            for (var level : s.getAllLevels()) for (var entity : level.getAllEntities()) if (type.isInstance(entity)) sum++;
            return sum;
        });
    }

    private int carried(Talisman talisman) {
        return server.computeOnServer(s -> {
            int sum = 0;
            for (var stack : player(s).getInventory()) if (stack.is(TalismanContent.ITEMS.get(talisman))) sum += stack.getCount();
            return sum;
        });
    }

    private int lying() {
        return server.computeOnServer(s -> {
            int sum = 0;
            for (var level : s.getAllLevels()) for (var entity : level.getAllEntities()) if (entity instanceof ItemEntity item) sum += item.getItem().getCount();
            return sum;
        });
    }

    private void king(double z) {
        // Crowned before it is there: until then it would be a beast like any other, and set off every trap.
        server.runOnServer(s -> {
            var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(dev.alan.cultivation.CultivationMod.id("mountain_bear"));
            var king = (Beast) type.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            king.snapTo(0.5, 120, z, 0, 0);
            king.setNoAi(true);
            king.setGrade(3);
            king.addTag("foe");
            king.addTag("king");
            king.crown(BeastKind.FLAME_FOX);
            s.overworld().addFreshEntity(king);
        });
        context.waitTicks(2);
    }

    /** A second half on the same block, the way a throw would do it. */
    private void throwDown(Talisman talisman, int quality, double z) {
        place(0.5, 120, z + 2, 180, 38);
        hold(talisman, quality, 4);
        click();
    }

    private Combo there() {
        return server.computeOnServer(s -> {
            for (var entity : s.overworld().getAllEntities()) if (entity instanceof StuckTalisman sheet && sheet.combo() != null) return sheet.combo();
            return null;
        });
    }

    // --- on enemies

    private void enemies() {
        implosion();
        tomb();
        seed();
        chase();
        stone();
        thrall();
        straw();
        refusals();
        records();
    }

    private void implosion() {
        ready();
        summon("husk", "a", 0.5, -5.5, SLOW);
        summon("husk", "b", 6, -5.5, SLOW);
        summon("husk", "c", -5, -7.5, SLOW);
        summon("cow", "cow", 2.5, -3.5, "NoAI:1b");
        summon("villager", "villager", 1.5, -7.5, "NoAI:1b");
        king(-9.5);
        hold(Talisman.FLAME, 3, 4);
        click();
        check(worn("a") == 1, "the first half sticks");
        hold(Talisman.BINDING, 1, 4);
        click();
        check(worn("a") == 0 && held() == 3 && !sealed("a"), "the second one is used up, and neither of the two is left (" + worn("a") + ", " + held() + ")");
        context.waitTicks(4);
        double near = of("b", LivingEntity::getX);
        check(near < 5.5, "enemies are drawn in (" + near + ")");
        for (int i = 0; i < 30 && lost("a") == 0; i++) context.waitTick();
        check(lost("a") >= 44 && lost("a") < 46.1 && lost("b") >= 44 && lost("c") >= 44, "and it bursts twice as hard (" + lost("a") + ", " + lost("b") + ", " + lost("c") + ")");
        check(of("a", e -> e.distanceTo(foe(e.level().getServer(), "b"))) < 3.5 && of("a", e -> e.distanceTo(foe(e.level().getServer(), "c"))) < 3.5, "with all of them in one place");
        check(lost("king") > 0 && Math.abs(of("king", LivingEntity::getZ) + 9.5) < 0.3, "a king is hurt but stays where it is (" + lost("king") + ")");
        check(lost("cow") == 0 && lost("villager") == 0 && health() == 20, "nobody else is hurt (" + health() + ")");
        check(knows(Combo.IMPLOSION), "it is remembered");
        context.waitTicks(40);
        check(of("a", e -> !Arrays.sealed(e)), "nobody stays bound");
        clear();

        // Several of one kind count together, whichever came first.
        ready();
        summon("husk", "a", 0.5, -5.5, "NoAI:1b," + STURDY);
        server.runOnServer(s -> { for (int i = 0; i < 5; i++) TalismanArts.stick(player(s), foe(s, "a"), Talisman.FLAME, 3); });
        stick("a", Talisman.BINDING, 1);
        for (int i = 0; i < 40 && lost("a") == 0; i++) context.waitTick();
        check(lost("a") >= 132 && lost("a") < 134.1, "a stack of five counts whole (" + lost("a") + ")");
        clear();
        ready();
        summon("husk", "a", 0.5, -5.5, STURDY);
        stick("a", Talisman.BINDING, 5);
        check(sealed("a"), "bound first");
        stick("a", Talisman.FLAME, 1);
        for (int i = 0; i < 40 && lost("a") == 0; i++) context.waitTick();
        check(lost("a") >= 80 && lost("a") < 82.1 && !sealed("a"), "the other way round is the same, with the better quality, and the binding is over (" + lost("a") + ")");
        clear();
        // Of several kinds the latest that fits.
        ready();
        summon("husk", "a", 0.5, -5.5, "NoAI:1b," + STURDY);
        server.runOnServer(s -> server(s, "a", Talisman.FLAME, Talisman.FROST, Talisman.BINDING));
        check(worn("a") == 1 && count(Display.BlockDisplay.class) == 1, "the latest that fits is the other half (" + worn("a") + ")");
        clear();
    }

    private static void server(net.minecraft.server.MinecraftServer s, String tag, Talisman... all) { for (Talisman talisman : all) TalismanArts.stick(player(s), foe(s, tag), talisman, 1); }

    private void tomb() {
        ready();
        summon("husk", "a", 0.5, -4.5, STURDY);
        summon("husk", "b", 4.5, -5.5, STURDY);
        king(-7.5);
        both("a", Talisman.FROST, Talisman.BINDING, 5);
        context.waitTicks(2);
        check(about(lost("a"), 24) && about(lost("b"), 24) && sealed("a") && sealed("b"), "the ice hurts and holds everyone near (" + lost("a") + ", " + lost("b") + ")");
        check(count(Display.BlockDisplay.class) == 2 && !sealed("king") && lost("king") > 0, "each in a block of its own, except a king (" + count(Display.BlockDisplay.class) + ")");
        var stood = of("a", LivingEntity::position);
        float king = lost("king");
        context.waitTicks(80);
        check(of("a", LivingEntity::position).distanceTo(stood) < 0.2 && about(lost("a"), 24) && health() == 20, "for five seconds (" + stood + ", " + of("a", LivingEntity::position) + ", " + lost("a") + ", " + health() + ")");
        context.waitTicks(25);
        check(about(lost("a"), 48) && about(lost("b"), 48) && !sealed("a") && count(Display.BlockDisplay.class) == 0, "then the ice breaks and hurts them again (" + lost("a") + ")");
        check(lost("king") > king, "the king as well (" + king + ", " + lost("king") + ")");
        clear();
        // Whoever dies in it leaves no ice behind.
        ready();
        summon("husk", "a", 0.5, -4.5, STURDY);
        both("a", Talisman.BINDING, Talisman.FROST, 1);
        commands("kill @e[tag=a]");
        context.waitTicks(3);
        check(count(Display.BlockDisplay.class) == 0 && knows(Combo.ICE_TOMB), "the ice goes with whoever dies in it");
        clear();
    }

    private void seed() {
        ready();
        summon("husk", "a", 0.5, -4.5, "NoAI:1b," + STURDY);
        for (int i = 0; i < 6; i++) summon("husk", "s" + i, -2 + i, -7, "NoAI:1b," + STURDY);
        summon("cow", "cow", 1.5, -4.5, "NoAI:1b");
        both("a", Talisman.CHARM, Talisman.VINE, 1);
        int others = 0;
        for (int i = 0; i < 6; i++) if (charmed("s" + i)) others++;
        check(charmed("a") && others == 4 && !charmed("cow"), "the charm spreads to four others (" + others + ")");
        check(worn("a") == 1 && lost("a") == 0, "all of them show it, and nobody is hurt");
        empty();
        commands("clear @p");
        server.runOnServer(s -> player(s).setPos(0.5, 120, -2));
        place(0.5, 120, -2, 180, 10);
        click();
        check(!charmed("a") && worn("a") == 0 && held() == 0, "it can be ended by hand, but there is no paper to get back (" + held() + ")");
        context.waitTicks(400);
        others = 0;
        for (int i = 0; i < 6; i++) if (charmed("s" + i) || worn("s" + i) > 0) others++;
        check(others == 0 && knows(Combo.HEART_SEED), "after its time all of them are themselves again (" + others + ")");
        clear();
    }

    private void chase() {
        ready();
        // Behind a corner from where blades fly level.
        for (int i = 0; i < 4; i++) summon("husk", "s" + i, -7 + i * 5, i % 2 == 0 ? -10 : -3, "NoAI:1b," + STURDY);
        summon("husk", "a", 0.5, -5.5, "NoAI:1b," + STURDY);
        summon("cow", "cow", 1.5, -5.5, "NoAI:1b");
        commands("fill 12 120 -8 12 124 -2 minecraft:stone", "fill 14 120 -8 14 124 -2 minecraft:stone", "fill 12 120 -8 14 124 -8 minecraft:stone", "fill 12 120 -2 14 124 -2 minecraft:stone", "fill 12 124 -8 14 124 -2 minecraft:stone");
        summon("husk", "w", 13.5, -5, "NoAI:1b," + STURDY);
        both("a", Talisman.BLADES, Talisman.SWIFT, 1);
        context.waitTicks(12);
        context.takeScreenshot("combo-soul-chase");
        context.waitTicks(100);
        boolean all = true;
        for (int i = 0; i < 4; i++) all &= lost("s" + i) >= 12;
        check(all && lost("a") >= 12, "the blades find everyone, high and low (" + lost("a") + ", " + lost("s0") + ", " + lost("s1") + ", " + lost("s2") + ", " + lost("s3") + ")");
        check(lost("w") == 0 && lost("cow") == 0 && health() == 20, "except behind walls, and never a cow (" + lost("w") + ")");
        clear();
        ready();
        summon("husk", "a", 0.5, -5.5, "NoAI:1b," + STURDY);
        both("a", Talisman.BLADES, Talisman.SWIFT, 1);
        context.waitTicks(110);
        check(lost("a") >= 24 && lost("a") <= 12 * 36, "with one enemy they come back to it (" + lost("a") + ")");
        clear();
        ready();
        king(-5.5);
        both("king", Talisman.BLADES, Talisman.SWIFT, 1);
        context.waitTicks(60);
        check(lost("king") > 0 && knows(Combo.SOUL_CHASE), "kings are fair game (" + lost("king") + ")");
        clear();
    }

    private void stone() {
        ready();
        summon("husk", "a", 0.5, -3.5, SLOW);
        summon("husk", "b", 0.5, -9.5, SLOW);
        summon("husk", "c", 8.5, -9.5, SLOW);
        hold(Talisman.MOUNTAIN, 1, 4);
        click();
        hold(Talisman.SWIFT, 1, 4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        check(about(lost("a"), 7.2) && held() == 3, "swiftness can be thrown at an enemy that wears the other half (" + lost("a") + ", " + held() + ")");
        context.waitTicks(40);
        check(of("a", LivingEntity::getZ) < -11 && about(lost("a"), 14.4), "it flies away from the thrower and is hurt again where it ends (" + of("a", LivingEntity::position) + ", " + lost("a") + ")");
        check(about(lost("b"), 7.2) && lost("c") == 0, "whoever was in the way is hurt, others are not (" + lost("b") + ")");
        clear();
        ready();
        king(-6.5);
        both("king", Talisman.MOUNTAIN, Talisman.SWIFT, 1);
        context.waitTicks(30);
        check(Math.abs(of("king", LivingEntity::getZ) + 6.5) < 0.3 && lost("king") > 7.3 && knows(Combo.FLYING_STONE), "a king is hurt twice but does not fly (" + lost("king") + ")");
        clear();
    }

    private void thrall() {
        ready();
        summon("husk", "a", 0.5, -4.5, "attributes:[{id:\"minecraft:max_health\",base:1000d},{id:\"minecraft:attack_damage\",base:10d}],Health:1000f");
        double tall = of("a", e -> (double) e.getBbHeight());
        summon("husk", "b", 5.5, -6.5, SLOW);
        both("a", Talisman.CHARM, Talisman.GIANT, 1);
        context.waitTicks(8);
        check(charmed("a") && about(of("a", e -> (double) e.getBbHeight()) / tall, 1.5), "a thrall king is half as tall again (" + of("a", e -> (double) e.getBbHeight()) / tall + ")");
        context.takeScreenshot("combo-thrall-king");
        for (int i = 0; i < 200 && lost("b") == 0; i++) context.waitTick();
        check(lost("b") >= 20 && lost("b") < 40, "and strikes twice as hard (" + lost("b") + ")");
        for (int i = 0; i < 420 && charmed("a"); i++) context.waitTick();
        context.waitTicks(5);
        check(!charmed("a") && about(of("a", e -> (double) e.getBbHeight()) / tall, 1) && worn("a") == 0, "until the charm ends");
        clear();
        ready();
        summon("skeleton", "a", 0.5, -4.5, "equipment:{mainhand:{id:\"minecraft:bow\"},head:{id:\"minecraft:iron_helmet\"}}");
        commands("fill -3 122 -8 3 122 -2 minecraft:stone");
        both("a", Talisman.CHARM, Talisman.GIANT, 5);
        context.waitTicks(10);
        check(of("a", e -> e.getBbHeight()) < 2.1 && charmed("a") && knows(Combo.THRALL_KING), "without room it does not grow into the ceiling");
        commands("fill -3 122 -8 3 122 -2 minecraft:air");
        context.waitTicks(10);
        check(of("a", e -> e.getBbHeight()) > 2.5, "but as soon as there is some");
        clear();
    }

    private void straw() {
        ready();
        commands("item replace entity @p armor.head with minecraft:diamond_helmet");
        summon("husk", "a", 0.5, -6.5, SLOW);
        summon("husk", "b", 7.5, -8.5, "");
        summon("creeper", "c", -7.5, -8.5, "");
        king(-14.5);
        both("a", Talisman.CHARM, Talisman.STEALTH, 1);
        context.waitTicks(3);
        check(count(Mannequin.class) == 1 && !charmed("a") && worn("a") == 0, "a figure stands there, and nobody is charmed");
        check(server.computeOnServer(s -> {
            for (var entity : s.overworld().getAllEntities()) if (entity instanceof Mannequin figure) return figure.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET);
            return false;
        }), "dressed like the player");
        context.waitTicks(20);
        context.takeScreenshot("combo-straw-man");
        check(of("b", e -> ((Mob) e).getTarget() instanceof Mannequin) && of("a", e -> ((Mob) e).getTarget() instanceof Mannequin), "every monster is after it");
        check(of("king", e -> !StrawMen.fooled(e)), "but no king");
        // Standing right beside them.
        place(5.5, 120, -8.5, 90, 0);
        context.waitTicks(80);
        check(health() == 20 && count(Mannequin.class) == 1, "the player beside them is left alone, and the figure takes no harm (" + health() + ")");
        check(server.computeOnServer(s -> {
            for (BlockPos pos : BlockPos.betweenClosed(-10, 119, -14, 10, 119, 2)) if (!s.overworld().getBlockState(pos).is(Blocks.GRASS_BLOCK)) return false;
            return true;
        }), "a creeper that falls for it breaks no block");
        for (int i = 0; i < 130 && count(Mannequin.class) > 0; i++) context.waitTick();
        context.waitTicks(1);
        check(count(Mannequin.class) == 0 && lost("a") >= 12 && lost("b") > 0 && health() == 20, "after ten seconds it bursts among them (" + lost("a") + ", " + health() + ")");
        for (int i = 0; i < 60 && of("a", e -> ((Mob) e).getTarget() == null); i++) context.waitTick();
        check(of("a", e -> ((Mob) e).getTarget() instanceof ServerPlayer) && knows(Combo.STRAW_MAN), "then they see the player again");
        commands("clear @p");
        clear();
    }

    private void refusals() {
        ready();
        king(-6.5);
        for (Talisman first : new Talisman[] {Talisman.FLAME, Talisman.FROST, Talisman.VINE}) {
            stick("king", first, 1);
            Talisman second = first == Talisman.VINE ? Talisman.CHARM : Talisman.BINDING;
            hold(second, 5, 4);
            click();
            check(held() == 4 && says("cultivation.talisman.boss") && !sealed("king"), first.key + " and " + second.key + " do not combine on a king: " + overlay());
            context.waitTicks(30);
        }
        clear();
        ready();
        summon("husk", "a", 0.5, -3.5, "NoAI:1b," + STURDY);
        for (Talisman talisman : new Talisman[] {Talisman.SWIFT, Talisman.STEALTH, Talisman.GIANT, Talisman.PASSAGE}) {
            hold(talisman, 1, 4);
            click();
            check(held() == 4 && worn("a") == 0 && says("cultivation.talisman.misplaced"), talisman.key + " alone still does not stick to an enemy: " + overlay());
        }
        clear();
        // What a friend wears never combines.
        ready();
        pet(BeastKind.GOLDREND_WOLF, 1);
        server.runOnServer(s -> TalismanArts.stick(player(s), dev.alan.cultivation.pet.Pets.body(player(s)), Talisman.SWIFT, 1));
        check(server.computeOnServer(s -> TalismanArts.stick(player(s), dev.alan.cultivation.pet.Pets.body(player(s)), Talisman.BLADES, 1) != null), "a swift pet cannot be made to burst");
        server.runOnServer(s -> dev.alan.cultivation.pet.Pets.stow(player(s)));
        clear();
    }

    private void records() {
        var known = server.computeOnServer(s -> player(s).getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY));
        check(known.combos().size() == 7, "seven of them work on enemies (" + known.combos() + ")");
        check(context.computeOnClient(mc -> mc.player.getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY)).equals(known), "the client knows as well");
        commands("kill @p");
        context.waitTicks(20);
        check(server.computeOnServer(s -> player(s).getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY)).equals(known), "death does not take that away");
        commands("cultivation path cultivation:demon", "cultivation realm 3", "cultivation avatar");
        context.waitTicks(5);
        server.runOnServer(s -> Avatar.swap(player(s)));
        context.waitTicks(5);
        check(server.computeOnServer(s -> Avatar.active(player(s)) && player(s).getAttachedOrElse(TalismanContent.BOOK, TalismanBook.EMPTY).equals(known)), "and both bodies share it");
    }

    // --- on blocks

    private void blocks() {
        var save = world(() -> {
            together();
            each();
            jar();
            kept();
        });
        try (TestSingleplayerContext world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(20);
            check(stuck() == 4 && traps() == 3, "all of them are there after a restart (" + stuck() + ", " + traps() + ")");
            check(count(Mannequin.class) == 0 && count(Display.BlockDisplay.class) == 0, "but no straw man and no ice");
            check(knows(Combo.INTO_THE_JAR) && knows(Combo.IMPLOSION), "what was tried is still known");
            // The combined one gives every sheet back.
            commands("clear @p");
            place(0.5, 120, -8.5, 180, 38);
            empty();
            click();
            check(carried(Talisman.FLAME) == 3 && carried(Talisman.BINDING) == 1 && stuck() == 3, "tearing one off gives back every sheet (" + carried(Talisman.FLAME) + ", " + carried(Talisman.BINDING) + ")");
            ready();
            summon("husk", "a", 10.5, -10.5, "NoAI:1b," + STURDY);
            context.waitTicks(4);
            check(about(lost("a"), 24) && sealed("a"), "one that was saved still works, with its quality (" + lost("a") + ")");
            summon("husk", "b", -10.5, 0.5, STURDY);
            context.waitTicks(6);
            check(of("b", LivingEntity::getZ) > 8 && sealed("b"), "and so does the jar (" + of("b", LivingEntity::position) + ")");
        }
    }

    /** How sheets on blocks come together. */
    private void together() {
        for (int i = 0; i < 3; i++) onFloor(Talisman.FLAME, i + 1, 0.3 + i * 0.2, -5.5);
        onFloor(Talisman.FLAME, 5, 1.5, -5.5);
        check(stuck() == 4 && traps() == 4, "four of a kind");
        throwDown(Talisman.BINDING, 2, -5.5);
        check(held() == 3 && stuck() == 2 && traps() == 2 && there() == Combo.IMPLOSION, "a binding one thrown at the same block joins all of them there, but not the next block (" + held() + ", " + stuck() + ", " + traps() + ")");
        context.takeScreenshot("combo-trap");
        click();
        check(held() == 3 && says("cultivation.talisman.misplaced"), "one is enough: " + overlay());
        commands("clear @p");
        empty();
        place(0.5, 120, -3.5, 180, 38);
        click();
        check(carried(Talisman.FLAME) == 3 && carried(Talisman.BINDING) == 1 && stuck() == 1 && traps() == 1, "torn off, all of them come back (" + carried(Talisman.FLAME) + ", " + carried(Talisman.BINDING) + ")");
        commands("clear @p");
        clear();
        // What stands on no block together either.
        onFloor(Talisman.FLAME, 1, 0.5, -5.5);
        for (Talisman talisman : new Talisman[] {Talisman.CHARM, Talisman.SWIFT, Talisman.GIANT, Talisman.STEALTH, Talisman.QUELL}) {
            throwDown(talisman, 1, -5.5);
            check(held() == 4 && there() == null && says("cultivation.talisman.misplaced"), talisman.key + " does not go with flame: " + overlay());
        }
        throwDown(Talisman.FROST, 1, -5.5);
        check(stuck() == 2 && there() == null, "two elements stay two traps");
        clear();
        // The block goes: everything falls down.
        onFloor(Talisman.MOUNTAIN, 1, 0.5, -5.5);
        throwDown(Talisman.SWIFT, 1, -5.5);
        check(there() == Combo.FLYING_STONE, "a flying stone waits");
        place(0.5, 120, 6, 180, 0);
        commands("setblock 0 119 -6 minecraft:air");
        context.waitTicks(15);
        check(stuck() == 0 && traps() == 0 && lying() == 2, "without its block both fall off (" + lying() + ")");
        clear();
        commands("clear @p");
    }

    private void trapped(Talisman first, Talisman second, int quality) {
        onFloor(first, quality, 0.5, -5.5);
        throwDown(second, 1, -5.5);
        commands("clear @p");
        place(0.5, 120, 8, 180, 10);
    }

    private void each() {
        trapped(Talisman.FLAME, Talisman.BINDING, 3);
        summon("husk", "b", 6.5, -5.5, SLOW);
        summon("cow", "cow", 0.5, -5.5, "NoAI:1b");
        context.waitTicks(5);
        check(traps() == 1, "a cow does not set it off");
        summon("husk", "a", 0.5, -4.5, SLOW);
        for (int i = 0; i < 30 && lost("a") == 0; i++) context.waitTick();
        check(lost("a") >= 44 && lost("b") >= 44 && lost("cow") == 0 && stuck() == 0, "implosion as a trap (" + lost("a") + ", " + lost("b") + ")");
        clear();

        trapped(Talisman.FROST, Talisman.BINDING, 1);
        summon("husk", "a", 0.5, -4.5, STURDY);
        context.waitTicks(3);
        check(about(lost("a"), 7.2) && sealed("a") && count(Display.BlockDisplay.class) == 1, "ice tomb as a trap (" + lost("a") + ")");
        clear();

        trapped(Talisman.VINE, Talisman.CHARM, 1);
        king(-5.5);
        context.waitTicks(15);
        check(traps() == 1 && lost("king") == 0, "a king does not even set off a heart seed");
        commands("kill @e[tag=king]");
        context.waitTicks(3);
        summon("husk", "b", 4.5, -5.5, "NoAI:1b," + STURDY);
        summon("husk", "a", 0.5, -4.5, "NoAI:1b," + STURDY);
        context.waitTicks(3);
        check(charmed("a") && charmed("b") && traps() == 0, "heart seed as a trap: whoever walked into it is the first");
        clear();

        trapped(Talisman.BLADES, Talisman.SWIFT, 1);
        summon("husk", "b", 7.5, -9.5, "NoAI:1b," + STURDY);
        summon("husk", "a", 0.5, -4.5, "NoAI:1b," + STURDY);
        context.waitTicks(60);
        check(lost("a") >= 12 && lost("b") >= 12, "soul chase as a trap (" + lost("a") + ", " + lost("b") + ")");
        clear();

        trapped(Talisman.MOUNTAIN, Talisman.SWIFT, 1);
        summon("husk", "a", 0.5, -4.5, SLOW);
        context.waitTicks(45);
        check(of("a", LivingEntity::getZ) < -12 && about(lost("a"), 14.4), "flying stone from the floor flies the way its owner looked (" + of("a", LivingEntity::position) + ", " + lost("a") + ")");
        clear();
        commands("fill -3 120 -7 3 123 -7 minecraft:stone");
        put(Talisman.MOUNTAIN, 1, new Vec3(0.5, 121.5, -6), new BlockPos(0, 121, -7), Direction.SOUTH);
        place(0.5, 120, -2, 180, 2);
        hold(Talisman.SWIFT, 1, 4);
        click();
        check(there() == Combo.FLYING_STONE, "on a wall as well");
        place(6.5, 120, 0.5, 90, 10);
        summon("husk", "a", 0.5, -4.5, SLOW);
        context.waitTicks(45);
        check(of("a", LivingEntity::getZ) > 3, "from a wall it flies straight away from it (" + of("a", LivingEntity::position) + ")");
        clear();

        // A king walks into those that hurt.
        trapped(Talisman.FROST, Talisman.BINDING, 1);
        king(-5.5);
        context.waitTicks(3);
        check(lost("king") > 0 && !sealed("king") && count(Display.BlockDisplay.class) == 0, "a king is only hurt by the ice (" + lost("king") + ")");
        clear();
        commands("clear @p");
    }

    private void jar() {
        onFloor(Talisman.PASSAGE, 1, 0.5, -5.5);
        throwDown(Talisman.BINDING, 5, -5.5);
        check(there() == Combo.INTO_THE_JAR && traps() == 1 && held() == 3, "a binding one on a passage makes a jar");
        place(0.5, 120, 8, 180, 10);
        summon("husk", "a", 0.5, -4.5, SLOW);
        context.waitTicks(15);
        check(traps() == 1 && of("a", LivingEntity::getZ) < -4, "without the other end nothing happens");
        onFloor(Talisman.PASSAGE, 1, 15.5, 10.5);
        context.waitTicks(30);
        check(of("a", LivingEntity::getX) > 13 && sealed("a") && worn("a") == 1, "with it the enemy is carried off and bound (" + of("a", LivingEntity::position) + ")");
        check(stuck() == 2 && traps() == 0 && there() == null, "the passage stays, only the binding one is gone (" + stuck() + ")");
        place(0.5, 120, -2.5, 180, 0);
        walk();
        check(me().x > 13, "and the player can still walk through (" + me() + ")");
        // A jar at both ends does not send it back and forth.
        clear();
        onFloor(Talisman.PASSAGE, 1, 0.5, -5.5);
        onFloor(Talisman.PASSAGE, 1, 15.5, -5.5);
        throwDown(Talisman.BINDING, 1, -5.5);
        place(15.5, 120, -3.5, 180, 38);
        hold(Talisman.BINDING, 1, 4);
        click();
        check(traps() == 2, "a jar at both ends (" + traps() + ")");
        place(0.5, 120, 8, 180, 10);
        king(-5.5);
        pet(BeastKind.FLAME_FOX, 1);
        server.runOnServer(s -> dev.alan.cultivation.pet.Pets.body(player(s)).setPos(1.5, 120, -5.5));
        context.waitTicks(15);
        check(traps() == 2 && of("king", LivingEntity::getX) < 2, "neither a king nor a pet falls for it");
        server.runOnServer(s -> dev.alan.cultivation.pet.Pets.stow(player(s)));
        commands("kill @e[tag=king]");
        summon("husk", "a", 0.5, -4.5, STURDY);
        context.waitTicks(30);
        check(of("a", LivingEntity::getX) > 13 && traps() == 1 && sealed("a"), "whoever arrives at the second jar stays there (" + of("a", LivingEntity::position) + ", " + traps() + ")");
        clear();
        commands("clear @p");
    }

    private void kept() {
        // Put there the way the first version saved them.
        server.runOnServer(s -> {
            var data = new CompoundTag();
            data.putString("talisman", "flame");
            data.putString("face", "up");
            data.putIntArray("block", new int[] {-6, 119, -11});
            data.putIntArray("owner", net.minecraft.core.UUIDUtil.uuidToIntArray(player(s).getUUID()));
            data.putInt("quality", 4);
            data.putFloat("attack", 2);
            var old = new StuckTalisman(TalismanContent.STUCK, s.overworld());
            old.load(TagValueInput.create(ProblemReporter.DISCARDING, s.registryAccess(), data));
            old.snapTo(-5.5, 120.01, -10.5, 0, 0);
            s.overworld().addFreshEntity(old);
            check(old.talisman() == Talisman.FLAME && old.quality() == 4 && old.combo() == null && old.belongsTo(player(s)), "talismans from before there were combinations are read as they were");
        });
        check(traps() == 1, "and still wait");
        summon("husk", "a", -5.5, -9.5, "NoAI:1b," + STURDY);
        context.waitTicks(3);
        check(lost("a") >= 32 && lost("a") < 34, "with their strength (" + lost("a") + ")");
        clear();
        for (int i = 0; i < 3; i++) onFloor(Talisman.FLAME, 2, 0.3 + i * 0.2, -10.5);
        throwDown(Talisman.BINDING, 4, -10.5);
        onFloor(Talisman.FROST, 1, 10.5, -10.5);
        place(10.5, 120, -8.5, 180, 38);
        hold(Talisman.BINDING, 5, 4);
        click();
        onFloor(Talisman.PASSAGE, 1, -10.5, 0.5);
        onFloor(Talisman.PASSAGE, 1, -10.5, 10.5);
        place(-10.5, 120, 3, 180, 38);
        click();
        check(stuck() == 4 && traps() == 3, "an implosion, a tomb and a jar with its other end (" + stuck() + ", " + traps() + ")");
        // They must not be there afterwards.
        place(0.5, 120, 18, 180, 10);
        summon("husk", "a", 0.5, 14, STURDY);
        summon("husk", "b", 8.5, 14, STURDY);
        both("a", Talisman.CHARM, Talisman.STEALTH, 1);
        both("b", Talisman.BINDING, Talisman.FROST, 1);
        check(count(Mannequin.class) == 1 && count(Display.BlockDisplay.class) >= 1, "a straw man and a block of ice while the world closes");
        commands("kill @e[tag=foe]");
        both2();
    }

    /** Again, as the ice went with the dead. */
    private void both2() {
        summon("husk", "z", 8.5, 14, "NoAI:1b," + STURDY);
        both("z", Talisman.BINDING, Talisman.FROST, 1);
        check(count(Display.BlockDisplay.class) == 1, "ice again");
        commands("tag @e[tag=z] add gone");
    }

    // --- volleys

    private void press(int ticks) {
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(ticks);
    }

    private void letGo() { context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT); }
    private int circling() { return count(Volley.class); }
    private int all(Talisman talisman) { return carried(talisman) + lying() + count(ThrownTalisman.class); }

    private void volleys() {
        var save = world(() -> {
            // Up in the air, where the first one meets nobody.
            place(0.5, 120, 0.5, 180, -60);
            for (int i = 0; i < 3; i++) summon("husk", "s" + i, -5 + i * 5, -8 - i * 2, "NoAI:1b," + STURDY);
            summon("cow", "cow", 0.5, -5, "NoAI:1b");
            summon("husk", "w", 0.5, 12.5, "NoAI:1b," + STURDY);
            commands("fill -3 120 10 3 124 10 minecraft:stone");
            hold(Talisman.FLAME, 1, 20);
            press(10);
            check(held() == 19 && circling() == 0, "the first one flies at once, and only that one (" + held() + ")");
            context.waitTicks(20);
            check(held() == 19 && circling() == 1 && server.computeOnServer(s -> {
                for (var entity : s.overworld().getAllEntities()) if (entity instanceof Volley volley) return volley.count();
                return 0;
            }) == 19, "after a second the rest circle, still in the hand (" + held() + ")");
            letGo();
            context.waitTicks(2);
            check(held() == 0 && circling() == 0, "let go, all of them fly (" + held() + ", " + circling() + ")");
            int[] most = new int[3];
            for (int i = 0; i < 25; i++) {
                context.waitTick();
                for (int n = 0; n < 3; n++) most[n] = Math.max(most[n], worn("s" + n));
            }
            check(most[0] + most[1] + most[2] == 19 && Math.min(most[0], Math.min(most[1], most[2])) == 6 && worn("w") == 0 && worn("cow") == 0, "evenly over everyone in sight (" + most[0] + ", " + most[1] + ", " + most[2] + ")");
            context.waitTicks(30);
            check(lost("s0") > 12 && lost("s1") > 12 && lost("s2") > 12 && lost("w") == 0 && lost("cow") == 0 && health() == 20, "and go off together (" + lost("s0") + ", " + lost("s1") + ", " + lost("s2") + ")");
            clear();
            commands("clear @p");

            // At most 32, on one enemy.
            place(0.5, 120, 0.5, 180, -60);
            summon("husk", "a", 0.5, -10, "NoAI:1b," + STURDY);
            hold(Talisman.FROST, 1, 64);
            press(30);
            letGo();
            context.waitTicks(3);
            check(held() == 31, "no more than thirty-two at once (" + held() + ")");
            context.waitTicks(45);
            check(about(lost("a"), 7.2 * (1 + 0.5 * 31)), "all on one, as a stack (" + lost("a") + ")");
            clear();
            commands("clear @p");

            // Too short, and without anyone.
            place(0.5, 120, 0.5, 180, -60);
            hold(Talisman.FLAME, 1, 8);
            press(12);
            letGo();
            context.waitTicks(15);
            check(held() == 7, "let go too early nothing more happens (" + held() + ")");
            press(30);
            letGo();
            context.waitTicks(5);
            check(held() == 6 && says("cultivation.talisman.volley.none"), "without an enemy they stay in the hand (" + held() + "): " + overlay());
            clear();
            commands("clear @p");
            // Other kinds go on as before.
            place(0.5, 120, 0.5, 180, 38);
            hold(Talisman.PASSAGE, 1, 8);
            press(22);
            letGo();
            context.waitTicks(3);
            check(held() <= 5 && circling() == 0, "a passage talisman is still thrown again and again (" + held() + ")");
            clear();
            commands("clear @p");

            interrupted();

            // A target that dies on the way: another one gets them, or the player.
            place(0.5, 120, 0.5, 180, -60);
            summon("husk", "a", 0.5, -20, "NoAI:1b," + STURDY);
            hold(Talisman.FLAME, 1, 11);
            press(30);
            letGo();
            context.waitTicks(3);
            check(count(ThrownTalisman.class) == 10 || count(ThrownTalisman.class) == 11, "ten on their way (" + count(ThrownTalisman.class) + ")");
            commands("tp @e[tag=a] 0 -300 0", "kill @e[tag=a]");
            context.waitTicks(25);
            check(carried(Talisman.FLAME) == 10, "without anybody left they come back (" + carried(Talisman.FLAME) + ", " + lying() + ")");
            clear();
            commands("clear @p");

            // Leaving the game while they fly.
            place(0.5, 120, 0.5, 180, -60);
            summon("husk", "a", 0.5, -22, "NoAI:1b," + STURDY);
            hold(Talisman.VINE, 2, 13);
            press(30);
            letGo();
            for (int i = 0; i < 10 && count(ThrownTalisman.class) < 12; i++) context.waitTick();
            check(held() == 0 && count(ThrownTalisman.class) >= 12, "twelve in the air when the world closes (" + count(ThrownTalisman.class) + ")");
        });
        try (TestSingleplayerContext world = save.open()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(10);
            check(carried(Talisman.VINE) >= 12 && carried(Talisman.VINE) <= 13 && count(ThrownTalisman.class) == 0 && circling() == 0, "all of them are back in the bag (" + carried(Talisman.VINE) + ")");
        }
    }

    private void interrupted() {
        for (String how : new String[] {"slot", "swap", "death", "travel", "drop"}) {
            place(0.5, 120, 0.5, 180, -60);
            context.getInput().pressKey(o -> o.keyHotbarSlots[0]);
            commands("clear @p", "kill @e[type=item]");
            summon("husk", "a", 0.5, -18, "NoAI:1b," + STURDY);
            hold(Talisman.FLAME, 1, 21);
            press(32);
            // The very first one has long dropped somewhere.
            commands("kill @e[type=item]");
            check(circling() == 1 && held() == 20, "twenty circle before " + how + " (" + held() + ")");
            switch (how) {
                case "slot" -> context.getInput().pressKey(o -> o.keyHotbarSlots[4]);
                case "swap" -> commands("item replace entity @p weapon.offhand with minecraft:stick");
                case "death" -> commands("kill @p");
                case "travel" -> commands("execute in minecraft:the_nether run tp @p 0.5 100 0.5");
                default -> context.getInput().pressKey(o -> o.keyDrop);
            }
            if (how.equals("swap")) context.getInput().pressKey(o -> o.keySwapOffhand);
            context.waitTicks(4);
            letGo();
            context.waitTicks(how.equals("travel") ? 60 : 30);
            boolean flown = how.equals("drop") || how.equals("swap");
            int there = all(Talisman.FLAME) + worn("a");
            if (!flown) check(there == 20 && circling() == 0 && worn("a") == 0 && (how.equals("travel") || lost("a") == 0), how + ": they stop circling, and none is lost or doubled (" + there + ", " + circling() + ")");
            else {
                int used = lost("a") == 0 ? 0 : Math.round((lost("a") / 12 - 1) / 0.5f) + 1;
                check(circling() == 0 && there + used >= 19 && there + used <= 21, how + ": none is lost or doubled (" + there + " left, " + used + " used, " + lost("a") + ")");
            }
            context.getInput().pressKey(o -> o.keyHotbarSlots[0]);
            if (how.equals("travel")) commands("execute in minecraft:overworld run tp @p 0.5 120 0.5");
            context.waitTicks(how.equals("travel") ? 60 : 5);
            commands("clear @p", "gamemode survival @p");
            clear();
        }
    }

    // --- thunder and quelling

    private void high() {
        ready();
        commands("setblock 0 119 -4 minecraft:exposed_cut_copper", "setblock 1 120 -4 minecraft:oak_planks", "setblock 2 120 -4 minecraft:lightning_rod", "gamerule fire_spread_radius_around_player 128");
        summon("husk", "a", 0.5, -3.5, "NoAI:1b," + STURDY);
        summon("creeper", "b", 3.5, -4.5, "NoAI:1b," + STURDY);
        summon("pig", "pig", -0.5, -4.5, "NoAI:1b");
        summon("villager", "villager", -0.8, -3, "NoAI:1b");
        for (int i = 0; i < 4; i++) summon("husk", "s" + i, -3 + i, -7, "NoAI:1b," + STURDY);
        summon("husk", "far", 0.5, -14, "NoAI:1b," + STURDY);
        commands("cultivation path cultivation:body", "cultivation realm 2");
        int layers = server.computeOnServer(s -> dev.alan.cultivation.body.BodyArts.tempering(player(s)).thunder());
        float attack = server.computeOnServer(s -> (float) dev.alan.cultivation.Cultivations.attackBonus(player(s)));
        throwAt(Talisman.THUNDER, 1);
        check(worn("a") == 1 && lost("a") == 0, "thunder sticks and waits like an element");
        float hit = blast("a");
        context.takeScreenshot("talisman-thunder");
        int struck = 0;
        for (String tag : new String[] {"b", "s0", "s1", "s2", "s3"}) if (lost(tag) > 0) struck++;
        check(about(hit, 3 * (12 + attack)) && struck == 4 && lost("far") == 0, "three times as strong, and it leaps to four others (" + hit + ", " + struck + ")");
        context.waitTicks(20);
        check(count(net.minecraft.world.entity.monster.Witch.class) == 0 && of("villager", e -> e != null) && of("pig", e -> e instanceof net.minecraft.world.entity.animal.pig.Pig) && lost("pig") == 0 && health() == server.computeOnServer(s -> player(s).getMaxHealth()) || lost("pig") == 0, "nobody is changed or hurt besides");
        check(of("b", e -> !((net.minecraft.world.entity.monster.Creeper) e).isPowered()), "a creeper is not charged by it");
        check(server.computeOnServer(s -> {
            for (BlockPos pos : BlockPos.betweenClosed(-8, 119, -12, 8, 123, 4)) if (s.overworld().getBlockState(pos).is(Blocks.FIRE)) return false;
            return s.overworld().getBlockState(new BlockPos(1, 120, -4)).is(Blocks.OAK_PLANKS) && net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.overworld().getBlockState(new BlockPos(0, 119, -4)).getBlock()).getPath().equals("exposed_cut_copper");
        }), "no fire, and copper stays as it is");
        check(server.computeOnServer(s -> dev.alan.cultivation.body.BodyArts.tempering(player(s)).thunder()) == layers, "it tempers nobody");
        clear();
        commands("cultivation reset");
        context.waitTicks(5);

        ready();
        summon("husk", "a", 0.5, -3.5, "NoAI:1b," + STURDY);
        server.runOnServer(s -> { for (int i = 0; i < 3; i++) TalismanArts.stick(player(s), foe(s, "a"), Talisman.THUNDER, 1); });
        check(about(blast("a"), 72), "three at once (" + lost("a") + ")");
        clear();
        place(0.5, 120, 8, 180, 0);
        onFloor(Talisman.THUNDER, 2, 0.5, -5.5);
        check(traps() == 1, "a trap of thunder");
        summon("husk", "a", 0.5, -4.5, "NoAI:1b," + STURDY);
        context.waitTicks(3);
        check(about(lost("a"), 48) && traps() == 0, "goes off (" + lost("a") + ")");
        clear();
        ready();
        summon("husk", "a", 0.5, -3.5, "NoAI:1b," + STURDY);
        summon("husk", "b", 3, -3.5, "NoAI:1b," + STURDY);
        stick("a", Talisman.FLAME, 1);
        context.waitTicks(14);
        stick("b", Talisman.THUNDER, 1);
        blast("a");
        context.waitTicks(3);
        check(worn("b") == 0, "and it is chained like the others");
        // Neither combines nor gathers.
        stick("a", Talisman.THUNDER, 1);
        stick("a", Talisman.BINDING, 1);
        check(worn("a") == 2, "it combines with nothing");
        clear();
        place(0.5, 120, 0.5, 180, 38);
        hold(Talisman.THUNDER, 1, 10);
        press(26);
        letGo();
        context.waitTicks(3);
        check(circling() == 0 && held() < 8, "nor does it circle (" + held() + ")");
        clear();
        commands("clear @p");
        quelling();
    }

    private void quelling() {
        // Whoever is no beast.
        ready();
        for (String type : new String[] {"husk", "cow", "wither"}) {
            place(0.5, 120, 0.5, 180, type.equals("cow") ? 13 : 5);
            summon(type, "a", 0.5, -3.5, "NoAI:1b");
            hold(Talisman.QUELL, 1, 4);
            click();
            check(held() == 4 && worn("a") == 0 && !sealed("a") && says("cultivation.talisman.misplaced"), "quelling does nothing to a " + type + ": " + overlay());
            clear();
        }
        // An ordinary beast.
        ready();
        summon("cultivation:goldrend_wolf", "a", 0.5, -3.5, "grade:3");
        throwAt(Talisman.QUELL, 1);
        check(held() == 3 && worn("a") == 1 && sealed("a"), "a beast is held (" + held() + ")");
        var stood = of("a", LivingEntity::position);
        place(0.5, 120, stood.z + 1.8, 180, 10);
        float before = lost("a");
        server.runOnServer(s -> foe(s, "a").hurtServer(s.overworld(), s.overworld().damageSources().magic(), 10));
        check(about(lost("a") - before, 13), "and takes thirty percent more damage (" + (lost("a") - before) + ")");
        context.waitTicks(250);
        check(of("a", LivingEntity::position).distanceTo(stood) < 0.3 && health() == 20 && sealed("a"), "for fifteen seconds");
        context.waitTicks(50);
        check(!sealed("a") && worn("a") == 0, "and no longer");
        clear();
        // Torn off.
        ready();
        summon("cultivation:goldrend_wolf", "a", 0.5, -2.5, "grade:1");
        throwAt(Talisman.QUELL, 1);
        empty();
        var there = of("a", e -> e.position());
        place(there.x, 120, there.z + 2, 180, 25);
        click();
        check(held() == 1 && !sealed("a") && worn("a") == 0, "a hand frees it again");
        clear();
        commands("clear @p");

        // A king in the middle of its move.
        ready();
        commands("summon cultivation:mountain_bear 0.5 120 -5.5 {Tags:[\"foe\",\"king\"],grade:3}");
        context.waitTicks(2);
        server.runOnServer(s -> ((Beast) foe(s, "king")).crown(BeastKind.FLAME_FOX));
        for (int i = 0; i < 300 && !of("king", e -> ((Beast) e).readying()); i++) context.waitTick();
        check(of("king", e -> ((Beast) e).readying()), "the king is about to strike");
        health(20);
        check(stick("king", Talisman.QUELL, 1) && of("king", e -> !((Beast) e).readying() && Arrays.sealed(e)), "and is stopped in the middle of it");
        stood = of("king", LivingEntity::position);
        float limit = server.computeOnServer(s -> {
            var king = (Beast) foe(s, "king");
            float had = king.getHealth();
            king.hurtServer(s.overworld(), s.overworld().damageSources().magic(), 100000);
            return had - king.getHealth();
        });
        float most = of("king", e -> e.getMaxHealth() * 0.05f);
        check(limit > 0 && limit <= most + 0.1, "a king still takes no more than its limit from one hit (" + limit + " of " + most + ")");
        hold(Talisman.QUELL, 1, 4);
        check(!stick("king", Talisman.QUELL, 1), "a second one does not make it longer");
        context.waitTicks(48);
        check(of("king", LivingEntity::position).distanceTo(stood) < 0.4 && sealed("king") && health() == 20, "it stands still (" + health() + ")");
        context.waitTicks(16);
        check(!sealed("king") && worn("king") == 0, "for three seconds");
        server.runOnServer(s -> ((Mob) foe(s, "king")).setNoAi(true));
        commands("tp @e[tag=king] 0.5 120 -5.5");
        ready();
        hold(Talisman.QUELL, 1, 4);
        click();
        check(held() == 4 && !sealed("king") && says("cultivation.talisman.rested"), "and is safe after that: " + overlay());
        context.waitTicks(295);
        check(stick("king", Talisman.QUELL, 1) && sealed("king"), "for fifteen seconds");
        // Torn off it rests as well.
        server.runOnServer(s -> foe(s, "king").setPos(0.5, 120, -2.5));
        empty();
        commands("clear @p");
        click();
        check(!sealed("king") && held() == 1 && !stick("king", Talisman.QUELL, 1), "also when it is torn off");
        check(!stick("king", Talisman.BINDING, 5) && of("king", e -> !dev.alan.cultivation.treasure.Stun.hold((Mob) e, 100)), "binding and the bell still do nothing to it");
        clear();
        commands("clear @p");
    }

    // --- how they look

    private void looks() {
        commands("gamerule send_command_feedback false");
        // Each of them, from the side.
        Talisman[][] pairs = {{Talisman.FLAME, Talisman.BINDING}, {Talisman.FROST, Talisman.BINDING}, {Talisman.VINE, Talisman.CHARM}, {Talisman.BLADES, Talisman.SWIFT}, {Talisman.MOUNTAIN, Talisman.SWIFT}, {Talisman.CHARM, Talisman.GIANT}, {Talisman.CHARM, Talisman.STEALTH}};
        int[][] when = {{4, 15}, {5, 45, 102}, {2, 20}, {6, 18}, {3, 8}, {8, 30}, {15, 201}};
        for (int i = 0; i < pairs.length; i++) {
            place(0.5, 121, 3.5, 180, 12);
            summon("husk", "a", 0.5, -5.5, SLOW);
            for (int n = 0; n < 5; n++) summon(n % 2 == 0 ? "husk" : "zombie", "s" + n, -4 + n * 2, n % 2 == 0 ? -8.5 : -3.5, SLOW + ",equipment:{head:{id:\"minecraft:leather_helmet\"}}");
            Talisman[] pair = pairs[i];
            both("a", pair[0], pair[1], 5);
            Combo combo = Combo.of(pair[0], pair[1], false);
            int gone = 0;
            for (int at : when[i]) {
                context.waitTicks(at - gone);
                gone = at;
                context.takeScreenshot("combo-" + combo.key + "-" + at);
            }
            clear();
            context.waitTicks(20);
        }
        // Every trap side by side on the ground and on a wall.
        commands("fill -6 120 -7 6 124 -7 minecraft:stone");
        Talisman[][] traps = {{Talisman.FLAME, Talisman.BINDING}, {Talisman.FROST, Talisman.BINDING}, {Talisman.VINE, Talisman.CHARM}, {Talisman.BLADES, Talisman.SWIFT}, {Talisman.MOUNTAIN, Talisman.SWIFT}, {Talisman.PASSAGE, Talisman.BINDING}};
        for (int i = 0; i < traps.length; i++) {
            double x = -4.5 + i * 2;
            put(traps[i][0], 3, new Vec3(x, 121.5, -6), BlockPos.containing(x, 121, -7), Direction.SOUTH);
            place(x, 120, -3, 180, 2);
            hold(traps[i][1], 3, 2);
            click();
            onFloor(traps[i][0], 3, x, -3.5);
            place(x, 120, -1.5, 180, 38);
            click();
        }
        commands("clear @p");
        place(0.5, 120, 1, 180, 5);
        context.waitTicks(5);
        check(traps() == 12, "twelve combined traps (" + traps() + ")");
        context.takeScreenshot("combo-traps");
        clear();
        // A volley, from the eyes and from outside.
        for (int count : new int[] {9, 33}) {
            place(0.5, 120, 0.5, 180, 5);
            hold(count == 9 ? Talisman.FLAME : Talisman.BLADES, 5, count);
            context.getInput().lookAt(180, -50);
            press(24);
            context.getInput().lookAt(180, 5);
            context.waitTicks(12);
            context.takeScreenshot("volley-eyes-" + count);
            for (var view : new net.minecraft.client.CameraType[] {net.minecraft.client.CameraType.THIRD_PERSON_BACK, net.minecraft.client.CameraType.THIRD_PERSON_FRONT}) {
                context.runOnClient(mc -> mc.options.setCameraType(view));
                context.waitTicks(4);
                context.takeScreenshot("volley-" + (view.isMirrored() ? "front-" : "back-") + count);
            }
            context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            for (int n = 0; n < 4; n++) summon("husk", "s" + n, -6 + n * 4, -14, "NoAI:1b," + STURDY);
            letGo();
            context.waitTicks(6);
            context.takeScreenshot("volley-flying-" + count);
            context.waitTicks(8);
            context.takeScreenshot("volley-stuck-" + count);
            context.waitTicks(30);
            clear();
            commands("clear @p");
        }
        // Thunder at night, and a king that is held.
        commands("time set midnight");
        place(0.5, 120, 4.5, 180, 0);
        summon("husk", "a", 0.5, -5.5, "NoAI:1b," + STURDY);
        for (int n = 0; n < 4; n++) summon("husk", "s" + n, -4.5 + n * 3.3, -8, "NoAI:1b," + STURDY);
        stick("a", Talisman.THUNDER, 5);
        blast("a");
        context.takeScreenshot("talisman-thunder-night-1");
        context.waitTicks(2);
        context.takeScreenshot("talisman-thunder-night-2");
        clear();
        commands("time set noon");
        king(-5.5);
        stick("king", Talisman.QUELL, 3);
        context.waitTicks(8);
        context.takeScreenshot("talisman-quell");
        clear();
    }
}
