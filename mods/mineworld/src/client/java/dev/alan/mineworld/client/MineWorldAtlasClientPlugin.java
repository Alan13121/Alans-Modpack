package dev.alan.mineworld.client;

import dev.alan.atlas.client.api.AtlasClientPlugin;
import dev.alan.atlas.client.api.Look;
import dev.alan.atlas.map.Sign;
import dev.alan.mineworld.city.City;
import dev.alan.mineworld.city.Wanted;
import java.util.Set;
import net.minecraft.world.entity.EntityType;

/** Wanted mobs have a sign of their own on the map, and the people of the monster cities are nobody's enemies. */
public final class MineWorldAtlasClientPlugin implements AtlasClientPlugin {
    private static final Set<EntityType<?>> PEOPLE = Set.of(City.ZOMBIE, City.SKELETON, City.PIGLIN, City.CAPTAIN, City.CREEPER, City.ENDERMAN);

    @Override public void register(Registry registry) {
        registry.look(entity -> {
            if (PEOPLE.contains(entity.getType())) return Look.HARMLESS;
            var tier = entity.getAttached(Wanted.TIER);
            return tier == null ? null : new Look(Sign.WANTED, switch (tier) {
                case C -> 0xB8862B;
                case B -> 0xC8501E;
                case A -> 0xA01818;
            });
        });
    }
}
