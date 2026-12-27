package dev.alan.cultivation.pet;

import dev.alan.cultivation.beast.BeastKind;
import dev.alan.cultivation.talisman.Support;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * How a ridden pet moves. Runs where its rider is at home, which is the client of whoever holds the reins; the server takes over the positions.
 * The speed always heads for what the keys ask for, so a pet runs exactly as fast as {@link PetLevel#speed} says.
 */
final class PetRide {
    /** How much of the difference to the wanted speed is made up each tick. */
    private static final double GROUND = 0.45, AIR = 0.12, WATER = 0.25;
    /** Climbing, as a share of the speed on the ground. */
    private static final double CLIMB = 0.6;
    /** The slowest fall of a gliding fox. */
    private static final double GLIDE = 0.1;
    /** Looking further down than this at the surface is diving, in degrees. */
    private static final float DIVE = 25;
    /** How much of a swimming body is under water while it stays at the surface. */
    private static final double DRAUGHT = 0.7;
    /** Ticks after letting go of a wall before it holds on again. */
    private static final int LET_GO = 8;
    /** Blocks per tick away from the wall on the way around a ledge. */
    private static final double OUT = 0.15;

    /** In the air like sword flight: the same push for each tick, the same drag. */
    private static final double FLIGHT = 0.1 * 0.98, FLIGHT_DRAG = 0.91, FLIGHT_DRAG_UP = 0.6;
    /** Ticks within which jump has to be pressed again to take off or to stop flying. */
    private static final int TWICE = 7;

    private final SpiritPet pet;
    /** The wall it hangs on: the way towards it. Null when it does not. */
    private @Nullable Direction wall;
    private int letGo;
    /** Ticks left for getting around a ledge overhead. */
    private int rounding;
    /** The jump key has to be let go of between two jumps, or a landing glide would end in the next jump. */
    private boolean jumped;
    private boolean flying;
    /** Ticks in which another press of jump counts as the second. */
    private int again;

    PetRide(SpiritPet pet) { this.pet = pet; }

    boolean clinging() { return wall != null; }
    boolean flying() { return flying; }

    void forget() {
        wall = null;
        letGo = rounding = 0;
        jumped = flying = false;
        again = 0;
    }

    void steer(Player pilot) {
        // The game takes two percent off every key.
        double side = pilot.xxa / 0.98, ahead = pilot.zza / 0.98, length = Math.sqrt(side * side + ahead * ahead);
        if (length > 1) {
            side /= length;
            ahead /= length;
        }
        boolean jump = pilot.isJumping(), fresh = jump && !jumped;
        jumped = jump;
        if (letGo > 0) letGo--;
        reins(fresh);
        double speed = PetLevel.speed(pet.kind(), pet.grade(), pet.isInWater()) / 20;
        if (pet.kind() == BeastKind.GOLDREND_WOLF && pilot.isSprinting()) speed *= 1.5;
        double forward = ahead;
        if (ahead < 0) ahead *= 0.5;
        Vec3 facing = Vec3.directionFromRotation(0, pilot.getYRot()), left = new Vec3(facing.z, 0, -facing.x);
        Vec3 wanted = facing.scale(ahead).add(left.scale(side)).scale(speed);
        if (flying) fly(pilot, facing.scale(forward).add(left.scale(side)), jump);
        else if (swims()) swim(pilot, side, ahead, left, speed, jump);
        else if (pet.isInWater() || pet.isInLava()) wade(wanted, jump);
        else if (pet.kind() != BeastKind.VINE_SPIDER || !climb(wanted, facing, speed, fresh)) run(pilot, wanted, jump, fresh);
    }

    private boolean swims() { return pet.kind() == BeastKind.DARKWATER_TURTLE && pet.isInWater(); }

    /** Jump twice in mid-air: off into the sky, or down again. The first press may be the jump off the ground. A swimming turtle needs that key for coming up. */
    private void reins(boolean pressed) {
        if (again > 0) again--;
        if (!PetSkill.FLIGHT.known(pet.petLevel()) || swims()) {
            flying = false;
            again = 0;
        } else if (pressed && again > 0 && !pet.onGround()) {
            flying = !flying;
            again = 0;
            wall = null;
            rounding = 0;
        } else if (pressed) again = TWICE;
    }

    /** Like creative flight at twice the speed. Touching the ground ends it. */
    private void fly(Player pilot, Vec3 wanted, boolean jump) {
        int up = (jump ? 1 : 0) - (pilot.isShiftKeyDown() ? 1 : 0);
        go(pet.getDeltaMovement().add(wanted.scale(FLIGHT * (pilot.isSprinting() ? 2 : 1))).add(0, up * FLIGHT * 3, 0));
        pet.setDeltaMovement(pet.getDeltaMovement().multiply(FLIGHT_DRAG, FLIGHT_DRAG_UP, FLIGHT_DRAG));
        pet.resetFallDistance();
        if (pet.onGround()) flying = false;
    }

    private void go(Vec3 motion) {
        pet.setDeltaMovement(motion);
        pet.move(MoverType.SELF, motion);
    }

    /** What is left after bumping into things, pulled down. */
    private void fall() {
        Vec3 motion = pet.getDeltaMovement();
        pet.setDeltaMovement(motion.x, pet.onGround() && motion.y <= 0 ? -PetLevel.GRAVITY * PetLevel.DRAG : (motion.y - PetLevel.GRAVITY) * PetLevel.DRAG, motion.z);
    }

    private void run(Player pilot, Vec3 wanted, boolean jump, boolean fresh) {
        Vec3 motion = pet.getDeltaMovement();
        // A swiftness talisman on either of the two; only on land.
        double haste = Math.max(Support.haste(pet), Support.haste(pilot));
        wanted = wanted.scale(1 + haste);
        double grip = pet.onGround() ? GROUND : pet.kind() == BeastKind.FLAME_FOX && jump ? 2 * AIR : AIR, up = motion.y;
        if (fresh && pet.onGround()) up = PetLevel.leap(haste > 0 ? Math.max(Support.LEAP, PetLevel.jump(pet.kind())) : PetLevel.jump(pet.kind()));
        else if (pet.kind() == BeastKind.FLAME_FOX && jump && up < -GLIDE) up = -GLIDE;
        go(new Vec3(Mth.lerp(grip, motion.x, wanted.x), up, Mth.lerp(grip, motion.z, wanted.z)));
        fall();
    }

    /** Beasts that do not live in the water keep their backs above it. */
    private void wade(Vec3 wanted, boolean jump) {
        Vec3 motion = pet.getDeltaMovement();
        double depth = Math.max(pet.getFluidHeight(FluidTags.WATER), pet.getFluidHeight(FluidTags.LAVA)), height = pet.getBbHeight();
        // Shallow water is walked through.
        double up = depth < height * DRAUGHT && pet.onGround() ? motion.y : Mth.lerp(0.3, motion.y, jump ? 0.2 : Math.clamp((depth - height * DRAUGHT) * 0.4, -0.15, 0.2));
        go(new Vec3(Mth.lerp(WATER, motion.x, wanted.x * 0.5), ashore(wanted, up), Mth.lerp(WATER, motion.z, wanted.z * 0.5)));
    }

    /** Pushing against the bank lifts it out of the water. */
    private double ashore(Vec3 wanted, double up) { return pet.horizontalCollision && wanted.horizontalDistanceSqr() > 1.0e-4 && depth() < pet.getBbHeight() * 1.2 ? Math.max(up, 0.42) : up; }
    private double depth() { return Math.max(pet.getFluidHeight(FluidTags.WATER), pet.getFluidHeight(FluidTags.LAVA)); }

    /** Swims wherever the rider looks. At the surface it stays there, unless the rider clearly looks up or down. */
    private void swim(Player pilot, double side, double ahead, Vec3 left, double speed, boolean jump) {
        Vec3 look = Vec3.directionFromRotation(pilot.getXRot(), pilot.getYRot());
        Vec3 wanted = look.scale(ahead).add(left.scale(side)).add(0, jump ? 1 : 0, 0);
        wanted = (wanted.lengthSqr() > 1 ? wanted.normalize() : wanted).scale(speed);
        Vec3 motion = pet.getDeltaMovement();
        double depth = depth(), height = pet.getBbHeight();
        boolean surface = depth < height, steep = Math.abs(pilot.getXRot()) > DIVE && ahead != 0;
        double up = surface && !steep && !jump ? Math.clamp((depth - height * DRAUGHT) * 0.4, -0.12, 0.12) : Mth.lerp(WATER, motion.y, wanted.y);
        go(new Vec3(Mth.lerp(WATER, motion.x, wanted.x), ashore(wanted, up), Mth.lerp(WATER, motion.z, wanted.z)));
    }

    /**
     * Up a wall by going towards it, down by going backwards, sideways along it, and it holds on while no key is pressed.
     * Jumping or turning around and walking off lets go.
     * @return false when there is nothing to climb
     */
    private boolean climb(Vec3 wanted, Vec3 facing, double speed, boolean jump) {
        Direction before = wall;
        wall = letGo > 0 ? null : rounding > 0 ? wall : grasp(wanted);
        if (wall == null) {
            // Over the edge: no hop, just onto the top.
            if (before != null && letGo == 0) pet.setDeltaMovement(pet.getDeltaMovement().multiply(1, 0, 1));
            return false;
        }
        Vec3 into = wall.getUnitVec3();
        double push = wanted.dot(into) / speed;
        boolean away = facing.dot(into) < 0;
        if (jump && push < 0.3 || push < -0.1 && away) {
            wall = null;
            letGo = LET_GO;
            Vec3 off = jump ? into.scale(-0.35).add(0, 0.35, 0) : wanted;
            go(off);
            fall();
            return true;
        }
        double rise = push > 0.2 ? Math.min(1, push * 1.4) : push < -0.05 ? -1 : 0;
        if (rise < 0 && pet.onGround()) {
            wall = null;
            return false;
        }
        if (rise > 0 && rounding == 0 && pet.verticalCollision && !pet.verticalCollisionBelow) rounding = ledge(into);
        if (rounding > 0) {
            rounding--;
            if (rise > 0) {
                double y = pet.getY();
                go(new Vec3(-into.x * OUT, speed * CLIMB, -into.z * OUT));
                // Past the edge: what was overhead is the wall now.
                if (pet.getY() - y > 0.05) rounding = 0;
                return true;
            }
            rounding = 0;
        }
        Vec3 along = wanted.subtract(into.scale(wanted.dot(into))).scale(CLIMB);
        Vec3 motion = pet.getDeltaMovement();
        go(new Vec3(Mth.lerp(GROUND, motion.x, along.x) * Math.abs(into.z) + into.x * 0.08, Mth.lerp(GROUND, motion.y, rise * speed * CLIMB), Mth.lerp(GROUND, motion.z, along.z) * Math.abs(into.x) + into.z * 0.08));
        pet.resetFallDistance();
        return true;
    }

    /** How many ticks it takes to get out from under what is overhead, or 0 when that is no mere ledge. */
    private int ledge(Vec3 into) {
        AABB box = pet.getBoundingBox().deflate(1.0e-3);
        for (int i = 1; i * OUT <= 2.2; i++) {
            AABB there = box.move(into.scale(-i * OUT));
            if (!pet.level().noBlockCollision(pet, there)) return 0;
            if (pet.level().noBlockCollision(pet, there.move(0, 0.3, 0))) return i + 1;
        }
        return 0;
    }

    /** The wall it goes for, or the one it already holds. A wall it could simply step onto does not count until it hangs on it. */
    private @Nullable Direction grasp(Vec3 wanted) {
        Direction best = null;
        double most = 0.3 * wanted.horizontalDistance();
        if (wanted.horizontalDistanceSqr() > 1.0e-4) for (Direction way : Direction.Plane.HORIZONTAL) {
            double push = wanted.dot(way.getUnitVec3());
            if (push <= most || !touches(way, wall == null)) continue;
            most = push;
            best = way;
        }
        return best != null ? best : wall != null && touches(wall, false) ? wall : null;
    }

    private boolean touches(Direction way, boolean high) {
        AABB box = pet.getBoundingBox();
        double low = high ? pet.maxUpStep() + 0.05 : -0.02;
        // A little narrower, so that a wall it only brushes past is not in the way.
        Vec3 into = way.getUnitVec3();
        var reach = new AABB(box.minX + 0.1 * Math.abs(into.z), box.minY + low, box.minZ + 0.1 * Math.abs(into.x), box.maxX - 0.1 * Math.abs(into.z), Math.max(box.maxY, box.minY + low + 0.4), box.maxZ - 0.1 * Math.abs(into.x))
            .move(into.scale(wall == null ? 0.2 : 0.4));
        return !pet.level().noBlockCollision(pet, reach);
    }
}
