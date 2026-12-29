package dev.alan.combat;

import dev.alan.atlas.api.AtlasPlugin;
import dev.alan.atlas.map.PlaceKind;

/** Puts the altars that call the Form King on the map. */
public final class CombatAtlasPlugin implements AtlasPlugin {
    @Override public void register(Registry registry) { registry.place(CombatMod.FORM_ALTAR_ENTITY, (player, block) -> PlaceKind.ALTAR); }
}
