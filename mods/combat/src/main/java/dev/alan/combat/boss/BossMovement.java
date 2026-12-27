package dev.alan.combat.boss;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Walks and flies the Form King's body. The bodies have no AI (a mob with AI off does not even fall), so each tick the fight
 * chooses a velocity for the form and moves the body with {@link Mob#move}, which handles collisions, plus a gravity of its own
 * for the walking forms.
 */
final class BossMovement {
    static final double WALK = 0.18, STRAFE = 0.16, CHARGE = 0.26, FLY = 0.2, FLY_VERTICAL = 0.1;
    static final double GRAVITY = 0.08, DRAG = 0.98, JUMP = 0.42;
    /** Walking forms that keep their distance stay between these ranges from the target; flyers circle at {@link #ORBIT}. */
    static final double NEAR = 9, FAR = 15, ORBIT = 10, HOVER_ABOVE = 5;
    /** Blocks per tick along the circle. */
    private static final double ORBIT_SPEED = 0.14;
    private static final int STRAFE_TICKS = 60;
    /** How far ahead flyers look for walls, how high they climb over one, and how long they fly one way round before turning again. */
    private static final double LOOK_AHEAD = 1.2;
    private static final int CLIMB = 8, TURN_TICKS = 20;
    /** A flyer that has not left a spot, or not seen its target, for this long appears again near the target. */
    private static final int STUCK_TICKS = 60, LOST_TICKS = 100, STUCK_RANGE = 1;

    private BossMovement() {}

    /** Moves the body one tick. {@code target} may be null (nobody to chase); the body then just stands, and falls if it must. */
    static void tick(FormKingFight fight, Mob boss, ServerPlayer target, long now) {
        if (fight.form.hovers) {
            fly(fight, boss, target, now);
            return;
        }
        Vec3 wish = target == null ? Vec3.ZERO : walkWish(fight, boss, target, now);
        walk(fight, boss, wish);
    }

    /** Horizontal velocity the walking form wants this tick. */
    private static Vec3 walkWish(FormKingFight fight, Mob boss, ServerPlayer target, long now) {
        Vec3 toward = flat(target.position().subtract(boss.position()));
        double distance = toward.length();
        if (distance < 1.0E-4) return Vec3.ZERO;
        Vec3 dir = toward.scale(1 / distance);
        return switch (fight.form) {
            case SKELETON, EVOKER -> {
                if (distance < NEAR) yield dir.scale(-WALK);
                if (distance > FAR) yield dir.scale(WALK);
                int side = ((now - fight.formStart) / STRAFE_TICKS) % 2 == 0 ? 1 : -1;
                yield new Vec3(-dir.z, 0, dir.x).scale(STRAFE * side);
            }
            case SPIDER -> now < fight.leapUntil ? fight.leapVelocity : distance > 3 ? dir.scale(WALK) : Vec3.ZERO;
            case CREEPER -> distance > 2 ? dir.scale(CHARGE) : Vec3.ZERO;
            default -> Vec3.ZERO;
        };
    }

    /** Applies horizontal {@code wish} with gravity, jumping when the last step was held back by something in the way. */
    private static void walk(FormKingFight fight, Mob boss, Vec3 wish) {
        wish = insideArena(fight, boss, wish);
        double vy = fight.fallSpeed;
        if (fight.leapPending) {
            vy = JUMP + 0.03;
            fight.leapPending = false;
        } else if (boss.onGround() && vy <= 0) {
            // Pressed gently onto the floor so the body keeps counting as standing on it.
            vy = fight.blocked ? JUMP : -GRAVITY;
        }
        Vec3 before = boss.position();
        boss.move(MoverType.SELF, new Vec3(wish.x, vy, wish.z));
        double moved = flat(boss.position().subtract(before)).length();
        fight.blocked = wish.length() > 0.05 && moved < wish.length() * 0.5;
        fight.fallSpeed = vy <= 0 && (boss.verticalCollisionBelow || boss.onGround()) ? 0 : (vy - GRAVITY) * DRAG;
    }

    /**
     * Flyers hold a height above the target and circle it: the velocity is a push along the circle plus a push toward the circle's
     * radius, so a flyer that starts far away curves in instead of cutting across over the player's head. Walls are flown over, or else
     * make it turn around or circle closer; where even that fails it vanishes and appears again near the target.
     */
    private static void fly(FormKingFight fight, Mob boss, ServerPlayer target, long now) {
        if (target == null) {
            fight.anchoredAt = fight.sawTargetAt = now;
            return;
        }
        if (boss.position().distanceToSqr(fight.anchor) > STUCK_RANGE * STUCK_RANGE) {
            fight.anchor = boss.position();
            fight.anchoredAt = now;
        }
        if (sees(boss, boss.getEyePosition(), target)) fight.sawTargetAt = now;
        if (now - fight.anchoredAt >= STUCK_TICKS || now - fight.sawTargetAt >= LOST_TICKS) {
            reappear(fight, boss, target);
            fight.anchor = boss.position();
            fight.anchoredAt = fight.sawTargetAt = now;
        }
        Vec3 center = target.position();
        Vec3 out = flat(boss.position().subtract(center));
        double radius = out.length();
        Vec3 radial = radius < 1.0E-4 ? new Vec3(1, 0, 0) : out.scale(1 / radius);
        Vec3 tangent = new Vec3(-radial.z, 0, radial.x).scale(ORBIT_SPEED * fight.orbitDirection);
        double correction = Math.max(-FLY, Math.min(FLY, (ORBIT - radius) * 0.1));
        Vec3 wish = tangent.add(radial.scale(correction));
        if (wish.length() > FLY) wish = wish.scale(FLY / wish.length());
        wish = insideArena(fight, boss, wish);
        double rise = Math.max(-FLY_VERTICAL, Math.min(FLY_VERTICAL, center.y + HOVER_ABOVE - boss.getY()));
        boss.move(MoverType.SELF, around(fight, boss, center, new Vec3(wish.x, rise, wish.z), tangent, radial, now));
    }

    /** The wished step, or the first one that is not held back by a wall: over it, under it, along it, the other way round, closer in. */
    private static Vec3 around(FormKingFight fight, Mob boss, Vec3 center, Vec3 wish, Vec3 tangent, Vec3 radial, long now) {
        Vec3 level = flat(wish);
        if (level.length() < 1.0E-4) return wish;
        if (open(boss, 0, level)) return step(boss, level, wish.y);
        for (int up = 1; up <= CLIMB && boss.getY() + up <= center.y + HOVER_ABOVE + CLIMB && open(boss, up, Vec3.ZERO); up++)
            if (open(boss, up, level)) return new Vec3(0, FLY_VERTICAL, 0);
        for (int down = 1; boss.getY() - down >= center.y + 1 && open(boss, -down, Vec3.ZERO); down++)
            if (open(boss, -down, level)) return new Vec3(0, -FLY_VERTICAL, 0);
        if (open(boss, 0, tangent)) return step(boss, tangent, wish.y);
        // Slide along the wall, which leads around the inside of a room and through its corners.
        Vec3 alongX = new Vec3(Math.signum(tangent.x) * ORBIT_SPEED, 0, 0), alongZ = new Vec3(0, 0, Math.signum(tangent.z) * ORBIT_SPEED);
        boolean mostlyX = Math.abs(tangent.x) > Math.abs(tangent.z);
        for (Vec3 along : new Vec3[] {mostlyX ? alongX : alongZ, mostlyX ? alongZ : alongX})
            if (along.length() > 0 && open(boss, 0, along)) return step(boss, along, wish.y);
        if (now - fight.turnedAt >= TURN_TICKS) {
            fight.orbitDirection = -fight.orbitDirection;
            fight.turnedAt = now;
        }
        Vec3 inward = radial.scale(-ORBIT_SPEED);
        return step(boss, open(boss, 0, inward) ? inward : tangent.scale(-1), wish.y);
    }

    /** Goes {@code way}, and up or down as well unless that would put the edge of a wall or a beam in the way again. */
    private static Vec3 step(Mob boss, Vec3 way, double rise) {
        return way.add(0, open(boss, Math.signum(rise) * 0.25, way) ? rise : 0, 0);
    }

    /** Whether the body would fit {@code up} blocks higher and a little further along {@code way}. */
    private static boolean open(Mob boss, double up, Vec3 way) {
        Vec3 ahead = way.length() < 1.0E-4 ? Vec3.ZERO : way.normalize().scale(LOOK_AHEAD);
        return boss.level().noBlockCollision(boss, boss.getBoundingBox().move(ahead.x, up, ahead.z).deflate(1.0E-3));
    }

    private static boolean sees(Mob boss, Vec3 eye, ServerPlayer target) {
        return boss.level().clip(new ClipContext(eye, target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, boss)).getType() == HitResult.Type.MISS;
    }

    /** Puts a stuck flyer at a free spot in sight of the target, as far out as there is room for; without one it stays where it is. */
    private static void reappear(FormKingFight fight, Mob boss, ServerPlayer target) {
        var random = boss.getRandom();
        for (int i = 0; i < 48; i++) {
            double angle = random.nextDouble() * Math.PI * 2, share = 1 - i / 48.0;
            Vec3 spot = target.position().add(Math.cos(angle) * ORBIT * share, 1 + (HOVER_ABOVE - 1) * share, Math.sin(angle) * ORBIT * share);
            Vec3 step = spot.subtract(boss.position());
            if (insideArena(fight, boss, step) != step || !boss.level().noBlockCollision(boss, boss.getBoundingBox().move(step))
                || !sees(boss, spot.add(0, boss.getEyeHeight(), 0), target)) continue;
            fight.level.sendParticles(ParticleTypes.POOF, boss.getX(), boss.getY(0.5), boss.getZ(), 30, 0.5, 0.8, 0.5, 0.05);
            boss.teleportTo(spot.x, spot.y, spot.z);
            fight.level.sendParticles(ParticleTypes.POOF, boss.getX(), boss.getY(0.5), boss.getZ(), 30, 0.5, 0.8, 0.5, 0.05);
            return;
        }
    }

    /** Drops the part of {@code wish} that would carry the body out of the arena. */
    private static Vec3 insideArena(FormKingFight fight, Mob boss, Vec3 wish) {
        double nx = boss.getX() + wish.x - (fight.altar.getX() + 0.5), nz = boss.getZ() + wish.z - (fight.altar.getZ() + 0.5);
        double limit = FormKingFight.RADIUS - 3;
        return nx * nx + nz * nz > limit * limit ? Vec3.ZERO : wish;
    }

    private static Vec3 flat(Vec3 v) { return new Vec3(v.x, 0, v.z); }
}
