package dev.alan.mechanism.test;

import dev.alan.mechanism.Body;
import dev.alan.mechanism.Craft;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Jade;
import dev.alan.mechanism.Look;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Puppet;
import dev.alan.mechanism.Puppets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Whom a guard shoots at, and whom not. */
public final class GuardGameTest extends BuildTest {
    private static final Frame YARD = frame(-8, G + 1, 4, 8, G + 5, 20);

    @Override public void runTest(ClientGameTestContext context) {
        this.context = context;
        if (wanted("guard_friends")) world(this::friends);
        if (wanted("guard_fight")) world(this::fight);
        if (wanted("guard_mods")) world(this::mods);
    }

    private void guard(BlockPos at, Jade jade) {
        server.runOnServer(s -> {
            Puppet puppet = Puppets.make(s.overworld(), at, 0, new Look(Body.WOOD, Craft.GUARD, jade));
            puppet.owner(s.getPlayerList().getPlayers().getFirst());
            puppet.order(order(YARD));
        });
        context.waitTicks(2);
    }

    /** Somebody that stands still. @return its number */
    private <T extends LivingEntity> int stand(EntityType<T> type, int x, int z, Consumer<T> more) {
        return server.computeOnServer(s -> {
            T it = type.create(s.overworld(), EntitySpawnReason.COMMAND);
            it.snapTo(x + 0.5, G + 1, z + 0.5, 0, 0);
            if (it instanceof Mob mob) {
                mob.setNoAi(true);
                mob.setPersistenceRequired();
            }
            if (it.getAttribute(Attributes.MAX_HEALTH) != null) it.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            it.setHealth(400);
            more.accept(it);
            s.overworld().addFreshEntity(it);
            return it.getId();
        });
    }

    private float health(int id) { return server.computeOnServer(s -> s.overworld().getEntity(id) instanceof LivingEntity living ? living.getHealth() : 0f); }

