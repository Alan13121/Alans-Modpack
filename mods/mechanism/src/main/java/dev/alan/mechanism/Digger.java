package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Clears an area for one puppet, from the top down, or takes only the ores out of it. It looks at two layers at a time, so that there is room to stand even under rock. */
final class Digger extends Work {
    private enum Doing { LOOK, CHOOSE, GO, DIG, CARRY, HOME, DONE }

    /** What water and lava are stopped with. */
    static final TagKey<Item> PLUGS = TagKey.create(Registries.ITEM, MechanismsMod.id("plugs"));
    /** Blocks that are thought about in one tick, layers that are passed when there is nothing in them, and how many stones it keeps where there is water. */
    private static final int TRIES = 16, LAYERS = 8, STONES = 32;
    /** How often it plugs the same place before it gives up on it. */
    private static final int MOST_PLUGS = 3, PLUG = 5, PAUSE = 10;
    /** How far the hand reaches, from the eyes to the middle of a block. */
    private static final double REACH = 4.3, EYES = 1.2;

    private final Frame area;
    private final Sweep sweep;
    private Doing doing = Doing.LOOK;

    /** The upper of the two layers. When it only wants the ores it looks at everything at once. */
    private int layer;
    private long since;
    private final List<BlockPos> found = new ArrayList<>();
    private int tried;
    /** Those that nobody can get at in this pass, and those that would take a better pickaxe. */
    private final Set<BlockPos> left = new HashSet<>(), hard = new HashSet<>();
    private final Map<BlockPos, Integer> plugged = new HashMap<>();
    /** Whether this pass has changed anything, so that it is worth another look; whether there is water; whether it has lacked stone. */
    private boolean dug, wet, dry;
    /** Whether only the last things have to be put down. */
    private boolean finishing;
    /** Whether something is left only because others are at it, and how long it waits for them. */
    private boolean others;
    private int pause;
    private Shares shares;
    private int sorted = -1;

    private @Nullable BlockPos target, spot;

    Digger(Puppet puppet) {
        super(puppet);
        area = order.area().orElseThrow();
        sweep = new Sweep(area);
        layer = area.max().getY();
        shares = new Shares(area, 1);
    }

    /** When it is the turn of a block; smaller is sooner. Its own share comes first. */
    private long turn(BlockPos pos) { return sweep.key(pos) | (shares.count() < 2 || shares.of(pos) == crew().seat(puppet) ? 0 : 1L << 60); }

    private void sort() {
        sorted = crew().changes();
        shares = new Shares(area, crew().size());
        found.sort(Comparator.comparingLong(this::turn));
    }

    private boolean ores() { return order.ores(); }

    @Override boolean done() { return doing == Doing.DONE; }
    @Override void save(ValueOutput out) { out.putBoolean("done", done()); }
    @Override void load(ValueInput in) { if (in.getBooleanOr("done", false)) doing = Doing.DONE; }
    @Override int keep(ItemStack stack) { return wet && !finishing && stack.is(PLUGS) ? STONES : 0; }

    @Override void drop(ServerLevel level) { leaveOff(level, target); }
    @Override Object about() { return area; }

    @Override Component doing() {
        return Component.translatable(switch (doing) {
            case CARRY -> "mechanism.doing.carry";
            case HOME -> "mechanism.doing.home";
            case DONE -> "mechanism.doing.done";
            default -> ores() ? "mechanism.doing.dig_ores" : "mechanism.doing.dig";
        });
    }

    @Override void tick(ServerLevel level) {
        switch (doing) {
            case LOOK -> look(level);
            case CHOOSE -> choose(level);
            case GO -> {
                if (!workable(level, target) || !Footing.stands(level, spot)) again(level);
                else if (puppet.reach(level, spot)) {
                    begin();
                    doing = Doing.DIG;
                }
            }
            case DIG -> dig(level);
            case CARRY -> {
                claim(level, List.of());
                if (!deliver(level)) return;
                if (finishing) doing = Doing.HOME;
                else again(level);
            }
            case HOME -> { if (puppet.reach(level, puppet.home())) doing = Doing.DONE; }
            case DONE -> {}
        }
    }

