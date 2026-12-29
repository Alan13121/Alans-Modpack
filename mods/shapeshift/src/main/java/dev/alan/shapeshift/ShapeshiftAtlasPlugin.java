package dev.alan.shapeshift;

import dev.alan.atlas.api.AtlasPlugin;

/** Whoever looks like something else is not given away by the map. */
public final class ShapeshiftAtlasPlugin implements AtlasPlugin {
    @Override public void register(Registry registry) { registry.players((player, at) -> player.hasAttached(ShapeshiftMod.FORM) ? null : at); }
}
