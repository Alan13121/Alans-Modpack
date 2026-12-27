package dev.alan.cultivation.garden;

import java.util.function.DoubleSupplier;

/**
 * What waits on a plant to be picked. Worked out from the game time like its growth, so nothing is lost while nobody is near. Immutable.
 * @param toward game ticks that count towards the next harvest
 * @param stock  what can be picked right now
 * @param aged   game ticks as an ancient plant that count towards the next chance for a seed
 * @param seeds  seeds it has set
 */
public record Harvest(long toward, int stock, long aged, int seeds) {
    public static final Harvest NONE = new Harvest(0, 0, 0, 0);
    /** Chance for a seed on every day of an ancient plant, and how many it keeps. */
    public static final double SEED_CHANCE = 0.2;
    public static final int MOST_SEEDS = 3;

    /** How much of a full-grown plant's gifts one of this size has. */
    public static double strength(PlantStage stage) {
        return switch (stage) {
            case SEED, SEEDLING -> 0;
            case SAPLING -> 0.3;
            case GREAT -> 0.6;
            case ANCIENT -> 1;
        };
    }

    public static int share(int full, PlantStage stage) { return strength(stage) == 0 ? 0 : Math.max(1, (int) (full * strength(stage))); }

    /** @param ripens whether a harvest that is due may appear now; otherwise it waits */
    public Harvest after(long ticks, Plant plant, PlantStage stage, boolean ripens, DoubleSupplier random) {
        long next = toward, old = aged;
        int have = stock, set = seeds;
        if (plant.period > 0 && strength(stage) > 0) {
            next += ticks;
            int most = share(plant.most, stage);
            if (ripens) {
                while (next >= plant.period && have < most) {
                    next -= plant.period;
                    have = Math.min(most, have + share(plant.batch, stage));
                }
                if (have >= most) next = 0;
            }
            // However long it takes to be picked, it never saves up more than it can hold.
            next = Math.min(next, (long) plant.period * plant.most);
        }
        if (stage == PlantStage.ANCIENT) {
            old += ticks;
            for (; old >= Growth.DAY; old -= Growth.DAY) if (set < MOST_SEEDS && random.getAsDouble() < SEED_CHANCE) set++;
        }
        return new Harvest(next, have, old, set);
    }

    public Harvest picked() { return new Harvest(toward, 0, aged, 0); }
    public Harvest withStock(int left) { return new Harvest(toward, left, aged, seeds); }
}
