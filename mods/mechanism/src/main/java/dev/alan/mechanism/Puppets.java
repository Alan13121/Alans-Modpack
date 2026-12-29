package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Making puppets, changing their parts and giving them orders. */
public final class Puppets {
    /** How near one has to be. */
    static final double REACH = 8;
    /** How far apart one looks whether an area is somebody's building. */
    private static final int STEP = 8;
    /** How far away a building may be when one gives the order for it. */
    private static final double FAR = 96;
    /** The jobs that a player has given so far, one bit for each. */
    private static final AttachmentType<Integer> GIVEN = AttachmentRegistry.create(MechanismsMod.id("jobs_given"), b -> b.persistent(Codec.INT).copyOnDeath());

    private Puppets() {}

    static void register() {}

    public static Component name(Body body) { return Component.translatable("mechanism.body." + body.id()); }
    public static Component name(Craft craft) { return Component.translatable("mechanism.craft." + craft.id()); }
    public static Component name(Jade jade) { return jade.known() ? jade.item().getName(new ItemStack(jade.item())) : Component.translatable("mechanism.jade.unknown"); }

    static @Nullable Puppet unfold(ServerLevel level, BlockPos place, float turn, ItemStack item) {
        Puppet puppet = MechanismsMod.PUPPET.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (puppet == null) return null;
        puppet.place(place, turn);
        puppet.unfold(item, level);
        return level.addFreshEntity(puppet) ? puppet : null;
    }

    public static ItemStack item(Packed packed) {
        var item = new ItemStack(MechanismsMod.PUPPET_ITEM);
        item.set(MechanismsMod.PACKED, packed);
        item.set(DataComponents.ITEM_MODEL, MechanismsMod.id("puppet_" + packed.look().craft().id()));
        return item;
    }

    /** Makes one that costs nothing and gives nothing back. */
    public static @Nullable Puppet make(ServerLevel level, BlockPos place, float turn, Look look) {
        return unfold(level, place, turn, item(Packed.fresh(look)));
    }

    /** What the parts cost that are not the same as before. @param old null for a new puppet */
    public static List<Need> needs(@Nullable Look old, Look look) {
        var needs = new ArrayList<Need>();
        if (old == null || old.body() != look.body()) needs.addAll(look.body().needs());
        if (old == null || old.craft() != look.craft()) needs.addAll(look.craft().needs());
        if (old == null || old.jade() != look.jade()) needs.addAll(look.jade().needs());
        return needs;
    }

    /** Makes a puppet at a bench. @return what went wrong, or null */
    public static @Nullable Component assemble(ServerPlayer player, BlockPos bench, Look look) {
        ServerLevel level = player.level();
        if (!player.mayBuild() || !look.jade().known() || !player.position().closerThan(Vec3.atBottomCenterOf(bench), REACH) || !level.getBlockState(bench).is(MechanismsMod.BENCH)) return Component.translatable("mechanism.problem.not_allowed");
        BlockPos place = Footing.best(level, bench.offset(-3, -2, -3), bench.offset(3, 2, 3), pos -> pos.distToCenterSqr(player.position()) < 0.6 ? Double.POSITIVE_INFINITY : pos.distSqr(bench) + pos.distToCenterSqr(player.position()) * 0.1);
        if (place == null) return Component.translatable("mechanism.puppet.no_room");
        var parts = pay(player, null, look);
        if (parts == null) return Component.translatable("mechanism.bench.lacking");
        Puppet puppet = MechanismsMod.PUPPET.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        double x = player.getX() - place.getX() - 0.5, z = player.getZ() - place.getZ() - 0.5;
        puppet.place(place, (float) Math.toDegrees(Math.atan2(-x, z)));
        puppet.build(parts);
        puppet.owner(player);
        level.addFreshEntity(puppet);
        level.playSound(null, bench, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.7f, 1.3f);
        Guide.grant(player, "ch9/first_puppet");
        return null;
    }

