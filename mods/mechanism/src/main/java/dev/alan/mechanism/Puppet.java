package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A carved figure that works. Nothing hurts it, nothing is after it, and it needs nothing. */
public final class Puppet extends PathfinderMob {
    /** What is told to those who see it: it swings its tool. */
    private static final byte SWING = 100;
    /** Ticks a swing takes, and when in it the tool hits. */
    public static final int SWING_TIME = 10, HIT_TIME = 5;
    /** Ticks without getting any nearer until it simply appears where it wants to be, and between two looks for a way. */
    private static final int PATIENCE = 60, REROUTE = 20;
    /** Plants it remembers to put back. */
    private static final int MOST_PLANTS = 256;
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Puppet.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STUCK = SynchedEntityData.defineId(Puppet.class, EntityDataSerializers.BOOLEAN);
    private static final Identifier PACE = MechanismsMod.id("jade");

    /** Holds everything but other puppets and what may not be put into boxes, so that no puppet is ever inside itself. */
    private static final class Pack extends SimpleContainer {
        Pack(int size) { super(size); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return stack.getItem().canFitInsideContainerItems(); }
    }

    private Parts parts = Parts.free(Look.PLAIN);
    private SimpleContainer pack = new Pack(Body.WOOD.pack);
    private Order order = Order.NONE;
    private final List<Planting> plants = new ArrayList<>();
    /** Whoever gave it its last order. */
    private @Nullable UUID owner;
    /** Where it waits. */
    private @Nullable BlockPos home;
    /** Nothing as long as it does not know enough to begin. */
    private @Nullable Work work;

    // On its way.
    private @Nullable BlockPos goal;
    private double nearest;
    private int stuck, reroute;
    /** Ticks until a guard can be pushed again. */
    private int pushed;

    /** When it swung last. Client only. */
    private int swung = -1000;

    public Puppet(EntityType<? extends Puppet> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.STEP_HEIGHT, 1.05).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override protected void registerGoals() { goalSelector.addGoal(0, new FloatGoal(this)); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(LOOK, Look.PLAIN.packed());
        data.define(STUCK, false);
    }

    public Look look() { return Look.unpack(entityData.get(LOOK)); }
    /** For pictures of puppets that are not there. */
    public void look(Look look) { entityData.set(LOOK, look.packed()); }
    /** Whether something keeps it from its work, for everybody to see. */
    public boolean stuck() { return entityData.get(STUCK); }

    public SimpleContainer pack() { return pack; }
    public Parts parts() { return parts; }
    public Order order() { return order; }
    @Nullable UUID owner() { return owner; }
    public void owner(ServerPlayer player) { owner = player.getUUID(); }
    /** Puts it somewhere before it is in the world, with its whole body looking that way. */
    void place(BlockPos feet, float turn) {
        snapTo(feet, turn, 0);
        setYBodyRot(turn);
        setYHeadRot(turn);
        settle(feet);
    }
    public void settle(BlockPos home) { this.home = home.immutable(); }
    public BlockPos home() { return home == null ? blockPosition() : home; }
    @Nullable Work work() { return work; }
    /** Whether it knows what to do. */
    boolean busy() { return work != null; }
    /** Whether it has nothing more to do. */
    public boolean done() { return work != null && work.done(); }

    void praise(String quest) {
        if (owner != null && level() instanceof ServerLevel level && level.getServer().getPlayerList().getPlayer(owner) instanceof ServerPlayer player) Guide.grant(player, quest);
    }

