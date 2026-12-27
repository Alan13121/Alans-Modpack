package dev.alan.cultivation.treasure;

import dev.alan.cultivation.array.Arrays;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;

/** Creatures that stand still for a moment. Like sealed ones they neither think nor hurt anyone, but they can be pushed. */
public final class Stun {
    /** Until when, in game time. */
    private static final Map<Mob, Long> STUNNED = new WeakHashMap<>();
    private Stun() {}

    /** Bosses shrug it off. @return whether it took hold */
    public static boolean hold(Mob mob, int ticks) {
        if (Arrays.boss(mob)) return false;
        STUNNED.merge(mob, mob.level().getGameTime() + ticks, Math::max);
        Arrays.seal(mob, ticks);
        still(mob);
        return true;
    }

    /** Before its time. */
    public static void release(Mob mob) {
        if (STUNNED.remove(mob) != null) Arrays.unseal(mob);
    }

    private static void still(Mob mob) {
        // What it was about to do would otherwise go on: walking is only decided in the step that is left out.
        mob.setXxa(0);
        mob.setYya(0);
        mob.setZza(0);
        mob.setJumping(false);
        mob.getNavigation().stop();
        if (mob instanceof Creeper creeper) creeper.setSwellDir(-1);
    }

    static void tick() {
        for (Iterator<Map.Entry<Mob, Long>> all = STUNNED.entrySet().iterator(); all.hasNext(); ) {
            var entry = all.next();
            Mob mob = entry.getKey();
            if (mob.isRemoved() || !mob.isAlive() || mob.level().getGameTime() >= entry.getValue()) {
                all.remove();
                continue;
            }
            still(mob);
            if (mob.tickCount % 5 == 0) ((ServerLevel) mob.level()).sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mob.getX(), mob.getY() + mob.getBbHeight() + 0.25, mob.getZ(), 2, 0.2, 0.05, 0.2, 0.005);
        }
    }

    static void clear() { STUNNED.clear(); }
}
