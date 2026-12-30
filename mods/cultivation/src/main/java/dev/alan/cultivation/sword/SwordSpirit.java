package dev.alan.cultivation.sword;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** What the native sword does at its owner's back when it has a mind of its own. A picture for the client only: on the server it never leaves its place. */
public final class SwordSpirit {
    /** Ahead of the others in this order: whoever is after the owner is what matters. */
    public enum Whim { NONE, WARN, LOOK, CIRCLE, SKIM }

    /** Ticks a look at another sword takes, once around the owner, and across the water, for a steady one. */
    private static final int LOOK = 50, CIRCLE = 60, SKIM = 50;
    /** Ticks it takes to leave the back or to settle there again. */
    private static final float LEAVE = 6;
    /** How far away water may be, and half of the way across it. */
    private static final int WATER = 5;
    private static final double ACROSS = 2;

    private Whim whim = Whim.NONE;
    private float age;
    private int rest = 100;
    /** The sword in the hand a moment ago; null before the first look. */
    private @Nullable ItemStack seen;
    /** 0 at the back, 1 wherever it wants to be. */
    private float out, outO;
    private Vec3 offset = Vec3.ZERO, offsetO = Vec3.ZERO, shake = Vec3.ZERO, shakeO = Vec3.ZERO;
    private Quaternionf turn = new Quaternionf(), turnO = new Quaternionf();
    /** The middle of the water, and which way across. */
    private Vec3 water = Vec3.ZERO, across = Vec3.ZERO;

    public Whim whim() { return whim; }
    /** Where it is, seen from its owner's feet, while it is out. */
    public Vec3 offset() { return offset; }
    public boolean out() { return out > 0; }

    void tick(SwordEntity sword, LivingEntity owner) {
        outO = out;
        offsetO = offset;
        turnO = new Quaternionf(turn);
        shakeO = shake;
        if (sword.striking() || !sword.awake()) {
            whim = Whim.NONE;
            out = outO = 0;
            shake = shakeO = Vec3.ZERO;
            return;
        }
        RandomSource random = owner.getRandom();
        Temper temper = Temper.of(sword.item());
        shake = temper.shiver == 0 ? Vec3.ZERO : new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(temper.shiver);
        choose(sword, owner, temper, random);
        if (whim == Whim.NONE) {
            out = Math.max(0, out - 1 / LEAVE);
            return;
        }
        Vec3 view = Vec3.directionFromRotation(0, owner.getYRot()), right = new Vec3(-view.z, 0, view.x), to, tip;
        switch (whim) {
            case WARN -> {
                // Where its owner can see it, wherever the enemy is.
                to = view.scale(1.9).add(right.scale(1.35)).add(0, 1.4, 0);
                tip = sword.foe().getBoundingBox().getCenter().subtract(owner.position().add(offset));
            }
            case LOOK -> {
                to = view.scale(1.25).add(right.scale(0.9)).add(0, 1.55 + 0.08 * Math.sin(age * 0.35), 0);
                // At what is in the hand.
                tip = view.scale(0.6).add(right.scale(0.35)).add(0, 0.95, 0).subtract(to);
            }
            case CIRCLE -> {
                double angle = Math.toRadians(owner.yBodyRot) - Math.PI / 2 + Math.PI * 2 * age / CIRCLE;
                double wave = temper == Temper.LIVELY ? 0.45 : 0.15;
                to = new Vec3(Math.cos(angle) * 1.7, 1.05 + wave * Math.sin(age * 0.3), Math.sin(angle) * 1.7);
                tip = new Vec3(-Math.sin(angle), wave * Math.cos(age * 0.3), Math.cos(angle));
            }
            default -> {
                to = water.add(across.scale(ACROSS * (2 * age / SKIM - 1))).add(0, 0.12, 0).subtract(owner.position());
                tip = across.add(0, -0.12, 0);
                if (out > 0.9f) for (int i = 0; i < 3; i++) {
                    Vec3 at = owner.position().add(offset);
                    owner.level().addParticle(ParticleTypes.SPLASH, at.x + random.nextGaussian() * 0.1, water.y + 0.05, at.z + random.nextGaussian() * 0.1, 0, 0.1, 0);
                }
            }
        }
        if (out == 0) {
            offset = offsetO = to;
            turn = aim(tip);
            turnO = new Quaternionf(turn);
        } else {
            offset = offset.lerp(to, Math.max(0.3f, temper.turn));
            turn.slerp(aim(tip), temper.turn);
        }
        out = Math.min(1, out + 1 / LEAVE);
    }

