package dev.alan.mechanism;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Builds a house after a blueprint, with what is in a chest. Everything it places it has carried there. */
final class Builder extends Work {
    /** How long one block takes, in ticks with a jade of redstone; blocks for which it takes material at once. */
    private static final int PLACE = 5, LOAD = 512;
    /** How far the hand reaches from the eyes; what lies further off flies there by itself. */
    private static final double REACH = 5.5, EYES = 1.2;

    private enum Doing { STOCK, BUILD, WAIT, HOME, DONE }

    private final Site site;
    private Doing doing = Doing.STOCK;
    private @Nullable Building building;
    private Deque<Integer> batch = new ArrayDeque<>();
    private @Nullable BlockPos spot;
    /** Blocks in a row that could not be placed. */
    private int refused;

    Builder(Puppet puppet) {
        super(puppet);
        site = order.site().orElseThrow();
    }

    @Override Object about() { return site; }
    @Override boolean done() { return doing == Doing.DONE; }

    @Override Component doing() {
        return switch (doing) {
            case STOCK -> Component.translatable("mechanism.doing.stock");
            case BUILD, WAIT -> building == null || building.total() == 0 ? Component.translatable("mechanism.doing.unroll") : Component.translatable(doing == Doing.WAIT ? "mechanism.doing.wait_build" : "mechanism.doing.build", building.count(Building.Is.THERE), building.total());
            case HOME -> Component.translatable("mechanism.doing.home");
            case DONE -> Component.translatable("mechanism.doing.done");
        };
    }

    @Nullable Building building() { return building; }

    @Override void drop(ServerLevel level) {
        if (building != null) building.release(puppet);
        batch.clear();
    }

    @Override void tick(ServerLevel level) {
        if (doing == Doing.DONE) return;
        building = Buildings.at(level, site);
        building.tick(level, crew().members());
        if (building.gone()) {
            trouble(Trouble.NO_PLAN);
            return;
        }
        if (!building.ready()) return;
        switch (doing) {
            case STOCK -> stock(level);
            case BUILD -> build(level);
            case WAIT -> { if (!waits()) doing = Doing.STOCK; }
            case HOME -> { if (puppet.reach(level, puppet.home())) doing = Doing.DONE; }
            case DONE -> {}
        }
    }

    /** What is missing beside what is in the chest and in the hands of all who build here. */
    Payloads.Lacks lacks(int menu, int most) {
        var needs = building.needs();
        var have = new HashMap<Item, Integer>();
        if (puppet.level() instanceof ServerLevel level && crew() != null) {
            for (Puppet member : crew().members()) for (ItemStack stack : member.pack().getItems()) Building.count(stack, needs, have);
            BlockPos depot = order.depot().orElseThrow();
            var box = level.isLoaded(depot) ? Boxes.at(level, depot) : null;
            if (box != null) for (int slot = 0; slot < box.getContainerSize(); slot++) Building.count(box.getItem(slot), needs, have);
        }
        var lacks = new ArrayList<Payloads.Lack>();
        needs.forEach((item, count) -> { if (count > have.getOrDefault(item, 0)) lacks.add(new Payloads.Lack(item, count - have.getOrDefault(item, 0))); });
        lacks.sort(Comparator.comparingInt(Payloads.Lack::count).reversed());
        var never = building.impossible().stream().limit(most).map(each -> new Payloads.Never(each.getKey(), each.getValue())).toList();
        return new Payloads.Lacks(menu, List.copyOf(lacks.subList(0, Math.min(most, lacks.size()))), lacks.size(), building.count(Building.Is.BLOCKED), never);
    }

    // --- material

    /** Puts back what it has, and takes what the next blocks need. */
    private void stock(ServerLevel level) {
        if (waits()) return;
        var box = open(level, order.depot().orElseThrow(), Trouble.NO_DEPOT);
        if (box == null) return;
        boolean empty = unload(stack -> Boxes.put(box, stack));
        var needs = building.needs();
        var have = new HashMap<Item, Integer>();
        for (ItemStack stack : puppet.pack().getItems()) Building.count(stack, needs, have);
        for (int slot = 0; slot < box.getContainerSize(); slot++) Building.count(box.getItem(slot), needs, have);
        int slots = (int) puppet.pack().getItems().stream().filter(stack -> stack.isEmpty() || needs.containsKey(stack.getItem()) && Building.plain(stack)).count();
        var missing = Building.missing(needs, have);
        batch = building.take(puppet, crew().seat(puppet), crew().size(), have, slots, Math.max(16, LOAD / crew().size()));
        if (batch.isEmpty()) {
            rest(empty, missing);
            return;
        }
        var want = new HashMap<Item, Integer>();
        for (int number : batch) for (var part : Materials.cost(building.state(number))) want.merge(part.item(), part.count(), Integer::sum);
        want.forEach((item, count) -> fetch(box, item, count - plain(item)));
        box.setChanged();
        trouble(Trouble.NONE);
        spot = null;
        refused = 0;
        begin();
        doing = Doing.BUILD;
    }

