package dev.alan.mechanism;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One job of one puppet, and what all jobs have in common: using the tool, breaking things and bringing them away. */
abstract class Work {
    /** Ticks until it tries again what was not possible. */
    private static final int AGAIN = 40;

    final Puppet puppet;
    final Order order;
    private Trouble trouble = Trouble.NONE;
    private int count;

    private @Nullable BlockPos pile;
    private int retry;
    /** How far it is with what it is hitting, in ticks of a pickaxe of iron. */
    private float worked;
    /** Those that do the same in the same place, itself among them. */
    private Crews.@Nullable Crew crew;

    Work(Puppet puppet) {
        this.puppet = puppet;
        order = puppet.order();
    }

    static Work of(Puppet puppet) {
        return switch (puppet.look().craft()) {
            case DIG -> new Digger(puppet);
            case FELL -> new Feller(puppet);
            case GATHER -> new Gatherer(puppet);
            case CARRY -> new Porter(puppet);
            case BUILD -> new Builder(puppet);
            case GUARD -> new Guard(puppet);
        };
    }

    /** One tick of it, together with whoever does the same. */
    final void run(ServerLevel level) {
        if (done()) Crews.leave(level, puppet);
        else crew = Crews.join(level, List.of(puppet.look().craft(), about()), puppet);
        tick(level);
    }

    abstract void tick(ServerLevel level);
    /** What those have in common who share this work. */
    abstract Object about();
    abstract Component doing();
    /** Whether there is nothing more to do, ever. */
    boolean done() { return false; }
    /** Goes on with what another one had begun, after its order has changed. */
    void inherit(Work old) {}
    /** It will not go on, or not for now. */
    final void stop(ServerLevel level) {
        drop(level);
        if (crew != null && crew.other(puppet) != null) handOver(level);
        Crews.leave(level, puppet);
        crew = null;
    }
    /** Lets go of what it is hitting. */
    void drop(ServerLevel level) {}
    /** Leaves to the others what only it knows about. */
    void handOver(ServerLevel level) {
        var others = crew().members().stream().filter(member -> member != puppet).toList();
        if (others.isEmpty()) return;
        int turn = 0;
        for (Planting planting : puppet.plants()) others.get(turn++ % others.size()).plant(planting);
        puppet.plants().clear();
    }
    void save(ValueOutput out) {}
    void load(ValueInput in) {}
    /** How many of these it keeps when it brings away the rest. */
    int keep(ItemStack stack) { return 0; }

    Trouble trouble() { return trouble; }
    int count() { return count; }
    void trouble(Trouble trouble, int count) {
        this.trouble = trouble;
        this.count = count;
    }
    void trouble(Trouble trouble) { trouble(trouble, 0); }

    // --- with others

    Crews.Crew crew() { return crew; }
    void claim(ServerLevel level, Collection<?> things) { Crews.claim(level, puppet, things); }
    boolean taken(ServerLevel level, Object thing) { return Crews.taken(level, puppet, thing); }

    // --- the tool

