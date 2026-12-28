package dev.alan.cultivation.sword;

import net.minecraft.world.phys.Vec3;

/** Where swords float around their owner. Shared by server (for real positions) and client (for smooth rendering). */
public final class Formation {
    public static final double DOMAIN_RADIUS = 8;
    private Formation() {}

    /** Waiting swords fan out behind the owner's shoulders. */
    public static Vec3 waiting(Vec3 owner, float bodyYaw, int index, int count, double time) {
        double yaw = Math.toRadians(bodyYaw);
        Vec3 back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw)), side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
        double angle = Math.toRadians(fan(index, count));
        double bob = Math.sin(time * 0.1 + index) * 0.06;
        return owner.add(back.scale(0.7)).add(side.scale(Math.sin(angle) * 1.4)).add(0, 1.1 + Math.cos(angle) * 1.3 + bob, 0);
    }

    /** The native sword floats across its owner's back. */
    public static Vec3 sheathed(Vec3 owner, float bodyYaw, double time) {
        double yaw = Math.toRadians(bodyYaw);
        return owner.add(Math.sin(yaw) * 0.6, 1.25 + Math.sin(time * 0.08) * 0.05, -Math.cos(yaw) * 0.6);
    }

    /** Tilt of a waiting sword away from straight up, in degrees. */
    public static float fan(int index, int count) { return count < 2 ? 0 : -75 + 150f * index / (count - 1); }

    /** Domain swords circle the owner at the edge of the domain. */
    public static Vec3 circling(Vec3 owner, int index, int count, double time) {
        double angle = circleAngle(index, count, time);
        return owner.add(Math.cos(angle) * DOMAIN_RADIUS, 1 + Math.sin(time * 0.08 + index * 2) * 0.5, Math.sin(angle) * DOMAIN_RADIUS);
    }

    public static double circleAngle(int index, int count, double time) { return Math.PI * 2 * index / count + time * 0.09; }
}
