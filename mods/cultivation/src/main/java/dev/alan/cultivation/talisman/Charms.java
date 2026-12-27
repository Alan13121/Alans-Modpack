package dev.alan.cultivation.talisman;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.array.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Monsters that fight other monsters for a player. Ends when the talisman comes off or the world closes. */
public final class Charms {
    private static final double SIGHT = 20;
    private static final int LOOK = 5, BUMP = 20;

    private static final Identifier KING = CultivationMod.id("talisman.thrall_king");
    /** How many times harder a king among them strikes. */
    private static final float MIGHT = 2;

    /** @param king whether it is larger and stronger than its kind */
    private record Bond(UUID owner, long until, boolean king) {}
    /** Only ever used by the server. */
    private static final Map<Entity, Bond> BOUND = new HashMap<>();
    private Charms() {}

    static void clear() { BOUND.clear(); }

    static void hold(Mob mob, UUID owner, int ticks, boolean king) {
        BOUND.put(mob, new Bond(owner, mob.level().getGameTime() + ticks, king));
        grow(mob, king);
        aim(mob, null);
    }

    /** As soon as there is room for it. */
    private static void grow(Mob mob, boolean large) {
        var scale = mob.getAttribute(Attributes.SCALE);
        if (scale == null || scale.hasModifier(KING) == large) return;
        if (!large) scale.removeModifier(KING);
        else {
            var size = mob.getDimensions(mob.getPose()).scale((float) Support.SWELL);
            if (mob.level().noCollision(mob, size.makeBoundingBox(mob.position()).deflate(1.0e-3))) scale.addTransientModifier(new AttributeModifier(KING, Support.SWELL - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        mob.refreshDimensions();
    }

    /** What the harm someone does is multiplied by, whichever way they do it. */
    public static float might(DamageSource source) { return charmed(source.getEntity()) && BOUND.get(source.getEntity()).king ? MIGHT : 1; }
    static boolean king(Entity entity) { return charmed(entity) && BOUND.get(entity).king; }

    static void release(Mob mob) {
        if (BOUND.remove(mob) == null) return;
        grow(mob, false);
        aim(mob, null);
    }

    public static boolean charmed(@Nullable Entity entity) { return entity != null && !BOUND.isEmpty() && !entity.level().isClientSide() && BOUND.containsKey(entity); }

    /** Whom it fights for, while they are online. */
    public static @Nullable ServerPlayer master(Entity entity) { return charmed(entity) && entity.level() instanceof ServerLevel level ? Blasts.player(level, BOUND.get(entity).owner) : null; }

    /** A charmed one sees nothing but enemies of its master. */
    public static boolean mayAttack(Mob mob, LivingEntity target) { return !charmed(mob) || prey(mob, target); }

    private static boolean prey(Mob mob, LivingEntity target) {
        return target != mob && target instanceof Mob other && !charmed(other) && mob.level() instanceof ServerLevel level
            && (Blasts.enemy(level, BOUND.get(mob).owner, other) || other.isAlive() && other.getTargetUnchecked() == mob && !Targets.isSpared(other) && !Arrays.imprisoned(other));
    }

    /** Whether this harm stops short: nothing charmed hurts players, what serves its master, residents, or others like it. */
    public static boolean spares(LivingEntity victim, DamageSource source) {
        if (!charmed(source.getEntity()) || victim == source.getEntity()) return false;
        var master = master(source.getEntity());
        return victim instanceof Player || charmed(victim) || Targets.isSpared(victim) || master != null && Targets.isFriend(master, victim);
    }

    /** What it brings down counts for its master. */
    public static void credit(LivingEntity victim, DamageSource source) {
        var master = source.getEntity() == null || source.getEntity() == victim ? null : master(source.getEntity());
        if (master != null) victim.setLastHurtByPlayer(master, 100);
    }

    /** The way every kind of mind is told. */
    static void aim(Mob mob, @Nullable LivingEntity target) {
        var brain = mob.getBrain();
        if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) brain.setMemory(MemoryModuleType.ATTACK_TARGET, target);
        // Piglins drop whomever they are not angry at.
        if (brain.checkMemory(MemoryModuleType.ANGRY_AT, MemoryStatus.REGISTERED)) brain.setMemory(MemoryModuleType.ANGRY_AT, target == null ? null : target.getUUID());
        mob.setTarget(target);
    }

    static void tick() {
        for (var entry : List.copyOf(BOUND.entrySet())) {
            Mob mob = (Mob) entry.getKey();
            if (mob.isRemoved() || !mob.isAlive() || !(mob.level() instanceof ServerLevel level)) {
                BOUND.remove(mob);
                continue;
            }
            if (level.getGameTime() >= entry.getValue().until) {
                release(mob);
                continue;
            }
            LivingEntity target = mob.getTargetUnchecked();
            if (target != null && (!target.isAlive() || !prey(mob, target))) target = null;
            if (mob.tickCount % LOOK == 0) {
                if (entry.getValue().king) grow(mob, true);
                if (target == null) target = nearest(level, mob);
                aim(mob, target);
            }
            if (mob.tickCount % 10 == 0) level.sendParticles(ParticleTypes.WITCH, mob.getX(), mob.getY() + mob.getBbHeight() + 0.2, mob.getZ(), 2, 0.2, 0.1, 0.2, 0);
            if (target == null || Arrays.sealed(mob)) continue;
            // Slimes only hurt whom they run into, and only players and golems. Others, like breezes, cannot even think of fighting a monster.
            boolean refuses = mob.getTarget() == null;
            if (refuses && mob.tickCount % LOOK == 0) mob.getNavigation().moveTo(target, 1.2);
            if ((refuses || mob instanceof AbstractCubeMob) && mob.tickCount % BUMP == 0 && mob.getBoundingBox().inflate(0.4).intersects(target.getBoundingBox()) && mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE))
                target.hurtServer(level, level.damageSources().mobAttack(mob), Math.max(1, (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE)));
        }
    }

    private static @Nullable LivingEntity nearest(ServerLevel level, Mob mob) {
        Mob best = null;
        for (Mob other : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(SIGHT), o -> prey(mob, o)))
            if ((best == null || other.distanceToSqr(mob) < best.distanceToSqr(mob)) && mob.getSensing().hasLineOfSight(other)) best = other;
        return best;
    }
}
