package dev.alan.cultivation.sword;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Guide;
import dev.alan.cultivation.Realm;
import dev.alan.cultivation.ShapeshiftLink;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.beast.BeastBody;
import dev.alan.cultivation.spell.Spells;
import dev.alan.cultivation.treasure.Inlay;
import dev.alan.cultivation.treasure.TreasureContent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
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
    /** See {@link #meter(Player)}. Never saved. */
    private static final AttachmentType<Integer> CHARGE = AttachmentRegistry.create(CultivationMod.id("sword_charge"), b -> b.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

    /** Swords this one has devoured. Stays on it outside of the body. */
    public static final DataComponentType<Integer> DEVOURED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, CultivationMod.id("native_sword"),
        DataComponentType.<Integer>builder().persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** Set while the sword is told not to guard. */
    public static final AttachmentType<Boolean> UNGUARDED = AttachmentRegistry.create(CultivationMod.id("native_sword_unguarded"), b -> b
        .persistent(com.mojang.serialization.Codec.BOOL)
        .copyOnDeath()
        .syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

    /** Set once the spirit of the native sword has woken up, so that it only says so the first time. */
    public static final AttachmentType<Boolean> AWAKENED = AttachmentRegistry.create(CultivationMod.id("sword_spirit_awakened"), b -> b
        .persistent(com.mojang.serialization.Codec.BOOL)
        .copyOnDeath());

    /** The art key that steers it, and the one for the two great moves. */
    public static final int KEY = 3, GREAT_KEY = 4;
    /** What happened to the second key: it went down, up, or something got in between. */
    public static final int BEGIN = 0, RELEASE = 1, CANCEL = 2;

    /** How a sword handles. Distances in blocks, times in ticks. */
    record Handling(double range, double speed, boolean pierces) {}
    static final Handling GUIDED = new Handling(24, 1, false), PIERCING = new Handling(64, 2, true);
    /** The realms from which on the sword goes through what it hits, and guards. */
    public static final int PIERCING_REALM = 1, GUARD_REALM = 2, UNITY_REALM = 3, CLEAVE_REALM = 4;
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
    /** Share of the damage the sky-splitting blow deals. */
    static final double CLEAVE_DAMAGE = 5;
    /** Ticks the key is held before the sword begins to rise, so that a tap leaves it where it is, and until the blow is ready. */
    private static final int RISE = 6;
    public static final int CHARGED = 20;
    /** How long the full meter flashes. */
    public static final int FLASH = 6;
    /** Ticks from the first sign of the meter until it is full. */
    public static final int METER = CHARGED - RISE + 1;
    /** Ticks the blow takes to come down, and how long the sword lies there. */
    private static final int FALL = 5, REST = 8;
    /** How many times its size it is by then. The picture of a sword is about 1.41 long. */
    private static final float GIANT = (float) (Slash.LENGTH / Math.sqrt(2));
    /** Ticks the cut goes on glowing. */
    private static final int SCAR = 70;

    /** The realm the sword has a mind of its own from. */
    public static final int SPIRIT_REALM = 3;
    /** From how far it feels that someone is after its owner. */
    static final double SENSES = 16;
    /** How close someone has to be for the sword to step in between, how hard it pushes, and after how many quiet ticks a foe counts as a new one. */
    private static final double WARDED = 6, SHOVE = 1.1;
    private static final int PEACE = 200;

    private enum Mode { WAITING, STEERED, AVENGING, RETURNING, RISING, FALLING }

    private static final DustParticleOptions LIGHT = new DustParticleOptions(0x9FDCFF, 1.2f);

    /** The light it leaves behind, in the colour of its core. */
    private static DustParticleOptions light(ItemStack sword) {
        Inlay inlay = Inlay.of(sword);
        return inlay == null ? LIGHT : new DustParticleOptions(inlay.element().color, 1.2f);
    }

    static DustParticleOptions light(ServerPlayer player) { return light(sword(player)); }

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
        /** The key that steers it is down. Outlasts the great moves, so that it goes on where the eyes point afterwards. */
        boolean held;
        /** Where the giant sword comes down, from where, and for how long already. */
        @Nullable Slash slash;
        Vec3 hilt = Vec3.ZERO;
        int falling;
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

        /** Out because its owner sent it, not on an errand of its own. */
        boolean sent() { return mode == Mode.STEERED || mode == Mode.RETURNING && !errand; }

        /** After a great move: small again, and back to the eyes or home. */
        void settle() {
            sword.resize(1);
            slash = null;
            velocity = Vec3.ZERO;
            if (held) mode = Mode.STEERED;
            else {
                // It has done its work: on the way home it harms nobody.
                errand = true;
                turnBack();
            }
        }
    }

    private record Aim(Vec3 point, @Nullable LivingEntity target) {}

    /** The second key is down. */
    private static final class Charge {
        final ServerLevel level;
        final long began;
        /** Where the sword was before it rose, if it was out. A blow that is not finished leads there. */
        @Nullable Vec3 place;
        Vec3 start = Vec3.ZERO;
        boolean risen;
        Charge(ServerLevel level) {
            this.level = level;
            began = level.getGameTime();
        }
        long age() { return level.getGameTime() - began; }
    }

    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();
    private static final Map<UUID, Charge> CHARGES = new HashMap<>();
    /** When whom of a player's foes last struck, by entity id. */
    private static final Map<UUID, Map<Integer, Long>> BLOWS = new HashMap<>();
    private NativeSwords() {}

    /** Attachments and the menu have to exist before the first player is loaded. */
    static void register() {
        Objects.requireNonNull(NativeSwordMenu.TYPE);
        Unity.register();
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer player) || !ward(player, source, amount));
    }

    /** How far the great blow is, for its owner's screen: nothing, up to METER while it charges, then ready and up to FLASH more. Told by the server, so that a full meter never lies. */
    public static int meter(Player player) { return player.getAttachedOrElse(CHARGE, 0); }

    private static void meter(ServerPlayer player, @Nullable Charge charge) {
        int now = charge == null || !charge.risen ? 0 : (int) Math.min(charge.age() - RISE + 1, METER + FLASH);
        if (now == meter(player)) return;
        if (now == 0) player.removeAttached(CHARGE);
        else player.setAttached(CHARGE, now);
    }

    static void clear() {
        FLIGHTS.clear();
        CHARGES.clear();
        BLOWS.clear();
        Unity.clear();
    }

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
        if (Inlay.of(stack) != null) Guide.grant(player, "ch7/sword_core");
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

    /** The same sword with this core in it, or with none. */
    static ItemStack inlaid(ItemStack sword, @Nullable Inlay inlay) {
        ItemStack next = sword.copy();
        if (inlay == null) next.remove(TreasureContent.INLAY);
        else next.set(TreasureContent.INLAY, inlay);
        return next;
    }

    /** For commands: this core, or none, is in the native sword now. The old one comes back. */
    public static void inlay(ServerPlayer player, @Nullable Inlay inlay) {
        Inlay before = Inlay.of(sword(player));
        if (sword(player).isEmpty() || Objects.equals(before, inlay)) return;
        player.closeContainer();
        keep(player, inlaid(sword(player), inlay));
        if (before != null) player.getInventory().placeItemBackInInventory(before.core(), Prediction.SERVER_ONLY);
    }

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

    /** @param fed what the sword is like now */
    static void devoured(ServerPlayer player, ItemStack fed) {
        if (Growth.stage(devoured(fed)) > Growth.stage(devoured(fed) - 1))
            player.sendSystemMessage(Component.translatable("cultivation.message.native_look", fed.getHoverName()).withStyle(ChatFormatting.AQUA));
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

    /** One hit with this sword and its core, before its enchantments. Both sides ask. */
    public static double damage(Player player, ItemStack sword) { return attack(sword, player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) + Cultivations.attackBonus(player)) * factor(player) * Inlay.factor(Inlay.of(sword)); }

    /** @param move what the move multiplies the damage by */
    static boolean strike(ServerPlayer player, LivingEntity victim, double move, boolean auto) {
        ItemStack sword = sword(player);
        return Inlay.strike(Inlay.of(sword), player.level(), victim, player, () -> SwordArts.strike(player, sword, victim, damage(player, sword) * move, auto));
    }

    // --- flying

    static Handling handling(ServerPlayer player) { return Cultivations.progress(player).realm() >= PIERCING_REALM ? PIERCING : GUIDED; }

    /** The key went down or up. Whatever calls the sword back in between also ends the hold: only a new press sends it out again. */
    public static void hold(ServerPlayer player, boolean down) {
        Flight flight = FLIGHTS.get(player.getUUID());
        if (!down) {
            if (flight == null) return;
            flight.held = false;
            if (flight.mode == Mode.STEERED) flight.turnBack();
            return;
        }
        if (!ready(player)) return;
        // It may be waiting at the back, or still be on its way there.
        if (flight == null || flight.sword.level() != player.level() || flight.sword.isRemoved()) flight = summon(player);
        flight.held = true;
        // A great move is finished first.
        if (flight.mode == Mode.RISING || flight.mode == Mode.FALLING) return;
        flight.launch(Mode.STEERED, player.getViewVector(1).scale(handling(player).speed), false);
        SwordFlight.sound(player, true);
    }

    /** Whether there is a sword to be used right now. Says so when there is not. */
    private static boolean ready(ServerPlayer player) {
        if (Cultivations.path(player) != CultivationMod.SWORD || !player.isAlive() || player.isSpectator()) return false;
        if (ShapeshiftLink.transformed(player)) player.sendOverlayMessage(Component.translatable("cultivation.message.human_only"));
        else if (sword(player).isEmpty()) player.sendOverlayMessage(Component.translatable("cultivation.message.no_native_sword", Component.keybind("key.cultivation.menu")));
        else return true;
        return false;
    }

    private static Flight summon(ServerPlayer player) {
        dismiss(player);
        var flight = new Flight(SwordEntity.summon(player, sword(player), SwordEntity.Role.NATIVE, 0, 1));
        FLIGHTS.put(player.getUUID(), flight);
        return flight;
    }

    /** Back in the body at once, from wherever it is. Whatever it was about to do does not happen. */
    static void recall(ServerPlayer player) {
        CHARGES.remove(player.getUUID());
        meter(player, null);
        dismiss(player);
    }

    private static void dismiss(ServerPlayer player) {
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
        if (awake(player)) awaken(player);
        // Under the feet it needs no second place at the back.
        boolean guards = guards(player), waits = guards && !SwordFlight.active(player);
        if (flight == null && waits) flight = summon(player);
        if (guards && (flight == null || flight.mode == Mode.WAITING || flight.errand)) parry(player, flight);
        Charge charge = CHARGES.get(player.getUUID());
        if (charge != null) flight = charging(player, flight, charge);
        meter(player, CHARGES.get(player.getUUID()));
        if (flight == null) return;
        switch (flight.mode) {
            case RISING -> { if (charge == null) flight.settle(); else rise(player, flight, charge); }
            case FALLING -> fall(player, flight);
            case WAITING -> { if (!waits) recall(player); else if (player.tickCount % 5 == 0) flight.sword.heed(awake(player), awake(player) ? follower(player) : null); }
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

    // --- the great moves

    /** The second key went down or up. Which move it is only shows when it is let go of; when something gets in between it is none. */
    public static void great(ServerPlayer player, int what) {
        Charge charge = CHARGES.remove(player.getUUID());
        meter(player, null);
        Flight flight = FLIGHTS.get(player.getUUID());
        if (charge != null && charge.level != player.level()) charge = null;
        if (what == RELEASE && charge != null && usable(player) && free(player)) {
            if (charge.age() >= CHARGED && Cultivations.progress(player).realm() >= CLEAVE_REALM) {
                bringDown(player, flight != null ? flight : summon(player));
                return;
            }
            Vec3 place = charge.risen ? charge.place : flight != null && flight.sent() ? flight.sword.position() : null;
            if (charge.risen && flight != null) flight.settle();
            Unity.go(player, place);
            // It was on its way to the sky: from here on it is where its owner is.
            if (charge.risen && flight != null) flight.sword.glide(player.getBoundingBox().getCenter(), player.getViewVector(1));
            return;
        }
        if (flight != null && flight.mode == Mode.RISING) flight.settle();
        if (what != BEGIN || !ready(player)) return;
        if (Cultivations.progress(player).realm() < UNITY_REALM) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.needs_realm", Component.translatable("cultivation.art.sword_unity"), Component.translatable(Realm.COMMON.get(UNITY_REALM).translationKey())));
            return;
        }
        CHARGES.put(player.getUUID(), new Charge(player.level()));
    }

    /** Once the key is held for longer than a tap, the sword leaves for the sky, wherever it is. */
    private static @Nullable Flight charging(ServerPlayer player, @Nullable Flight flight, Charge charge) {
        if (charge.level != player.level()) {
            CHARGES.remove(player.getUUID());
            return flight;
        }
        if (charge.risen || charge.age() < RISE || Cultivations.progress(player).realm() < CLEAVE_REALM || flight != null && flight.mode == Mode.FALLING) return flight;
        if (flight == null) flight = summon(player);
        charge.risen = true;
        charge.place = flight.sent() ? flight.sword.position() : null;
        flight.launch(Mode.RISING, Vec3.ZERO, false);
        charge.start = flight.sword.position();
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.6f);
        return flight;
    }

    /** Where the giant sword is held: upright, a few steps ahead, high enough to look past. */
    private static Vec3 raised(ServerPlayer player) { return player.position().add(Slash.way(player.getYRot(), 0).scale(6)).add(0, 2.5, 0); }

    private static void rise(ServerPlayer player, Flight flight, Charge charge) {
        var level = player.level();
        double share = Math.clamp((charge.age() - RISE + 1) / (double) (CHARGED - RISE), 0, 1);
        float size = (float) (1 + (GIANT - 1) * share * share);
        Vec3 middle = raised(player).add(0, Slash.LENGTH / 2 * size / GIANT, 0);
        flight.sword.resize(size);
        flight.sword.pose(charge.start.lerp(middle, share), player.getYRot(), -90 * (float) share);
        Vec3 at = flight.sword.position();
        level.sendParticles(light(player), true, true, at.x, at.y, at.z, 6, 0.4, size / 3, 0.4, 0);
        if (charge.age() != CHARGED) return;
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.5f, 1.8f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.5f, 0.6f);
        level.sendParticles(ParticleTypes.END_ROD, true, true, at.x, at.y, at.z, 80, 0.6, Slash.LENGTH / 4, 0.6, 0.08);
    }

    private static void bringDown(ServerPlayer player, Flight flight) {
        var level = player.level();
        Vec3 eye = player.getEyePosition(), view = player.getViewVector(1);
        var seen = level.clip(new ClipContext(eye, eye.add(view.scale(loaded(level, eye, view, 2 * Slash.LENGTH))), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        flight.launch(Mode.FALLING, Vec3.ZERO, false);
        flight.slash = Slash.aimed(player.position(), player.getYRot(), player.getXRot(), seen.getType() == HitResult.Type.MISS ? null : seen.getLocation());
        flight.hilt = raised(player);
        flight.falling = 0;
        flight.sword.resize(GIANT);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 2f, 0.5f);
    }

    private static void fall(ServerPlayer player, Flight flight) {
        Slash slash = flight.slash;
        if (slash == null || ++flight.falling > FALL + REST) {
            flight.settle();
            return;
        }
        double share = Math.min(1, flight.falling / (double) FALL);
        float pitch = Slash.falling(share, slash.pitch());
        Vec3 hilt = flight.hilt.lerp(slash.from().add(0, 0.6, 0), share);
        flight.sword.pose(hilt.add(Slash.way(slash.yaw(), pitch).scale(Slash.LENGTH / 2)), slash.yaw(), pitch);
        if (flight.falling == FALL) land(player, slash);
    }

    private static void land(ServerPlayer player, Slash slash) {
        var level = player.level();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, slash.box(), e -> Targets.isEnemy(player, e) && slash.cuts(e.getBoundingBox())))
            strike(player, victim, CLEAVE_DAMAGE, false);
        for (double far : new double[] {4, 16, 28}) {
            Vec3 at = slash.at(far);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 2f, 0.6f);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1.2f, 0.8f);
        }
        Guide.grant(player, "ch7/sword_cleave");
        var light = light(player);
        var scar = new ArrayList<Vec3>();
        for (double far = 1; far <= Slash.LENGTH; far += 0.5) {
            Vec3 at = slash.at(far);
            if (!level.getChunkSource().hasChunk(Mth.floor(at.x) >> 4, Mth.floor(at.z) >> 4)) break;
            // On the ground below, or in the air when there is none near.
            var ground = level.clip(new ClipContext(at.add(0, 2, 0), at.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
            scar.add(ground.getType() == HitResult.Type.MISS ? at : ground.getLocation().add(0, 0.15, 0));
        }
        Vec3 side = Slash.way(slash.yaw() + 90, 0).scale(Slash.WIDTH / 2);
        for (Vec3 at : scar) {
            level.sendParticles(ParticleTypes.CLOUD, true, true, at.x, at.y + 0.3, at.z, 3, Math.abs(side.x) / 2, 0.2, Math.abs(side.z) / 2, 0.06);
            for (int edge = -1; edge <= 1; edge += 2) level.sendParticles(light, true, true, at.x + side.x * edge, at.y + 0.2, at.z + side.z * edge, 2, 0.1, 0.4, 0.1, 0);
        }
        Spells.run(Spells.aim(player, 0, 1, 1), null, age -> {
            if (age % 5 == 0) for (Vec3 at : scar) {
                level.sendParticles(light, true, true, at.x, at.y, at.z, 2, 0.12, 0.05, 0.12, 0);
                if ((age / 5 + (int) (at.x + at.z)) % 3 == 0) level.sendParticles(ParticleTypes.END_ROD, true, true, at.x, at.y, at.z, 1, 0.1, 0.05, 0.1, 0.005);
            }
            return age < SCAR;
        });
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
            if (strike(player, foe, 1, true)) player.level().playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 1.4f);
            flight.turnBack();
        }
        flight.sword.glide(to, flight.velocity);
        trail(player.level(), flight, from, to, PIERCING);
    }

    // --- its spirit

    /** Whether the sword has a mind of its own. It only shows at the back, so a sword that does not guard sleeps on. */
    public static boolean awake(Player player) { return usable(player) && Cultivations.progress(player).realm() >= SPIRIT_REALM; }

    private static void awaken(ServerPlayer player) {
        if (player.getAttachedOrElse(AWAKENED, false)) return;
        player.setAttached(AWAKENED, true);
        player.sendSystemMessage(Component.translatable("cultivation.message.sword_spirit", sword(player).getHoverName()).withStyle(ChatFormatting.GOLD));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1f, 1.6f);
        Guide.grant(player, "ch7/sword_spirit");
    }

    /** The nearest one nearby who is after the player, behind walls as well. */
    private static @Nullable LivingEntity follower(ServerPlayer player) {
        return player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(SENSES), m -> m.getTarget() == player && m.distanceToSqr(player) <= SENSES * SENSES && Targets.isEnemy(player, m))
            .stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    /** Whether this is a plain blow, from someone standing there. Not what they shoot, breathe or blow up, and none of the moves of beasts: those are there to be dodged. */
    private static boolean blow(DamageSource source, LivingEntity foe) {
        return source.getDirectEntity() == foe && !(foe instanceof BeastBody) && !source.is(DamageTypes.THORNS) && !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.IS_EXPLOSION)
            && !source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypeTags.BYPASSES_ARMOR) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /** Steps in between when a foe strikes for the first time, and throws it back. Whoever keeps on striking gets through until there has been peace for a while. */
    private static boolean ward(ServerPlayer player, DamageSource source, float amount) {
        if (amount <= 0 || !(source.getEntity() instanceof LivingEntity foe) || !blow(source, foe) || !awake(player) || !guards(player) || !free(player) || player.getAbilities().invulnerable
            // It would not have hurt anyway.
            || player.damageCooldownTime > 10 || !Targets.isEnemy(player, foe) || foe.distanceToSqr(player) > WARDED * WARDED) return false;
        long now = player.level().getGameTime();
        var blows = BLOWS.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        blows.values().removeIf(at -> now - at > PEACE);
        Flight flight = FLIGHTS.get(player.getUUID());
        boolean known = blows.containsKey(foe.getId());
        // One it had no hand free for still has its first blow to come.
        if (!known && (flight == null || flight.mode != Mode.WAITING)) return false;
        blows.put(foe.getId(), now);
        if (known) return false;
        var level = player.level();
        Vec3 heart = player.getBoundingBox().getCenter(), way = foe.getBoundingBox().getCenter().subtract(heart), at = heart.add(way.scale(0.6));
        flight.launch(Mode.RETURNING, way.normalize().scale(0.3), true);
        flight.sword.glide(at, way);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.2, 0.2, 0.2, 0.3);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 1f, 1.3f);
        strike(player, foe, 1, true);
        foe.knockback(SHOVE, player.getX() - foe.getX(), player.getZ() - foe.getZ(), level.damageSources().playerAttack(player), 0);
        return true;
    }

    // --- aiming and cutting

    /** What the crosshair says: an enemy to go through, or a place to be at. */
    private static Aim aim(ServerPlayer player, Flight flight, double range) {
        var level = player.level();
        Vec3 eye = player.getEyePosition(), view = player.getViewVector(1);
        range = loaded(level, eye, view, range);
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

    /** How much of a distance lies in chunks that are there: none is loaded just to look at it. */
    static double loaded(ServerLevel level, Vec3 eye, Vec3 view, double range) {
        while (range > 16 && !level.getChunkSource().hasChunk(Mth.floor(eye.x + view.x * range) >> 4, Mth.floor(eye.z + view.z * range) >> 4)) range -= 8;
        return range;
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
            if (strike(player, victim, 1, false)) {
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
        ItemStack sword = flight.sword.item();
        var light = light(sword);
        boolean dyed = Inlay.of(sword) != null;
        int stage = Growth.stage(devoured(sword)), count = (handling.pierces ? 4 : flight.sword.tickCount % 2) + (stage >= Growth.LAST_STAGE ? 4 : 0);
        for (int i = 0; i < count; i++) {
            Vec3 at = from.lerp(to, (double) i / count);
            // Seen from further away than particles usually are.
            level.sendParticles(dyed ? light : ParticleTypes.END_ROD, true, true, at.x, at.y + 0.2, at.z, 1, 0, 0, 0, 0);
        }
        // The finer it looks, the more light it leaves behind.
        if (stage >= 2) for (int i = 0; i < 2 * stage; i++) {
            Vec3 at = from.lerp(to, i / (2.0 * stage));
            level.sendParticles(light, true, true, at.x, at.y + 0.2, at.z, 1, 0.06, 0.06, 0.06, 0);
        }
        if (handling.pierces && length > 1.2 && flight.sword.tickCount % 6 == 0)
            level.playSound(null, to.x, to.y, to.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.5f, 1.9f);
    }
}
