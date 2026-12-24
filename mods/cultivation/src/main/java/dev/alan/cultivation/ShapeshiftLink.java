package dev.alan.cultivation;

import dev.alan.shapeshift.ShapeshiftMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.player.Player;

/** Optional shapeshift integration: arts only work in human form, so they never clash with form skills. */
public final class ShapeshiftLink {
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("shapeshift");
    private ShapeshiftLink() {}

    public static boolean transformed(Player player) { return LOADED && Loaded.transformed(player); }

    /** Only touched, and so only loaded, when shapeshift is installed. */
    private static final class Loaded {
        static boolean transformed(Player player) { return player.hasAttached(ShapeshiftMod.FORM); }
    }
}
