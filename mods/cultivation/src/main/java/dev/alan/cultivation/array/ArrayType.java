package dev.alan.cultivation.array;

/** What an array does. Every kind works from one star on; more stars mean more range and more effect. */
public enum ArrayType {
    DEFENSE("defense", 0x6FC8FF), KILLING("killing", 0xFF5A4A), TRAPPING("trapping", 0xE0A040), ILLUSION("illusion", 0xD07CFF),
    GATHERING("gathering", 0x7CFFB2), TELEPORT("teleport", 0x5A7CFF), SEALING("sealing", 0xFFE070);

    private static final int[] RADIUS = {8, 16, 24, 32, 48};
    private static final double[] ESCAPE = {0.4, 0.25, 0.1, 0, 0}, GATHER = {1.5, 2, 2.5, 3, 5};
    private static final float[] DAMAGE = {4, 8, 14, 24, 40};
    private static final int[] VICTIMS = {3, 5, 8, Integer.MAX_VALUE, Integer.MAX_VALUE}, SEALED = {1, 3, 6, 10, 16};
    private static final double[] REACH = {500, 2000, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};

    /** Stars from which a defensive array also stops projectiles and explosions, weakens heaven's lightning and holds back bosses. */
    public static final int STOPS_PROJECTILES = 2, STOPS_EXPLOSIONS = 3, WEAKENS_LIGHTNING = 4, BOSSES = 5;
    /** Stars from which an illusion makes creatures wander, sometimes fight each other, and always do. */
    public static final int WANDER = 2, QUARREL = 3, FRENZY = 4;
    /** Stars from which a seal holds creatures of 80 health and more, and a teleport array crosses dimensions or asks where to go. */
    public static final int SEALS_MIGHTY = 4, CROSSES = 4, CHOOSES = 5;

    public final String key;
    public final int color;

    ArrayType(String key, int color) {
        this.key = key;
        this.color = color;
    }

    private static int at(int star) { return Math.clamp(star, 1, SpiritStone.MAX) - 1; }

    public static int radius(int star) { return RADIUS[at(star)]; }
    /** Chance that a trapped creature gets out when it reaches the edge. */
    public static double escape(int star) { return ESCAPE[at(star)]; }
    public static double gather(int star) { return GATHER[at(star)]; }
    /** Damage per second of a killing array. */
    public static float damage(int star) { return DAMAGE[at(star)]; }
    /** How many enemies a killing array strikes at once. */
    public static int victims(int star) { return VICTIMS[at(star)]; }
    public static int sealed(int star) { return SEALED[at(star)]; }

    /** Whether two teleport arrays can be joined; the weaker of the two decides. */
    public static boolean reaches(int from, int to, boolean sameDimension, double distance) {
        int star = Math.min(from, to);
        return star >= 1 && (sameDimension ? distance <= REACH[at(star)] : star >= CROSSES);
    }

    public String translationKey() { return "cultivation.array." + key; }

    public static ArrayType byId(int id) { return id >= 0 && id < values().length ? values()[id] : DEFENSE; }
}
