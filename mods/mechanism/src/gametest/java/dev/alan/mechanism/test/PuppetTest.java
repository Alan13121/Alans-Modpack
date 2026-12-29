package dev.alan.mechanism.test;

import dev.alan.mechanism.Body;
import dev.alan.mechanism.Craft;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Jade;
import dev.alan.mechanism.Look;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Order;
import dev.alan.mechanism.Puppet;
import dev.alan.mechanism.Puppets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What the tests of puppets have in common. */
abstract class PuppetTest extends MechanismTest {
    static List<? extends Puppet> puppets(MinecraftServer server) { return server.overworld().getEntities(MechanismsMod.PUPPET, puppet -> !puppet.isRemoved()); }
    static Puppet puppet(MinecraftServer server) { return puppets(server).getFirst(); }

    static void add(Map<String, Integer> all, ItemStack stack) { if (!stack.isEmpty()) all.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), stack.getCount(), Integer::sum); }

    /** Everything that lies about or is carried, by puppets or by the player who stands next to the pile. */
    static Map<String, Integer> things(TestServerContext server) {
        return server.computeOnServer(s -> {
            var all = new HashMap<String, Integer>();
            for (var entity : s.overworld().getAllEntities()) {
                if (entity instanceof ItemEntity item) add(all, item.getItem());
                if (entity instanceof Puppet puppet) for (ItemStack stack : puppet.pack().getItems()) add(all, stack);
            }
            for (var player : s.getPlayerList().getPlayers()) for (ItemStack stack : player.getInventory()) add(all, stack);
            return all;
        });
    }

    /** What is in the packs of those that are folded up and lie about. */
    static Map<String, Integer> folded(TestServerContext server) {
        return server.computeOnServer(s -> {
            var all = new HashMap<String, Integer>();
            for (var entity : s.overworld().getAllEntities()) if (entity instanceof ItemEntity item && item.getItem().get(MechanismsMod.PACKED) != null) inside(item.getItem().get(MechanismsMod.PACKED).data().getListOrEmpty("pack"), all);
            return all;
        });
    }

    private static void inside(net.minecraft.nbt.Tag tag, Map<String, Integer> all) {
        if (tag instanceof net.minecraft.nbt.ListTag list) for (var each : list) inside(each, all);
        if (!(tag instanceof net.minecraft.nbt.CompoundTag one)) return;
        if (one.contains("id") && one.getString("id").isPresent()) all.merge(one.getStringOr("id", "").replace("minecraft:", ""), one.getIntOr("count", 1), Integer::sum);
        else for (String key : one.keySet()) inside(one.get(key), all);
    }

    /** All blocks around an area, but not in it. */
    static Map<BlockPos, BlockState> around(TestServerContext server, Frame area, int far) {
        return server.computeOnServer(s -> {
            var all = new HashMap<BlockPos, BlockState>();
            for (BlockPos pos : BlockPos.betweenClosed(area.min().offset(-far, -far, -far), area.max().offset(far, far, far))) if (!area.inside(pos)) all.put(pos.immutable(), s.overworld().getBlockState(pos));
            return all;
        });
    }

    /** Grass comes and goes by itself, and a fence no longer holds on to what is gone; everything else has to be the very same. */
    static void untouched(TestServerContext server, Frame area, Map<BlockPos, BlockState> before) {
        var other = new HashMap<BlockPos, String>();
        around(server, area, 3).forEach((pos, now) -> {
            BlockState then = before.get(pos);
            boolean ground = (now.is(Blocks.GRASS_BLOCK) || now.is(Blocks.DIRT)) && (then.is(Blocks.GRASS_BLOCK) || then.is(Blocks.DIRT));
            if (now != then && !ground && !(now.is(Blocks.OAK_FENCE) && then.is(Blocks.OAK_FENCE))) other.put(pos, then + " -> " + now);
        });
        check(other.isEmpty(), "nothing outside the area has changed " + other);
    }

    /** A puppet two blocks from where the player begins, that already works. */
    protected void put(TestServerContext server, Craft craft, Jade jade, Order order) {
        server.runOnServer(s -> {
            Puppet puppet = Puppets.make(s.overworld(), new BlockPos(2, GROUND + 1, 1), 0, new Look(Body.WOOD, craft, jade));
            puppet.owner(s.getPlayerList().getPlayers().getFirst());
            puppet.order(order);
        });
        context.waitTicks(2);
    }

    static Order order(Frame area) { return Order.NONE.with(Level.OVERWORLD, Optional.of(area), Optional.empty(), Optional.empty()); }
    static Order order(Frame area, BlockPos depot) { return Order.NONE.with(Level.OVERWORLD, Optional.of(area), Optional.of(depot), Optional.empty()); }

    protected void dig(TestServerContext server, Frame area) {
        BlockPos at = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().blockPosition());
        server.runOnServer(s -> {
            Puppet puppet = Puppets.make(s.overworld(), at.offset(1, 0, 1), 0, Look.PLAIN);
            puppet.owner(s.getPlayerList().getPlayers().getFirst());
            puppet.order(order(area));
        });
        context.waitTicks(2);
        check(server.computeOnServer(s -> puppets(s).size()) == 1, "there is a puppet");
    }

    /** Waits until something is so. */
    protected void until(TestServerContext server, int ticks, String what, Predicate<MinecraftServer> so) {
        for (int i = 0; i < ticks; i += 5) {
            if (server.computeOnServer(so::test)) {
                check(true, what + ", after " + i + " ticks");
                return;
            }
            context.waitTicks(5);
        }
        throw new AssertionError("not after " + ticks + " ticks: " + what + "; " + state(server) + "; " + things(server));
    }

    static String state(TestServerContext server) {
        return server.computeOnServer(s -> puppets(s).stream().map(puppet -> puppet.position() + " " + puppet.doing().getString() + " " + puppet.trouble().getString() + " " + puppet.pack().getItems().stream().filter(stack -> !stack.isEmpty()).toList()).toList().toString());
    }

    static String trouble(MinecraftServer server) { return puppet(server).trouble().getContents() instanceof TranslatableContents text ? text.getKey() : ""; }
    static String doing(MinecraftServer server) { return puppet(server).doing().getContents() instanceof TranslatableContents text ? text.getKey() : ""; }

    /** The same as {@link #things}, together with what is in these chests. */
    static Map<String, Integer> all(TestServerContext server, BlockPos... boxes) {
        var all = things(server);
        for (BlockPos pos : boxes) in(server, pos).forEach((item, count) -> all.merge(item, count, Integer::sum));
        return all;
    }

    static Map<String, Integer> in(TestServerContext server, BlockPos box) {
        return server.computeOnServer(s -> {
            var all = new HashMap<String, Integer>();
            if (s.overworld().getBlockEntity(box) instanceof Container container) for (ItemStack stack : container) add(all, stack);
            return all;
        });
    }

    static long blocks(TestServerContext server, Frame area, Predicate<BlockState> which) { return server.computeOnServer(s -> BlockPos.betweenClosedStream(area.min(), area.max()).filter(pos -> which.test(s.overworld().getBlockState(pos))).count()); }

    /** Waits until the job is done. @return the lowest place it has been at */
    protected double finish(TestServerContext server, int ticks) {
        double lowest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < ticks; i += 2) {
            context.waitTicks(2);
            lowest = Math.min(lowest, server.computeOnServer(s -> puppet(s).getY()));
            if (server.computeOnServer(s -> puppet(s).done())) return lowest;
        }
        String where = server.computeOnServer(s -> puppet(s).position() + " " + puppet(s).doing().getString() + " " + puppet(s).trouble().getString());
        throw new AssertionError("still not done after " + ticks + " ticks, at " + where);
    }

    protected void clear(TestServerContext server) {
        server.runCommand("kill @e[type=mechanism:puppet]");
        context.waitTicks(1);
        server.runCommand("kill @e[type=item]");
        server.runCommand("clear @p");
        context.waitTicks(2);
    }
}
