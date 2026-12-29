package dev.alan.mechanism;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** How a floor becomes a flight of stairs: round its middle, or straight if it is narrow. Every block above or below another one belongs to the same step. */
public final class Steps {
    /** Where stairs can begin: at each corner, one way round or the other. */
    public static final int TURNS = 8;
    /** How deep they usually go: from one storey to the next. */
    private static final int USUAL = 5;

    private Steps() {}

    /** Whether there is no room to walk round. */
    public static boolean straight(Frame frame) {
        int wide = frame.size(Direction.Axis.X), deep = frame.size(Direction.Axis.Z);
        return Math.min(wide, deep) < 3 && wide != deep;
    }

    /** How many blocks one walks over from the first to the last; with as many steps each is one block. */
    public static int length(Frame frame) {
        int wide = frame.size(Direction.Axis.X), deep = frame.size(Direction.Axis.Z);
        return straight(frame) ? Math.max(wide, deep) : Math.max(1, 2 * (wide + deep - 2));
    }

    static int usual(Frame frame) { return Math.min(USUAL, length(frame)); }

    /** @param turn where the stairs begin @return how far this block goes when the last step goes {@code distance}; 0 for the pillar in the middle */
    public static int of(Frame frame, int distance, int turn, BlockPos home) {
        int wide = frame.size(Direction.Axis.X), deep = frame.size(Direction.Axis.Z), length = length(frame), place;
        int x = home.getX() - frame.min().getX(), z = home.getZ() - frame.min().getZ();
        if (straight(frame)) {
            place = wide > deep ? x : z;
            if (turn % 2 != 0) place = length - 1 - place;
        } else if (length == 1) place = 0;
        else {
            // From the middle straight on to the rim, then along the rim.
            double fromX = x - (wide - 1) / 2.0, fromZ = z - (deep - 1) / 2.0;
            if (fromX == 0 && fromZ == 0) return 0;
            double out = Math.min(fromX == 0 ? Double.POSITIVE_INFINITY : (wide - 1) / 2.0 / Math.abs(fromX), fromZ == 0 ? Double.POSITIVE_INFINITY : (deep - 1) / 2.0 / Math.abs(fromZ));
            place = along(wide - 1, deep - 1, fromX * out + (wide - 1) / 2.0, fromZ * out + (deep - 1) / 2.0);
            int corner = switch (turn % 4) {
                case 0 -> 0;
                case 1 -> wide - 1;
                case 2 -> wide + deep - 2;
                default -> 2 * (wide - 1) + deep - 1;
            };
            place = Math.floorMod(turn % TURNS < 4 ? place - corner : corner - place, length);
        }
        return 1 + place * distance / length;
    }

    /** Along the rim, clockwise from the north-west corner. */
    private static int along(int wide, int deep, double x, double z) {
        double near = 1e-6;
        return (int) Math.round(z < near ? x : x > wide - near ? wide + z : z > deep - near ? wide + deep + (wide - x) : 2 * wide + deep + (deep - z)) % (2 * (wide + deep));
    }
}
