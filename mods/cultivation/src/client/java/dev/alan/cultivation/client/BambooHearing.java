package dev.alan.cultivation.client;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** Enemies that a listening bamboo nearby has heard. Only those the server has told of it see the outlines. */
public final class BambooHearing {
    private static final int COLOR = 0xFF7CFFC8, LASTS = 30;
    private static final Int2LongOpenHashMap UNTIL = new Int2LongOpenHashMap();
    private BambooHearing() {}

    static void heard(List<Integer> entities) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = level.getGameTime();
        // A new world begins with a clean slate, whatever its time is.
        UNTIL.values().removeIf(until -> until < now || until > now + LASTS);
        for (int id : entities) UNTIL.put(id, now + LASTS);
    }

    /** Outline colour of an entity, or 0 for none. */
    public static int color(Entity entity) {
        if (UNTIL.isEmpty() || !entity.isAlive()) return 0;
        long now = entity.level().getGameTime(), until = UNTIL.get(entity.getId());
        return until >= now && until <= now + LASTS ? COLOR : 0;
    }
}
