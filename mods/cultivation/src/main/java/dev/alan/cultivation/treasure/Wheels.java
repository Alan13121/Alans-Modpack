package dev.alan.cultivation.treasure;

import dev.alan.cultivation.CultivationMod;
import dev.alan.cultivation.array.ArrayBlockEntity;
import dev.alan.cultivation.array.ArrayEye;
import dev.alan.cultivation.talisman.Support;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** The wind fire wheels: once switched on they work from anywhere in the inventory. In an array they hurry everyone inside. */
final class Wheels {
    /** Jumps two blocks high, and walks up one. */
    private static final double JUMP = 0.14, STEP = 0.4;
    private static final Identifier ID = CultivationMod.id("wind_fire_wheels");
    private static final Set<UUID> ON = new HashSet<>();
    /** The best quality of the arrays a player stood in this tick. */
    private static final Map<UUID, Integer> INSIDE = new HashMap<>();
    private Wheels() {}

    static void clear() {
        ON.clear();
        INSIDE.clear();
    }

    static boolean toggle(ServerPlayer player) {
        if (!HeldButton.fresh(player)) return false;
        boolean on = ON.add(player.getUUID());
        if (!on) ON.remove(player.getUUID());
        player.sendOverlayMessage(Component.translatable(on ? "cultivation.wheels.on" : "cultivation.wheels.off"));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), on ? SoundEvents.FIRECHARGE_USE : SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.7f, 1.2f);
        return true;
    }

    /** The best pair the player carries, or 0. */
    private static int carried(ServerPlayer player) {
        int best = 0;
        // Moving them about in the inventory does not switch them off.
        ItemStack held = player.containerMenu.getCarried();
        if (held.is(TreasureContent.ITEMS.get(Treasure.WHEELS))) best = TreasureItem.quality(held);
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(TreasureContent.ITEMS.get(Treasure.WHEELS))) best = Math.max(best, TreasureItem.quality(stack));
        }
        return best;
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean on = ON.contains(player.getUUID());
            int own = on ? carried(player) : 0, quality = Math.max(own, INSIDE.getOrDefault(player.getUUID(), 0));
            // Given away or lost: over.
            if (on && own == 0) ON.remove(player.getUUID());
            // A swiftness talisman does not add to them: the faster of the two counts.
            set(player, Attributes.MOVEMENT_SPEED, quality == 0 ? 0 : Math.max(0, Treasure.wheelSpeed(quality) - Support.speed(player)), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            set(player, Attributes.JUMP_STRENGTH, own == 0 ? 0 : Math.max(0, JUMP - Support.jump(player)), AttributeModifier.Operation.ADD_VALUE);
            set(player, Attributes.STEP_HEIGHT, own == 0 ? 0 : STEP, AttributeModifier.Operation.ADD_VALUE);
            if (own == 0 || !player.onGround() || player.tickCount % 2 != 0 || player.getKnownMovement().horizontalDistanceSqr() < 0.01) continue;
            player.level().sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 0.1, player.getZ(), 2, 0.2, 0.02, 0.2, 0.01);
        }
        INSIDE.clear();
    }

    private static void set(ServerPlayer player, Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        var instance = player.getAttribute(attribute);
        if (instance == null) return;
        var now = instance.getModifier(ID);
        if ((now == null ? 0 : now.amount()) == amount) return;
        instance.removeModifier(ID);
        if (amount != 0) instance.addTransientModifier(new AttributeModifier(ID, amount, operation));
    }

    static final ArrayEye EYE = new ArrayEye() {
        @Override public void tick(ArrayBlockEntity array, ItemStack eye) {
            if (array.getLevel() instanceof ServerLevel level)
                for (ServerPlayer player : level.players()) if (array.covers(player.position())) INSIDE.merge(player.getUUID(), TreasureItem.quality(eye), Math::max);
        }
    };
}
