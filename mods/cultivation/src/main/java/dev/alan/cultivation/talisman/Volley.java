package dev.alan.cultivation.talisman;

import dev.alan.cultivation.treasure.TreasureItem;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Sheets that circle around whoever holds the button, until they let go. This is only what it looks like: the sheets stay in the hand
 * until they fly, so whatever interrupts it there is nothing to give back.
 */
public final class Volley extends Entity {
    /** Ticks of holding the button, the most at once, and how far they find somebody. */
    public static final int READY = 20, MOST = 32;
    public static final double RANGE = 24;
    /** Ticks for one turn, and how far away they circle. */
    public static final float TURN = 40, CIRCLE = 1.5f;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Volley.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COUNT = SynchedEntityData.defineId(Volley.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(Volley.class, EntityDataSerializers.INT);
    private static final Map<UUID, Volley> CIRCLING = new HashMap<>();
    private @Nullable ServerPlayer owner;

    public Volley(EntityType<? extends Volley> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static void clear() { CIRCLING.clear(); }

    public Talisman talisman() { return Talisman.values()[Math.clamp(entityData.get(KIND), 0, Talisman.values().length - 1)]; }
    public int count() { return entityData.get(COUNT); }
    public @Nullable Entity owner() { return level().getEntity(entityData.get(OWNER)); }

    /** Where each of them is, around the feet of its owner. In two rings when there are many. @param time in ticks */
    public static Vec3 place(int index, int count, float time) {
        int inner = count > 16 ? count / 2 : 0;
        boolean low = index < inner;
        int of = low ? inner : count - inner, at = low ? index : index - inner;
        double angle = Math.PI * 2 * (at / (double) of + (low ? -time : time) / TURN);
        double r = low ? CIRCLE - 0.35 : CIRCLE;
        return new Vec3(Math.cos(angle) * r, (low ? 0.35 : 1) + Math.sin(angle * 2 + time * 0.1) * 0.08, Math.sin(angle) * r);
    }

    // --- the button

    private static int most(ItemStack stack) { return Math.min(MOST, stack.getCount()); }

    /** @param held for how many ticks */
    static void hold(ServerPlayer player, ItemStack stack, Talisman talisman, int held) {
        if (held < READY || stack.isEmpty()) return;
        var circling = CIRCLING.get(player.getUUID());
        if (circling == null || circling.isRemoved() || circling.owner != player) {
            circling = new Volley(TalismanContent.VOLLEY, player.level());
            circling.owner = player;
            circling.entityData.set(KIND, talisman.ordinal());
            circling.entityData.set(OWNER, player.getId());
            circling.entityData.set(COUNT, most(stack));
            circling.snapTo(player.position());
            CIRCLING.put(player.getUUID(), circling);
            player.level().addFreshEntity(circling);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.5f, 0.7f);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 1.8f);
        }
        circling.entityData.set(COUNT, most(stack));
    }

    static void release(ServerPlayer player, ItemStack stack, Talisman talisman, int held) {
        var circling = CIRCLING.remove(player.getUUID());
        if (circling != null) circling.discard();
        if (held < READY || stack.isEmpty() || !player.isAlive() || player.isSpectator()) return;
        var targets = targets(player.level(), player, player.position());
        if (targets.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("cultivation.talisman.volley.none", (int) RANGE));
            return;
        }
        int count = most(stack), quality = TreasureItem.quality(stack);
        int[] to = Talisman.share(count, targets.size());
        // Taken from the hand first: from here on each of them is an entity of its own.
        stack.consume(count, player);
        for (int i = 0; i < count; i++) ThrownTalisman.seek(player, talisman, quality, player.position().add(place(i, count, circling == null ? 0 : circling.tickCount)), targets.get(to[i]));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 1.2f, 1.2f);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1.2f, 1.6f);
    }

    /** Enemies the player can see, the nearest first. */
    static List<LivingEntity> targets(ServerLevel level, ServerPlayer player, Vec3 from) {
        return level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE), e -> e.distanceToSqr(player) <= RANGE * RANGE && Blasts.enemy(level, player.getUUID(), e) && player.hasLineOfSight(e)).stream()
            .sorted(Comparator.comparingDouble(e -> e.distanceToSqr(from))).toList();
    }

    // --- the picture

    @Override public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        // Another item in the hand, death, another world or leaving the game: they are simply not there any more.
        if (owner == null || owner.isRemoved() || !owner.isAlive() || owner.level() != level() || CIRCLING.get(owner.getUUID()) != this || !(owner.getUseItem().getItem() instanceof TalismanItem item) || item.talisman != talisman()) {
            if (owner != null) CIRCLING.remove(owner.getUUID(), this);
            discard();
            return;
        }
        setPos(owner.position());
    }

    @Override protected InterpolationHandler createInterpolationHandler() { return LinearInterpolationHandler.create(this, 1); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(KIND, 0);
        data.define(COUNT, 0);
        data.define(OWNER, 0);
    }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
}
