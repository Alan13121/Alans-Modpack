package dev.alan.cultivation.talisman;

import dev.alan.cultivation.Cultivations;
import dev.alan.cultivation.Targets;
import dev.alan.cultivation.array.Arrays;
import dev.alan.cultivation.beast.Beast;
import dev.alan.cultivation.pet.SpiritPet;
import dev.alan.cultivation.secret.SecretRealms;
import dev.alan.cultivation.treasure.HeldButton;
import dev.alan.cultivation.treasure.Stun;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Prediction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Talismans in the hand and on creatures: throwing, sticking, tearing off and going off. Server only. */
public final class TalismanArts {
    /** From the first sheet on an enemy until all of its kind go off, and how much sooner a neighbour sets them off. */
    static final int FUSE = 20, CHAIN = 2;
    /** Everything that is stuck on creatures. The attachment is a copy of it for the clients. */
    private static final Map<LivingEntity, List<Sheet>> WORN = new HashMap<>();
    private TalismanArts() {}

    static void clear() { WORN.clear(); }

    static float attack(ServerPlayer player) { return (float) Cultivations.attackBonus(player); }

    static void giveBack(ServerPlayer player, Talisman talisman, int quality) {
        ItemStack stack = TalismanItem.stack(talisman, quality, 1);
        player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
    }

    // --- in the hand

    /** @return whether one was used */
    static boolean use(ServerPlayer player, ItemStack stack, Talisman talisman, int quality) {
        if (player.isShiftKeyDown() && talisman.self()) {
            // Holding the button would use up the whole stack on oneself.
            if (!HeldButton.fresh(player)) return false;
            Component why = stick(player, player, talisman, quality);
            if (why != null) {
                player.sendOverlayMessage(why);
                return false;
            }
        } else ThrownTalisman.launch(player, talisman, quality);
        stack.consume(1, player);
        return true;
    }

    static Component misplaced(Talisman talisman) {
        return Component.translatable("cultivation.talisman.misplaced", Component.translatable(talisman.translationKey()), Component.translatable(place(talisman)));
    }

    /** Where a kind sticks, for messages and tooltips. */
    static String place(Talisman talisman) {
        return "cultivation.talisman.on." + switch (talisman) {
            case BINDING, CHARM -> "enemy";
            case QUELL -> "beast";
            case SWIFT -> "friend";
            case STEALTH -> "player";
            case GIANT -> "pet";
            case PASSAGE -> "block";
            default -> "enemy_block";
        };
    }

    static Component refused(String key, Talisman talisman) { return Component.translatable("cultivation.talisman." + key, Component.translatable(talisman.translationKey())); }

    // --- on creatures

    /** @return why it does not stick, or null when it does */
    public static @Nullable Component stick(ServerPlayer thrower, LivingEntity target, Talisman talisman, int quality) {
        Combo combo = joins(thrower, target, talisman);
        boolean fits = combo != null || switch (talisman) {
            case SWIFT -> target instanceof Player || target instanceof SpiritPet;
            case STEALTH -> target instanceof Player;
            case GIANT -> target instanceof SpiritPet;
            case PASSAGE -> false;
            case QUELL -> target instanceof Beast && Targets.canHit(thrower, target);
            case BINDING, CHARM -> target instanceof Mob && Blasts.fair(thrower, target);
            default -> Blasts.fair(thrower, target);
        };
        if (!fits) return misplaced(talisman);
        if (Arrays.imprisoned(target)) return refused("sealed", talisman);
        if (target instanceof Beast beast && talisman == Talisman.QUELL) {
            if (!Quell.ready(beast)) return refused("rested", talisman);
        } else if (talisman.group == Talisman.Group.CONTROL && Arrays.boss(target)) return refused("boss", talisman);
        if (combo != null) {
            combine(thrower, target, combo, talisman, quality);
            return null;
        }
        if (talisman == Talisman.SWIFT && target instanceof ServerPlayer walker && SecretRealms.trying(walker)) return refused("trial", talisman);
        long now = target.level().getGameTime(), due = Sheet.OPEN;
        int ticks = talisman.seconds(quality) * 20;
        var worn = WORN.computeIfAbsent(target, t -> new ArrayList<>());
        switch (talisman) {
            case BINDING -> {
                Stun.hold((Mob) target, ticks);
                due = now + ticks;
            }
            case CHARM -> {
                Charms.hold((Mob) target, thrower.getUUID(), ticks, false);
                due = now + ticks;
            }
            case QUELL -> {
                Quell.hold((Beast) target);
                due = now + Quell.ticks((Beast) target);
            }
            case SWIFT, STEALTH, GIANT -> Support.give(target, talisman, ticks);
            // Whatever arrives before the first one goes off joins it.
            default -> due = worn.stream().filter(s -> s.talisman() == talisman).mapToLong(Sheet::due).min().orElse(now + FUSE);
        }
        if (!talisman.element()) worn.removeIf(s -> s.talisman() == talisman);
        worn.add(new Sheet(talisman, quality, thrower.getUUID(), attack(thrower), due));
        show(target, worn);
        target.level().playSound(null, target.getX(), target.getY(0.8), target.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 1.3f);
        // Throwing one at an enemy is an attack.
        if (talisman.hostile()) Support.reveal(thrower);
        return null;
    }

