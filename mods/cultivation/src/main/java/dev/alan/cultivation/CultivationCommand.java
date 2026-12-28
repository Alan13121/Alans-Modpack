package dev.alan.cultivation;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.alan.cultivation.alchemy.AlchemyContent;
import dev.alan.cultivation.alchemy.AlchemyRecord;
import dev.alan.cultivation.alchemy.Brewing;
import dev.alan.cultivation.alchemy.CauldronType;
import dev.alan.cultivation.alchemy.ElementStore;
import dev.alan.cultivation.alchemy.Elements;
import dev.alan.cultivation.alchemy.Grade;
import dev.alan.cultivation.alchemy.NativeCauldron;
import dev.alan.cultivation.alchemy.Pill;
import dev.alan.cultivation.beast.BeastGrade;
import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.beast.BeastSpawner;
import dev.alan.cultivation.beast.InnerCoreItem;
import dev.alan.cultivation.body.BodyArts;
import dev.alan.cultivation.body.Tempering;
import dev.alan.cultivation.demon.Avatar;
import dev.alan.cultivation.demon.DemonArts;
import dev.alan.cultivation.demon.DemonContent;
import dev.alan.cultivation.garden.Garden;
import dev.alan.cultivation.garden.Plant;
import dev.alan.cultivation.garden.PlantStage;
import dev.alan.cultivation.garden.SpiritTree;
import dev.alan.cultivation.grotto.Grottos;
import dev.alan.cultivation.pet.PetLevel;
import dev.alan.cultivation.pet.PetOrder;
import dev.alan.cultivation.pet.Pets;
import dev.alan.cultivation.secret.SecretRealms;
import dev.alan.cultivation.secret.Trial;
import dev.alan.cultivation.soul.SoulArts;
import dev.alan.cultivation.soul.SoulContent;
import dev.alan.cultivation.soul.SoulKind;
import dev.alan.cultivation.spell.Element;
import dev.alan.cultivation.spell.SpellArts;
import dev.alan.cultivation.sword.NativeSwords;
import dev.alan.cultivation.talisman.Talisman;
import dev.alan.cultivation.talisman.TalismanItem;
import dev.alan.cultivation.talisman.Tracing;
import dev.alan.cultivation.treasure.Inlay;
import dev.alan.cultivation.tribulation.Tribulations;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.phys.Vec3;

