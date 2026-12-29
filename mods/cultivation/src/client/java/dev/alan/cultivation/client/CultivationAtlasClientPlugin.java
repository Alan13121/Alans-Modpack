package dev.alan.cultivation.client;

import dev.alan.atlas.client.api.AtlasClientPlugin;
import dev.alan.atlas.client.api.Look;
import dev.alan.atlas.map.Sign;
import dev.alan.cultivation.beast.Beast;

/** Beasts and their kings have signs of their own on the map, in the colour of their element. */
public final class CultivationAtlasClientPlugin implements AtlasClientPlugin {
    @Override public void register(Registry registry) {
        registry.look(entity -> entity instanceof Beast beast ? new Look(beast.isKing() ? Sign.CROWN : Sign.BEAST, beast.kind().element.color) : null);
    }
}