    // --- what may be done

    /** Water, lava, and what gives way to a stone in it. */
    private static boolean soft(BlockState state) { return state.getBlock() instanceof LiquidBlock || !state.getFluidState().isEmpty() && (state.canBeReplaced() || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT)); }

    private static boolean pluggable(ServerLevel level, BlockPos pos, BlockState state) { return soft(state) && !level.isOutsideBuildHeight(pos) && !Keep.kept(level, pos, state); }

    /** Where something would flow in from if this one were gone; null if that cannot be stopped. */
    private static @Nullable List<BlockPos> leaks(ServerLevel level, BlockPos pos) {
        List<BlockPos> leaks = List.of();
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) continue;
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next)) return null;
            BlockState state = level.getBlockState(next);
            if (state.getFluidState().isEmpty()) continue;
            if (!pluggable(level, next, state)) return null;
            if (leaks.isEmpty()) leaks = new ArrayList<>();
            leaks.add(next);
        }
        return leaks;
    }

    /** Whether it may be taken away, wanted or not. Unknown places are left alone. */
    private boolean removable(ServerLevel level, BlockPos pos) {
        if (!area.has(pos) || !level.isLoaded(pos) || plugged.getOrDefault(pos, 0) > MOST_PLUGS) return false;
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || Keep.kept(level, pos, state)) return false;
        if (soft(state)) return true;
        return (!state.requiresCorrectToolForDrops() || tool(state).isCorrectToolForDrops(state)) && leaks(level, pos) != null;
    }

    private boolean workable(ServerLevel level, BlockPos pos) { return removable(level, pos) && (!ores() || Scans.ore(level.getBlockState(pos))); }

    private boolean stones() { return puppet.pack().hasAnyMatching(stack -> stack.is(PLUGS)); }

    /** Whether there is a stone, where one is needed. */
    private boolean equipped(ServerLevel level, BlockPos pos) {
        var leaks = leaks(level, pos);
        if (!soft(level.getBlockState(pos)) && (leaks == null || leaks.isEmpty())) return true;
        wet = true;
        if (stones()) return true;
        dry = true;
        return false;
    }

    /** Puts a stone from the pack there. */
    private boolean plug(ServerLevel level, BlockPos pos) {
        var pack = puppet.pack();
        for (int slot = 0; slot < pack.getContainerSize(); slot++) {
            ItemStack stack = pack.getItem(slot);
            if (!stack.is(PLUGS) || !(stack.getItem() instanceof BlockItem item)) continue;
            pack.removeItem(slot, 1);
            BlockState stone = item.getBlock().defaultBlockState();
            level.setBlock(pos, stone, Block.UPDATE_ALL);
            level.playSound(null, pos, stone.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8f, 0.9f);
            plugged.merge(pos.immutable(), 1, Integer::sum);
            wet = dug = true;
            return true;
        }
        return false;
    }

    // --- what is next

    private void look(ServerLevel level) {
        if (waits()) return;
        for (int i = 0; i < LAYERS; i++) {
            int bottom = ores() ? area.min().getY() : Math.max(area.min().getY(), layer - 1);
            var scan = Scans.ask(level, area.min().atY(bottom), area.max().atY(layer), ores() ? Scans.Sort.ORE : Scans.Sort.SOLID, since);
            if (!scan.done()) return;
            if (scan.missing()) {
                // Half a layer would leave the rest hanging; it waits for all of it.
                wait(Trouble.UNLOADED);
                return;
            }
            if (trouble() == Trouble.UNLOADED) trouble(Trouble.NONE);
            found.clear();
            for (BlockPos pos : scan.found()) if (!left.contains(pos)) found.add(pos);
            if (found.isEmpty() && layer > area.min().getY() && !ores()) {
                layer--;
                continue;
            }
            sort();
            again(level);
            return;
        }
    }

    private void again(ServerLevel level) {
        tried = 0;
        others = false;
        target = null;
        claim(level, List.of());
        doing = Doing.CHOOSE;
    }

    private void choose(ServerLevel level) {
        if (pause > 0 && --pause > 0) return;
        if (sorted != crew().changes()) {
            sort();
            tried = 0;
            others = false;
        }
        for (int i = 0; i < TRIES && tried < found.size(); i++) {
            BlockPos pos = found.get(tried);
            if (!workable(level, pos)) {
                found.remove(tried);
                BlockState state = level.isLoaded(pos) ? level.getBlockState(pos) : Blocks.AIR.defaultBlockState();
                if (!state.isAir() && state.getFluidState().isEmpty() && !Keep.kept(level, pos, state)) hard.add(pos);
                continue;
            }
            if (taken(level, pos) || taken(level, new Crews.Ground(pos))) {
                others = true;
                tried++;
                continue;
            }
            if (!free(level, pos) || !equipped(level, pos)) {
                tried++;
                continue;
            }
            if (!Scans.maySearch(level)) return;
            BlockPos place = place(level, pos);
            if (place != null) {
                target = pos;
                spot = place;
                claim(level, List.of(pos, new Crews.Ground(place.below())));
                doing = Doing.GO;
                return;
            }
            tried++;
        }
        if (tried < found.size()) return;
        if (others) {
            // It is not over as long as somebody is still at it.
            tried = 0;
            others = false;
            pause = PAUSE;
            return;
        }
        if (!found.isEmpty() && open(level)) return;
        // Nothing more to be done in the upper layer; the lower one becomes the upper.
        for (BlockPos pos : found) if (ores() || pos.getY() == layer || layer == area.min().getY()) left.add(pos);
        doing = Doing.LOOK;
        if (layer > area.min().getY() && !ores()) {
            layer--;
            return;
        }
        // Once more from the top if there was anything: sand may have come down, or a place to stand may have turned up.
        layer = area.max().getY();
        since = level.getGameTime() + 1;
        if (dug) {
            left.clear();
            hard.clear();
            dry = false;
        } else {
            finishing = true;
            doing = puppet.pack().isEmpty() ? Doing.HOME : Doing.CARRY;
            hard.removeIf(pos -> level.isLoaded(pos) && level.getBlockState(pos).isAir());
            if (!left.isEmpty() || !hard.isEmpty()) trouble(dry ? Trouble.NO_STONE : Trouble.TOO_HARD, left.size() + hard.size());
        }
        dug = false;
    }

    private static boolean open(ServerLevel level, BlockPos pos) { return level.isLoaded(pos) && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(); }

    /** What lies above comes first, and one has to be able to get at it. */
    private boolean free(ServerLevel level, BlockPos pos) {
        if (!left.contains(pos.above()) && workable(level, pos.above())) return false;
        for (Direction side : Direction.values()) if (open(level, pos.relative(side))) return true;
        return false;
    }

    /** Where to stand for this one: near it, near where the puppet is, and on something that will still be there. */
    private @Nullable BlockPos place(ServerLevel level, BlockPos pos) {
        Vec3 middle = Vec3.atCenterOf(pos), now = puppet.position();
        long turn = turn(pos);
        return Footing.best(level, pos.offset(-4, -3, -4), pos.offset(4, 1, 4), feet -> {
            Vec3 eyes = new Vec3(feet.getX() + 0.5, feet.getY() + EYES, feet.getZ() + 0.5);
            double far = eyes.distanceTo(middle), price = Math.sqrt(now.distanceToSqr(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5)) + Math.max(0, far - 2.4) * 3;
            if (far > REACH) return Double.POSITIVE_INFINITY;
            BlockPos ground = feet.below();
            if (ground.equals(pos)) return Footing.firm(level, pos.below()) ? price + 8 : Double.POSITIVE_INFINITY;
            if (taken(level, ground) || area.has(ground) && turn(ground) < turn && workable(level, ground)) return Double.POSITIVE_INFINITY;
            return taken(level, new Crews.Ground(ground)) ? price + 6 : price;
        });
    }

    /** All of it is inside rock or water: makes room for the puppet with a little magic, and lets it appear there. */
    private boolean open(ServerLevel level) {
        for (BlockPos pos : found) {
            if (!ores()) {
                if (pos.getY() == layer && pocket(level, pos.below())) return true;
                continue;
            }
            for (Direction side : Direction.values()) {
                BlockPos beside = pos.relative(side);
                if (pocket(level, beside) || side.getAxis() != Direction.Axis.Y && pocket(level, beside.below())) return true;
            }
        }
        return false;
    }

    /** Clears the two blocks a puppet needs to stand here. @return whether something has changed */
    private boolean pocket(ServerLevel level, BlockPos feet) {
        BlockPos head = feet.above(), ground = feet.below();
        if (!level.isLoaded(ground) || !clearable(level, feet) || !clearable(level, head)) return false;
        boolean air = level.getBlockState(feet).isAir() && level.getBlockState(head).isAir();
        BlockState floor = level.getBlockState(ground);
        int stones = 0;
        if (!Footing.firm(level, ground)) {
            if (!pluggable(level, ground, floor)) return false;
            stones++;
        } else if (air) return false;
        for (BlockPos pos : List.of(head, feet)) if (!level.getBlockState(pos).isAir()) stones += leaks(level, pos).size();
        if (stones > 0) wet = true;
        if (stones > puppet.pack().getItems().stream().filter(stack -> stack.is(PLUGS)).mapToInt(ItemStack::getCount).sum()) {
            dry = true;
            return false;
        }
        if (!Footing.firm(level, ground)) plug(level, ground);
        for (BlockPos pos : List.of(head, feet)) if (!level.getBlockState(pos).isAir() && !clear(level, pos)) return true;
        target = null;
        spot = feet;
        tried = 0;
        return true;
    }

    private boolean clearable(ServerLevel level, BlockPos pos) { return level.isLoaded(pos) && (level.getBlockState(pos).isAir() || removable(level, pos) && leaks(level, pos) != null); }

    /** Takes it away and stops everything that would flow in. @return false if the pack is full */
    private boolean clear(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!soft(state) && !room(drops(level, pos, state, tool(state)))) {
            doing = Doing.CARRY;
            return false;
        }
        for (BlockPos leak : leaks(level, pos)) plug(level, leak);
        if (soft(state)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        else return remove(level, pos);
        dug = true;
        return true;
    }

    private boolean remove(ServerLevel level, BlockPos pos) {
        var drops = take(level, pos, area::has);
        if (drops == null) {
            doing = Doing.CARRY;
            return false;
        }
        dug = true;
        if (drops.stream().anyMatch(stack -> stack.is(Items.DIAMOND))) puppet.praise("ch9/puppet_diamond");
        return true;
    }

    // --- digging

    private void dig(ServerLevel level) {
        if (!workable(level, target) || !puppet.at(spot)) {
            leaveOff(level, target);
            again(level);
            return;
        }
        BlockState state = level.getBlockState(target);
        // Water first, one stone with every movement.
        var leaks = soft(state) ? List.of(target) : leaks(level, target);
        if (leaks != null && !leaks.isEmpty()) {
            BlockPos stop = leaks.getFirst();
            if (!stones()) again(level);
            else if (hit(level, target, PLUG)) {
                plug(level, stop);
                begin();
                if (stop.equals(target)) again(level);
            }
            return;
        }
        // As fast as with a pickaxe of iron: five ticks for every point of hardness.
        if (hit(level, target, state.getDestroySpeed(level, target) * 5) && remove(level, target)) again(level);
    }
}