    /** Gives it other parts. @return what no longer fits into its pack */
    List<ItemStack> build(Parts parts) {
        boolean other = parts.look().craft() != this.parts.look().craft();
        this.parts = parts;
        look(parts.look());
        getAttribute(Attributes.MOVEMENT_SPEED).addOrReplacePermanentModifier(new AttributeModifier(PACE, parts.look().jade().pace() - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(parts.look().craft() == Craft.GUARD ? 0 : 1);
        var over = new ArrayList<ItemStack>();
        if (pack.getContainerSize() != parts.look().body().pack) {
            var old = pack;
            pack = new Pack(parts.look().body().pack);
            for (ItemStack stack : old.removeAllItems()) {
                ItemStack rest = pack.addItem(stack);
                if (!rest.isEmpty()) over.add(rest);
            }
        }
        if (other) begin();
        return over;
    }

    public void order(Order order) {
        this.order = order;
        begin();
    }

    /** Begins anew with what it has been told. */
    private void begin() {
        if (work != null && level() instanceof ServerLevel level) work.stop(level);
        goal = null;
        navigation.stop();
        boolean enough = switch (parts.look().craft()) {
            case CARRY -> order.follow() || order.from().isPresent() && order.depot().isPresent();
            case BUILD -> order.site().isPresent() && order.depot().isPresent();
            default -> order.area().isPresent();
        };
        Work old = work;
        work = enough ? Work.of(this) : null;
        if (work != null && old != null) work.inherit(old);
    }

    // --- what it says

    public Component doing() {
        if (order.rest()) return Component.translatable("mechanism.doing.rest");
        if (work != null) return work.doing();
        return Component.translatable(switch (parts.look().craft()) {
            case CARRY -> "mechanism.doing.no_chests";
            case BUILD -> order.site().isEmpty() ? "mechanism.doing.no_site" : "mechanism.doing.no_material";
            default -> "mechanism.doing.no_area";
        });
    }

    private boolean elsewhere() { return work != null && !order.follow() && order.dimension() != level().dimension(); }

    /** Why it cannot go on; empty if it can. */
    public Component trouble() {
        if (order.rest() || work == null) return Component.empty();
        if (elsewhere()) return Trouble.ELSEWHERE.text(0);
        return work.trouble() == Trouble.NONE ? Component.empty() : work.trouble().text(work.count());
    }

    // --- nothing happens to it

    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // A guard holds its shield up: it is pushed back, and that is all.
        Vec3 from = source.getSourcePosition();
        if (guards() && from != null && !(source.getEntity() instanceof Player) && !(source.getEntity() instanceof Puppet) && pushed == 0) {
            pushed = 10;
            knockback(0.4, from.x - getX(), from.z - getZ(), source, 0);
            level.playSound(null, blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.NEUTRAL, 0.6f, 0.9f + random.nextFloat() * 0.2f);
        }
        return false;
    }
    private boolean guards() { return look().craft() == Craft.GUARD; }
    /** Only a command does this; what it carries is not lost. */
    @Override public void kill(ServerLevel level) {
        dismiss(level);
    }
    @Override protected void onBelowWorld() { if (level() instanceof ServerLevel level) rescue(level); }
    /** Monsters turn on a guard that shoots at them, and leave alone whom it guards. */
    @Override public boolean canBeSeenAsEnemy() { return guards() && work != null && !order.rest(); }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean skipAttackInteraction(Entity source) { return true; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override protected boolean canRide(Entity vehicle) { return false; }
    @Override public boolean canUsePortal(boolean ignorePassenger) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override public int getMaxFallDistance() { return 3; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.BAMBOO_WOOD_STEP, 0.12f, 1.5f + random.nextFloat() * 0.2f); }

    /** Becomes an item where it stands. */
    void dismiss(ServerLevel level) {
        if (isRemoved()) return;
        ItemStack item = packUp(level);
        leave(level, position(), item);
    }

    /** Folds it up with everything it is and has. It is gone then; whoever calls this has the only one. */
    ItemStack packUp(ServerLevel level) {
        if (work != null) work.stop(level);
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registryAccess());
        write(out);
        int used = (int) pack.getItems().stream().filter(stack -> !stack.isEmpty()).count();
        ItemStack item = Puppets.item(new Packed(parts.look(), used, out.buildResult()));
        if (hasCustomName()) item.set(DataComponents.CUSTOM_NAME, getCustomName());
        glitter(level);
        pack.clearContent();
        discard();
        return item;
    }