    private void choose(SwordEntity sword, LivingEntity owner, Temper temper, RandomSource random) {
        ItemStack held = owner.getMainHandItem();
        boolean other = seen != null && SwordArts.isSword(held) && !ItemStack.isSameItem(held, seen);
        if (seen == null || !ItemStack.isSameItem(held, seen)) seen = held.copy();
        if (sword.foe() != null) {
            whim = Whim.WARN;
            return;
        }
        if (whim == Whim.WARN) end(temper, random);
        if (other && temper.playful()) begin(Whim.LOOK);
        if (whim != Whim.NONE) {
            age += temper.speed;
            // Whoever walks away from the water is not kept waiting.
            if (age >= (whim == Whim.LOOK ? LOOK : whim == Whim.CIRCLE ? CIRCLE : SKIM) || whim == Whim.SKIM && water.distanceToSqr(owner.position()) > 4 * WATER * WATER) end(temper, random);
        } else if (temper.playful() && --rest <= 0) begin(findWater(owner, random) ? Whim.SKIM : Whim.CIRCLE);
    }

    private void begin(Whim next) {
        whim = next;
        age = 0;
    }

    private void end(Temper temper, RandomSource random) {
        whim = Whim.NONE;
        rest = temper.playful() ? temper.rest + random.nextInt(temper.rest) : 0;
    }

    /** Open water nearby, long enough to fly across. */
    private boolean findWater(LivingEntity owner, RandomSource random) {
        Level level = owner.level();
        for (int i = 0; i < 40; i++) {
            BlockPos at = owner.blockPosition().offset(random.nextInt(2 * WATER + 1) - WATER, 1, random.nextInt(2 * WATER + 1) - WATER);
            for (int down = 0; down < 4 && !surface(level, at); down++) at = at.below();
            if (!surface(level, at)) continue;
            boolean along = random.nextBoolean();
            boolean open = true;
            for (int step = -2; step <= 2; step++) open &= surface(level, along ? at.offset(step, 0, 0) : at.offset(0, 0, step));
            if (!open) continue;
            water = new Vec3(at.getX() + 0.5, at.getY() + 0.9, at.getZ() + 0.5);
            across = along ? new Vec3(random.nextBoolean() ? 1 : -1, 0, 0) : new Vec3(0, 0, random.nextBoolean() ? 1 : -1);
            return true;
        }
        return false;
    }

    private static boolean surface(Level level, BlockPos at) { return level.getFluidState(at).is(FluidTags.WATER) && level.getBlockState(at.above()).isAir(); }

    /** With the tip that way. */
    static Quaternionf aim(Vec3 way) { return new Quaternionf().rotateY((float) Math.atan2(way.x, way.z)).rotateX((float) -Math.atan2(way.y, way.horizontalDistance())); }

    /** Across the back, the hilt over the right shoulder. */
    public static Quaternionf sheathed(float body) { return new Quaternionf().rotateY((float) Math.toRadians(-body)).rotateZ((float) Math.toRadians(-50)).rotateY((float) Math.toRadians(90)); }

    // --- what is drawn

    /** How far it is away from the back, 0 to 1. */
    public float share(float partial) {
        float share = Mth.lerp(partial, outO, out);
        return share * share * (3 - 2 * share);
    }

    /** @param back where it would be at the back of an owner standing at this place */
    public Vec3 place(Vec3 owner, Vec3 back, float partial) { return back.lerp(owner.add(offsetO.lerp(offset, partial)), share(partial)).add(shakeO.lerp(shake, partial)); }

    public Quaternionf turn(float body, float partial) { return sheathed(body).slerp(new Quaternionf(turnO).slerp(turn, partial), share(partial)); }
}
