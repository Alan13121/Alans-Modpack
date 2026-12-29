package dev.alan.atlas.client.api;

import dev.alan.atlas.client.Enemies;
import dev.alan.atlas.map.Sign;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

/** What an enemy looks like on the map. @param color without alpha */
public record Look(Sign sign, int color) {
    /** Any monster. */
    public static final Look ENEMY = new Look(Sign.DOT, 0xE0241C);
    /** Looks like a monster, but is none. */
    public static final Look HARMLESS = new Look(Sign.DOT, 0);

    /** What the map makes of this creature whether or not it can be seen, or null when it is nobody's enemy. */
    public static @Nullable Look of(Mob mob) { return Enemies.kind(mob); }
}
