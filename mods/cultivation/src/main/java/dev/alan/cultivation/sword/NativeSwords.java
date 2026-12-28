package dev.alan.cultivation.sword;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.Targets;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The sword a swordsman keeps in the body: steered with the eyes for as long as the key is held, and from the golden core on a guard at the back. */
public final class NativeSwords {
    /** The sword itself. There is only this one stack: it is either in here or an ordinary item. Never change it in place. */
    public static final AttachmentType<ItemStack> SWORD = AttachmentRegistry.create(CultivationMod.id("native_sword"), b -> b
        .persistent(ItemStack.CODEC)
        .copyOnDeath()
        .syncWith(ItemStack.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

    /** Swords this one has devoured. Stays on it outside of the body. */
    public static final DataComponentType<Integer> DEVOURED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("native_sword"),
        DataComponentType.<Integer>builder().persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** Set while the sword is told not to guard. */
    public static final AttachmentType<Boolean> UNGUARDED = AttachmentRegistry.create(CultivationMod.id("native_sword_unguarded"), b -> b
        .persistent(com.mojang.serialization.Codec.BOOL)
        .copyOnDeath()
        .syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

    /** The art key that steers it. */
    public static final int KEY = 3;

    /** How a sword handles. Distances in blocks, times in ticks. */
    record Handling(double range, double speed, boolean pierces) {}
    static final Handling GUIDED = new Handling(24, 1, false), PIERCING = new Handling(64, 2, true);
    /** The realms from which on the sword goes through what it hits, and guards. */
    public static final int PIERCING_REALM = 1, GUARD_REALM = 2;
    /** How close to its owner a projectile may come. */
    private static final double GUARDED = 3;
    /** Ticks it looks for whoever struck its owner. */
    private static final int REVENGE = 60;
    /** Enemies in one second that count as one thrust. */
    private static final int ROW = 5;
    /** How much of its way a sword changes per tick: 1 turns on the spot, small values make wide curves. */
    private static final double TURN = 0.45, TURN_BACK = 0.6;
    /** It comes back faster and faster, so that nobody outruns it. */
    private static final double HASTE = 0.06;
    /** How long it flies on behind an enemy it was sent at, and how long it is thrown back by one it cannot pierce. */
    private static final int OVERSHOOT = 4, BOUNCE = 5;
    private static final int HIT_INTERVAL = 10;
    /** How far from the blade it cuts. */
    private static final double REACH = 0.5;
    /** How far beside an enemy one may aim. Everyone else has to be aimed at exactly. */
    private static final double LENIENCY = 0.3;
    /** Ticks the eyes have to rest on someone who is no enemy; sweeping past a villager must not cost its life. */
    private static final int INTENT = 5;
    /** Further away than this it is called in at once. */
    private static final double LOST = 100;

    private enum Mode { WAITING, STEERED, AVENGING, RETURNING }

    private static final DustParticleOptions LIGHT = new DustParticleOptions(0x9FDCFF, 1.2f);

    private static final class Flight {
        final SwordEntity sword;
        Vec3 velocity = Vec3.ZERO;
        Mode mode = Mode.WAITING;
        /** Sent by itself and not by the key: it is never far, still guards, and harms no one but its foe. */
        boolean errand;
        @Nullable LivingEntity foe;
        int chasing;
        int returning;
        /** Ticks it flies on by itself. */
        int adrift;
        /** The peaceful creature under the crosshair, and for how long. */
        int watched = -1, watching;
        /** The enemy it is flying through right now. */
        int passing = -1;
        final Map<Integer, Long> struck = new HashMap<>();
        /** Enemies hit within the last second. */
        final Map<Integer, Long> row = new HashMap<>();
        Flight(SwordEntity sword) { this.sword = sword; }

        void launch(Mode next, Vec3 way, boolean alone) {
            if (mode == Mode.WAITING) velocity = way;
            mode = next;
            errand = alone;
            returning = chasing = adrift = 0;
            passing = -1;
            sword.away(true);
        }

        void turnBack() {
            mode = Mode.RETURNING;
            returning = 0;
            foe = null;
        }
    }

    private record Aim(Vec3 point, @Nullable LivingEntity target) {}

    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();
    private NativeSwords() {}

    /** Attachments and the menu have to exist before the first player is loaded. */
    static void register() { Objects.requireNonNull(NativeSwordMenu.TYPE); }

    static void clear() { FLIGHTS.clear(); }

    /** The sword in the body, or an empty stack. Not to be changed. */
    public static ItemStack sword(Player player) { return player.getAttachedOrElse(SWORD, ItemStack.EMPTY); }

    /** For commands: the sword in the main hand, else the one in the body, else the first in the inventory, else a new one is the native sword now and has devoured this many. The old one comes back. */
    public static void bind(ServerPlayer player, int devoured) {
        ItemStack held = player.getMainHandItem();
        if (SwordArts.isSword(held) || sword(player).isEmpty()) {
            var inventory = player.getInventory();
            int from = -1;
            if (SwordArts.isSword(held)) from = inventory.getSelectedSlot();
            else for (int i = 0; i < inventory.getContainerSize() && from < 0; i++) if (SwordArts.isSword(inventory.getItem(i))) from = i;
            // An open screen would show, and give away, what is not there any more.
            player.closeContainer();
            ItemStack chosen = from < 0 ? new ItemStack(Items.NETHERITE_SWORD) : inventory.removeItem(from, 1), old = sword(player).copy();
            keep(player, chosen);
            if (!old.isEmpty()) inventory.placeItemBackInInventory(old, Prediction.SERVER_ONLY);
        }
        setDevoured(player, devoured);
    }

    /** Puts this sword, or none, into the body. Where the old one went is up to the caller. */
    static void keep(ServerPlayer player, ItemStack stack) {
        if (ItemStack.matches(stack, sword(player))) return;
        recall(player);
        if (stack.isEmpty()) {
            player.removeAttached(SWORD);
            return;
        }
        player.setAttached(SWORD, stack.copy());
        Guide.grant(player, "ch7/native_sword");
    }

    /** Hands it out, whatever the path. */
    public static void giveBack(ServerPlayer player) {
        ItemStack kept = sword(player).copy();
        if (kept.isEmpty()) return;
        // An open screen still holds it.
        player.closeContainer();
        kept = sword(player).copy();
        keep(player, ItemStack.EMPTY);
        player.getInventory().placeItemBackInInventory(kept, Prediction.SERVER_ONLY);
    }

    /** Whether there is one, and this is the path to use it on. */
    public static boolean usable(Player player) { return Cultivations.path(player) == CultivationMod.SWORD && !sword(player).isEmpty(); }

    /** Whether its screen has anything to offer. */
    public static boolean opens(Player player) { return Cultivations.path(player) == CultivationMod.SWORD || !sword(player).isEmpty(); }

    public static void open(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !opens(player)) return;
        player.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new NativeSwordMenu(id, player), Component.translatable("cultivation.native_sword")));
    }

