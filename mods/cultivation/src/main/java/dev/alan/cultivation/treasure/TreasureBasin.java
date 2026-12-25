package dev.alan.cultivation.treasure;

import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayContent;
import dev.alan.cultivation.array.ArrayEye;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.array.SpiritStone;
import dev.alan.cultivation.bag.Bags.Pickup;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The treasure basin draws in what lies around. In an array it multiplies what creatures leave behind and heaps it up beside the plate. */
public final class TreasureBasin {
    /** Things on their way. A null destination means they have nowhere to go any more. */
    private static final Map<Entity, Supplier<@Nullable Vec3>> COMING = new LinkedHashMap<>();
    static final ArrayEye EYE = new ArrayEye() {};
    private TreasureBasin() {}

    static void clear() { COMING.clear(); }

    static boolean draw(ServerPlayer player, int quality) {
        ServerLevel level = player.level();
        double range = Treasure.basinRange(quality);
        for (Entity thing : level.getEntities((Entity) null, player.getBoundingBox().inflate(range), e -> e.isAlive() && e.distanceToSqr(player) <= range * range
            && (e instanceof ExperienceOrb || e instanceof ItemEntity item && !((Pickup) item).cultivation$notFor(player)))) {
            if (thing instanceof ItemEntity item) item.setNoPickUpDelay();
            COMING.put(thing, () -> player.isRemoved() || !player.isAlive() || player.level() != level ? null : player.position().add(0, 0.3, 0));
        }
        level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1, player.getZ(), 40, 1.5, 0.8, 1.5, 0.5);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 0.6f);
        return true;
    }

    /** Straight through walls, faster from further away. */
    static void tick() {
        for (Iterator<Map.Entry<Entity, Supplier<@Nullable Vec3>>> all = COMING.entrySet().iterator(); all.hasNext(); ) {
            var entry = all.next();
            Entity thing = entry.getKey();
            Vec3 to = thing.isRemoved() ? null : entry.getValue().get();
            if (to == null) {
                all.remove();
                continue;
            }
            Vec3 way = to.subtract(thing.position());
            double distance = way.length(), step = Math.max(0.8, distance * 0.25);
            thing.setPos(distance <= step ? to : thing.position().add(way.scale(step / distance)));
            thing.setDeltaMovement(Vec3.ZERO);
            thing.needsSync = true;
            if (distance <= step) all.remove();
        }
    }

    // --- in an array

    /** The best basin whose array covers this creature. */
    private static @Nullable ArrayBlockEntity basin(LivingEntity victim) {
        if (!(victim instanceof Mob)) return null;
        ArrayBlockEntity best = null;
        for (var array : Arrays.at(victim.level(), victim.position()))
            if (array.eye().is(TreasureContent.ITEMS.get(Treasure.BASIN)) && (best == null || TreasureItem.quality(array.eye()) > TreasureItem.quality(best.eye()))) best = array;
        return best;
    }

    private static List<ItemEntity> lying(ServerLevel level, LivingEntity around) { return level.getEntitiesOfClass(ItemEntity.class, around.getBoundingBox().inflate(3), ItemEntity::isAlive); }

    /** Around everything a creature leaves behind when it dies. */
    public static void leaving(ServerLevel level, LivingEntity victim, Runnable drops) {
        var array = basin(victim);
        if (array == null) {
            drops.run();
            return;
        }
        Set<ItemEntity> before = new HashSet<>(lying(level, victim));
        drops.run();
        Vec3 plate = Vec3.atBottomCenterOf(array.getBlockPos());
        for (ItemEntity drop : lying(level, victim)) {
            if (before.contains(drop)) continue;
            double angle = level.getRandom().nextDouble() * Math.PI * 2;
            Vec3 beside = plate.add(Math.cos(angle) * 0.9, 0.25, Math.sin(angle) * 0.9);
            COMING.put(drop, () -> beside);
        }
    }

    /** Around the part of it that comes from the loot table: what a creature had picked up is never doubled. */
    public static void looting(ServerLevel level, LivingEntity victim, Runnable drops) {
        var array = Arrays.boss(victim) ? null : basin(victim);
        if (array == null || level.getRandom().nextDouble() >= Treasure.basinChance(TreasureItem.quality(array.eye()))) {
            drops.run();
            return;
        }
        Set<ItemEntity> before = new HashSet<>(lying(level, victim));
        drops.run();
        for (ItemEntity drop : lying(level, victim)) {
            if (before.contains(drop) || ArrayContent.stone(drop.getItem()) == SpiritStone.IMMORTAL) continue;
            var twin = new ItemEntity(level, drop.getX(), drop.getY(), drop.getZ(), drop.getItem().copy());
            twin.setDefaultPickUpDelay();
            level.addFreshEntity(twin);
        }
        level.sendParticles(ParticleTypes.WAX_ON, victim.getX(), victim.getY() + victim.getBbHeight() / 2, victim.getZ(), 12, 0.4, 0.4, 0.4, 0);
    }
}