    ItemStack tool(BlockState state) {
        boolean hard = puppet.look().jade().hard();
        var tool = new ItemStack(state.is(BlockTags.MINEABLE_WITH_SHOVEL) ? hard ? Items.DIAMOND_SHOVEL : Items.IRON_SHOVEL : state.is(BlockTags.MINEABLE_WITH_AXE) ? hard ? Items.DIAMOND_AXE : Items.IRON_AXE
            : state.is(BlockTags.MINEABLE_WITH_HOE) ? hard ? Items.DIAMOND_HOE : Items.IRON_HOE : hard ? Items.DIAMOND_PICKAXE : Items.IRON_PICKAXE);
        int fortune = puppet.look().jade().fortune();
        if (fortune > 0) tool.enchant(puppet.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), fortune);
        return tool;
    }

    void begin() { worked = 0; }

    /** Hits it once more. @param need how long it takes, in ticks with a jade of redstone @return whether that was enough */
    boolean hit(ServerLevel level, BlockPos pos, float need) {
        puppet.face(pos);
        float before = worked;
        if (before == 0) puppet.swing(level);
        worked += puppet.look().jade().speed();
        int hits = beat(worked), had = beat(before);
        // The tool goes up again half a swing after it came down.
        if (before > 0 && Mth.floor(worked / Puppet.SWING_TIME) > Mth.floor(before / Puppet.SWING_TIME)) puppet.swing(level);
        if (hits == had) return false;
        BlockState state = level.getBlockState(pos);
        // Only whole blows count, so that a better jade is faster by just as much with every block.
        need = Puppet.HIT_TIME + Puppet.SWING_TIME * Mth.ceil(Math.max(0, need - Puppet.HIT_TIME) / Puppet.SWING_TIME);
        if (worked < need) {
            level.destroyBlockProgress(puppet.getId(), pos, (int) (worked / need * 10));
            var sound = state.getSoundType();
            level.playSound(null, pos, sound.getHitSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 6, sound.getPitch() * 0.7f);
            return false;
        }
        level.destroyBlockProgress(puppet.getId(), pos, -1);
        return true;
    }

    /** How often the tool has come down. */
    private static int beat(float worked) { return Mth.floor((worked + Puppet.SWING_TIME - Puppet.HIT_TIME) / Puppet.SWING_TIME); }

    void leaveOff(ServerLevel level, @Nullable BlockPos pos) { if (pos != null) level.destroyBlockProgress(puppet.getId(), pos, -1); }

    List<ItemStack> drops(ServerLevel level, BlockPos pos, BlockState state, ItemStack tool) {
        return level.getGameRules().get(GameRules.BLOCK_DROPS) ? Block.getDrops(state, level, pos, null, puppet, tool) : List.of();
    }

    /** Whether there is room for these, or would never be more. */
    boolean room(List<ItemStack> drops) { return puppet.pack().isEmpty() || puppet.fits(drops); }

    /** Breaks a block and packs what it gives. @return what came out of it, or null if there is no room: then nothing has happened */
    @Nullable List<ItemStack> take(ServerLevel level, BlockPos pos, Predicate<BlockPos> mine) {
        BlockState state = level.getBlockState(pos);
        ItemStack tool = tool(state);
        var drops = drops(level, pos, state, tool);
        if (!room(drops)) return null;
        AABB around = new AABB(pos).inflate(1.5);
        var before = new HashSet<>(level.getEntitiesOfClass(ItemEntity.class, around));
        level.destroyBlock(pos, false, puppet);
        state.spawnAfterBreak(level, pos, tool, true);
        var gone = drops.stream().map(ItemStack::copy).toList();
        for (ItemStack drop : drops) pack(level, drop);
        // Torches and the like that came off with it, and what lies about in the area.
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, around)) {
            if (!item.isAlive() || before.contains(item) && (item.tickCount == 0 || item.getOwner() != null || !mine.test(item.blockPosition()))) continue;
            pick(item);
        }
        return gone;
    }

    /** Puts as much of it as there is room for into the pack. */
    void pick(ItemEntity item) {
        if (!puppet.pack().canPlaceItem(0, item.getItem())) return;
        ItemStack rest = puppet.pack().addItem(item.getItem().copy());
        if (rest.isEmpty()) item.discard();
        else item.setItem(rest);
    }

    void pack(ServerLevel level, ItemStack stack) { Puppet.leave(level, puppet.position(), puppet.pack().addItem(stack)); }

    // --- bringing it away

    /** Goes on bringing away what is in the pack. @return whether nothing is left but what it keeps */
    boolean deliver(ServerLevel level) {
        BlockPos depot = order.depot().orElse(null);
        if (depot == null) {
            if (pile == null || !Footing.stands(level, pile)) pile = beside(level);
            if (!puppet.reach(level, pile)) return false;
            unload(stack -> {
                Puppet.leave(level, puppet.position(), stack);
                return ItemStack.EMPTY;
            });
            return true;
        }
        if (retry > 0) {
            retry--;
            return false;
        }
        var box = open(level, depot, Trouble.NO_DEPOT);
        if (box == null) return false;
        if (!unload(stack -> Boxes.put(box, stack))) {
            wait(Trouble.FULL);
            return false;
        }
        trouble(Trouble.NONE);
        return true;
    }

    void wait(Trouble trouble) {
        trouble(trouble);
        retry = AGAIN;
    }
    /** @return whether it still has to wait */
    boolean waits() { return retry > 0 && retry-- > 0; }

    /** Goes to a chest. @return what is in it, once it is there */
    @Nullable Container open(ServerLevel level, BlockPos pos, Trouble missing) {
        if (!level.isLoaded(pos)) {
            wait(Trouble.UNLOADED);
            return null;
        }
        if (Boxes.at(level, pos) == null) {
            wait(missing);
            return null;
        }
        if (pile == null || pile.distSqr(pos) > 16 || !Footing.stands(level, pile)) {
            pile = Footing.best(level, pos.offset(-3, -3, -3), pos.offset(3, 2, 3), feet -> feet.distSqr(pos) + (feet.getY() > pos.getY() ? 6 : 0));
            if (pile == null) {
                wait(Trouble.NO_WAY);
                return null;
            }
        }
        if (!puppet.reach(level, pile)) return null;
        puppet.face(pos);
        return Boxes.at(level, pos);
    }

    /** @param to puts a stack somewhere and returns what had no room @return whether everything went */
    boolean unload(UnaryOperator<ItemStack> to) {
        var kept = new HashMap<Item, Integer>();
        var pack = puppet.pack();
        boolean all = true, any = false;
        for (int slot = 0; slot < pack.getContainerSize(); slot++) {
            ItemStack stack = pack.getItem(slot);
            if (stack.isEmpty()) continue;
            int stay = Math.clamp(keep(stack) - kept.getOrDefault(stack.getItem(), 0), 0, stack.getCount()), go = stack.getCount() - stay;
            kept.merge(stack.getItem(), stay, Integer::sum);
            if (go == 0) continue;
            ItemStack rest = to.apply(pack.removeItem(slot, go));
            any |= rest.getCount() < go;
            if (rest.isEmpty()) continue;
            all = false;
            ItemStack there = pack.getItem(slot);
            if (there.isEmpty()) pack.setItem(slot, rest);
            else there.grow(rest.getCount());
        }
        if (any) puppet.playSound(SoundEvents.BUNDLE_DROP_CONTENTS, 0.6f, 1);
        return all;
    }

    /** Whether there is anything to bring away. */
    boolean loaded() {
        var kept = new HashMap<Item, Integer>();
        for (ItemStack stack : puppet.pack().getItems()) if (!stack.isEmpty() && kept.merge(stack.getItem(), stack.getCount(), Integer::sum) > keep(stack)) return true;
        return false;
    }

    /** A place next to the area, as near to home as there is. */
    private BlockPos beside(ServerLevel level) {
        BlockPos home = puppet.home();
        if (order.area().isEmpty()) return home;
        BlockPos min = order.area().get().min(), max = order.area().get().max();
        int low = Math.clamp(home.getY(), min.getY(), max.getY() + 1);
        BlockPos place = Footing.best(level, new BlockPos(min.getX() - 2, low - 4, min.getZ() - 2), new BlockPos(max.getX() + 2, low + 4, max.getZ() + 2), pos ->
            pos.getX() >= min.getX() && pos.getX() <= max.getX() && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ() ? Double.POSITIVE_INFINITY : pos.distSqr(home));
        return place == null ? home : place;
    }

    /** Where to stand to get at something with the hand: near it, and near where the puppet is. */
    @Nullable BlockPos near(ServerLevel level, BlockPos pos, double reach) {
        BlockPos place = within(level, pos, reach);
        // Behind low branches, for example. It has a long arm then.
        return place == null ? within(level, pos, reach + 4) : place;
    }

    private @Nullable BlockPos within(ServerLevel level, BlockPos pos, double reach) {
        Vec3 now = puppet.position();
        int far = (int) Math.ceil(reach);
        return Footing.best(level, pos.offset(-far, -far, -far), pos.offset(far, 1, far), feet -> {
            double x = feet.getX() - pos.getX(), y = feet.getY() + 0.7 - pos.getY(), z = feet.getZ() - pos.getZ(), away = Math.sqrt(x * x + y * y + z * z);
            return away > reach ? Double.POSITIVE_INFINITY : Math.sqrt(now.distanceToSqr(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5)) + Math.max(0, away - 1.5) * 2;
        });
    }
}