    private void friends() {
        run("gamemode survival @p", "difficulty hard");
        var friends = new HashMap<String, Integer>();
        friends.put("villager", stand(EntityTypes.VILLAGER, -6, 8, it -> {}));
        friends.put("cow", stand(EntityTypes.COW, -4, 8, it -> {}));
        friends.put("iron golem", stand(EntityTypes.IRON_GOLEM, -2, 8, it -> {}));
        friends.put("tame wolf", stand(EntityTypes.WOLF, 0, 8, it -> it.tame(server(it))));
        friends.put("wild wolf", stand(EntityTypes.WOLF, 2, 8, it -> {}));
        friends.put("enderman that means no harm", stand(EntityTypes.ENDERMAN, 4, 8, it -> {}));
        friends.put("zombified piglin that means no harm", stand(EntityTypes.ZOMBIFIED_PIGLIN, 6, 8, it -> {}));
        friends.put("cat", stand(EntityTypes.CAT, -6, 11, it -> {}));
        // Pots, glass and a painting around the targets, which arrows would break or stick in.
        run("setblock 0 " + (G + 1) + " 14 decorated_pot", "setblock 1 " + G + " 14 end_stone", "setblock 1 " + (G + 1) + " 14 chorus_flower");
        context.waitTicks(3);
        var before = new HashMap<String, Float>();
        friends.forEach((name, id) -> before.put(name, health(id)));
        guard(new BlockPos(0, G + 1, 5), Jade.REDSTONE);
        int husk = stand(EntityTypes.HUSK, 0, 15, it -> {});
        context.waitTicks(200);
        run("tp @p 0.5 " + (G + 1) + " 10.5");
        context.takeScreenshot("guard-friends");
        context.waitTicks(100);
        check(health(husk) < 400, "the husk behind them is hit: " + health(husk));
        friends.forEach((name, id) -> check(health(id) == before.get(name), "not the " + name));
        check(server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth()) == 20, "and not the player");
        check(blocks(server, YARD, state -> state.is(Blocks.DECORATED_POT) || state.is(Blocks.CHORUS_FLOWER)) == 2, "nothing is broken");
        check(server.computeOnServer(s -> s.overworld().getEntities(EntityTypes.ARROW, a -> true).size()) == 0 && !things(server).containsKey("arrow"), "no arrows lie about");
        // Once it is after somebody it is an enemy.
        int angry = friends.get("zombified piglin that means no harm");
        server.runOnServer(s -> ((Mob) s.overworld().getEntity(angry)).setTarget(s.getPlayerList().getPlayers().getFirst()));
        server.runOnServer(s -> s.overworld().getEntity(husk).discard());
        for (int i = 0; i < 20; i++) {
            context.waitTicks(5);
            server.runOnServer(s -> ((Mob) s.overworld().getEntity(angry)).setTarget(s.getPlayerList().getPlayers().getFirst()));
        }
        check(health(angry) < 400, "the piglin is after the player now: " + health(angry));
    }

    private net.minecraft.world.entity.player.Player server(TamableAnimal it) { return it.level().getServer().getPlayerList().getPlayers().getFirst(); }

    private void fight() {
        run("difficulty hard");
        // How hard it hits, for each jade. Armour would take some of it.
        float[] damage = {4, 6, 8, 12, 16};
        for (Jade jade : new Jade[] {Jade.REDSTONE, Jade.LAPIS, Jade.EMERALD, Jade.DIAMOND, Jade.STAR}) {
            guard(new BlockPos(0, G + 1, 5), jade);
            int target = stand(EntityTypes.HUSK, 0, 12, it -> it.getAttribute(Attributes.ARMOR).setBaseValue(0));
            until(server, 200, "a " + jade.id() + " guard hits it", s -> ((LivingEntity) s.overworld().getEntity(target)).getHealth() < 400);
            float lost = 400 - health(target);
            check(lost == damage[jade.grade], jade.id() + " takes " + lost);
            server.runOnServer(s -> {
                s.overworld().getEntity(target).discard();
                puppet(s).discard();
            });
            context.waitTicks(20);
        }
        // Real ones, that fight back.
        guard(new BlockPos(0, G + 1, 5), Jade.STAR);
        guard(new BlockPos(3, G + 1, 5), Jade.STAR);
        for (int i = 0; i < 6; i++) run("summon husk " + (i * 2 - 5) + " " + (G + 1) + " 18 {PersistenceRequired:1b}");
        run("summon creeper 0 " + (G + 1) + " 19 {PersistenceRequired:1b}");
        context.waitTicks(30);
        run("tp @p -9 " + (G + 5) + " 3 -40 25");
        context.waitTicks(12);
        context.takeScreenshot("guard-fight");
        until(server, 1200, "all are gone", s -> s.overworld().getEntities(EntityTypes.HUSK, e -> e.isAlive()).isEmpty() && s.overworld().getEntities(EntityTypes.CREEPER, e -> e.isAlive()).isEmpty());
        check(server.computeOnServer(s -> puppets(s).size()) == 2, "both guards are still there");
        check(blocks(server, frame(-8, G, 4, 8, G, 20), state -> state.isAir()) == 0, "and there is no hole in the yard");
        // Something strong pushes it, no more.
        run("kill @e[type=item]");
        var was = server.computeOnServer(s -> puppet(s).position());
        run("summon ravager " + (int) Math.floor(was.x) + " " + (G + 1) + " " + ((int) Math.floor(was.z) + 3) + " {PersistenceRequired:1b}");
        double pushed = 0;
        for (int i = 0; i < 40; i++) {
            context.waitTicks(3);
            pushed = Math.max(pushed, server.computeOnServer(s -> puppets(s).stream().mapToDouble(p -> p.getDeltaMovement().horizontalDistance()).max().orElse(0)));
        }
        check(server.computeOnServer(s -> puppets(s).size() == 2 && puppets(s).stream().allMatch(p -> p.getHealth() == p.getMaxHealth())), "nothing hurts them, pushed with " + pushed);
        run("kill @e[type=ravager]");
        until(server, 400, "they go back to their posts", s -> doing(s).equals("mechanism.doing.guard") && puppets(s).stream().allMatch(p -> YARD.inside(p.blockPosition())));
        check(server.computeOnServer(s -> puppets(s).get(0).distanceTo(puppets(s).get(1))) > 4, "each has a side of its own");
    }

    /** Spirit beasts and what is summoned. */
    private void mods() {
        run("gamemode survival @p", "difficulty hard");
        var types = Map.of("spirit pet", "cultivation:spirit_pet", "soul", "cultivation:soul", "tree spirit", "cultivation:tree_spirit");
        System.out.println("[mechanism-test] types: " + server.computeOnServer(s -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.keySet().stream().filter(id -> !id.getNamespace().equals("minecraft")).toList()));
        check(net.fabricmc.loader.api.FabricLoader.getInstance().getObjectShare().get("cultivation:serves") instanceof java.util.function.Predicate<?>, "the other mod says who serves");
        var serves = (java.util.function.Predicate<net.minecraft.world.entity.Entity>) (Object) net.fabricmc.loader.api.FabricLoader.getInstance().getObjectShare().get("cultivation:serves");
        int known = server.computeOnServer(s -> {
            int count = 0;
            for (var type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) if (net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("cultivation")) {
                var it = type.create(s.overworld(), EntitySpawnReason.COMMAND);
                if (it != null && serves.test(it)) {
                    count++;
                    System.out.println("[mechanism-test] serves: " + type);
                }
            }
            return count;
        });
        check(known >= 2, known + " kinds serve a player");
        guard(new BlockPos(0, G + 1, 5), Jade.REDSTONE);
        int city = stand((EntityType<? extends LivingEntity>) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse("mineworld:city_zombie")), 0, 10, it -> {});
        int beast = stand((EntityType<? extends LivingEntity>) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse("cultivation:mountain_bear")), 4, 12, it -> {});
        float peace = health(city), wild = health(beast);
        context.waitTicks(160);
        check(health(city) == peace, "those who live in a city are left alone");
        check(health(beast) < wild, "a wild beast is not: " + health(beast));
    }
}
