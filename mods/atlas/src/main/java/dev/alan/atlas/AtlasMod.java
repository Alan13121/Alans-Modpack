package dev.alan.atlas;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.alan.atlas.map.WorldKind;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AtlasMod implements ModInitializer {
    public static final String MOD_ID = "atlas";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    private static final SimpleCommandExceptionType NO_MAP = new SimpleCommandExceptionType(Component.translatable("atlas.command.no_map"));
    private static final SimpleCommandExceptionType NO_SURFACE = new SimpleCommandExceptionType(Component.translatable("atlas.command.no_surface"));
    public static Identifier id(String name) { return Identifier.fromNamespaceAndPath(MOD_ID, name); }

    @Override public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(AtlasPayloads.Done.TYPE, AtlasPayloads.Done.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AtlasPayloads.Travel.TYPE, AtlasPayloads.Travel.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AtlasPayloads.Order.TYPE, AtlasPayloads.Order.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AtlasPayloads.Reveal.TYPE, AtlasPayloads.Reveal.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(AtlasPayloads.Done.TYPE, (payload, context) -> {
            var deeds = AtlasPayloads.Deed.values();
            if (payload.deed() >= 0 && payload.deed() < deeds.length) Guide.grant(context.player(), deeds[payload.deed()].quest);
        });
        ServerPlayNetworking.registerGlobalReceiver(AtlasPayloads.Travel.TYPE, (payload, context) -> Travels.go(context.player(), payload));
        ServerTickEvents.END_SERVER_TICK.register(Reveals::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Reveals.clear());
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(Commands.literal(MOD_ID)
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("clear").executes(c -> order(c.getSource(), AtlasPayloads.Order.CLEAR, "atlas.command.cleared")))
            .then(Commands.literal("markers").executes(c -> order(c.getSource(), AtlasPayloads.Order.MARKERS, "atlas.command.markers")))
            .then(Commands.literal("reveal").executes(c -> {
                var player = player(c.getSource());
                var id = player.level().dimension().identifier();
                if (WorldKind.of(id.getNamespace(), id.getPath(), player.level().dimensionType().hasCeiling()) == WorldKind.CAVES) throw NO_SURFACE.create();
                Reveals.start(player);
                c.getSource().sendSuccess(() -> Component.translatable("atlas.command.revealing"), false);
                return 1;
            }))));
        LOG.info("Atlas loaded");
    }

    /** The map belongs to the client, so its game has to have this mod. */
    private static ServerPlayer player(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (!ServerPlayNetworking.canSend(player, AtlasPayloads.Order.TYPE)) throw NO_MAP.create();
        return player;
    }

    private static int order(CommandSourceStack source, int what, String done) throws CommandSyntaxException {
        ServerPlayNetworking.send(player(source), new AtlasPayloads.Order(what));
        source.sendSuccess(() -> Component.translatable(done), false);
        return 1;
    }
}