    /** Takes the material for what is new. @return the parts afterwards, or null if something is lacking: then nothing has been taken */
    private static @Nullable Parts pay(ServerPlayer player, @Nullable Parts old, Look look) {
        boolean body = old == null || old.look().body() != look.body(), craft = old == null || old.look().craft() != look.craft(), jade = old == null || old.look().jade() != look.jade();
        // In creative mode it costs nothing, and so there is nothing to give back later.
        if (player.hasInfiniteMaterials()) return new Parts(look, body ? List.of() : old.body(), craft ? List.of() : old.craft(), jade ? List.of() : old.jade());
        var all = new ArrayList<List<ItemStack>>();
        for (var needs : List.of(body ? look.body().needs() : List.<Need>of(), craft ? look.craft().needs() : List.<Need>of(), jade ? look.jade().needs() : List.<Need>of())) {
            var paid = Need.take(player, needs);
            if (paid == null) {
                for (var stacks : all) Need.give(player, stacks);
                return null;
            }
            all.add(paid);
        }
        return new Parts(look, body ? all.get(0) : old.body(), craft ? all.get(1) : old.craft(), jade ? all.get(2) : old.jade());
    }

    /** Changes parts of a puppet; the old ones go to the player, and so does what no longer fits into its pack. */
    public static @Nullable Component change(ServerPlayer player, Puppet puppet, Look look) {
        if (!near(player, puppet) || !look.jade().known()) return Component.translatable("mechanism.problem.not_allowed");
        Parts old = puppet.parts();
        if (old.look().equals(look)) return null;
        var parts = pay(player, old, look);
        if (parts == null) return Component.translatable("mechanism.bench.lacking");
        var back = new ArrayList<ItemStack>(puppet.build(parts));
        if (old.look().body() != look.body()) back.addAll(copies(old.body()));
        if (old.look().craft() != look.craft()) back.addAll(copies(old.craft()));
        if (old.look().jade() != look.jade()) back.addAll(copies(old.jade()));
        Need.give(player, back);
        puppet.level().playSound(null, puppet.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.NEUTRAL, 0.7f, 1.3f);
        given(player, puppet);
        return null;
    }

    private static List<ItemStack> copies(List<ItemStack> stacks) { return stacks.stream().map(ItemStack::copy).toList(); }

    static boolean near(ServerPlayer player, Puppet puppet) { return !puppet.isRemoved() && !player.isSpectator() && player.mayBuild() && puppet.level() == player.level() && puppet.distanceToSqr(player) < REACH * REACH; }

