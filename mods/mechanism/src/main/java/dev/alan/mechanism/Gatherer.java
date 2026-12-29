package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Harvests what is ripe and plants it again, round after round. */
final class Gatherer extends Work {
    /** Ticks between two rounds, and how long it takes to pick one. */
    private static final int PAUSE = 100, PICK = 5;
    private static final double REACH = 3.2;

    private enum Doing { LOOK, CHOOSE, GO, PICK, CARRY, PAUSE }

    private final Frame area;
    private Doing doing = Doing.LOOK;
    private final List<BlockPos> found = new ArrayList<>();
    private @Nullable BlockPos target, spot;
    private @Nullable Planting planting;
    private int pause;
    /** Whether there was something that it could not get at. */
    private boolean missed;
    private long since;

    Gatherer(Puppet puppet) {
        super(puppet);
        area = order.area().orElseThrow();
    }

    @Override void drop(ServerLevel level) { leaveOff(level, target); }
    @Override Object about() { return area; }

    @Override Component doing() { return Component.translatable(doing == Doing.CARRY ? "mechanism.doing.carry" : doing == Doing.PAUSE ? "mechanism.doing.wait_ripe" : "mechanism.doing.gather"); }
    @Override int keep(ItemStack stack) { return puppet.seeds(stack.getItem()); }

    private boolean wanted(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (!Crops.harvest(level, pos, state) || Keep.kept(level, pos, state)) return false;
        return order.only().isEmpty() || order.wants(state.getBlock().asItem()) || drops(level, pos, state, ItemStack.EMPTY).stream().anyMatch(stack -> order.wants(stack.getItem()));
    }

    @Override void tick(ServerLevel level) {
        switch (doing) {
            case LOOK -> {
                var scan = Scans.ask(level, area.min(), area.max(), Scans.Sort.RIPE, since);
                if (!scan.done()) return;
                trouble(scan.missing() && scan.found().isEmpty() ? Trouble.UNLOADED : Trouble.NONE);
                found.clear();
                found.addAll(scan.found());
                doing = Doing.CHOOSE;
            }
            case CHOOSE -> choose(level);
            case GO -> {
                if (planting == null ? !wanted(level, target) : !planting.fits(level)) doing = Doing.CHOOSE;
                else if (!Footing.stands(level, spot)) doing = Doing.CHOOSE;
                else if (puppet.reach(level, spot)) {
                    begin();
                    doing = Doing.PICK;
                }
            }
            case PICK -> pick(level);
            case CARRY -> { if (deliver(level)) doing = found.isEmpty() ? Doing.PAUSE : Doing.CHOOSE; }
            case PAUSE -> {
                if (--pause > 0) return;
                since = level.getGameTime();
                doing = Doing.LOOK;
            }
        }
    }

    private void choose(ServerLevel level) {
        claim(level, List.of());
        planting = puppet.planting(level);
        target = planting != null ? planting.spots().getFirst() : null;
        if (target == null) {
            // The nearest one; those that are no good are sorted out when it is their turn.
            var shares = new Shares(area, crew().size());
            int seat = crew().seat(puppet);
            for (int tries = 0; tries < 8 && !found.isEmpty(); tries++) {
                int best = 0;
                double least = Double.POSITIVE_INFINITY;
                for (int i = 0; i < found.size(); i++) {
                    double far = found.get(i).distToCenterSqr(puppet.position()) + (shares.count() < 2 || shares.of(found.get(i)) == seat ? 0 : 1 << 20);
                    if (far >= least) continue;
                    least = far;
                    best = i;
                }
                BlockPos pos = found.set(best, found.getLast());
                found.removeLast();
                if (taken(level, pos) || !wanted(level, pos)) continue;
                target = pos;
                break;
            }
            if (target == null && !found.isEmpty()) return;
        }
        if (target == null) {
            if (missed) trouble(Trouble.NO_WAY);
            missed = false;
            pause = PAUSE;
            doing = loaded() ? Doing.CARRY : Doing.PAUSE;
            return;
        }
        if (!Scans.maySearch(level)) {
            if (planting == null) found.add(target);
            return;
        }
        spot = near(level, target, REACH);
        if (spot == null) {
            if (planting != null) puppet.plants().remove(planting);
            missed = true;
            return;
        }
        claim(level, List.of(target));
        doing = Doing.GO;
    }

    private void pick(ServerLevel level) {
        if (planting != null) {
            if (!hit(level, target, PICK)) return;
            if (planting.fits(level) && puppet.count(planting.seed()) >= planting.spots().size()) {
                planting.plant(level, puppet);
                puppet.plants().remove(planting);
            }
            doing = Doing.CHOOSE;
            return;
        }
        if (!puppet.at(spot) || !wanted(level, target)) {
            leaveOff(level, target);
            doing = Doing.CHOOSE;
            return;
        }
        if (!hit(level, target, PICK)) return;
        BlockState state = level.getBlockState(target), picked = Crops.picked(state), fresh = Crops.fresh(state);
        if (picked == null && fresh == null) {
            // It grows back from its foot or its stem.
            if (take(level, target, area::has) == null) carry(level);
            else {
                // What was below it is the top now.
                if (Crops.harvest(level, target.below(), level.getBlockState(target.below())) && area.has(target.below())) found.add(target.below());
                doing = Doing.CHOOSE;
            }
            return;
        }
        var drops = new ArrayList<>(drops(level, target, state, tool(state)));
        if (!room(drops)) {
            carry(level);
            return;
        }
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, target, Block.getId(state));
        if (picked != null) level.setBlock(target, picked, Block.UPDATE_ALL);
        else {
            var seed = fresh.getBlock().asItem();
            boolean sown = false;
            for (ItemStack drop : drops) if (!sown && drop.is(seed) && !drop.isEmpty()) {
                drop.shrink(1);
                sown = true;
            }
            if (!sown) sown = puppet.pack().removeItemType(seed, 1).getCount() == 1;
            level.setBlock(target, sown ? fresh : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (!sown) puppet.plant(new Planting(fresh, List.of(target)));
        }
        for (ItemStack drop : drops) pack(level, drop);
        doing = Doing.CHOOSE;
    }

    private void carry(ServerLevel level) {
        found.add(target);
        claim(level, List.of());
        doing = Doing.CARRY;
    }
}
