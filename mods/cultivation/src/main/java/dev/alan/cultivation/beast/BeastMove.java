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
import org.jspecify.annotations.Nullable;

/**
 * The special move of each kind of beast. Every one starts with a warning and is aimed before it lands, so it can be dodged.
 * It is a goal so that whatever stops a creature from thinking (seals, bonds) stops the move as well.
 */
public final class BeastMove extends Goal {
    /** Ticks between two moves, and up to this many more. */
    public static final int REST = 100, REST_MORE = 40;
    /** Ticks a vine holds. */
    static final int BOUND = 40;
    /** How far the vines of a honed move spread, and the angle between its rows of spikes. */
    private static final double SPREAD = 4;
    private static final float FAN = 0.45f;
    private final BeastBody body;
    private final Mob beast;
    private final Set<LivingEntity> struck = new HashSet<>();
    private BeastKind kind;
    private int tick;
    private long rested;
    private Vec3 from = Vec3.ZERO, aim = Vec3.ZERO;
    private boolean done, borrowed;
    /** An ordinary strike instead: from up there its move would find no ground under the target. */
    private boolean plain;
    /** Ticks of rest after an ordinary strike. */
    private static final int BREATH = 20;

    public BeastMove(BeastBody body) {
        this.body = body;
        beast = body.self();
        kind = body.kind();
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override public boolean canUse() {
        var target = beast.getTarget();
        return target != null && target.isAlive() && beast.level().getGameTime() >= rested && beast.distanceToSqr(target) <= reach(next(), target) * reach(next(), target)
            && (body.planted() || beast.onGround() || beast.isInWater()) && beast.getSensing().hasLineOfSight(target);
    }

    private double reach(BeastKind kind, LivingEntity target) { return body.planted() && kind == BeastKind.GOLDREND_WOLF || hangs(kind, target) ? claws() : kind.reach + body.farther(); }

    /** Whether a move needs ground under its target and there is none. */
    private boolean hangs(BeastKind kind, LivingEntity target) {
        return body.aloft() && (kind == BeastKind.DARKWATER_TURTLE || kind == BeastKind.MOUNTAIN_BEAR) && target != null && below((ServerLevel) beast.level(), target.position(), 0, 2) == null;
    }

    /** Whoever has borrowed a move takes turns between that and its own. */
    private BeastKind next() {
        BeastKind other = body.borrowed(), wanted = borrowed && other != null ? other : body.kind(), rather = wanted == other ? body.kind() : other;
        return other != null && hangs(wanted, beast.getTarget()) && !hangs(rather, beast.getTarget()) ? rather : wanted;
    }

    @Override public boolean canContinueToUse() { return !done; }
    @Override public boolean isInterruptable() { return false; }
    @Override public boolean requiresUpdateEveryTick() { return true; }

    @Override public void start() {
        tick = 0;
        done = false;
        kind = next();
        plain = hangs(kind, beast.getTarget());
        body.cast(kind);
        struck.clear();
        beast.getNavigation().stop();
        body.ready(true);
        body.warn();
        takeAim();
    }

    @Override public void stop() {
        body.ready(false);
        rested = beast.level().getGameTime() + (plain ? BREATH : body.rest());
        borrowed = kind == body.kind();
    }

    @Override public void tick() {
        var level = (ServerLevel) beast.level();
        var target = beast.getTarget();
        if (target != null) beast.getLookControl().setLookAt(target, 30, 30);
        if (plain) paw(level, target);
        else switch (kind) {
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

    /** The same from up in the air: what runs along the ground starts right under the target. @param before how far ahead of there it begins */
    private void takeAim(ServerLevel level, double before) {
        takeAim();
        var target = beast.getTarget();
        Vec3 ground = body.aloft() && target != null ? below(level, target.position(), 1, 4) : null;
        if (ground != null) from = ground.subtract(aim.scale(before));
    }

    /** A strike with the paw, if anyone is within reach. */
    private void paw(ServerLevel level, LivingEntity target) {
        if (tick < 8) return;
        body.ready(false);
        done = true;
        if (target == null || beast.distanceTo(target) > claws() + 0.5 || !body.mayHit(target)) return;
        Vec3 at = target.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        beast.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1, 0.8f);
        body.strike(level, target, 1, false);
    }

    /** Three leaps (six when it is honed), then a gust of golden claws. Under a rider every leap is a gust instead. */
    private void pounce(ServerLevel level, LivingEntity target) {
        int last = body.honed() ? 70 : 34;
        if (tick <= last && tick % 12 == 10) {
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
        if (tick > 10 && tick < last + 10 && !body.planted()) for (var victim : body.victims(beast.getBoundingBox().inflate(0.5)))
            if (struck.add(victim)) body.strike(level, victim, 1);
        if (tick != last + 11) return;
        takeAim();
        claw(level, 1.25f);
        done = true;
    }

    private double claws() { return 3 + beast.getScale(); }

    /** The gust of claws, over everything in front. */
    private void claw(ServerLevel level, float share) {
        double reach = claws();
        if (body.aloft()) {
            swoop(level, share, reach);
            return;
        }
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

    /** The same gust from up in the air, straight at the target. */
    private void swoop(ServerLevel level, float share, double reach) {
        var target = beast.getTarget();
        Vec3 middle = beast.getBoundingBox().getCenter(), way = target == null ? aim : target.getBoundingBox().getCenter().subtract(middle).normalize(), side = new Vec3(-aim.z, 0, aim.x);
        for (int i = -4; i <= 4; i++) for (double d = 1.5; d <= reach; d += 0.5) {
            Vec3 at = middle.add(way.add(side.scale(i * 0.2)).normalize().scale(d));
            level.sendParticles(body.dust(1.3f), at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
        }
        beast.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.3f, 0.7f);
        for (var victim : body.victims(beast.getBoundingBox().inflate(reach))) {
            Vec3 there = victim.getBoundingBox().getCenter().subtract(middle);
            if (beast.distanceTo(victim) < reach + 0.5 && (there.length() < 1 || there.normalize().dot(way) > 0.5) && body.strike(level, victim, share)) BeastBody.push(victim, aim.scale(0.4).add(0, 0.2, 0));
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
            if (body.honed()) spread(level, victim);
            return;
        }
    }

    /** Shoots of a honed vine hold everyone around the first one as well. */
    private void spread(ServerLevel level, LivingEntity first) {
        Vec3 root = first.getBoundingBox().getCenter();
        for (var other : body.victims(first.getBoundingBox().inflate(SPREAD))) {
            if (other == first || other.distanceTo(first) > SPREAD) continue;
            body.bind(other, BOUND);
            Vec3 end = other.getBoundingBox().getCenter();
            for (int i = 0; i <= 12; i++) {
                Vec3 at = root.lerp(end, i / 12.0);
                level.sendParticles(body.dust(1.1f), at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0);
            }
        }
    }

    /** Hides in its shell first, then sends a wave ahead, or all around when it is honed. */
    private void wave(ServerLevel level) {
        if (tick < 30) {
            if (tick % 4 == 0) level.sendParticles(ParticleTypes.SPLASH, beast.getX(), beast.getY(0.6), beast.getZ(), 12, 0.6, 0.2, 0.6, 0);
            return;
        }
        if (tick == 30) {
            body.ready(false);
            takeAim(level, body.honed() ? 0 : 1);
            beast.playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.5f, 0.7f);
        }
        double distance = 1 + (tick - 30) * 0.55;
        if (distance > kind.reach + body.farther() + 1) {
            done = true;
            return;
        }
        if (body.honed()) {
            ring(level, body.aloft() ? distance - 1 : distance);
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

    /** A wave that runs away from its middle on all sides. */
    private void ring(ServerLevel level, double radius) {
        int points = Math.max(6, (int) (radius * 7));
        for (int i = 0; i < points; i++) {
            Vec3 at = floor(level, from.add(aim.yRot((float) (i * 2 * Math.PI / points)).scale(radius)));
            level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.5, at.z, 4, 0.2, 0.4, 0.2, 0.1);
            level.sendParticles(body.dust(1.6f), at.x, at.y + 0.6, at.z, 1, 0.1, 0.4, 0.1, 0);
        }
        for (var victim : body.victims(new AABB(from, from).inflate(radius + 2, 3.5, radius + 2))) {
            Vec3 way = victim.position().subtract(from).multiply(1, 0, 1);
            // The same height above the ground as a wave to the front reaches.
            if (Math.abs(way.length() - radius) > 0.9 || Math.abs(victim.getY() - floor(level, new Vec3(victim.getX(), from.y, victim.getZ())).y) > 1.6 || !struck.add(victim)) continue;
            if (body.strike(level, victim, 1.25f)) BeastBody.push(victim, (way.lengthSqr() < 1.0e-2 ? aim : way.normalize()).scale(0.9).add(0, 0.35, 0));
        }
    }

    /** Three balls of fox fire, one after the other; six in the same time when it is honed. */
    private void flames(LivingEntity target) {
        int pause = body.honed() ? 6 : 12, last = body.honed() ? 40 : 34;
        if (tick >= 10 && tick <= last && (tick - 10) % pause == 0) {
            if (target == null) {
                done = true;
                return;
            }
            Vec3 at = beast.getEyePosition().add(0, 0.6 * beast.getScale(), 0);
            // A little to the left, to the right and straight, so that they come from different sides.
            body.flames().add(at, target.getBoundingBox().getCenter().subtract(at).normalize().yRot((tick - (10 + last) / 2f) * (body.honed() ? 0.03f : 0.04f)).scale(0.6));
            beast.playSound(SoundEvents.BLAZE_SHOOT, 1, 1.3f);
        }
        if (tick >= last + 2) done = true;
    }

    /** Stands up and slams the ground: spikes run ahead in a line, or in three when it is honed. */
    private void spikes(ServerLevel level) {
        if (tick == 14) takeAim(level, 1.5);
        if (tick < 20) return;
        if (tick == 20) {
            body.ready(false);
            beast.playSound(SoundEvents.RAVAGER_STUNNED, 1.2f, 0.6f);
            level.sendParticles(ParticleTypes.EXPLOSION, from.x + aim.x, from.y + 0.3, from.z + aim.z, 1, 0, 0, 0, 0);
        }
        double distance = 1.5 + (tick - 20) * 0.8;
        if (distance > kind.reach + body.farther() + 1) {
            done = true;
            return;
        }
        for (int row = body.honed() ? -1 : 0; row <= (body.honed() ? 1 : 0); row++) spike(level, floor(level, from.add(aim.yRot(row * FAN).scale(distance))));
    }

    private void spike(ServerLevel level, Vec3 at) {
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
        Vec3 found = below(level, at, 2, 4);
        return found == null ? at : found;
    }

    /** The first ground from so many blocks above a point to so many below it, or null. */
    private static @Nullable Vec3 below(ServerLevel level, Vec3 at, int up, int down) {
        for (int dy = up; dy >= -down; dy--) {
            var below = BlockPos.containing(at.x, at.y + dy - 1, at.z);
            double top = level.getBlockState(below).getCollisionShape(level, below).max(Direction.Axis.Y);
            if (top > 0 && level.getBlockState(below.above()).getCollisionShape(level, below.above()).isEmpty()) return new Vec3(at.x, below.getY() + top, at.z);
        }
        return null;
    }
}
