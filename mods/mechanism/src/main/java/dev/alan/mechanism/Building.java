package dev.alan.mechanism;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A house that is being built, for all who work on it. How far it is does not have to be written down: the world itself says which blocks are there.
 * Everything that takes long, such as the order of the blocks, is worked out beside the game.
 */
final class Building {
    private static final int MOST_LOOKED = 4096;
    /** Ticks after which it looks again whether everything is still as it was. */
    private static final int AGAIN = 100;

    enum Is { UNKNOWN, TODO, THERE, BLOCKED, CANNOT }

    /** The blueprint, turned, with its blocks in the order in which they are placed. */
    private record Prepared(Blueprint plan, List<BlockState> palette, int[] order, int[] starts) {}

    /** The places of a building in their order: by turn, and from the bottom up. @param starts where each turn begins */
    static Prepared prepare(Blueprint plan, Site site) {
        var palette = new ArrayList<BlockState>(plan.palette.size());
        int[] turns = new int[plan.palette.size()];
        for (int kind = 0; kind < turns.length; kind++) {
            BlockState state = plan.palette.get(kind);
            // Second halves come along with the first ones.
            turns[kind] = state.isAir() || Materials.second(state) ? -1 : Materials.turn(state);
            palette.add(state.rotate(site.rotation()));
        }
        int[] order = new int[plan.blocks], starts = new int[4];
        int count = 0;
        for (int turn = 0; turn < 3; turn++) {
            starts[turn] = count;
            for (int index = 0; index < plan.cells(); index++) if (turns[plan.kind(index)] == turn) order[count++] = index;
        }
        starts[3] = count;
        return new Prepared(plan, palette, order, starts);
    }

    final Site site;
    private final CompletableFuture<@Nullable Prepared> preparing;
    private @Nullable Prepared it;
    private Is[] is = {};
    /** Numbers are places in the order. */
    private final BitSet todo = new BitSet(), taken = new BitSet(), waiting = new BitSet();
    /** Places that belong to somebody else. */
    private final BitSet forbidden = new BitSet();
    private final Map<Puppet, List<Integer>> holders = new IdentityHashMap<>();
    /** How many blocks of each kind are still to be placed. */
    private int[] left = {};
    private final int[] counts = new int[Is.values().length];
    private int cursor;
    private long looked = -1, placed, waited;
    long used;

    Building(ServerLevel level, Site site) {
        this.site = site;
        preparing = Blueprints.find(level.getServer(), site.plan()).thenApplyAsync(plan -> plan == null || !plan.size.equals(site.size()) ? null : prepare(plan, site), Util.backgroundExecutor());
    }

    /** Whether there is no such blueprint. */
    boolean gone() { return preparing.isDone() && it == null; }
    /** Whether it has looked at everything at least once. */
    boolean ready() { return it != null && looked >= 0; }
    int total() { return it == null ? 0 : it.order.length - count(Is.CANNOT); }
    int count(Is what) { return counts[what.ordinal()]; }
    int todo() { return todo.cardinality(); }
    boolean busy() { return !taken.isEmpty(); }
    /** Blocks that have nothing to hold on to. */
    int hanging() { return waiting.cardinality(); }

    BlockPos place(int number) { return at(it.order[number]); }
    private BlockPos at(int index) {
        int x = site.size().getX(), z = site.size().getZ();
        return site.place(index % x, index / x / z, index / x % z);
    }
    BlockState state(int number) { return it.palette.get(it.plan.kind(it.order[number])); }
    @Nullable CompoundTag note(int number) { return it.plan.note(it.order[number]); }

    /** What belongs into a place in the world; null outside. */
    @Nullable BlockState wanted(BlockPos pos) {
        int index = site.index(pos.getX(), pos.getY(), pos.getZ());
        return index < 0 ? null : it.palette.get(it.plan.kind(index));
    }

    // --- looking