    /** Makes it what it was before it was folded up. */
    void unfold(ItemStack item, ServerLevel level) {
        var packed = item.getOrDefault(MechanismsMod.PACKED, Packed.PLAIN);
        if (packed.data().isEmpty()) build(Parts.free(packed.look()));
        else read(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), packed.data().copy()));
        if (item.has(DataComponents.CUSTOM_NAME)) setCustomName(item.get(DataComponents.CUSTOM_NAME));
    }

    /** Brings it back to where it waits, or to somewhere near if that is taken. */
    private void rescue(ServerLevel level) {
        BlockPos home = home(), free = level.isLoaded(home) ? Footing.best(level, home.offset(-3, -3, -3), home.offset(3, 3, 3), pos -> pos.distSqr(home)) : null;
        appear(level, free == null ? home : free);
    }

    // --- moving

    /** Goes there on foot. When it gets no nearer for a while, it appears there. @return whether it is there */
    boolean reach(ServerLevel level, BlockPos feet) {
        if (at(feet)) {
            navigation.stop();
            goal = null;
            return true;
        }
        if (!feet.equals(goal)) {
            goal = feet;
            nearest = Double.POSITIVE_INFINITY;
            stuck = reroute = 0;
        }
        if (--reroute < 0 && navigation.isDone()) {
            // Its turn will come; that it waits is not that it is stuck.
            if (!Scans.mayRoute(level)) return false;
            navigation.moveTo(navigation.createPath(feet, 0), 1);
            reroute = REROUTE;
        }
        var path = navigation.getPath();
        double left = path == null || path.isDone() ? Math.sqrt(distanceToSqr(Vec3.atBottomCenterOf(feet))) : path.getNodeCount() - path.getNextNodeIndex() + Math.sqrt(distanceToSqr(Vec3.atBottomCenterOf(path.getNextNodePos())));
        if (left < nearest - 0.5) {
            nearest = left;
            stuck = 0;
        } else if (++stuck >= PATIENCE) {
            appear(level, feet);
            return true;
        }
        return false;
    }

    /** Farmland is a little lower than a whole block, but one stands above it all the same. */
    boolean at(BlockPos feet) { return onGround() && BlockPos.containing(getX(), getY() + 0.2, getZ()).equals(feet); }

    void appear(ServerLevel level, BlockPos feet) {
        glitter(level);
        navigation.stop();
        goal = null;
        setDeltaMovement(Vec3.ZERO);
        resetFallDistance();
        teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        setOnGround(true);
        glitter(level);
        level.playSound(null, feet, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.6f, 1.4f);
    }

    private void glitter(ServerLevel level) { level.sendParticles(MechanismsMod.MOTE, getX(), getY(0.5), getZ(), 24, 0.25, 0.45, 0.25, 0.02); }

    // --- working

    void swing(ServerLevel level) { level.broadcastEntityEvent(this, SWING); }

    void face(BlockPos pos) {
        getLookControl().setLookAt(Vec3.atCenterOf(pos));
        double x = pos.getX() + 0.5 - getX(), z = pos.getZ() + 0.5 - getZ();
        if (x * x + z * z < 0.1) return;
        setYRot((float) Math.toDegrees(Math.atan2(-x, z)));
        setYBodyRot(getYRot());
    }

    /** @return whether all of this fits into its pack */
    boolean fits(List<ItemStack> stacks) {
        var trial = new SimpleContainer(pack.getItems().stream().map(ItemStack::copy).toArray(ItemStack[]::new));
        for (ItemStack stack : stacks) if (!trial.addItem(stack.copy()).isEmpty()) return false;
        return true;
    }

    /** How many of these there is room for. */
    int room(ItemStack stack) {
        int room = 0;
        for (ItemStack there : pack.getItems()) room += there.isEmpty() ? stack.getMaxStackSize() : ItemStack.isSameItemSameComponents(there, stack) ? there.getMaxStackSize() - there.getCount() : 0;
        return Math.min(room, stack.getCount());
    }

    int count(Item item) { return pack.countItem(item); }

    // --- what has to be planted again

    List<Planting> plants() { return plants; }
    void plant(Planting planting) { if (plants.size() < MOST_PLANTS) plants.add(planting); }

    /** How much of this it needs to plant everything again. */
    int seeds(Item item) {
        int count = 0;
        for (Planting planting : plants) if (planting.seed() == item) count += planting.spots().size();
        return count;
    }

    /** The next thing there is seed for. What can no longer grow is forgotten. */
    @Nullable Planting planting(ServerLevel level) {
        for (var i = plants.iterator(); i.hasNext();) {
            Planting planting = i.next();
            if (count(planting.seed()) < planting.spots().size() || !planting.spots().stream().allMatch(level::isLoaded)) continue;
            if (planting.fits(level)) return planting;
            i.remove();
        }
        return null;
    }

    /** Puts something on a pile that stays there until somebody comes for it. */
    static void leave(ServerLevel level, Vec3 at, ItemStack stack) {
        if (stack.isEmpty()) return;
        for (ItemEntity lying : level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(at, 2, 2, 2))) {
            ItemStack there = lying.getItem();
            if (!lying.isAlive() || lying.hasPickUpDelay() || !ItemStack.isSameItemSameComponents(there, stack) || there.getCount() >= there.getMaxStackSize()) continue;
            int more = Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount());
            lying.setItem(there.copyWithCount(there.getCount() + more));
            lying.setUnlimitedLifetime();
            stack.shrink(more);
            if (stack.isEmpty()) return;
        }
        var item = new ItemEntity(level, at.x, at.y + 0.2, at.z, stack.copy(), 0, 0, 0);
        item.setUnlimitedLifetime();
        level.addFreshEntity(item);
        stack.setCount(0);
    }

    @Override protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (home == null) settle(blockPosition());
        if (pushed > 0) pushed--;
        if (isInLava()) {
            rescue(level);
            return;
        }
        if (work != null && !order.rest() && !elsewhere()) work.run(level);
        entityData.set(STUCK, !order.rest() && work != null && (elsewhere() || work.trouble() != Trouble.NONE));
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer server) || !(level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (player.isSecondaryUseActive()) {
            if (!player.mayBuild()) return InteractionResult.PASS;
            Need.give(server, List.of(packUp(level)));
            level.playSound(null, player.blockPosition(), SoundEvents.BAMBOO_WOOD_PLACE, SoundSource.NEUTRAL, 0.8f, 1.2f);
        } else server.openMenu(new PuppetMenu.Provider(this));
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override public void handleEntityEvent(byte event) {
        if (event == SWING) swung = tickCount;
        else super.handleEntityEvent(event);
    }

    /** Ticks since it began to swing its tool. Client only. */
    public float sinceSwing(float partial) { return tickCount - swung + partial; }

    // --- on disk

    /** Everything that also goes along when it is folded up. */
    private void write(ValueOutput out) {
        out.store("parts", Parts.CODEC, parts);
        out.store("order", Order.CODEC, order);
        out.storeNullable("owner", UUIDUtil.CODEC, owner);
        pack.storeAsItemList(out.list("pack", ItemStack.CODEC));
        if (!plants.isEmpty()) out.store("plants", Planting.CODEC.listOf(), plants);
        if (work != null) work.save(out.child("work"));
    }

    private void read(ValueInput in) {
        build(in.read("parts", Parts.CODEC).orElse(Parts.free(Look.PLAIN)));
        order(in.read("order", Order.CODEC).orElse(Order.NONE));
        owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
        pack.fromItemList(in.listOrEmpty("pack", ItemStack.CODEC));
        plants.clear();
        plants.addAll(in.read("plants", Planting.CODEC.listOf()).orElse(List.of()));
        if (work != null) work.load(in.childOrEmpty("work"));
    }

    @Override protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.storeNullable("home", BlockPos.CODEC, home);
        write(out);
    }

    @Override protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        home = in.read("home", BlockPos.CODEC).orElse(null);
        read(in);
    }
}