    /** Nothing to be done for now, or for good. */
    private void rest(boolean empty, int missing) {
        // Others still have some of it in their hands.
        if (building.busy()) {
            pause(Trouble.NONE, 0);
            return;
        }
        if (!empty) pause(Trouble.FULL, 0);
        else if (building.hanging() == building.todo() && building.todo() > 0) pause(Trouble.NO_HOLD, building.hanging());
        else if (building.todo() > 0) pause(Trouble.MISSING, missing);
        else if (building.count(Building.Is.UNKNOWN) > 0) pause(Trouble.UNLOADED, 0);
        else if (building.count(Building.Is.BLOCKED) > 0) pause(Trouble.BLOCKED, building.count(Building.Is.BLOCKED));
        else {
            trouble(Trouble.NONE);
            if (building.total() > 0) puppet.praise("ch9/first_plan");
            doing = Doing.HOME;
        }
    }

    private void pause(Trouble trouble, int count) {
        wait(trouble);
        trouble(trouble, count);
        doing = Doing.WAIT;
    }

    /** How many plain ones it has with it. */
    private int plain(Item item) {
        int count = 0;
        for (ItemStack stack : puppet.pack().getItems()) if (stack.is(item) && Building.plain(stack)) count += stack.getCount();
        return count;
    }

    private void fetch(Container box, Item item, int count) {
        for (int slot = 0; slot < box.getContainerSize() && count > 0; slot++) {
            ItemStack there = box.getItem(slot);
            if (!there.is(item) || !Building.plain(there)) continue;
            int some = Math.min(count, puppet.room(there.copyWithCount(Math.min(count, there.getCount()))));
            if (some <= 0) return;
            ItemStack taken = box.removeItem(slot, some);
            count -= taken.getCount();
            ItemStack rest = puppet.pack().addItem(taken);
            if (!rest.isEmpty()) Puppet.leave((ServerLevel) puppet.level(), puppet.position(), rest);
        }
    }

    /** Takes this many plain ones out of the pack; there have to be enough. */
    private void use(Item item, int count) {
        var pack = puppet.pack();
        for (int slot = 0; slot < pack.getContainerSize() && count > 0; slot++) {
            ItemStack stack = pack.getItem(slot);
            if (stack.is(item) && Building.plain(stack)) count -= pack.removeItem(slot, count).getCount();
        }
    }

    // --- building

    private void build(ServerLevel level) {
        if (batch.isEmpty()) {
            doing = Doing.STOCK;
            return;
        }
        int number = batch.getFirst();
        BlockPos pos = building.place(number);
        if (!level.isLoaded(pos)) {
            batch.removeFirst();
            building.done(puppet, number, false);
            return;
        }
        if (!near(pos)) {
            if (spot == null || Vec3.atBottomCenterOf(spot).add(0, EYES, 0).distanceTo(Vec3.atCenterOf(pos)) > REACH || !Footing.stands(level, spot)) {
                if (!Scans.maySearch(level)) return;
                spot = ground(level, pos);
                begin();
            }
            // Up where nobody can stand it is done with a little magic. Whoever has arrived may still be a few inches off.
            if (spot != null && !puppet.reach(level, spot)) return;
        }
        if (!puppet.getNavigation().isDone()) puppet.getNavigation().stop();
        if (building.look(level, number) != Building.Is.TODO) {
            batch.removeFirst();
            building.done(puppet, number, false);
            return;
        }
        if (!Puppets.allowed(level, puppet, pos)) {
            building.forbid(level, number);
            batch.removeFirst();
            building.done(puppet, number, false);
            return;
        }
        if (!holds(level, pos, building.state(number)) || crowded(level, pos, building.state(number))) {
            batch.addLast(batch.removeFirst());
            // It has been through all of them and none can be placed.
            if (++refused < batch.size()) return;
            for (int one : batch) {
                building.later(one);
                building.done(puppet, one, false);
            }
            batch.clear();
            return;
        }
        if (!hit(level, pos, PLACE)) return;
        begin();
        batch.removeFirst();
        boolean placed = place(level, pos, number);
        building.done(puppet, number, placed);
        building.look(level, number);
        if (placed) refused = 0;
    }

    private boolean near(BlockPos pos) { return puppet.position().add(0, EYES, 0).distanceTo(Vec3.atCenterOf(pos)) <= REACH; }

    /** Where to stand for it, but not where it will be. */
    private @Nullable BlockPos ground(ServerLevel level, BlockPos pos) {
        Vec3 now = puppet.position(), middle = Vec3.atCenterOf(pos);
        return Footing.best(level, pos.offset(-5, -5, -5), pos.offset(5, 3, 5), feet -> {
            if (feet.getX() == pos.getX() && feet.getZ() == pos.getZ() && (feet.getY() == pos.getY() || feet.getY() + 1 == pos.getY())) return Double.POSITIVE_INFINITY;
            Vec3 there = Vec3.atBottomCenterOf(feet);
            double far = there.add(0, EYES, 0).distanceTo(middle);
            return far > REACH ? Double.POSITIVE_INFINITY : now.distanceTo(there) + Math.max(0, 2 - far) * 2;
        });
    }

