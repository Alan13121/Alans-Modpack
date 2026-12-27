package dev.alan.cultivation.array;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.soul.SoulKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Every running array that is loaded, and what other parts of the game want to know about them. */
public final class Arrays {
    private static final Map<Level, Map<BlockPos, ArrayBlockEntity>> RUNNING = new HashMap<>();
    /** Sealed creatures, and the game time their seal lasts to unless it is renewed. */
    private static final Map<Entity, Long> SEALED = new WeakHashMap<>();
    /** Those that an array holds, in contrast to creatures a treasure or a talisman stops for a moment. */
    private static final Map<Entity, Long> PRISONERS = new WeakHashMap<>();
    /** Plants that a gathering array hurries along. */
    public static final TagKey<Block> GROWS = TagKey.create(Registries.BLOCK, CultivationMod.id("grows_in_array"));
    /** How far from an array a caster may sit to feed it. */
    private static final int FEED_RANGE = 3;
    private Arrays() {}

    static void add(ServerLevel level, ArrayBlockEntity array) { RUNNING.computeIfAbsent(level, l -> new LinkedHashMap<>()).put(array.getBlockPos(), array); }

    static void remove(ServerLevel level, ArrayBlockEntity array) {
        var here = RUNNING.get(level);
        if (here != null) here.remove(array.getBlockPos(), array);
    }

    public static void clear() {
        RUNNING.clear();
        SEALED.clear();
        PRISONERS.clear();
    }

    /** All running arrays around a place. */
    public static List<ArrayBlockEntity> at(Level level, Vec3 place) {
        var out = new ArrayList<ArrayBlockEntity>();
        for (var array : RUNNING.getOrDefault(level, Map.of()).values()) if (array.state().running() && array.covers(place)) out.add(array);
        return out;
    }

    /** Stars of the best running array of a kind around a place, or 0. */
    public static int star(Level level, ArrayType type, Vec3 place) {
        int best = 0;
        for (var array : RUNNING.getOrDefault(level, Map.of()).values())
            if (array.star() > best && array.running(type) && array.covers(place)) best = array.star();
        return best;
    }

    // --- who is an enemy

    public static boolean boss(Entity entity) { return SoulKind.boss(entity); }

    public static boolean mighty(LivingEntity entity) { return entity.getMaxHealth() >= SoulKind.MIGHTY; }

    /** Monsters, and whatever is after a player. */
    public static boolean hostile(Entity entity) { return entity instanceof Mob mob && mob.isAlive() && Targets.isHostile(mob); }

    /** Every enemy inside an array. */
    public static List<Mob> enemies(ArrayBlockEntity array) {
        return array.getLevel() == null ? List.of() : array.getLevel().getEntitiesOfClass(Mob.class, array.box(), mob -> hostile(mob) && array.covers(mob.position()));
    }

    // --- effects that are asked for

    /** How much faster meditation goes here. */
    public static double meditation(Player player) {
        int star = star(player.level(), ArrayType.GATHERING, player.position());
        return star == 0 ? 1 : ArrayType.gather(star);
    }

    /** A meditating caster feeds the nearest array that has room. @return that array, or null */
    public static @org.jspecify.annotations.Nullable ArrayBlockEntity feed(ServerPlayer player, int stars) {
        ArrayBlockEntity best = null;
        BlockPos feet = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-FEED_RANGE, -2, -FEED_RANGE), feet.offset(FEED_RANGE, 2, FEED_RANGE)))
            if (player.level().getBlockState(pos).getBlock() instanceof ArrayBlock block && block.star == 0 && player.level().getBlockEntity(pos) instanceof ArrayBlockEntity array
                && (best == null || pos.distSqr(feet) < best.getBlockPos().distSqr(feet)) && array.feed(stars)) best = array;
        return best;
    }

    /** Stars of the illusion that has hold of this creature, or 0. */
    public static int deluded(Mob mob) {
        if (RUNNING.getOrDefault(mob.level(), Map.of()).isEmpty() || !hostile(mob)) return 0;
        int star = star(mob.level(), ArrayType.ILLUSION, mob.position());
        return star < ArrayType.BOSSES && boss(mob) ? 0 : star;
    }

    /** Whether an illusion lets the creature see this target for what it is. */
    public static boolean mayAttack(Mob mob, LivingEntity target) {
        if (mob.level().isClientSide()) return true;
        int star = deluded(mob);
        return star == 0 || star >= ArrayType.QUARREL && hostile(target);
    }

    /** What a sealing array does to its prisoners, over and over. */
    static void seal(Entity entity) {
        seal(entity, 2);
        PRISONERS.put(entity, entity.level().getGameTime() + 2);
    }

    /** Holds a creature for so many ticks: it neither thinks nor hurts anyone. A longer hold is never cut short. */
    public static void seal(Entity entity, int ticks) { SEALED.merge(entity, entity.level().getGameTime() + ticks, Math::max); }

    public static boolean sealed(Entity entity) {
        Long until = SEALED.get(entity);
        return until != null && until >= entity.level().getGameTime();
    }

    /** Lets go of a creature again, unless an array has hold of it. */
    public static void unseal(Entity entity) { if (!imprisoned(entity)) SEALED.remove(entity); }

    /** Whether a sealing array has hold of it: nothing that is stuck on reaches it there. */
    public static boolean imprisoned(Entity entity) {
        Long until = PRISONERS.get(entity);
        return until != null && until >= entity.level().getGameTime();
    }

    /** Whether an array keeps this harm away altogether: nothing sealed can hurt anyone, and explosions from outside stop at the wall. */
    public static boolean wards(LivingEntity victim, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (source.getEntity() != null && sealed(source.getEntity())) return true;
        Vec3 from = source.getSourcePosition();
        if (from == null || !source.is(DamageTypeTags.IS_EXPLOSION) || source.getEntity() instanceof Player || hostile(victim)) return false;
        for (var array : at(victim.level(), victim.position()))
            if (array.type() == ArrayType.DEFENSE && array.star() >= ArrayType.STOPS_EXPLOSIONS && !array.covers(from)) return true;
        return false;
    }

    /** Whether explosions leave this block alone. */
    public static boolean shelters(Level level, BlockPos pos) { return star(level, ArrayType.DEFENSE, Vec3.atCenterOf(pos)) >= ArrayType.STOPS_EXPLOSIONS; }

    /** Whether monsters can appear here. */
    public static boolean barsSpawning(Mob mob) {
        int star = star(mob.level(), ArrayType.DEFENSE, mob.position());
        return star > 0 && hostile(mob) && (star >= ArrayType.BOSSES || !boss(mob));
    }

    /** Whether a seal keeps this player away from a container or the array itself. */
    public static boolean locked(Player player, Level level, BlockPos pos) {
        for (var array : at(level, Vec3.atCenterOf(pos)))
            if (array.type() == ArrayType.SEALING && array.owner() != null && !array.owner().equals(player.getUUID())) return true;
        return false;
    }
}