    /** Goes on looking at what is there, as far as there is time for it in this tick. */
    void tick(ServerLevel level, List<Puppet> members) {
        long now = level.getGameTime();
        if (used == now) return;
        used = now;
        if (it == null) {
            if (!preparing.isDone() || preparing.isCompletedExceptionally() || preparing.join() == null) return;
            it = preparing.join();
            is = new Is[it.order.length];
            java.util.Arrays.fill(is, Is.UNKNOWN);
            counts[0] = is.length;
            left = new int[it.palette.size()];
        }
        if (!holders.isEmpty()) for (Puppet puppet : List.copyOf(holders.keySet())) if (!members.contains(puppet)) release(puppet);
        if (cursor >= is.length) {
            if (looked < 0) looked = now;
            if (now - looked < AGAIN) return;
            cursor = 0;
            looked = now;
        }
        int most = Scans.spend(level, MOST_LOOKED);
        for (int i = 0; i < most && cursor < is.length; i++) look(level, cursor++);
        if (cursor < is.length) return;
        looked = now;
        waiting.clear();
    }

    /** Looks at one place, and remembers what is there. */
    Is look(ServerLevel level, int number) {
        BlockPos pos = place(number);
        if (!level.isLoaded(pos)) return is[number];
        BlockState wanted = state(number), there = level.getBlockState(pos);
        Is now;
        if (Materials.same(wanted, there)) now = Is.THERE;
        else if (forbidden.get(number) || !can(level, pos, wanted)) now = Is.CANNOT;
        else {
            now = free(level, pos, there) ? Is.TODO : Is.BLOCKED;
            Direction way = Materials.other(wanted);
            if (way != null && now == Is.TODO && (!level.isLoaded(pos.relative(way)) || !free(level, pos.relative(way), level.getBlockState(pos.relative(way))))) now = Is.BLOCKED;
        }
        set(number, now);
        return now;
    }

    void forbid(ServerLevel level, int number) {
        forbidden.set(number);
        look(level, number);
    }

