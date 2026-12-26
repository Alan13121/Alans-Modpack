package dev.alan.cheat;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CheatMod implements ModInitializer {
    public static final String MOD_ID = "cheat";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    public static Identifier id(String name) { return Identifier.fromNamespaceAndPath(MOD_ID, name); }

    @Override public void onInitialize() {
        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(id("cheats"), new Cheats.Loader());
        PayloadTypeRegistry.serverboundPlay().register(Payloads.Request.TYPE, Payloads.Request.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Payloads.Run.TYPE, Payloads.Run.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Payloads.Open.TYPE, Payloads.Open.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Request.TYPE, (payload, context) -> {
            if (allowed(context.player())) ServerPlayNetworking.send(context.player(), Payloads.Open.current());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Run.TYPE, (payload, context) -> run(context.player(), payload));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(Commands.literal("cheat")
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("clear_monsters").executes(c -> {
                int count = CheatRunner.clearMonsters(c.getSource().getPlayerOrException());
                c.getSource().sendSuccess(() -> Component.translatable("cheat.message.cleared", count), false);
                return count;
            }))));
        LOG.info("Cheat menu loaded");
    }

    private static boolean allowed(ServerPlayer player) {
        if (CheatRunner.mayCheat(player)) return true;
        player.sendOverlayMessage(Component.translatable("cheat.message.not_allowed"));
        return false;
    }

    private static void run(ServerPlayer player, Payloads.Run request) {
        if (!allowed(player) || !player.isAlive()) return;
        var plan = Cheats.plan(request.tab(), request.row(), request.choice(), request.options());
        if (plan == null) return;
        var row = Component.translatable("cheat.row." + request.tab() + "." + request.row());
        var problems = CheatRunner.run(player, plan);
        if (problems.isEmpty()) {
            player.sendSystemMessage(Component.translatable("cheat.message.done", row).withStyle(ChatFormatting.GRAY));
            return;
        }
        player.sendSystemMessage(Component.translatable("cheat.message.failed", row).withStyle(ChatFormatting.RED));
        problems.forEach(player::sendSystemMessage);
    }
}
