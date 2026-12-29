package dev.alan.atlas.map;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Puts icons together that would lie on top of each other. Only their distances from each other count, not where they are on the screen: moving
 * or turning the map never changes who belongs together.
 */
public final class Clusters {
    /** @param x where to draw it: the middle of its members @param members places in the list that was given */
    public record Cluster(double x, double z, int[] members) {
        public int size() { return members.length; }
        public int first() { return members[0]; }
    }

    private Clusters() {}

    /**
     * Several sources may know of the same one.
     * @param who    whom each icon stands for; those below 0 stand for nobody and all stay
     * @param weight the heaviest of several stays, and the first of equals
     * @return places in the lists that stay, in their order
     */
    public static int[] unique(int[] who, float[] weight) {
        var best = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();
        for (int i = 0; i < who.length; i++) if (who[i] >= 0 && (!best.containsKey(who[i]) || weight[i] > weight[best.get(who[i])])) best.put(who[i], i);
        return java.util.stream.IntStream.range(0, who.length).filter(i -> who[i] < 0 || best.get(who[i]) == i).toArray();
    }

    /**
     * @param groups only icons of the same group are put together
     * @param radius how close to the first of a cluster the others have to be
     * @param least  fewer than this stay apart
     */
    public static List<Cluster> of(double[] xs, double[] zs, int[] groups, double radius, int least) {
        int count = xs.length, found = 0;
        int[] seeds = new int[count], sizes = new int[count], belongs = new int[count];
        for (int i = 0; i < count; i++) {
            int into = -1;
            for (int c = 0; c < found && into < 0; c++) {
                double dx = xs[i] - xs[seeds[c]], dz = zs[i] - zs[seeds[c]];
                if (groups[i] == groups[seeds[c]] && dx * dx + dz * dz < radius * radius) into = c;
            }
            if (into < 0) seeds[into = found++] = i;
            belongs[i] = into;
            sizes[into]++;
        }
        var members = new int[found][];
        Arrays.setAll(members, c -> new int[sizes[c]]);
        var filled = new int[found];
        for (int i = 0; i < count; i++) members[belongs[i]][filled[belongs[i]]++] = i;
        var out = new ArrayList<Cluster>(found);
        for (int[] all : members) {
            if (all.length < least) for (int i : all) out.add(new Cluster(xs[i], zs[i], new int[] {i}));
            else out.add(new Cluster(Arrays.stream(all).mapToDouble(i -> xs[i]).average().orElseThrow(), Arrays.stream(all).mapToDouble(i -> zs[i]).average().orElseThrow(), all));
        }
        return out;
    }
}