    private static boolean can(ServerLevel level, BlockPos pos, BlockState wanted) {
        var cost = Materials.cost(wanted);
        if (cost == null || level.isOutsideBuildHeight(pos)) return false;
        for (var part : cost) if (part.item() == Items.WATER_BUCKET) return !level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, pos);
        return true;
    }

    /** Whether something may be put there: air, grass, snow and the like, and not in the way of a mechanism. */
    private static boolean free(ServerLevel level, BlockPos pos, BlockState there) { return (there.isAir() || there.canBeReplaced()) && !Keep.kept(level, pos, there); }

    private void set(int number, Is now) {
        Is before = is[number];
        if (before == now) return;
        counts[before.ordinal()]--;
        counts[now.ordinal()]++;
        is[number] = now;
        int kind = it.plan.kind(it.order[number]);
        if (before == Is.TODO) left[kind]--;
        if (now == Is.TODO) left[kind]++;
        todo.set(number, now == Is.TODO);
        if (now != Is.TODO) waiting.clear(number);
    }

    // --- dividing it

    /** Gives a puppet its next blocks: what there is material for, its own share first, from the bottom up. @param have how many there are of each thing; what the blocks take is taken off @param slots places for the material */
    Deque<Integer> take(Puppet puppet, int seat, int size, Map<Item, Integer> have, int slots, int most) {
        release(puppet);
        // Something has been built since, so what had nothing to hold on to may have it now.
        if (!waiting.isEmpty() && placed != waited) {
            waiting.clear();
            waited = placed;
        }
        var mine = new ArrayDeque<Integer>();
        boolean[] able = new boolean[left.length];
        boolean any = false;
        for (int kind = 0; kind < left.length; kind++) any |= able[kind] = left[kind] > 0 && enough(it.palette.get(kind), have);
        if (!any) return mine;
        var shares = new Shares(site.frame(), size);
        var want = new HashMap<Item, Integer>();
        search:
        for (int turn = 0; turn < 3; turn++) for (int others = 0; others < (size > 1 ? 2 : 1); others++)
            for (int number = todo.nextSetBit(it.starts[turn]); number >= 0 && number < it.starts[turn + 1]; number = todo.nextSetBit(number + 1)) {
                if (taken.get(number) || waiting.get(number) || !able[it.plan.kind(it.order[number])]) continue;
                if (size > 1 && (shares.of(place(number)) == seat) != (others == 0)) continue;
                BlockState state = state(number);
                var cost = Materials.cost(state);
                if (!enough(state, have)) {
                    able[it.plan.kind(it.order[number])] = false;
                    continue;
                }
                for (var part : cost) want.merge(part.item(), part.count(), Integer::sum);
                if (slots(want) > slots) {
                    for (var part : cost) want.merge(part.item(), -part.count(), Integer::sum);
                    if (mine.isEmpty()) continue;
                    break search;
                }
                for (var part : cost) have.merge(part.item(), -part.count(), Integer::sum);
                taken.set(number);
                mine.add(number);
                if (mine.size() >= most) break search;
            }
        if (!mine.isEmpty()) holders.put(puppet, new ArrayList<>(mine));
        return mine;
    }

    private static boolean enough(BlockState state, Map<Item, Integer> have) {
        for (var part : Materials.cost(state)) if (have.getOrDefault(part.item(), 0) < part.count()) return false;
        return true;
    }

    private static int slots(Map<Item, Integer> want) {
        int slots = 0;
        for (var each : want.entrySet()) slots += (each.getValue() + each.getKey().getDefaultMaxStackSize() - 1) / each.getKey().getDefaultMaxStackSize();
        return slots;
    }

    void release(Puppet puppet) {
        var mine = holders.remove(puppet);
        if (mine != null) for (int number : mine) taken.clear(number);
    }

    /** One of them is done, or left for somebody else. */
    void done(Puppet puppet, int number, boolean placed) {
        if (placed) this.placed++;
        var mine = holders.get(puppet);
        if (mine != null && mine.remove((Integer) number)) taken.clear(number);
        if (mine != null && mine.isEmpty()) holders.remove(puppet);
    }

    /** Nothing holds it for now; it is tried again when more has been built. */
    void later(int number) {
        waiting.set(number);
        waited = placed;
    }

    // --- what is missing

    /** Everything that still has to be placed. */
    Map<Item, Integer> needs() {
        var needs = new LinkedHashMap<Item, Integer>();
        if (it == null) return needs;
        for (int kind = 0; kind < left.length; kind++) if (left[kind] > 0) for (var part : Materials.cost(it.palette.get(kind))) needs.merge(part.item(), part.count() * left[kind], Integer::sum);
        return needs;
    }

    /** Kinds of blocks that nobody can build, and how many there are of each. */
    List<Map.Entry<net.minecraft.world.level.block.Block, Integer>> impossible() {
        var all = new LinkedHashMap<net.minecraft.world.level.block.Block, Integer>();
        if (it != null && count(Is.CANNOT) > 0) for (int number = 0; number < is.length; number++) if (is[number] == Is.CANNOT) all.merge(state(number).getBlock(), 1, Integer::sum);
        return List.copyOf(all.entrySet());
    }

    static int missing(Map<Item, Integer> needs, Map<Item, Integer> have) {
        int missing = 0;
        for (var need : needs.entrySet()) missing += Math.max(0, need.getValue() - have.getOrDefault(need.getKey(), 0));
        return missing;
    }

    /** Only plain things: whatever has a name or holds something is not for building. */
    static void count(ItemStack stack, Map<Item, Integer> needs, Map<Item, Integer> have) { if (needs.containsKey(stack.getItem()) && plain(stack)) have.merge(stack.getItem(), stack.getCount(), Integer::sum); }
    static boolean plain(ItemStack stack) { return !stack.isEmpty() && stack.getComponentsPatch().isEmpty(); }
}