    /** What this kind becomes together with what an enemy already wears, or null. */
    private static @Nullable Combo joins(ServerPlayer thrower, LivingEntity target, Talisman talisman) {
        var worn = WORN.get(target);
        if (worn == null || !(target instanceof Mob) || !Targets.canHit(thrower, target)) return null;
        // Only enemies wear these. One that was charmed is no longer an enemy, but may still get the second half.
        return Combo.find(worn.stream().map(Sheet::talisman).filter(Talisman::hostile).toList(), talisman, false);
    }

    /** Takes the place of what is already there, and goes off at once. */
    private static void combine(ServerPlayer thrower, LivingEntity target, Combo combo, Talisman added, int quality) {
        Talisman there = combo.first == added ? combo.second : combo.first;
        var worn = WORN.get(target);
        var used = worn.stream().filter(s -> s.talisman() == there).toList();
        worn.removeAll(used);
        end(target, there);
        show(target, worn);
        if (worn.isEmpty()) WORN.remove(target);
        int best = Math.max(quality, used.stream().mapToInt(Sheet::quality).max().orElse(1));
        float attack = Math.max(attack(thrower), (float) used.stream().mapToDouble(Sheet::attack).max().orElse(0));
        // Whichever of the two is an element is the first, and only of those there can be several.
        int sheets = there == combo.first ? used.size() : 1;
        Support.reveal(thrower);
        target.level().playSound(null, target.getX(), target.getY(0.8), target.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.6f);
        Combos.set(combo, new Blasts.Blast((ServerLevel) target.level(), thrower.getUUID(), target.getBoundingBox().getCenter(), target, combo.first, best, attack, sheets, false), target, thrower.getLookAngle().multiply(1, 0, 1).lengthSqr() < 1.0e-3 ? Vec3.directionFromRotation(0, thrower.getYRot()) : thrower.getLookAngle());
    }

    /** What a sheet does all the time it is worn is over. */
    private static void end(LivingEntity target, Talisman talisman) {
        switch (talisman) {
            case BINDING -> Stun.release((Mob) target);
            case CHARM -> Charms.release((Mob) target);
            case QUELL -> Quell.release((Beast) target);
            case SWIFT, STEALTH, GIANT -> Support.end(target, talisman);
            default -> {}
        }
    }

    /** Charms someone through a combination. There is no paper to take off again, but the charm can be ended the same way. */
    static void enthral(Mob mob, Blasts.Blast blast, int ticks, boolean king) {
        Charms.hold(mob, blast.owner(), ticks, king);
        wear(mob, new Sheet(Talisman.CHARM, blast.quality(), blast.owner(), blast.attack(), mob.level().getGameTime() + ticks, true));
    }

    /** What came along with someone who walked into a jar. */
    static void bind(Mob mob, @Nullable UUID owner, int quality, float attack) {
        int ticks = Talisman.BINDING.seconds(quality) * 20;
        Stun.hold(mob, ticks);
        if (owner != null) wear(mob, new Sheet(Talisman.BINDING, quality, owner, attack, mob.level().getGameTime() + ticks));
    }

