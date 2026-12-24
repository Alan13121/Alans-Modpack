package dev.alan.cultivation;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.alan.cultivation.alchemy.ElementStore;
import dev.alan.cultivation.alchemy.Elements;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.function.UnaryOperator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;

/** {@code /cultivation path|realm|progress|mastery|energy|tribulation}: set your own cultivation, for testing and fixing saves. */
final class CultivationCommand {
    private CultivationCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cultivation").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("path").then(Commands.argument("path", IdentifierArgument.id())
                .suggests((context, builder) -> {
                    for (Path path : Path.all()) if (path.open()) builder.suggest(path.id().toString());
                    return builder.buildFuture();
                })
                .executes(c -> Cultivations.walk(c.getSource().getPlayerOrException(), IdentifierArgument.getId(c, "path")) ? 1 : 0)))
            .then(Commands.literal("realm").then(Commands.argument("value", IntegerArgumentType.integer(0, 100))
                .executes(c -> set(c, p -> new PathProgress(value(c), 0, p.mastery())))))
            .then(Commands.literal("progress").then(Commands.argument("value", IntegerArgumentType.integer(0))
                .executes(c -> set(c, p -> new PathProgress(p.realm(), value(c), p.mastery())))))
            .then(Commands.literal("mastery").then(Commands.argument("value", IntegerArgumentType.integer(0))
                .executes(c -> set(c, p -> new PathProgress(p.realm(), p.cultivation(), value(c))))))
            .then(Commands.literal("energy").then(Commands.argument("value", IntegerArgumentType.integer(0)).executes(c -> {
                var player = c.getSource().getPlayerOrException();
                SpellArts.setEnergy(player, value(c));
                c.getSource().sendSuccess(() -> Component.translatable("cultivation.message.energy_set", value(c)), false);
                return 1;
            })))
            .then(Commands.literal("elements").then(Commands.argument("value", IntegerArgumentType.integer(1)).executes(c -> {
                if (!ElementStore.add(c.getSource().getPlayerOrException(), Elements.each(value(c)))) {
                    c.getSource().sendFailure(Component.translatable("cultivation.alchemy.no_store"));
                    return 0;
                }
                c.getSource().sendSuccess(() -> Component.translatable("cultivation.message.elements_added", value(c)), false);
                return 1;
            })))
            .then(Commands.literal("tribulation").executes(c -> Tribulations.start(c.getSource().getPlayerOrException()) ? 1 : 0)));
    }

    private static int value(CommandContext<CommandSourceStack> context) { return IntegerArgumentType.getInteger(context, "value"); }

    private static int set(CommandContext<CommandSourceStack> context, UnaryOperator<PathProgress> change) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        Path path = Cultivations.path(player);
        if (path == null) {
            context.getSource().sendFailure(Component.translatable("cultivation.message.no_path"));
            return 0;
        }
        // Clamp to the ladder: a number typed too high means "the top".
        Cultivations.update(player, p -> {
            var next = change.apply(p);
            int realm = Math.min(next.realm(), path.realms().size() - 1);
            return new PathProgress(realm, Math.min(next.cultivation(), path.realms().get(realm).need()), next.mastery());
        });
        Cultivations.applyRealm(player);
        path.arts().brokeThrough(player);
        context.getSource().sendSuccess(() -> Cultivations.title(player), false);
        return 1;
    }
}
