package dev.alan.mechanism.test;

import dev.alan.mechanism.Body;
import dev.alan.mechanism.Craft;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Jade;
import dev.alan.mechanism.Look;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Order;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.Puppet;
import dev.alan.mechanism.Puppets;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** What tests of blueprints have in common. Everything goes the way it goes for a player: from the client to the server. */
abstract class BuildTest extends PuppetTest {
    static final int G = GROUND;
    protected TestServerContext server;

    protected void world(Runnable part) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            server = world.getServer();
            prepare(server);
            run("gamemode creative @p", "gamerule random_tick_speed 0");
            part.run();
        }
    }

    protected void run(String... commands) { for (String command : commands) server.runCommand(command); }

    protected void hold(ItemStack stack) {
        server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND, stack));
        context.waitTicks(3);
    }

    /** Draws an area, and leaves the scroll in the hand. */
    protected void draw(Frame area, String name) {
        run("clear @p");
        hold(new ItemStack(MechanismsMod.WARRANT));
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Draw(area, name)));
        until(server, 200, "the scroll is drawn", s -> s.getPlayerList().getPlayers().getFirst().getInventory().hasAnyMatching(stack -> stack.is(MechanismsMod.SCROLL_ITEM)));
        ItemStack scroll = scroll();
        run("clear @p");
        hold(scroll);
    }

    protected ItemStack scroll() {
        return server.computeOnServer(s -> {
            for (ItemStack stack : s.getPlayerList().getPlayers().getFirst().getInventory()) if (stack.is(MechanismsMod.SCROLL_ITEM)) return stack.copy();
            throw new AssertionError("no scroll");
        });
    }

    /** A builder, with a chest of material. @return its number */
    protected int builder(BlockPos at, BlockPos depot, Jade jade, Body body) {
        return server.computeOnServer(s -> {
            Puppet puppet = Puppets.make(s.overworld(), at, 0, new Look(body, Craft.BUILD, jade));
            puppet.owner(s.getPlayerList().getPlayers().getFirst());
            puppet.order(Order.NONE.with(Level.OVERWORLD, Optional.empty(), Optional.of(depot), Optional.empty()));
            return puppet.getId();
        });
    }

    /** Gives a builder the scroll in the hand. */
    protected void assign(int puppet, BlockPos at, int turn) {
        server.runOnServer(s -> {
            var player = s.getPlayerList().getPlayers().getFirst();
            var there = s.overworld().getEntity(puppet).position();
            player.teleportTo(there.x, there.y, there.z - 1.5);
        });
        context.waitTicks(5);
        context.runOnClient(mc -> ClientPlayNetworking.send(new Payloads.Build(puppet, at, turn)));
        context.waitTicks(5);
    }

    /** Puts a barrel with these things in it, as many as there are. */
    protected void stock(BlockPos pos, Map<String, Integer> things) {
        run("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " barrel");
        fill(pos, things);
    }

    protected void fill(BlockPos pos, Map<String, Integer> things) {
        server.runOnServer(s -> {
            var box = (Container) s.overworld().getBlockEntity(pos);
            things.forEach((name, count) -> {
                var item = BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(name));
                for (int slot = 0, left = count; left > 0; slot++) {
                    if (slot >= box.getContainerSize()) throw new AssertionError("no room for " + name);
                    if (!box.getItem(slot).isEmpty()) continue;
                    int some = Math.min(left, item.getDefaultMaxStackSize());
                    box.setItem(slot, new ItemStack(item, some));
                    left -= some;
                }
            });
        });
    }

    protected static String at(BlockPos pos) { return pos.getX() + " " + pos.getY() + " " + pos.getZ(); }
}
