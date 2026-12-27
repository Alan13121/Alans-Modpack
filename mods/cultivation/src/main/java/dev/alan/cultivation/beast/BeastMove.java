package dev.alan.cultivation.beast;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The special move of each kind of beast. Every one starts with a warning and is aimed before it lands, so it can be dodged.
 * It is a goal so that whatever stops a creature from thinking (seals, bonds) stops the move as well.
 */
public final class BeastMove extends Goal {
    /** Ticks between two moves, and up to this many more. */
    public static final int REST = 100, REST_MORE = 40;
    /** Ticks a vine holds. */
    static final int BOUND = 40;
    private final BeastBody body;
    private final Mob beast;
    private final Set<LivingEntity> struck = new HashSet<>();
    private BeastKind kind;
    private int tick;
    private long rested;
    private Vec3 from = Vec3.ZERO, aim = Vec3.ZERO;
    private boolean done, borrowed;

    public BeastMove(BeastBody body) {
        this.body = body;
        beast = body.self();
        kind = body.kind();
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override public boolean canUse() {
        var target = beast.getTarget();
        return target != null && target.isAlive() && beast.level().getGameTime() >= rested && beast.distanceToSqr(target) <= reach(next()) * reach(next())
            && (body.planted() || beast.onGround() || beast.isInWater()) && beast.getSensing().hasLineOfSight(target);
    }

    private double reach(BeastKind kind) { return body.planted() && kind == BeastKind.GOLDREND_WOLF ? claws() : kind.reach + body.farther(); }

    /** Whoever has borrowed a move takes turns between that and its own. */
    private BeastKind next() { return borrowed && body.borrowed() != null ? body.borrowed() : body.kind(); }

    @Override public boolean canContinueToUse() { return !done; }
    @Override public boolean isInterruptable() { return false; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void start() {
        tick = 0;
        done = false;
        kind = next();
        body.cast(kind);
        struck.clear();
        beast.getNavigation().stop();
        body.ready(true);
        body.warn();
        takeAim();
    }

    @Override public void stop() {
        body.ready(false);
        rested = beast.level().getGameTime() + body.rest();
        borrowed = !borrowed;
    }

    @Override public void tick() {
        var level = (ServerLevel) beast.level();
        var target = beast.getTarget();
        if (target != null) beast.getLookControl().setLookAt(target, 30, 30);
        switch (kind) {
            case GOLDREND_WOLF -> pounce(level, target);
            case VINE_SPIDER -> vine(level);
            case DARKWATER_TURTLE -> wave(level);
            case FLAME_FOX -> flames(target);
            case MOUNTAIN_BEAR -> spikes(level);
        }
        tick++;
    }

    /** Fixes where the move goes: level with the ground, except for what is spat. */
    private void takeAim() {
        var target = beast.getTarget();
        Vec3 way = target == null ? beast.getLookAngle() : target.position().subtract(beast.position());
        way = new Vec3(way.x, 0, way.z);
        aim = way.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0, beast.getYRot()) : way.normalize();
        from = beast.position();
    }

    /** Three leaps, then a gust of golden claws. Under a rider every leap is a gust instead. */
    private void pounce(ServerLevel level, LivingEntity target) {
        if (tick == 10 || tick == 22 || tick == 34) {
            if (target == null) {
                done = true;
                return;
            }
            body.ready(false);
            struck.clear();
            takeAim();
            if (body.planted()) {
                claw(level, 1);
                return;
            }
            double speed = Math.min(1.2, 0.3 + 0.14 * beast.distanceTo(target));
            beast.setDeltaMovement(aim.x * speed, 0.32, aim.z * speed);
            beast.playSound(SoundEvents.FOX_BITE, 1.2f, 0.7f);
        }
        if (tick > 10 && tick < 44 && !body.planted()) for (var victim : body.victims(beast.getBoundingBox().inflate(0.5)))
            if (struck.add(victim)) body.strike(level, victim, 1);
        if (tick != 45) return;
        takeAim();
        claw(level, 1.25f);
        done = true;
    }

    private double claws() { return 3 + beast.getScale(); }

    /** The gust of claws, over everything in front. */
    private void claw(ServerLevel level, float share) {
        double reach = claws();
        for (int i = -4; i <= 4; i++) {
            Vec3 way = aim.yRot(i * 0.2f);
            for (double d = 1.5; d <= reach; d += 0.5) level.sendParticles(body.dust(1.3f), beast.getX() + way.x * d, beast.getY() + 0.5 + (i + 4) * 0.12, beast.getZ() + way.z * d, 1, 0.05, 0.05, 0.05, 0);
        }
        Vec3 middle = beast.position().add(aim.scale(2)).add(0, 0.8, 0);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, middle.x, middle.y, middle.z, 3, 0.6, 0.3, 0.6, 0);
        beast.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.3f, 0.7f);
        for (var victim : body.victims(beast.getBoundingBox().inflate(reach, 1.5, reach))) {
            Vec3 way = victim.position().subtract(beast.position()).multiply(1, 0, 1);
            if (way.length() < reach + 0.5 && (way.length() < 1 || way.normalize().dot(aim) > 0.5) && body.strike(level, victim, share)) BeastBody.push(victim, aim.scale(0.4).add(0, 0.2, 0));
        }
    }

    /** A vine shot in a straight line; whoever it touches cannot move for two seconds. */
    private void vine(ServerLevel level) {
        if (tick == 12) {
            var target = beast.getTarget();
            from = beast.getEyePosition();
            aim = target == null ? beast.getLookAngle() : target.getBoundingBox().getCenter().subtract(from).normalize();
        }
        if (tick < 16) return;
        if (tick == 16) {
            body.ready(false);
            beast.playSound(SoundEvents.FOX_SPIT, 1.5f, 0.6f);
        }
        Vec3 start = from.add(aim.scale((tick - 16) * 1.1)), end = start.add(aim.scale(1.1));
        if (tick > 28 || level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, beast)).getType() != HitResult.Type.MISS) {
            done = true;
            return;
        }
        for (int i = 0; i < 5; i++) {
            Vec3 at = start.lerp(end, i / 5.0);
            level.sendParticles(body.dust(1.2f), at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.VINE.defaultBlockState()), end.x, end.y, end.z, 4, 0.1, 0.1, 0.1, 0);
        for (var victim : body.victims(new AABB(start, end).inflate(0.4))) {
            done = true;
            if (!body.strike(level, victim, 1)) return;
            body.bind(victim, BOUND);
            for (int i = 0; i < 40; i++) level.sendParticles(body.dust(1), victim.getX() + Math.cos(i * 0.5) * 0.6, victim.getY() + i * 0.04, victim.getZ() + Math.sin(i * 0.5) * 0.6, 1, 0, 0, 0, 0);
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.VINE_PLACE, beast.getSoundSource(), 1.5f, 0.7f);
            return;
        }
    }

    /** Hides in its shell first, then sends a wave ahead. */
    private void wave(ServerLevel level) {
        if (tick < 30) {
            if (tick % 4 == 0) level.sendParticles(ParticleTypes.SPLASH, beast.getX(), beast.getY(0.6), beast.getZ(), 12, 0.6, 0.2, 0.6, 0);
            return;
        }
        if (tick == 30) {
            body.ready(false);
            takeAim();
            beast.playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.5f, 0.7f);
        }
        double distance = 1 + (tick - 30) * 0.55;
        if (distance > reach(kind) + 1) {
            done = true;
            return;
        }
        Vec3 side = new Vec3(-aim.z, 0, aim.x), middle = floor(level, from.add(aim.scale(distance)));
        double half = 2 + 0.3 * beast.getScale();
        for (double s = -half; s <= half; s += 0.5) {
            Vec3 at = middle.add(side.scale(s));
            level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.5, at.z, 4, 0.2, 0.4, 0.2, 0.1);
            level.sendParticles(body.dust(1.6f), at.x, at.y + 0.6, at.z, 1, 0.1, 0.4, 0.1, 0);
        }
        for (var victim : body.victims(new AABB(middle, middle).inflate(half + 1, 1.6, half + 1))) {
            Vec3 way = victim.position().subtract(middle);
            if (Math.abs(way.dot(aim)) > 0.8 || Math.abs(way.dot(side)) > half || !struck.add(victim)) continue;
            if (body.strike(level, victim, 1.25f)) BeastBody.push(victim, aim.scale(0.9).add(0, 0.35, 0));
        }
    }

    /** Three balls of fox fire, one after the other. */
    private void flames(LivingEntity target) {
        if (tick == 10 || tick == 22 || tick == 34) {
            if (target == null) {
                done = true;
                return;
            }
            Vec3 at = beast.getEyePosition().add(0, 0.6 * beast.getScale(), 0);
            // A little to the left, to the right and straight, so that they come from different sides.
            body.flames().add(at, target.getBoundingBox().getCenter().subtract(at).normalize().yRot((tick - 22) * 0.04f).scale(0.6));
            beast.playSound(SoundEvents.BLAZE_SHOOT, 1, 1.3f);
        }
        if (tick >= 36) done = true;
    }

    /** Stands up and slams the ground: spikes run ahead in a line. */
    private void spikes(ServerLevel level) {
        if (tick == 14) takeAim();
        if (tick < 20) return;
        if (tick == 20) {
            body.ready(false);
            beast.playSound(SoundEvents.RAVAGER_STUNNED, 1.2f, 0.6f);
            level.sendParticles(ParticleTypes.EXPLOSION, beast.getX() + aim.x, beast.getY() + 0.3, beast.getZ() + aim.z, 1, 0, 0, 0, 0);
        }
        double distance = 1.5 + (tick - 20) * 0.8;
        if (distance > reach(kind) + 1) {
            done = true;
            return;
        }
        Vec3 at = floor(level, from.add(aim.scale(distance)));
        var stone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POINTED_DRIPSTONE.defaultBlockState());
        for (double y = 0; y < 1.8; y += 0.2) {
            double width = 0.35 * (1.8 - y) / 1.8;
            level.sendParticles(stone, at.x, at.y + y, at.z, 4, width, 0.05, width, 0);
            level.sendParticles(body.dust(1.5f), at.x, at.y + y, at.z, 1, width, 0.05, width, 0);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.DRIPSTONE_BLOCK_BREAK, beast.getSoundSource(), 1.2f, 0.7f);
        for (var victim : body.victims(new AABB(at, at).inflate(1.1, 0, 1.1).expandTowards(0, 2, 0).inflate(0, 0.5, 0)))
            if (struck.add(victim) && body.strike(level, victim, 1.5f)) BeastBody.push(victim, new Vec3(0, 0.55, 0));
    }

    /** The ground a few blocks up or down from a point; the point itself when there is none. */
    private static Vec3 floor(ServerLevel level, Vec3 at) {
        for (int dy = 2; dy >= -4; dy--) {
            var below = BlockPos.containing(at.x, at.y + dy - 1, at.z);
            double top = level.getBlockState(below).getCollisionShape(level, below).max(Direction.Axis.Y);
            if (top > 0 && level.getBlockState(below.above()).getCollisionShape(level, below.above()).isEmpty()) return new Vec3(at.x, below.getY() + top, at.z);
        }
        return at;
    }
}
