package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Cuts down whole trees and plants new ones, round after round. */
final class Feller extends Work {
    /** An area drawn on the ground is this high at least, or no tree would ever be inside. */
    static final int HIGH = 32;
    private static final int PAUSE = 200, SPARE = 8, PLANT = 5;
    /** Ticks for the leaves to notice, and leaves that come down in one tick. */
    private static final int WITHER = 80, FALL = 4;
    private static final double REACH = 3.2;

    private enum Doing { LOOK, CHOOSE, GO, CUT, SHED, PLANT, CARRY, PAUSE }

    private final Frame area;
    private Doing doing = Doing.LOOK;
    private final List<BlockPos> found = new ArrayList<>();
    private final HashSet<BlockPos> seen = new HashSet<>();
    /** What is left of the tree it is cutting. Written down, because half a tree no longer looks like one. */
    private final List<BlockPos> logs = new ArrayList<>(), leaves = new ArrayList<>();
    private @Nullable Block wood;
    private @Nullable BlockPos foot, spot;
    private @Nullable Planting planting;
    private int pause, wither, spared;
    private long since;

    Feller(Puppet puppet) {
        super(puppet);
        Frame area = order.area().orElseThrow();
        this.area = Frame.of(area.min(), area.max().atY(Math.max(area.max().getY(), area.min().getY() + HIGH - 1)));
    }

    @Override void drop(ServerLevel level) { leaveOff(level, foot); }
    @Override Object about() { return area; }

    @Override void handOver(ServerLevel level) {
        super.handOver(level);
        halve();
    }

    /** What is left of its tree is there for the others. */
    private void halve() {
        if (wood == null || logs.isEmpty() && leaves.isEmpty()) return;
        crew().halves.add(new Crews.Half(wood, List.copyOf(logs), List.copyOf(leaves)));
        logs.clear();
        leaves.clear();
    }

    @Override Component doing() {
        return Component.translatable(switch (doing) {
            case CARRY -> "mechanism.doing.carry";
            case PAUSE -> "mechanism.doing.wait_grow";
            default -> "mechanism.doing.fell";
        });
    }

    @Override int keep(ItemStack stack) { return puppet.seeds(stack.getItem()) + (stack.is(ItemTags.SAPLINGS) ? SPARE : 0); }

    @Override void tick(ServerLevel level) {
        switch (doing) {
            case LOOK -> {
                // Half a tree from before it was packed up or the world was left.
                if (!logs.isEmpty()) {
                    claim(level, logs);
                    foot = logs.getLast();
                    doing = Doing.GO;
                    return;
                }
                var scan = Scans.ask(level, area.min(), area.max(), Scans.Sort.LOG, since);
                if (!scan.done()) return;
                if (scan.missing() && scan.found().isEmpty()) trouble(Trouble.UNLOADED);
                else if (spared == 0) trouble(Trouble.NONE);
                spared = 0;
                seen.clear();
                found.clear();
                found.addAll(scan.found());
                // The nearest one is the last, and those in the shares of others come before all of its own.
                var shares = new Shares(area, crew().size());
                int seat = crew().seat(puppet);
                found.sort(Comparator.<BlockPos>comparingDouble(pos -> pos.distToCenterSqr(puppet.position()) + (shares.of(pos) == seat ? 0 : 1 << 20)).reversed());
                doing = Doing.CHOOSE;
            }
            case CHOOSE -> choose(level);
            case GO -> go(level);
            case CUT -> cut(level);
            case SHED -> shed(level);
            case PLANT -> plant(level);
            case CARRY -> {
                if (deliver(level)) doing = logs.isEmpty() ? leaves.isEmpty() ? Doing.CHOOSE : Doing.SHED : Doing.GO;
                else if ((trouble() == Trouble.FULL || trouble() == Trouble.NO_DEPOT) && crew().other(puppet) != null) {
                    // It cannot get rid of what it has, so somebody else has to finish this one.
                    halve();
                    claim(level, List.of());
                }
            }
            case PAUSE -> {
                if (--pause > 0) return;
                since = level.getGameTime();
                doing = Doing.LOOK;
            }
        }
    }

