package dev.alan.cheat;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Does what a menu entry says, on the server. */
public final class CheatRunner {
    private static final double CLEAR_RADIUS = 96;

    private CheatRunner() {}

    /** Creative players, the owner of a singleplayer world, and operators may cheat; nobody else. The same rule as Lookup's cheat mode. */
    public static boolean mayCheat(ServerPlayer player) {
        return player.isCreative() || player.level().getServer().isSingleplayerOwner(player.nameAndId())
            || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    /** Takes failure messages and keeps quiet about everything else. */
    private static final class Failures implements CommandSource {
        final List<Component> messages = new ArrayList<>();
        @Override public void sendSystemMessage(Component message) { messages.add(message); }
        @Override public boolean acceptsSuccess() { return false; }
        @Override public boolean acceptsFailure() { return true; }
        @Override public boolean shouldInformAdmins() { return false; }
    }

    /** Runs an entry; stops at the first command that fails. @return what went wrong, empty when nothing did */
    public static List<Component> run(ServerPlayer player, Cheats.Plan plan) {
        for (String item : plan.items()) {
            try {
                give(player, item);
            } catch (CommandSyntaxException e) {
                return List.of(ComponentUtils.fromMessage(e.getRawMessage()));
            }
        }
        for (String line : plan.commands()) {
            boolean optional = line.startsWith("?");
            var failures = new Failures();
            // Made anew every time: the command before may have moved the player.
            var source = player.createCommandSourceStack().withSource(failures).withPermission(PermissionSet.ALL_PERMISSIONS);
            player.level().getServer().getCommands().performPrefixedCommand(source, optional ? line.substring(1) : line);
            if (!optional && !failures.messages.isEmpty()) return failures.messages;
        }
        return List.of();
    }

    /** Tops the player up to the wanted number of an item, e.g. {@code cultivation:vajra_pill[cultivation:grade=9] 16}. */
    private static void give(ServerPlayer player, String wanted) throws CommandSyntaxException {
        var reader = new StringReader(wanted);
        ItemInput input = new ItemParser(player.registryAccess()).parse(reader);
        reader.skipWhitespace();
        int missing = (reader.canRead() ? reader.readInt() : 1) - owned(player, input);
        while (missing > 0) {
            ItemStack stack = input.createItemStack(1);
            stack.setCount(Math.min(missing, stack.getMaxStackSize()));
            missing -= stack.getCount();
            if (!player.getInventory().add(stack)) player.spawnAtLocation(player.level(), stack);
        }
    }

    private static int owned(ServerPlayer player, ItemInput input) {
        int count = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(input.item()) && input.components().split().added().stream().allMatch(c -> c.value().equals(stack.get(c.type())))) count += stack.getCount();
        }
        return count;
    }

    /** Removes every hostile creature nearby without loot. City residents, which cannot be hurt, stay. */
    static int clearMonsters(ServerPlayer player) {
        var monsters = player.level().getEntitiesOfClass(Entity.class, new AABB(player.blockPosition()).inflate(CLEAR_RADIUS), e -> e instanceof Enemy && !e.isPermanentlyInvulnerable());
        monsters.forEach(Entity::discard);
        return monsters.size();
    }
}
