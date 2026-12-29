package dev.alan.combat.client;

import dev.alan.atlas.client.api.AtlasClientPlugin;
import dev.alan.atlas.client.api.Look;
import dev.alan.atlas.map.Sign;
import dev.alan.combat.CombatMod;

/** The Form King is a boss on the map, whatever form he has. */
public final class CombatAtlasClientPlugin implements AtlasClientPlugin {
    private static final Look KING = new Look(Sign.BOSS, 0x7A1FA0);

    @Override public void register(Registry registry) { registry.look(entity -> entity.hasAttached(CombatMod.BOSS_MARK) ? KING : null); }
}