    private void choose(ServerLevel level) {
        planting = puppet.planting(level);
        if (planting != null) {
            spot = Scans.maySearch(level) ? near(level, planting.spots().getFirst(), REACH) : null;
            if (spot != null) {
                begin();
                doing = Doing.PLANT;
                return;
            }
        }
        if (!crew().halves.isEmpty()) {
            var half = crew().halves.removeLast();
            wood = half.wood();
            logs.addAll(half.logs());
            leaves.addAll(half.leaves());
            claim(level, logs);
            foot = logs.isEmpty() ? null : logs.getLast();
            spot = null;
            doing = logs.isEmpty() ? Doing.SHED : Doing.GO;
            return;
        }
        for (int looks = 0; looks < 256 && !found.isEmpty(); looks++) {
            BlockPos pos = found.removeLast();
            if (seen.contains(pos) || !level.isLoaded(pos) || taken(level, pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (!state.is(BlockTags.LOGS)) continue;
            Tree tree = Tree.of(level, pos, seen, area::has);
            if (tree == null) {
                // Logs without any leaves are nobody's tree, so there is nothing to explain.
                if (grown(level, pos)) spared++;
                return;
            }
            if (!wanted(state, tree)) return;
            logs.addAll(tree.logs());
            leaves.addAll(tree.leaves());
            claim(level, logs);
            wood = state.getBlock();
            for (Planting planting : tree.plantings()) puppet.plant(planting);
            foot = logs.getLast();
            spot = null;
            doing = Doing.GO;
            return;
        }
        if (!found.isEmpty()) return;
        if (loaded()) {
            doing = Doing.CARRY;
            return;
        }
        if (spared > 0) trouble(Trouble.NO_TREE, spared);
        pause = PAUSE;
        doing = Doing.PAUSE;
    }

    /** Whether leaves that have grown are close, so that somebody might take it for a tree. */
    private static boolean grown(ServerLevel level, BlockPos pos) {
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 5, 2))) {
            BlockState state = level.isLoaded(near) ? level.getBlockState(near) : null;
            if (state != null && state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT)) return true;
        }
        return false;
    }

    private boolean wanted(BlockState log, Tree tree) {
        if (order.only().isEmpty() || order.wants(log.getBlock().asItem())) return true;
        for (Planting planting : tree.plantings()) if (order.wants(planting.seed())) return true;
        return false;
    }

    private void go(ServerLevel level) {
        if (!level.isLoaded(foot)) {
            trouble(Trouble.UNLOADED);
            return;
        }
        if (spot == null || !Footing.stands(level, spot)) {
            if (!Scans.maySearch(level)) return;
            spot = near(level, foot, REACH);
            if (spot == null) {
                trouble(Trouble.NO_WAY);
                return;
            }
        }
        if (!puppet.reach(level, spot)) return;
        trouble(Trouble.NONE);
        begin();
        doing = Doing.CUT;
    }

    private boolean mine(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(wood) && !Keep.kept(level, pos, state);
    }

    /** It hits the foot of the tree, and the tree comes down from the top. */
    private void cut(ServerLevel level) {
        while (!logs.isEmpty() && level.isLoaded(logs.getFirst()) && !mine(level, logs.getFirst())) logs.removeFirst();
        if (logs.isEmpty()) {
            wither = 0;
            doing = Doing.SHED;
            return;
        }
        BlockPos top = logs.getFirst();
        if (!level.isLoaded(top) || !puppet.at(spot)) {
            leaveOff(level, foot);
            doing = Doing.GO;
            return;
        }
        if (!hit(level, foot, level.getBlockState(top).getDestroySpeed(level, top) * 5)) return;
        begin();
        if (take(level, top, area::has) == null) doing = Doing.CARRY;
        else {
            logs.removeFirst();
            if (logs.isEmpty()) puppet.playSound(SoundEvents.AZALEA_LEAVES_BREAK, 1, 0.7f);
        }
    }

    /** What has no log near it any more comes down as well, as it would by itself. */
    private void shed(ServerLevel level) {
        int fell = 0;
        for (int i = leaves.size() - 1; i >= 0; i--) {
            BlockPos leaf = leaves.get(i);
            BlockState state = level.isLoaded(leaf) ? level.getBlockState(leaf) : null;
            if (state == null || !area.has(leaf) || !(state.getBlock() instanceof LeavesBlock) || state.getValue(LeavesBlock.PERSISTENT) || Keep.kept(level, leaf, state)) {
                leaves.remove(i);
                continue;
            }
            if (fell >= FALL || state.getValue(LeavesBlock.DISTANCE) != LeavesBlock.DECAY_DISTANCE) continue;
            if (take(level, leaf, area::has) == null) {
                doing = Doing.CARRY;
                return;
            }
            leaves.remove(i);
            fell++;
            wither = 0;
        }
        if (!leaves.isEmpty() && ++wither < WITHER) return;
        // The rest hangs on another tree now.
        leaves.clear();
        doing = Doing.CHOOSE;
    }

    private void plant(ServerLevel level) {
        if (planting == null || !planting.fits(level) || puppet.count(planting.seed()) < planting.spots().size() || !Footing.stands(level, spot)) {
            doing = Doing.CHOOSE;
            return;
        }
        if (!puppet.reach(level, spot) || !hit(level, planting.spots().getFirst(), PLANT)) return;
        planting.plant(level, puppet);
        puppet.plants().remove(planting);
        doing = Doing.CHOOSE;
    }

    @Override void inherit(Work old) {
        if (!(old instanceof Feller other)) return;
        wood = other.wood;
        logs.addAll(other.logs);
        leaves.addAll(other.leaves);
        if (logs.isEmpty() && !leaves.isEmpty()) doing = Doing.SHED;
    }

    // --- on disk

    @Override void save(ValueOutput out) {
        if (wood == null || logs.isEmpty() && leaves.isEmpty()) return;
        out.store("wood", BuiltInRegistries.BLOCK.byNameCodec(), wood);
        out.store("logs", BlockPos.CODEC.listOf(), logs);
        out.store("leaves", BlockPos.CODEC.listOf(), leaves);
    }

    @Override void load(ValueInput in) {
        wood = in.read("wood", BuiltInRegistries.BLOCK.byNameCodec()).orElse(null);
        if (wood == null) return;
        logs.addAll(in.read("logs", BlockPos.CODEC.listOf()).orElse(List.of()));
        leaves.addAll(in.read("leaves", BlockPos.CODEC.listOf()).orElse(List.of()));
        if (logs.isEmpty() && !leaves.isEmpty()) doing = Doing.SHED;
    }
}