    // --- growing

    public static int devoured(ItemStack stack) { return stack.getOrDefault(DEVOURED, 0); }

    /** Somebody may be sorry about this one. */
    public static boolean precious(ItemStack stack) { return stack.has(DataComponents.CUSTOM_NAME) || stack.isEnchanted() || devoured(stack) > 0; }

    private static double attack(ItemStack stack, double base) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).compute(Attributes.ATTACK_DAMAGE, base, EquipmentSlot.MAINHAND);
    }

    /** What the first sword is after devouring the second. Neither of them is changed. Curses are not learned. */
    public static ItemStack devour(ItemStack sword, ItemStack food) {
        ItemStack fed = sword.copy();
        if (Growth.better(attack(sword, 1), attack(food, 1))) {
            fed = sword.transmuteCopy(food.getItem());
            fed.set(DataComponents.ATTRIBUTE_MODIFIERS, food.get(DataComponents.ATTRIBUTE_MODIFIERS));
            fed.setDamageValue(food.getDamageValue());
        }
        var learned = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        Growth.merge(levels(sword, true), levels(food, false), (Holder<Enchantment> e) -> e.value().getMaxLevel()).forEach(learned::set);
        EnchantmentHelper.setEnchantments(fed, learned.toImmutable());
        fed.set(DEVOURED, devoured(sword) + 1);
        return fed;
    }

    private static Map<Holder<Enchantment>, Integer> levels(ItemStack stack, boolean curses) {
        var levels = new HashMap<Holder<Enchantment>, Integer>();
        for (var entry : stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet())
            if (curses || !entry.getKey().is(EnchantmentTags.CURSE)) levels.put(entry.getKey(), entry.getIntValue());
        return levels;
    }

    static void devoured(ServerPlayer player) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SMITHING_TABLE_USE, SoundSource.PLAYERS, 0.8f, 1.4f);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 0.8f);
        Guide.grant(player, "ch7/sword_devour");
    }

    private static void setDevoured(ServerPlayer player, int count) {
        if (devoured(sword(player)) == count) return;
        player.closeContainer();
        ItemStack next = sword(player).copy();
        if (count == 0) next.remove(DEVOURED);
        else next.set(DEVOURED, count);
        keep(player, next);
    }

    /** What intent makes of the damage. */
    public static double factor(Player player) { return Growth.factor(Cultivations.progress(player).mastery()); }

    /** One hit with this sword, before its enchantments. Both sides ask. */
    public static double damage(Player player, ItemStack sword) { return attack(sword, player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) + Cultivations.attackBonus(player)) * factor(player); }

    private static boolean strike(ServerPlayer player, LivingEntity victim, boolean auto) {
        ItemStack sword = sword(player);
        return SwordArts.strike(player, sword, victim, damage(player, sword), auto);
    }

    // --- flying

    static Handling handling(ServerPlayer player) { return Cultivations.progress(player).realm() >= PIERCING_REALM ? PIERCING : GUIDED; }

    /** The key went down or up. Whatever calls the sword back in between also ends the hold: only a new press sends it out again. */
    public static void hold(ServerPlayer player, boolean down) {
        Flight flight = FLIGHTS.get(player.getUUID());
        if (!down) {
            if (flight != null && flight.mode == Mode.STEERED) flight.turnBack();
            return;
        }
        if (Cultivations.path(player) != CultivationMod.SWORD || !player.isAlive() || player.isSpectator()) return;
        if (ShapeshiftLink.transformed(player)) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.human_only"));
            return;
        }
        if (sword(player).isEmpty()) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.no_native_sword", Component.keybind("key.cultivation.menu")));
            return;
        }
        // It may be waiting at the back, or still be on its way there.
        if (flight == null || flight.sword.level() != player.level() || flight.sword.isRemoved()) flight = summon(player);
        flight.launch(Mode.STEERED, player.getViewVector(1).scale(handling(player).speed), false);
        SwordFlight.sound(player, true);
    }

    private static Flight summon(ServerPlayer player) {
        recall(player);
        var flight = new Flight(SwordEntity.summon(player, sword(player), SwordEntity.Role.NATIVE, 0, 1));
        FLIGHTS.put(player.getUUID(), flight);
        return flight;
    }

    /** Back in the body at once, from wherever it is. */
    static void recall(ServerPlayer player) {
        Flight flight = FLIGHTS.remove(player.getUUID());
        if (flight != null) flight.sword.discard();
    }

    static boolean serves(ServerPlayer owner, SwordEntity sword) {
        Flight flight = FLIGHTS.get(owner.getUUID());
        return flight != null && flight.sword == sword;
    }

    static void tick(ServerPlayer player) {
        Flight flight = FLIGHTS.get(player.getUUID());
        if (!usable(player) || !free(player)) {
            recall(player);
            return;
        }
        if (flight != null && (flight.sword.isRemoved() || flight.sword.level() != player.level() || flight.sword.distanceToSqr(player) > LOST * LOST)) {
            recall(player);
            flight = null;
        }
        // Under the feet it needs no second place at the back.
        boolean guards = guards(player), waits = guards && !SwordFlight.active(player);
        if (flight == null && waits) flight = summon(player);
        if (guards && (flight == null || flight.mode == Mode.WAITING || flight.errand)) parry(player, flight);
        if (flight == null) return;
        switch (flight.mode) {
            case WAITING -> { if (!waits) recall(player); }
            case AVENGING -> avenge(player, flight);
            case RETURNING -> comeBack(player, flight, waits);
            case STEERED -> steer(player, flight);
        }
    }

    private static boolean free(ServerPlayer player) { return player.isAlive() && !player.isSpectator() && !ShapeshiftLink.transformed(player); }

    private static void steer(ServerPlayer player, Flight flight) {
        SwordEntity sword = flight.sword;
        var handling = handling(player);
        Aim aim = aim(player, flight, handling.range);
        Vec3 from = sword.position();
        if (flight.adrift > 0 && (flight.passing < 0 || aim.target != null && aim.target.getId() == flight.passing)) flight.adrift--;
        else {
            flight.adrift = 0;
            flight.passing = -1;
            Vec3 way = aim.point.subtract(from);
            // At an enemy with full speed, anywhere else it comes to rest.
            double speed = aim.target != null ? handling.speed : Math.min(handling.speed, way.length());
            flight.velocity = flight.velocity.lerp(way.normalize().scale(speed), TURN);
        }
        Vec3 to = from.add(flight.velocity);
        LivingEntity bouncer = cut(player, flight, aim.target, from, to, handling.pierces);
        if (bouncer != null) {
            // Thrown back and up from where it struck.
            to = bouncer.getBoundingBox().inflate(REACH).clip(from, to).orElse(from);
            flight.velocity = flight.velocity.normalize().scale(-0.5 * handling.speed).add(0, 0.2, 0);
            flight.adrift = BOUNCE;
            flight.passing = -1;
        }
        sword.glide(to, bouncer == null && flight.velocity.lengthSqr() > 0.04 ? flight.velocity : player.getViewVector(1));
        trail(player.level(), flight, from, to, handling);
    }

    /** @param waits whether it stays at the back instead of going into the body */
    private static void comeBack(ServerPlayer player, Flight flight, boolean waits) {
        var handling = handling(player);
        Vec3 from = flight.sword.position(), way = player.getEyePosition().add(0, -0.4, 0).subtract(from);
        double speed = handling.speed * (1 + HASTE * flight.returning++);
        if (way.length() <= Math.max(speed, 1.5)) {
            if (!flight.errand) SwordFlight.sound(player, false);
            if (waits) {
                flight.mode = Mode.WAITING;
                flight.errand = false;
                flight.sword.away(false);
            } else recall(player);
            return;
        }
        flight.velocity = flight.velocity.lerp(way.normalize().scale(speed), TURN_BACK);
        Vec3 to = from.add(flight.velocity);
        if (!flight.errand) cut(player, flight, null, from, to, true);
        flight.sword.glide(to, flight.velocity);
        trail(player.level(), flight, from, to, handling);
    }

    // --- guarding

    /** Whether it looks after its owner. Both sides ask. */
    public static boolean guards(Player player) { return usable(player) && Cultivations.progress(player).realm() >= GUARD_REALM && !player.getAttachedOrElse(UNGUARDED, false); }

    static void toggleGuard(ServerPlayer player) {
        if (player.getAttachedOrElse(UNGUARDED, false)) player.removeAttached(UNGUARDED);
        else player.setAttached(UNGUARDED, true);
    }

    /** Knocks down what enemies have shot at its owner. */
    private static void parry(ServerPlayer player, @Nullable Flight flight) {
        var level = player.level();
        AABB near = player.getBoundingBox().inflate(GUARDED);
        Vec3 heart = player.getBoundingBox().getCenter();
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, near.inflate(5), Projectile::isAlive)) {
            if (!(shot.getOwner() instanceof LivingEntity shooter) || !Targets.isEnemy(player, shooter)) continue;
            Vec3 at = shot.position(), way = shot.getDeltaMovement();
            // Stuck in the ground, or on its way to someone else.
            if (shot.tickCount > 1 && at.distanceToSqr(shot.xo, shot.yo, shot.zo) < 1e-4 || way.dot(heart.subtract(at)) <= 0) continue;
            // The fast ones would be through before the next look.
            if (!near.contains(at) && near.clip(at, at.add(way)).isEmpty()) continue;
            shot.discard();
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.1, 0.1, 0.1, 0.3);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
            Guide.grant(player, "ch7/sword_guard");
            if (flight == null || flight.mode != Mode.WAITING) continue;
            flight.launch(Mode.RETURNING, way.scale(-0.2), true);
            flight.sword.glide(near.contains(at) ? at : near.clip(at, at.add(way)).orElse(at), way.reverse());
        }
    }

    /** Its owner was hurt: whoever did it is struck once. */
    static void avenge(ServerPlayer player, DamageSource source, float lost) {
        if (lost <= 0 || !(source.getEntity() instanceof LivingEntity foe) || !free(player) || !guards(player) || !Targets.isEnemy(player, foe)
            || foe.distanceToSqr(player) > PIERCING.range * PIERCING.range) return;
        Flight flight = FLIGHTS.get(player.getUUID());
        if (flight == null) flight = summon(player);
        else if (flight.mode != Mode.WAITING && !(flight.mode == Mode.RETURNING && flight.errand)) return;
        flight.launch(Mode.AVENGING, foe.getBoundingBox().getCenter().subtract(flight.sword.position()).normalize().scale(PIERCING.speed), true);
        flight.foe = foe;
    }

    private static void avenge(ServerPlayer player, Flight flight) {
        LivingEntity foe = flight.foe;
        if (foe == null || !foe.isAlive() || foe.level() != player.level() || !Targets.canHit(player, foe) || ++flight.chasing > REVENGE) {
            flight.turnBack();
            return;
        }
        Vec3 from = flight.sword.position();
        flight.velocity = flight.velocity.lerp(foe.getBoundingBox().getCenter().subtract(from).normalize().scale(PIERCING.speed), TURN_BACK);
        Vec3 to = from.add(flight.velocity);
        if (meets(foe, from, to)) {
            if (strike(player, foe, true)) player.level().playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 1.4f);
            flight.turnBack();
        }
        flight.sword.glide(to, flight.velocity);
        trail(player.level(), flight, from, to, PIERCING);
    }

    // --- aiming and cutting

    /** What the crosshair says: an enemy to go through, or a place to be at. */
    private static Aim aim(ServerPlayer player, Flight flight, double range) {
        var level = player.level();
        Vec3 eye = player.getEyePosition(), view = player.getViewVector(1);
        // Never load chunks just to look at them.
        while (range > 16 && !level.getChunkSource().hasChunk(Mth.floor(eye.x + view.x * range) >> 4, Mth.floor(eye.z + view.z * range) >> 4)) range -= 8;
        Vec3 end = eye.add(view.scale(range));
        var block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean blocked = block.getType() != HitResult.Type.MISS;
        if (blocked) end = block.getLocation();
        LivingEntity enemy = null, other = null;
        double enemyAt = Double.MAX_VALUE, otherAt = Double.MAX_VALUE;
        for (LivingEntity seen : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1), e -> Targets.canHit(player, e))) {
            boolean hostile = Targets.isEnemy(player, seen);
            AABB box = seen.getBoundingBox().inflate(hostile ? LENIENCY : 0);
            if (!box.contains(eye) && box.clip(eye, end).isEmpty()) continue;
            double at = seen.distanceToSqr(eye);
            if (hostile && at < enemyAt) {
                enemy = seen;
                enemyAt = at;
            } else if (!hostile && at < otherAt) {
                other = seen;
                otherAt = at;
            }
        }
        // An enemy anywhere on the line is meant rather than whoever stands in between.
        int watched = enemy != null || other == null ? -1 : other.getId();
        flight.watching = watched >= 0 && watched == flight.watched ? flight.watching + 1 : 0;
        flight.watched = watched;
        LivingEntity target = enemy != null ? enemy : flight.watching >= INTENT ? other : null;
        if (target != null) return new Aim(target.getBoundingBox().getCenter(), target);
        return new Aim(blocked ? end.subtract(view.scale(Math.min(0.6, end.distanceTo(eye)))) : end, null);
    }

    /** Hits what lies between two places. Returns the one that stopped the sword, if anything can. */
    private static @Nullable LivingEntity cut(ServerPlayer player, Flight flight, @Nullable LivingEntity target, Vec3 from, Vec3 to, boolean pierces) {
        var level = player.level();
        long now = level.getGameTime();
        var met = level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(REACH), e -> (e == target || Targets.isEnemy(player, e)) && Targets.canHit(player, e) && meets(e, from, to));
        met.sort(Comparator.comparingDouble(e -> e.distanceToSqr(from)));
        for (LivingEntity victim : met) {
            if (victim == target && pierces && flight.adrift == 0) {
                flight.adrift = OVERSHOOT;
                flight.passing = victim.getId();
            }
            Long last = flight.struck.get(victim.getId());
            if (last != null && now - last < HIT_INTERVAL) continue;
            flight.struck.put(victim.getId(), now);
            boolean enemy = Targets.isEnemy(player, victim);
            if (strike(player, victim, false)) {
                level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 1.4f);
                if (enemy) flight.row.put(victim.getId(), now);
                if (enemy && !victim.isAlive()) Guide.grant(player, "ch7/sword_steering");
                flight.row.values().removeIf(at -> now - at > 20);
                if (flight.row.size() >= ROW) Guide.grant(player, "ch7/five_in_a_row");
            }
            if (!pierces) return victim;
        }
        return null;
    }

    private static boolean meets(LivingEntity victim, Vec3 from, Vec3 to) {
        AABB box = victim.getBoundingBox().inflate(REACH);
        return box.contains(from) || box.clip(from, to).isPresent();
    }

    private static void trail(ServerLevel level, Flight flight, Vec3 from, Vec3 to, Handling handling) {
        double length = from.distanceTo(to);
        if (length < 0.15) return;
        int stage = Growth.stage(devoured(flight.sword.item())), count = (handling.pierces ? 4 : flight.sword.tickCount % 2) + (stage >= Growth.LAST_STAGE ? 4 : 0);
        for (int i = 0; i < count; i++) {
            Vec3 at = from.lerp(to, (double) i / count);
            // Seen from further away than particles usually are.
            level.sendParticles(ParticleTypes.END_ROD, true, true, at.x, at.y + 0.2, at.z, 1, 0, 0, 0, 0);
        }
        // The finer it looks, the more light it leaves behind.
        if (stage >= 2) for (int i = 0; i < 2 * stage; i++) {
            Vec3 at = from.lerp(to, i / (2.0 * stage));
            level.sendParticles(LIGHT, true, true, at.x, at.y + 0.2, at.z, 1, 0.06, 0.06, 0.06, 0);
        }
        if (handling.pierces && length > 1.2 && flight.sword.tickCount % 6 == 0)
            level.playSound(null, to.x, to.y, to.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.5f, 1.9f);
    }
}
