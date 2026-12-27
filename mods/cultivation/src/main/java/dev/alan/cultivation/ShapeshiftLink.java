package dev.alan.cultivation;

import dev.alan.shapeshift.ShapeshiftMod;
import dev.alan.shapeshift.Shapeshifter;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Optional shapeshift integration: arts only work in human form, so they never clash with form skills. */
public final class ShapeshiftLink {
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("shapeshift");
    private ShapeshiftLink() {}

    public static boolean transformed(Player player) { return LOADED && Loaded.transformed(player); }

    /** A creature that something serving this player killed: shapeshift itself only counts what players kill with their own hands. */
    public static void slain(ServerPlayer player, LivingEntity dead) { if (LOADED && !(dead instanceof Player)) Loaded.slain(player, dead); }

    /** Only touched, and so only loaded, when shapeshift is installed. */
    private static final class Loaded {
        static boolean transformed(Player player) { return player.hasAttached(ShapeshiftMod.FORM); }

        static void slain(ServerPlayer player, LivingEntity dead) {
            if (Shapeshifter.unlock(player, dead.getType())) player.sendSystemMessage(Component.translatable("shapeshift.unlocked", dead.getType().getDescription()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }
}