    private static void wear(LivingEntity target, Sheet sheet) {
        var worn = WORN.computeIfAbsent(target, t -> new ArrayList<>());
        worn.removeIf(s -> s.talisman() == sheet.talisman());
        worn.add(sheet);
        show(target, worn);
    }

    private static void show(LivingEntity target, List<Sheet> worn) {
        if (worn.isEmpty()) target.removeAttached(TalismanContent.WORN);
        else target.setAttached(TalismanContent.WORN, List.copyOf(worn));
    }

    static void tick() {
        for (LivingEntity target : List.copyOf(WORN.keySet())) {
            var worn = WORN.get(target);
            if (worn == null) continue;
            boolean dead = target.isDeadOrDying();
            if (target.isRemoved() && !dead || !(target.level() instanceof ServerLevel level)) {
                WORN.remove(target);
                continue;
            }
            long now = level.getGameTime();
            int before = worn.size();
            // Those on someone who dies first go off all the same.
            for (Talisman talisman : Talisman.values()) {
                var together = worn.stream().filter(s -> s.talisman() == talisman).toList();
                if (together.isEmpty() || !dead && together.stream().noneMatch(s -> over(target, s, now))) continue;
                worn.removeAll(together);
                if (talisman.element()) goOff(level, target, talisman, together);
            }
            if (worn.size() != before) show(target, worn);
            if (worn.isEmpty()) WORN.remove(target);
        }
    }

    private static boolean over(LivingEntity target, Sheet sheet, long now) {
        return sheet.due() == Sheet.OPEN ? !Support.active(target, sheet.talisman()) : now >= sheet.due() || sheet.talisman() == Talisman.CHARM && !Charms.charmed(target);
    }

    private static void goOff(ServerLevel level, LivingEntity target, Talisman talisman, List<Sheet> together) {
        if (Arrays.imprisoned(target)) return;
        int quality = together.stream().mapToInt(Sheet::quality).max().orElse(1);
        float attack = (float) together.stream().mapToDouble(Sheet::attack).max().orElse(0);
        Blasts.set(new Blasts.Blast(level, together.getFirst().owner(), target.getBoundingBox().getCenter(), target, talisman, quality, attack, together.size(), false));
    }

    /** Element talismans on whoever else is in reach follow at once. */
    static void chain(Blasts.Blast blast) {
        long soon = blast.level().getGameTime() + CHAIN;
        double reach = blast.reach();
        for (var entry : WORN.entrySet()) {
            var other = entry.getKey();
            if (other == blast.on() || other.level() != blast.level() || other.getBoundingBox().distanceToSqr(blast.at()) > reach * reach) continue;
            entry.getValue().replaceAll(s -> s.talisman().element() && s.due() > soon ? s.at(soon) : s);
        }
    }

    // --- tearing off

    /** Whether this player could tear something off here. Works on both sides. */
    public static boolean tearable(Player player, Entity entity) {
        return player.getMainHandItem().isEmpty() && !player.isSpectator() && (!(entity instanceof SpiritPet) || player.isSecondaryUseActive())
            && entity instanceof LivingEntity && entity.getAttachedOrElse(TalismanContent.WORN, List.of()).stream().anyMatch(s -> s.owner().equals(player.getUUID()));
    }

    /** The last one this player stuck there comes off. */
    static void tear(ServerPlayer player, LivingEntity target) {
        var worn = WORN.get(target);
        if (worn == null) return;
        for (int i = worn.size() - 1; i >= 0; i--) {
            Sheet sheet = worn.get(i);
            if (!sheet.owner().equals(player.getUUID())) continue;
            worn.remove(i);
            end(target, sheet.talisman());
            show(target, worn);
            if (!sheet.echo() && !player.hasInfiniteMaterials()) giveBack(player, sheet.talisman(), sheet.quality());
            Vec3 at = target.getBoundingBox().getCenter();
            player.level().playSound(null, at.x, at.y, at.z, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 0.8f);
            return;
        }
    }

    /** From one body of a creature to the next. */
    static void carry(LivingEntity from, LivingEntity to) {
        var worn = WORN.remove(from);
        if (worn == null) return;
        WORN.put(to, worn);
        show(to, worn);
    }
}
