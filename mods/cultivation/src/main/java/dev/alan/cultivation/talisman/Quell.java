package dev.alan.cultivation.talisman;

import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.beast.Beast;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;

/** Spirit beasts that a quelling talisman pins down, and their kings, which nothing else can stop ({@link dev.alan.cultivation.treasure.Stun} leaves bosses alone). */
public final class Quell {
    /** Ticks for beasts and for kings, and how long a king is safe from the next one after that. */
    public static final int BEAST = 300, KING = 60, REST = 300;
    /** How much more they are hurt meanwhile. A king's limit to a single hit still holds. */
    public static final float WOUNDS = 1.3f;

    private static final Map<Beast, Long> HELD = new HashMap<>(), RESTED = new WeakHashMap<>();
    private Quell() {}

    static void clear() {
        HELD.clear();
        RESTED.clear();
    }

    /** Whether it takes hold now. Otherwise a stack of them would keep a king still for good. */
    static boolean ready(Beast beast) { return !beast.isKing() || !HELD.containsKey(beast) && beast.level().getGameTime() >= RESTED.getOrDefault(beast, 0L); }

    static int ticks(Beast beast) { return beast.isKing() ? KING : BEAST; }

    static void hold(Beast beast) {
        HELD.put(beast, beast.level().getGameTime() + ticks(beast));
        // Also in the middle of a move, which is over with that.
        beast.interrupt();
        still(beast);
    }

    static void release(Beast beast) {
        if (HELD.remove(beast) != null && beast.isKing()) RESTED.put(beast, beast.level().getGameTime() + REST);
    }

    public static boolean held(Beast beast) { return HELD.containsKey(beast); }

    /** What a hit on this one is multiplied by. */
    public static float wounds(Beast beast) { return held(beast) ? WOUNDS : 1; }

    /** Sealed for a moment at a time: whatever else lets go of it does not free it, and nothing is left when this ends. */
    private static void still(Beast beast) {
        Arrays.seal(beast, 2);
        beast.setXxa(0);
        beast.setYya(0);
        beast.setZza(0);
        beast.setJumping(false);
        beast.getNavigation().stop();
        beast.setDeltaMovement(0, Math.min(0, beast.getDeltaMovement().y), 0);
    }

    static void tick() {
        for (var entry : List.copyOf(HELD.entrySet())) {
            Beast beast = entry.getKey();
            if (beast.isRemoved() || !beast.isAlive() || !(beast.level() instanceof ServerLevel level)) {
                HELD.remove(beast);
                continue;
            }
            if (level.getGameTime() >= entry.getValue()) {
                release(beast);
                continue;
            }
            still(beast);
            if (beast.tickCount % 3 != 0) continue;
            double r = beast.getBbWidth() * 0.75, angle = beast.tickCount * 0.35;
            for (int i = 0; i < 6; i++) level.sendParticles(new DustParticleOptions(Talisman.QUELL.color, 1.4f), beast.getX() + Math.cos(angle + i * Math.PI / 3) * r, beast.getY() + beast.getBbHeight() * (0.15 + i * 0.15), beast.getZ() + Math.sin(angle + i * Math.PI / 3) * r, 1, 0, 0, 0, 0);
        }
    }
}
