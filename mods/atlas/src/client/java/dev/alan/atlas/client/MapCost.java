package dev.alan.atlas.client;

/** How much of the main thread's time the map takes, for the measurements in the game tests. */
public final class MapCost {
    private static long reading, drawing, looking, worstReading, worstDrawing, worstLooking;
    private MapCost() {}

    static void reading(long nanos) {
        reading += nanos;
        worstReading = Math.max(worstReading, nanos);
    }

    static void drawing(long nanos) {
        drawing += nanos;
        worstDrawing = Math.max(worstDrawing, nanos);
    }

    /** Looking for enemies, once in every tick. */
    static void looking(long nanos) {
        looking += nanos;
        worstLooking = Math.max(worstLooking, nanos);
        looks++;
    }
    private static int looks;

    /** Since the last call: in how many ticks, and the mean and the longest time in milliseconds. */
    public static double[] looks() {
        var total = new double[] {looks, looks == 0 ? 0 : looking / 1e6 / looks, worstLooking / 1e6};
        looking = worstLooking = 0;
        looks = 0;
        return total;
    }

    /** Finding the caves around the player, on the background thread. */
    private static volatile long flooding, worstFlooding;
    private static volatile int floods, mostCells;

    static void flooding(long nanos, int cells) {
        flooding += nanos;
        worstFlooding = Math.max(worstFlooding, nanos);
        floods++;
        mostCells = Math.max(mostCells, cells);
    }

    /** Since the last call: how many, their mean and the longest in milliseconds, and the most blocks looked at. */
    public static double[] floods() {
        var total = new double[] {floods, floods == 0 ? 0 : flooding / 1e6 / floods, worstFlooding / 1e6, mostCells};
        flooding = worstFlooding = 0;
        floods = mostCells = 0;
        return total;
    }

    public record Total(long reading, long drawing, long worstReading, long worstDrawing) {}

    /** The nanoseconds since the last call. */
    public static Total take() {
        var total = new Total(reading, drawing, worstReading, worstDrawing);
        reading = drawing = worstReading = worstDrawing = 0;
        return total;
    }
}
