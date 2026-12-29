package dev.alan.logistics;

import dev.alan.atlas.api.AtlasPlugin;
import dev.alan.atlas.map.PlaceKind;

/** Puts a player's own controllers and teleporters on the map. */
public final class LogisticsAtlasPlugin implements AtlasPlugin {
    @Override public void register(Registry registry) {
        registry.place(LogisticsMod.CONTROLLER_ENTITY, (player, block) -> player.getUUID().equals(block.owner()) ? PlaceKind.CONTROLLER : null);
        registry.place(LogisticsMod.TELEPORTER_ENTITY, (player, block) -> player.getUUID().equals(block.owner()) ? PlaceKind.TELEPORTER : null);
    }
}
