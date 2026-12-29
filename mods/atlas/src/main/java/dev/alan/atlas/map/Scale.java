package dev.alan.atlas.map;

/** How large blocks are drawn. Whole pixels per block, and moving by whole pixels, keep the picture crisp and still. */
public final class Scale {
    private Scale() {}

    /**
     * @param pixels how wide the map is on the screen
     * @param blocks how much it should show; what it does show is as close to that as whole pixels allow
     * @param most   how much it may show
     */
    public static double blocksPerPixel(int pixels, int blocks, double most) {
        double size = (double) pixels / blocks;
        if (size < 1) return Math.min(blocks, most) / pixels;
        double whole = Math.round(size);
        return 1 / (pixels / whole > most ? Math.ceil(pixels / most) : whole);
    }

    public static double snap(double block, double blocksPerPixel) { return Math.floor(block / blocksPerPixel) * blocksPerPixel; }
}
