package dev.alan.cultivation.talisman;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

/** Where the talismans on blocks that wait for enemies are. They never look for anyone: whoever moves looks for them. */
public final class Traps {
    /** From how near an enemy sets one off. */
    static final double NEAR = 2;
    /** Traps are kept by cubes of this many blocks (as a power of two), so that only a few are ever looked at. */
    private static final int CELL = 2;
    /** While someone still reels from the last hit another would be wasted on them. */
    private static final int REELING = 10;

    private static final Map<ServerLevel, Long2ObjectMap<List<StuckTalisman>>> SET = new HashMap<>();
    /** Enemies that have just set one off, and when to look again even if they stand still. */
    private static final Map<Mob, Long> SPRUNG = new WeakHashMap<>();
    /** The end of a passage someone was just carried to: it must not send them straight back. */
    private static final Map<Mob, UUID> ARRIVED = new WeakHashMap<>();
    private Traps() {}

    static void clear() {
        SET.clear();
        SPRUNG.clear();
        ARRIVED.clear();
    }

    private static long cell(double x, double y, double z) { return BlockPos.asLong(Mth.floor(x) >> CELL, Mth.floor(y) >> CELL, Mth.floor(z) >> CELL); }

    static void loaded(Entity entity, ServerLevel level) {
        // Whoever appears right beside one need not move either.
        if (entity instanceof Mob mob && !SET.isEmpty()) SPRUNG.put(mob, level.getGameTime());
        if (entity instanceof StuckTalisman sheet && sheet.waits()) set(sheet, level);
    }

    static void set(StuckTalisman sheet, ServerLevel level) {
        SET.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>()).computeIfAbsent(cell(sheet.getX(), sheet.getY(), sheet.getZ()), c -> new ArrayList<>()).add(sheet);
        wake(sheet, level);
    }

    /** Whoever is there already need not move first. */
    static void wake(StuckTalisman sheet, ServerLevel level) {
        for (Mob mob : level.getEntitiesOfClass(Mob.class, sheet.getBoundingBox().inflate(NEAR))) SPRUNG.put(mob, level.getGameTime());
    }

    static void unloaded(Entity entity, ServerLevel level) {
        if (entity instanceof Mob mob) ARRIVED.remove(mob);
        var here = SET.get(level);
        if (here == null || !(entity instanceof StuckTalisman sheet)) return;
        long cell = cell(sheet.getX(), sheet.getY(), sheet.getZ());
        var some = here.get(cell);
        if (some == null) return;
        some.remove(sheet);
        if (some.isEmpty()) here.remove(cell);
        if (here.isEmpty()) SET.remove(level);
    }

    /** How many there are where the world is loaded. */
    public static int count(ServerLevel level) { return SET.getOrDefault(level, new Long2ObjectOpenHashMap<>()).values().stream().mapToInt(List::size).sum(); }

    static void arrived(Mob mob, UUID at) { ARRIVED.put(mob, at); }

    /** At the end of every tick of a creature. Next to nothing happens unless it has moved. */
    public static void tread(Mob mob) {
        if (SET.isEmpty() || !(mob.level() instanceof ServerLevel level) || !mob.isAlive()) return;
        Long again = SPRUNG.get(mob);
        boolean due = again != null && level.getGameTime() >= again;
        if (!due && mob.getX() == mob.xo && mob.getY() == mob.yo && mob.getZ() == mob.zo) return;
        var here = SET.get(level);
        if (here == null || mob.damageCooldownTime > REELING) return;
        if (due) SPRUNG.remove(mob);
        AABB box = mob.getBoundingBox();
        StuckTalisman nearest = null;
        double distance = NEAR * NEAR;
        UUID arrived = ARRIVED.get(mob);
        boolean still = false;
        for (int x = Mth.floor(box.minX - NEAR) >> CELL; x <= Mth.floor(box.maxX + NEAR) >> CELL; x++)
            for (int y = Mth.floor(box.minY - NEAR) >> CELL; y <= Mth.floor(box.maxY + NEAR) >> CELL; y++)
                for (int z = Mth.floor(box.minZ - NEAR) >> CELL; z <= Mth.floor(box.maxZ + NEAR) >> CELL; z++) {
                    var some = here.get(BlockPos.asLong(x, y, z));
                    if (some == null) continue;
                    for (StuckTalisman sheet : some) {
                        double away = box.distanceToSqr(sheet.position());
                        if (sheet.getUUID().equals(arrived) && away <= NEAR * NEAR) {
                            still = true;
                            continue;
                        }
                        if (away > distance || sheet.isRemoved() || !Blasts.enemy(level, sheet.owner(), mob) || !sheet.fits(level, mob)) continue;
                        distance = away;
                        nearest = sheet;
                    }
                }
        if (arrived != null && !still) ARRIVED.remove(mob);
        if (nearest == null) return;
        // One at a time: the next one waits until this hit is over.
        SPRUNG.put(mob, level.getGameTime() + REELING + 1);
        nearest.spring(level, mob);
    }
}