/** {@code /cultivation path|realm|progress|mastery|sword|energy|elements|alchemist|souls|mains|tempering|thunder|avatar|tribulation|grotto|beast|pet|king|core|secret|plant|garden|reset}: set your own cultivation, for testing and fixing saves. */
final class CultivationCommand {
    private CultivationCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cultivation").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("path").then(Commands.argument("path", IdentifierArgument.id())
                .suggests((context, builder) -> {
                    for (Path path : Path.all()) if (path.open()) builder.suggest(path.id().toString());
                    return builder.buildFuture();
                })
                .executes(CultivationCommand::walk)))
            .then(Commands.literal("realm").then(Commands.argument("value", IntegerArgumentType.integer(0, 100))
                .executes(c -> set(c, p -> new PathProgress(value(c), 0, p.mastery())))))
            .then(Commands.literal("progress").then(Commands.argument("value", IntegerArgumentType.integer(0))
                .executes(c -> set(c, p -> new PathProgress(p.realm(), value(c), p.mastery())))))
            .then(Commands.literal("mastery").then(Commands.argument("value", IntegerArgumentType.integer(0))
                .executes(c -> set(c, p -> new PathProgress(p.realm(), p.cultivation(), value(c))))))
            .then(Commands.literal("sword").then(Commands.argument("value", IntegerArgumentType.integer(0)).executes(CultivationCommand::sword)
                .then(Commands.literal("none").executes(c -> sword(c, null))
                    // So that the menu of the cheats can leave the grade in.
                    .then(Commands.argument("grade", IntegerArgumentType.integer(1, BeastGrade.MAX)).executes(c -> sword(c, null))))
                .then(Commands.argument("element", StringArgumentType.word()).suggests((context, builder) -> words(builder, Element.values(), Element::getSerializedName))
                    .then(Commands.argument("grade", IntegerArgumentType.integer(1, BeastGrade.MAX)).executes(c -> {
                        var element = constant(c, Element.class, "element");
                        return element == null ? 0 : sword(c, new Inlay(element, IntegerArgumentType.getInteger(c, "grade")));
                    })))))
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
            .then(Commands.literal("souls").then(Commands.argument("kind", IdentifierArgument.id())
                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ENTITY_TYPE.stream().filter(DefaultAttributes::hasSupplier).map(SoulKind::id), builder))
                .then(Commands.argument("value", IntegerArgumentType.integer(1)).executes(c -> {
                    var type = SoulKind.type(IdentifierArgument.getId(c, "kind")).orElse(null);
                    if (type == null) {
                        c.getSource().sendFailure(Component.translatable("cultivation.message.no_such_soul"));
                        return 0;
                    }
                    SoulArts.addUsual(c.getSource().getPlayerOrException(), type, value(c));
                    c.getSource().sendSuccess(() -> Component.translatable("cultivation.message.souls_added", type.getDescription(), value(c)), false);
                    return 1;
                }))))
            .then(Commands.literal("mains").executes(c -> {
                int count = SoulArts.condenseStrongest(c.getSource().getPlayerOrException());
                c.getSource().sendSuccess(() -> Component.translatable("cultivation.message.mains_set", count), false);
                return count;
            }))
            .then(Commands.literal("tempering").then(Commands.argument("value", IntegerArgumentType.integer(0, Tempering.FULL)).executes(c -> {
                BodyArts.update(c.getSource().getPlayerOrException(), t -> {
                    for (Element element : Element.values()) t = t.set(element, value(c));
                    return t;
                });
                c.getSource().sendSuccess(() -> Component.translatable("cultivation.message.tempering_set", value(c)), false);
                return 1;
            })))
            .then(Commands.literal("thunder").then(Commands.argument("value", IntegerArgumentType.integer(0, Tempering.MAX_THUNDER)).executes(c -> {
                var player = c.getSource().getPlayerOrException();
                BodyArts.update(player, t -> t.withThunder(value(c)));
                Cultivations.applyRealm(player);
                c.getSource().sendSuccess(() -> Component.translatable("cultivation.message.thunder_set", value(c)), false);
                return 1;
            })))
            .then(Commands.literal("alchemist").then(Commands.argument("value", IntegerArgumentType.integer(1, Grade.MAX)).executes(c -> {
                alchemist(c.getSource().getPlayerOrException(), value(c));
                c.getSource().sendSuccess(() -> Component.translatable("cultivation.message.alchemist_set", value(c)), false);
                return 1;
            })))
            .then(Commands.literal("grotto").executes(c -> {
                var player = c.getSource().getPlayerOrException();
                boolean inside = Grottos.in(player.level());
                Grottos.toggle(player);
                if (Grottos.in(player.level()) != inside) return 1;
                c.getSource().sendFailure(Component.translatable(Tribulations.active(player) ? "cultivation.grotto.busy" : "cultivation.grotto.too_weak"));
                return 0;
            }))
            .then(Commands.literal("beast").then(Commands.argument("kind", StringArgumentType.word())
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(BeastKind.values()).map(BeastKind::key), builder))
                .then(Commands.argument("value", IntegerArgumentType.integer(1, BeastGrade.MAX)).executes(CultivationCommand::beast))))
            .then(Commands.literal("pet").then(Commands.argument("kind", StringArgumentType.word()).suggests((context, builder) -> words(builder, BeastKind.values(), BeastKind::key))
                .then(Commands.argument("value", IntegerArgumentType.integer(1, PetLevel.MAX)).executes(CultivationCommand::pet))))
            .then(Commands.literal("talisman").then(Commands.argument("kind", StringArgumentType.word()).suggests((context, builder) -> words(builder, Talisman.values(), Talisman::getSerializedName))
                .then(Commands.argument("value", IntegerArgumentType.integer(1, Tracing.MAX_QUALITY)).executes(CultivationCommand::talismans))))
            .then(Commands.literal("king").then(Commands.argument("kind", StringArgumentType.word()).suggests((context, builder) -> words(builder, BeastKind.values(), BeastKind::key))
                .then(Commands.argument("value", IntegerArgumentType.integer(1, BeastGrade.MAX)).executes(c -> king(c, null))
                    .then(Commands.argument("borrowed", StringArgumentType.word()).suggests((context, builder) -> words(builder, BeastKind.values(), BeastKind::key)).executes(c -> king(c, "borrowed"))))))
            .then(Commands.literal("secret").then(Commands.argument("element", StringArgumentType.word()).suggests((context, builder) -> words(builder, Element.values(), Element::getSerializedName))
                .then(Commands.argument("value", IntegerArgumentType.integer(1, BeastGrade.MAX))
                    .then(Commands.argument("trial", StringArgumentType.word()).suggests((context, builder) -> words(builder, Trial.values(), Trial::getSerializedName)).executes(CultivationCommand::secret)))))
            .then(Commands.literal("core").then(Commands.argument("element", StringArgumentType.word())
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(Element.values()).map(Element::getSerializedName), builder))
                .then(Commands.argument("value", IntegerArgumentType.integer(1, BeastGrade.MAX)).executes(c -> core(c, 1))
                    .then(Commands.argument("count", IntegerArgumentType.integer(1, 64)).executes(c -> core(c, IntegerArgumentType.getInteger(c, "count")))))))
            .then(Commands.literal("plant").then(Commands.argument("kind", StringArgumentType.word()).suggests((context, builder) -> words(builder, Plant.values(), Plant::getSerializedName))
                .then(Commands.argument("value", IntegerArgumentType.integer(1, PlantStage.values().length)).executes(CultivationCommand::plant))))
            .then(Commands.literal("garden").then(Commands.literal("grow").executes(CultivationCommand::grow)))
            .then(Commands.literal("reset").executes(c -> {
                var player = c.getSource().getPlayerOrException();
                if (Tribulations.active(player)) {
                    c.getSource().sendFailure(Component.translatable("cultivation.message.busy"));
                    return 0;
                }
                reset(player);
                c.getSource().sendSuccess(() -> Component.translatable("cultivation.message.reset"), false);
                return 1;
            }))
            .then(Commands.literal("avatar").executes(c -> {
                var player = c.getSource().getPlayerOrException();
                if (!DemonArts.is(player) || Avatar.made(player)) {
                    c.getSource().sendFailure(Component.translatable("cultivation.message.avatar_command"));
                    return 0;
                }
                Avatar.shape(player);
                return 1;
            }))
            .then(Commands.literal("tribulation").executes(c -> {
                if (Tribulations.start(c.getSource().getPlayerOrException())) return 1;
                c.getSource().sendFailure(Component.translatable("cultivation.message.no_tribulation"));
                return 0;
            })));
    }

    /** The constant a word names, or null after telling the player that there is none. */
    private static <T extends Enum<T>> @org.jspecify.annotations.Nullable T constant(CommandContext<CommandSourceStack> context, Class<T> type, String argument) {
        String word = StringArgumentType.getString(context, argument);
        for (T value : type.getEnumConstants()) if (value.name().equals(word.toUpperCase(Locale.ROOT))) return value;
        context.getSource().sendFailure(Component.translatable("cultivation.message.no_such", word));
        return null;
    }

    /** Whatever core is in it stays. */
    private static int sword(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        NativeSwords.bind(player, value(context));
        context.getSource().sendSuccess(() -> Component.translatable("cultivation.message.native_sword", NativeSwords.sword(player).getHoverName(), value(context)), false);
        return 1;
    }

    private static int sword(CommandContext<CommandSourceStack> context, @org.jspecify.annotations.Nullable Inlay inlay) throws CommandSyntaxException {
        sword(context);
        NativeSwords.inlay(context.getSource().getPlayerOrException(), inlay);
        return 1;
    }

    /** In a peaceful world a beast would be gone at once. Says so, in the words of /summon. */
    private static boolean peaceful(CommandContext<CommandSourceStack> context) {
        if (context.getSource().getLevel().getDifficulty() != Difficulty.PEACEFUL) return false;
        context.getSource().sendFailure(Component.translatable("commands.summon.failed.peaceful"));
        return true;
    }

    /** Puts a beast three blocks in front of the player. */
    private static int beast(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var kind = constant(context, BeastKind.class, "kind");
        if (kind == null || peaceful(context)) return 0;
        var beast = BeastSpawner.spawn(player.level(), player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(3)), kind, value(context), EntitySpawnReason.COMMAND);
        context.getSource().sendSuccess(() -> Component.translatable("cultivation.message.beast_summoned", beast.getDisplayName()), false);
        return 1;
    }

    /** A rested pet of this level. It is chosen right away, so the key calls it. */
    private static int pet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var kind = constant(context, BeastKind.class, "kind");
        if (kind == null) return 0;
        int level = value(context);
        var pet = Pets.add(player, kind, level, PetLevel.health(level));
        Pets.order(player, PetOrder.CHOOSE, pet.id(), "");
        context.getSource().sendSuccess(() -> Component.translatable("cultivation.message.pet_given", pet.rank(), pet.level()), false);
        return 1;
    }

    /** A stack of one kind. What the player can draw stays as it is. */
    private static int talismans(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        Talisman kind = null;
        String word = StringArgumentType.getString(context, "kind");
        for (Talisman talisman : Talisman.values()) if (talisman.key.equalsIgnoreCase(word)) kind = talisman;
        if (kind == null) {
            context.getSource().sendFailure(Component.translatable("cultivation.message.no_such", word));
            return 0;
        }
        var stack = TalismanItem.stack(kind, value(context), 64);
        var name = stack.getHoverName();
        Brewing.give(player, stack);
        context.getSource().sendSuccess(() -> Component.translatable("cultivation.message.talismans_given", name, 64), false);
        return 64;
    }

    private static <T> CompletableFuture<Suggestions> words(SuggestionsBuilder builder, T[] values, Function<T, String> word) { return SharedSuggestionProvider.suggest(Arrays.stream(values).map(word), builder); }

    /** Crowns a beast six blocks in front of the player, outside of any realm if need be. The place where it appears is its throne. */
    private static int king(CommandContext<CommandSourceStack> context, @org.jspecify.annotations.Nullable String argument) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var kind = constant(context, BeastKind.class, "kind");
        if (kind == null) return 0;
        var borrowed = argument == null ? BeastKind.values()[(kind.ordinal() + 1) % BeastKind.values().length] : constant(context, BeastKind.class, argument);
        if (borrowed == null || peaceful(context)) return 0;
        var beast = BeastSpawner.spawn(player.level(), player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(6)), kind, value(context), EntitySpawnReason.COMMAND);
        beast.crown(borrowed);
        context.getSource().sendSuccess(() -> Component.translatable("cultivation.message.beast_summoned", beast.getDisplayName()), false);
        return 1;
    }

    /** Opens the nearest gate with exactly this realm; without one it puts one up in front of the player. */
    private static int secret(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var element = constant(context, Element.class, "element");
        var trial = element == null ? null : constant(context, Trial.class, "trial");
        if (trial == null) return 0;
        if (SecretRealms.in(player.level())) {
            context.getSource().sendFailure(Component.translatable("cultivation.gate.not_here"));
            return 0;
        }
        var problem = SecretRealms.command(player, element, value(context), trial);
        if (problem == null) return 1;
        context.getSource().sendFailure(problem);
        return 0;
    }

    /** Plants this far along in front of the player, at the first height that has room and ground. Large ones a little further away, so that nobody stands in the trunk. */
    private static int plant(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var kind = constant(context, Plant.class, "kind");
        if (kind == null) return 0;
        var stage = PlantStage.values()[value(context) - 1];
        if (SecretRealms.in(player.level())) {
            context.getSource().sendFailure(Component.translatable("cultivation.garden.not_in_realm"));
            return 0;
        }
        var ahead = BlockPos.containing(context.getSource().getPosition().add(Vec3.directionFromRotation(0, context.getSource().getRotation().y).scale(stage.ordinal() < PlantStage.GREAT.ordinal() ? 3 : kind == Plant.JIANMU ? 10 : 5)));
        for (int down = -3; down <= 5; down++) {
            var pos = ahead.below(down);
            // The puddle that a lotus has left behind.
            if (Garden.puddle(player.level(), pos, kind)) player.level().setBlockAndUpdate(pos.below(), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
            if (!Garden.room(player.level(), pos, kind)) continue;
            // What floats gets a puddle, with a bottom so that it does not run away.
            if (kind.floats() && !player.level().getFluidState(pos.below()).isSource()) {
                if (player.level().getBlockState(pos.below(2)).canBeReplaced()) player.level().setBlockAndUpdate(pos.below(2), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
                player.level().setBlockAndUpdate(pos.below(), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            }
            if (!Garden.plant(player.level(), pos, kind, SpiritTree.of(stage, player.getRandom().nextLong()), player.getUUID())) break;
            context.getSource().sendSuccess(() -> Component.translatable("cultivation.message.planted", Component.translatable(kind.translationKey()), Component.translatable(stage.translationKey())), false);
            return 1;
        }
        context.getSource().sendFailure(Component.translatable("cultivation.garden.needs_soil"));
        return 0;
    }

    /** Every plant within 32 blocks reaches its next stage at once. */
    private static int grow(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        int count = 0;
        for (var root : Garden.near(player.level(), player.position(), 32)) {
            if (root.growth().stage() == PlantStage.ANCIENT) continue;
            root.reach(root.growth().stage().next());
            count++;
        }
        int grown = count;
        if (count == 0) context.getSource().sendFailure(Component.translatable("cultivation.message.nothing_to_grow"));
        else context.getSource().sendSuccess(() -> Component.translatable("cultivation.message.garden_grown", grown), false);
        return count;
    }

    private static int core(CommandContext<CommandSourceStack> context, int count) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var element = constant(context, Element.class, "element");
        if (element == null) return 0;
        var stack = InnerCoreItem.stack(element, value(context), count);
        var name = stack.getHoverName();
        Brewing.give(player, stack);
        context.getSource().sendSuccess(() -> Component.translatable("cultivation.message.cores_given", name, count), false);
        return count;
    }

    /** Already walking the path counts as done. */
    private static int walk(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var id = IdentifierArgument.getId(context, "path");
        Path wanted = Path.get(id);
        Cultivations.walk(player, id);
        if (wanted != null && Cultivations.path(player) == wanted) return 1;
        context.getSource().sendFailure(Component.translatable(wanted == null ? "cultivation.message.no_such_path"
            : Tribulations.active(player) ? "cultivation.message.busy" : "cultivation.message.avatar_pure"));
        return 0;
    }

    /**
     * What an alchemist of this grade has behind them: every pill up to it, one of the next grade (which is what allows the next
     * tribulation), and every kind of cauldron up to it in the bound one. The elements stay.
     */
    private static void alchemist(ServerPlayer player, int grade) {
        var record = AlchemyRecord.EMPTY.forge();
        for (int g = 1; g <= grade; g++) for (Pill pill : Pill.values()) record = record.brew(pill, g);
        if (grade < Grade.MAX) record = record.brew(Pill.QI_GATHERING, grade + 1);
        var next = record;
        AlchemyContent.update(player, r -> next);
        var kinds = EnumSet.noneOf(CauldronType.class);
        for (CauldronType type : CauldronType.values()) if (type.bindable() && type.grade <= grade) kinds.add(type);
        player.setAttached(AlchemyContent.NATIVE, new NativeCauldron(kinds, ElementStore.nativeCauldron(player).elements()));
    }

    /** Back to a mortal who never cultivated. The grotto and the spirit pets stay. */
    private static void reset(ServerPlayer player) {
        Cultivations.stopArts(player);
        // It is a real sword; nothing makes it disappear.
        NativeSwords.giveBack(player);
        player.removeAttached(NativeSwords.AWAKENED);
        Avatar.discard(player);
        player.removeAttached(DemonContent.STATE);
        player.removeAttached(CultivationMod.SPELL_BOOK);
        player.removeAttached(SoulContent.SOULS);
        player.removeAttached(BodyArts.TEMPERING);
        player.removeAttached(AlchemyContent.RECORD);
        player.removeAttached(AlchemyContent.NATIVE);
        player.setAttached(CultivationMod.CULTIVATION, Cultivation.MORTAL);
        Cultivations.applyRealm(player);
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