    /** Why somebody may not have work done there: it is too large, or not theirs. */
    private static @Nullable Component forbidden(ServerPlayer player, Frame frame) {
        ServerLevel level = player.level();
        if (!Order.fits(frame)) return Component.translatable("mechanism.warrant.too_large", Order.MOST_SIDE);
        if (level.isOutsideBuildHeight(frame.min()) || level.isOutsideBuildHeight(frame.max())) return Component.translatable("mechanism.demo.height");
        for (int x = frame.min().getX(); ; x = Math.min(x + STEP, frame.max().getX())) {
            for (int z = frame.min().getZ(); ; z = Math.min(z + STEP, frame.max().getZ())) {
                if (!level.mayInteract(player, new BlockPos(x, frame.min().getY(), z))) return Component.translatable("mechanism.problem.not_allowed");
                for (int y = frame.min().getY(); ; y = Math.min(y + STEP, frame.max().getY())) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (level.isLoaded(pos) && level.structureManager().getStructureWithPieceAt(pos, MechanismsMod.NOT_HERE).isValid()) return Component.translatable("mechanism.warrant.not_here");
                    if (y == frame.max().getY()) break;
                }
                if (z == frame.max().getZ()) break;
            }
            if (x == frame.max().getX()) break;
        }
        return null;
    }

    /** Whether something may be built here, asked for every block. An owner who is not there has been asked when they gave the order. */
    static boolean allowed(ServerLevel level, Puppet puppet, BlockPos pos) {
        if (level.structureManager().getStructureWithPieceAt(pos, MechanismsMod.NOT_HERE).isValid()) return false;
        return !(puppet.owner() != null && level.getServer().getPlayerList().getPlayer(puppet.owner()) instanceof ServerPlayer player) || player.level() != level || level.mayInteract(player, pos);
    }

    /** Lets a puppet build what is on the scroll that a player has in the hand. @param answer is told why not, or null once it has begun */
    static void build(ServerPlayer player, Puppet puppet, BlockPos at, int turn, Consumer<@Nullable Component> answer) {
        var scroll = player.getMainHandItem().get(MechanismsMod.SCROLL);
        if (!near(player, puppet)) answer.accept(Component.translatable("mechanism.problem.too_far"));
        else if (scroll == null) answer.accept(Component.translatable("mechanism.problem.not_allowed"));
        else if (puppet.look().craft() != Craft.BUILD) answer.accept(Component.translatable("mechanism.scroll.not_builder"));
        else Blueprints.find(player.level().getServer(), scroll.plan()).thenAcceptAsync(plan -> answer.accept(build(player, puppet, scroll.plan(), plan, at, turn)), player.level().getServer());
    }

    static @Nullable Component build(ServerPlayer player, Puppet puppet, UUID id, @Nullable Blueprint plan, BlockPos at, int turn) {
        if (plan == null) return Component.translatable("mechanism.trouble.no_plan", 0);
        if (!near(player, puppet)) return Component.translatable("mechanism.problem.too_far");
        ServerLevel level = player.level();
        // The size is that of the blueprint, whatever the scroll or the client says.
        var site = new Site(id, at, turn, plan.size);
        Frame frame = site.frame();
        if (AABB.encapsulatingFullBlocks(frame.min(), frame.max()).distanceToSqr(player.position()) > FAR * FAR) return Component.translatable("mechanism.problem.too_far");
        if (!Blueprints.loaded(level, frame)) return Component.translatable("mechanism.trouble.unloaded", 0);
        Component problem = forbidden(player, frame);
        if (problem != null) return problem;
        puppet.owner(player);
        puppet.order(puppet.order().withSite(level.dimension(), site));
        return null;
    }

    /** Tells a puppet where to work. What is not said stays as it was. */
    public static @Nullable Component assign(ServerPlayer player, Puppet puppet, Optional<Frame> area, Optional<BlockPos> depot, Optional<BlockPos> from) {
        if (!near(player, puppet)) return Component.translatable("mechanism.problem.too_far");
        ServerLevel level = player.level();
        if (area.isPresent()) {
            // Only its corners count.
            Frame frame = Frame.of(area.get().min(), area.get().max());
            Component problem = forbidden(player, frame);
            if (problem != null) return problem;
            area = Optional.of(frame);
        }
        for (var chest : List.of(depot, from)) {
            if (chest.isEmpty()) continue;
            if (!level.isLoaded(chest.get()) || Boxes.at(level, chest.get()) == null) return Component.translatable("mechanism.trouble.no_depot");
            if (!level.mayInteract(player, chest.get())) return Component.translatable("mechanism.problem.not_allowed");
        }
        Order order = puppet.order().with(level.dimension(), area, depot, from);
        // Whoever gives a carrier two chests wants it to go between them.
        if (from.isPresent()) order = order.withFollow(false);
        if (order.depot().isPresent() && order.depot().equals(order.from())) return Component.translatable("mechanism.warrant.same_chest");
        puppet.owner(player);
        puppet.order(order);
        given(player, puppet);
        return null;
    }

    /** Counts the kinds of jobs a player has given. */
    static void given(ServerPlayer player, Puppet puppet) {
        if (!puppet.busy() || puppet.look().craft().ordinal() >= Craft.FIRST) return;
        int given = player.getAttachedOrElse(GIVEN, 0) | 1 << puppet.look().craft().ordinal();
        player.setAttached(GIVEN, given);
        if (Integer.bitCount(given) == Craft.FIRST) Guide.grant(player, "ch9/four_jobs");
    }
}
