package dev.alan.cultivation.treasure;

/** How hard something has to be thrown to come down a given distance away. */
final class Gust {
    private static final double GRAVITY = 0.08, DRAG = 0.91, FALL_DRAG = 0.98, GROUND = 0.546;
    private Gust() {}

    /** Upward speed: the further it goes, the higher the arc, but never so high that landing hurts much. */
    static double lift(double distance) { return 0.35 + distance * 0.012; }

    /** Sideways speed for something that starts on level ground. */
    static double speed(double distance) {
        // How far a speed of one carries: through the air until it lands, then sliding to a stop.
        double height = 0, up = lift(distance), speed = 1, way = 0;
        do {
            way += speed;
            height += up;
            up = (up - GRAVITY) * FALL_DRAG;
            speed *= DRAG;
        } while (height > 0 && way < 100);
        way += speed / (1 - GROUND);
        return distance / way;
    }
}
