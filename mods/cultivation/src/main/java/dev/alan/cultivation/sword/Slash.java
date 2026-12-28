package dev.alan.cultivation.sword;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Where the sword that splits the sky comes down: a straight cut from someone's feet, long and narrow. Only numbers, so it can be tested without a game.
 * @param yaw   in degrees, where the cut leads
 * @param pitch in degrees, downwards is positive
 */
public record Slash(Vec3 from, float yaw, float pitch) {
    public static final double LENGTH = 32, WIDTH = 5;
    /** How far above and below the cut it still reaches: the blade comes from the sky, and the ground is rarely even. */
    static final double HEIGHT = 6;

    /**
     * The cut someone means. Looking down means the ground there, not a hole in it: on even ground the cut stays level, from a height it leads down.
     * @param seen the place the eyes rest on, or null when that is only sky
     */
    public static Slash aimed(Vec3 feet, float yaw, float pitch, @Nullable Vec3 seen) {
        if (pitch <= 0 || seen == null) return new Slash(feet, yaw, pitch);
        double down = feet.y - seen.y, flat = seen.subtract(feet).horizontalDistance();
        // At a wall in front, or at the own feet.
        if (down <= 0 || flat < 1 && down < 3) return new Slash(feet, yaw, 0);
        return new Slash(feet, yaw, (float) Math.toDegrees(Math.atan2(down, flat)));
    }

    public Vec3 way() { return way(yaw, pitch); }

    static Vec3 way(float yaw, float pitch) {
        double turn = Math.toRadians(yaw), tilt = Math.toRadians(pitch);
        return new Vec3(-Math.sin(turn) * Math.cos(tilt), -Math.sin(tilt), Math.cos(turn) * Math.cos(tilt));
    }

    public Vec3 at(double distance) { return from.add(way().scale(distance)); }

    /** Everything it might reach. */
    public AABB box() { return new AABB(from, at(LENGTH)).inflate(HEIGHT + 1); }

    /** Whether it goes through this body. */
    public boolean cuts(AABB body) {
        Vec3 off = body.getCenter().subtract(from), way = way(), side = way(yaw + 90, 0), up = way(yaw, pitch - 90);
        double thick = Math.max(body.getXsize(), body.getZsize()) / 2, tall = body.getYsize() / 2;
        // Lengthwise its height counts as well when the cut is a steep one.
        double reach = thick * Math.cos(Math.toRadians(pitch)) + tall * Math.abs(way.y), high = tall * Math.abs(up.y) + thick * Math.abs(way.y);
        double ahead = off.dot(way);
        return ahead >= -reach && ahead <= LENGTH + reach && Math.abs(off.dot(side)) <= WIDTH / 2 + thick && Math.abs(off.dot(up)) <= HEIGHT + high;
    }

    /** The blade on its way down: straight up at 0, along the cut at 1, and faster and faster. */
    static float falling(double share, float pitch) { return (float) Mth.lerp(share * share, -90, pitch); }
}