    /** Whether it would stay there. */
    private static boolean holds(ServerLevel level, BlockPos pos, BlockState state) {
        return (!(state.getBlock() instanceof FallingBlock) || !FallingBlock.isFree(level.getBlockState(pos.below()))) && state.canSurvive(level, pos);
    }

    /** Whether somebody stands there; puppets step aside. */
    private static boolean crowded(ServerLevel level, BlockPos pos, BlockState state) {
        var shape = state.getCollisionShape(level, pos);
        return !shape.isEmpty() && !level.getEntitiesOfClass(LivingEntity.class, shape.bounds().move(pos), who -> !(who instanceof Puppet) && !who.isSpectator() && who.isAlive()).isEmpty();
    }

    /** @return whether it is there now; otherwise nothing has been used up */
    private boolean place(ServerLevel level, BlockPos pos, int number) {
        BlockState state = building.state(number), before = level.getBlockState(pos);
        boolean wet = before.getFluidState().is(Fluids.WATER) && before.getFluidState().isSource();
        var parts = new ArrayList<Materials.Part>();
        // Where there is water already, none has to be brought.
        for (var part : Materials.cost(state)) if (part.item() != Items.WATER_BUCKET || !wet) parts.add(part);
        var needed = new HashMap<Item, Integer>();
        for (var part : parts) needed.merge(part.item(), part.count(), Integer::sum);
        for (var each : needed.entrySet()) if (plain(each.getKey()) < each.getValue()) return false;

        Direction way = Materials.other(state);
        BlockState second = way == null ? null : building.wanted(pos.relative(way));
        if (way != null && (second == null || !second.is(state.getBlock()))) return false;
        BlockState now = fit(level, pos, state);
        if (now.isAir()) return false;
        // Snow and grass that give way leave nothing behind, as when a player builds there.
        if (!level.setBlock(pos, now, Block.UPDATE_ALL)) return false;
        // The water in the first half has been brought, for the second one there is only what was there.
        if (second != null && second.hasProperty(BlockStateProperties.WATERLOGGED)) second = second.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(pos.relative(way)).isSource() && level.getFluidState(pos.relative(way)).is(Fluids.WATER));
        if (second != null) level.setBlock(pos.relative(way), second, Block.UPDATE_ALL);
        for (var part : parts) {
            use(part.item(), part.count());
            if (part.back() != null) pack(level, new ItemStack(part.back(), part.count()));
        }
        var note = building.note(number);
        var entity = note == null ? null : level.getBlockEntity(pos);
        if (entity != null) {
            Blueprint.apply(note, entity, level.registryAccess());
            entity.setChanged();
            level.sendBlockUpdated(pos, now, now, Block.UPDATE_CLIENTS);
        }
        var sound = state.getSoundType();
        level.playSound(null, pos, state.getBlock() instanceof LiquidBlock ? net.minecraft.sounds.SoundEvents.BUCKET_EMPTY : sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 3, sound.getPitch() * 0.8f);
        glide(level, pos);
        for (BlockPos half : second == null ? List.of(pos) : List.of(pos, pos.relative(way))) aside(level, half);
        return true;
    }

    /** What belongs next to it is on its way; to what is there instead of that, it is joined as it is. */
    private BlockState fit(ServerLevel level, BlockPos pos, BlockState state) {
        // Two chests that belong together find each other by what they were.
        if (state.getBlock() instanceof ChestBlock || Materials.other(state) != null) return state;
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next)) continue;
            BlockState there = level.getBlockState(next), wanted = building.wanted(next);
            if (wanted != null && !wanted.isAir() && Materials.cost(wanted) != null && (there.isAir() || there.canBeReplaced() || Materials.same(wanted, there))) continue;
            state = state.updateShape(level, level, pos, side, next, there, level.getRandom());
            if (state.isAir()) return state;
        }
        return state;
    }

    /** Points of light from its hand to a block that is far away. */
    private void glide(ServerLevel level, BlockPos pos) {
        if (near(pos)) return;
        Vec3 from = puppet.position().add(0, 1, 0), way = Vec3.atCenterOf(pos).subtract(from);
        int steps = Math.min(16, (int) (way.length() / 1.5));
        for (int i = 1; i <= steps; i++) {
            Vec3 at = from.add(way.scale((double) i / steps));
            level.sendParticles(MechanismsMod.MOTE, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0);
        }
    }

    /** Puppets that stood where the block is now. */
    private static void aside(ServerLevel level, BlockPos pos) {
        var shape = level.getBlockState(pos).getCollisionShape(level, pos);
        if (shape.isEmpty()) return;
        for (Puppet each : level.getEntitiesOfClass(Puppet.class, shape.bounds().move(pos).deflate(0.01))) {
            BlockPos free = Footing.best(level, pos.offset(-3, -2, -3), pos.offset(3, 3, 3), feet -> feet.distToCenterSqr(each.position()));
            if (free != null) each.appear(level, free);
        }
    }
}
