package dev.alan.cultivation.secret;

/** Where the swords of the gallery are at any moment. Positions run along the corridor (from -{@link Isle#GALLERY_HALF} at the entrance) and across it. */
public final class GalleryRules {
    public static final int ROWS = 9;
    /** How close a sword has to come, along and across the corridor. */
    public static final double ALONG = 0.7, ACROSS = 0.95;
    private static final int[] PERIOD = {64, 56, 50, 44, 38};
    private static final double SWEEP = 3;
    private GalleryRules() {}

    public static double row(int row) { return -12 + 3 * row; }

    /** From the third grade on every third row has two swords that cross each other. */
    public static int swords(int row, int grade) { return grade >= 3 && row % 3 == 2 ? 2 : 1; }

    public static double across(int row, int sword, int grade, long time) {
        double angle = Math.PI * 2 * (time % PERIOD[grade - 1]) / PERIOD[grade - 1] + row * 1.7;
        return SWEEP * Math.sin(angle) * (sword == 0 ? 1 : -1);
    }

    public static boolean hit(double along, double across, int grade, long time) {
        for (int row = 0; row < ROWS; row++) {
            if (Math.abs(along - row(row)) >= ALONG) continue;
            for (int sword = 0; sword < swords(row, grade); sword++) if (Math.abs(across - across(row, sword, grade, time)) < ACROSS) return true;
        }
        return false;
    }
}
