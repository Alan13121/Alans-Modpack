package dev.alan.cultivation.demon;

import dev.alan.cultivation.CultivationMod;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;

/** The heavenly demon walks: twice as tall, horned and winged for half a minute. Borrowed moves have their full power back. Never saved. */
final class DemonForm {
    static final int TICKS = 600;
    static final double HEIGHT = 2;
    private static final Identifier ID = CultivationMod.id("heavenly_demon");

    private record Change(Holder<Attribute> attribute, double amount, Operation operation) {}

    private static final List<Change> CHANGES = List.of(
        new Change(Attributes.SCALE, HEIGHT - 1, Operation.ADD_VALUE),
        new Change(Attributes.STEP_HEIGHT, 0.5, Operation.ADD_VALUE),
        new Change(Attributes.JUMP_STRENGTH, 0.25, Operation.ADD_VALUE),
        new Change(Attributes.SAFE_FALL_DISTANCE, 12, Operation.ADD_VALUE),
        new Change(Attributes.BLOCK_INTERACTION_RANGE, 2, Operation.ADD_VALUE),
        new Change(Attributes.ENTITY_INTERACTION_RANGE, 2, Operation.ADD_VALUE),
        new Change(Attributes.ARMOR, 10, Operation.ADD_VALUE),
        new Change(Attributes.MOVEMENT_SPEED, 0.4, Operation.ADD_MULTIPLIED_BASE),
        new Change(Attributes.ATTACK_DAMAGE, 0.5, Operation.ADD_MULTIPLIED_TOTAL));
    /** Player to the server tick at which it is over. */
    private static final Map<UUID, Integer> ENDS = new HashMap<>();
    private DemonForm() {}

    static void clear() { ENDS.clear(); }

    static boolean active(ServerPlayer player) { return ENDS.containsKey(player.getUUID()); }

    /** @return whether the form was taken on */
    static boolean start(ServerPlayer player) {
        var box = player.getBoundingBox();
        double grow = (HEIGHT - 1) * box.getXsize() / 2;
        if (!player.level().noCollision(player, new AABB(box.minX - grow, box.minY + 0.6, box.minZ - grow, box.maxX + grow, box.minY + box.getYsize() * HEIGHT, box.maxZ + grow))) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.no_room"));
            return false;
        }
        for (Change change : CHANGES) player.getAttribute(change.attribute).addOrUpdateTransientModifier(new AttributeModifier(ID, change.amount, change.operation));
        ENDS.put(player.getUUID(), player.level().getServer().getTickCount() + TICKS);
        player.setAttached(DemonContent.FORM, true);
        var level = player.level();
        level.sendParticles(new DustParticleOptions(0xB00018, 3f), player.getX(), player.getY() + 1.8, player.getZ(), 160, 1.2, 1.8, 1.2, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 1, player.getZ(), 80, 1, 1.2, 1, 0.06);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.8f, 0.6f);
        return true;
    }

    static void end(ServerPlayer player) {
        ENDS.remove(player.getUUID());
        player.removeAttached(DemonContent.FORM);
        for (Change change : CHANGES) player.getAttribute(change.attribute).removeModifier(ID);
    }

    /** @return true when it ended in this very tick */
    static boolean tick(ServerPlayer player) {
        Integer until = ENDS.get(player.getUUID());
        if (until == null) return false;
        int left = until - player.level().getServer().getTickCount();
        if (left <= 0) {
            end(player);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 0.8f, 0.6f);
            return true;
        }
        if (left % 2 == 0) player.level().sendParticles(new DustParticleOptions(0xC01020, 1.6f), player.getX(), player.getY() + 1.4, player.getZ(), 3, 1.1, 1, 1.1, 0);
        if (left % 4 == 0) player.level().sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 0.3, player.getZ(), 2, 0.6, 0.2, 0.6, 0.02);
        return false;
    }
}
