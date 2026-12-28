package dev.alan.cultivation.spell;

import dev.alan.cultivation.CultivationMod;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Law of Heaven and Earth: four times as tall, with spells to match. The modifiers are never saved. */
public final class GiantForm {
    private static final Identifier ID = CultivationMod.id("giant");
    static final double HEIGHT = 4;
    /** How much larger and stronger a giant's spells are. */
    static final float SIZE = 2, POWER = 1.5f;

    /** Added to the walking speed: legs four times as long should not feel slow. */
    private static final double QUICK = 2;
    /** The part of it that widens the view; with all of it the picture would be stretched even at rest. */
    private static final double SEEN = 0.5;
    /** What the walking speed counts for in the width of the view. */
    public static final double VIEW = (1 + SEEN) / (1 + QUICK);

    private record Change(Holder<Attribute> attribute, double amount, Operation operation) {}

    private static final List<Change> CHANGES = List.of(
        new Change(Attributes.SCALE, HEIGHT - 1, Operation.ADD_VALUE),
        new Change(Attributes.STEP_HEIGHT, 2.4, Operation.ADD_VALUE),
        new Change(Attributes.JUMP_STRENGTH, 0.4, Operation.ADD_VALUE),
        new Change(Attributes.SAFE_FALL_DISTANCE, 12, Operation.ADD_VALUE),
        new Change(Attributes.BLOCK_INTERACTION_RANGE, 6, Operation.ADD_VALUE),
        new Change(Attributes.ENTITY_INTERACTION_RANGE, 6, Operation.ADD_VALUE),
        new Change(Attributes.MOVEMENT_SPEED, QUICK, Operation.ADD_MULTIPLIED_BASE),
        new Change(Attributes.ATTACK_DAMAGE, 0.5, Operation.ADD_MULTIPLIED_TOTAL));
    private GiantForm() {}

    /** Also on the client, which is told of every change. */
    public static boolean active(Player player) { return player.getAttribute(Attributes.SCALE).hasModifier(ID); }

    static void toggle(ServerPlayer player) {
        if (active(player)) {
            end(player);
            return;
        }
        var box = player.getBoundingBox();
        double grow = (HEIGHT - 1) * box.getXsize() / 2;
        var giant = new net.minecraft.world.phys.AABB(box.minX - grow, box.minY + 1.1, box.minZ - grow, box.maxX + grow, box.minY + box.getYsize() * HEIGHT, box.maxZ + grow);
        if (!player.level().noCollision(player, giant)) {
            player.sendOverlayMessage(Component.translatable("cultivation.message.no_room"));
            return;
        }
        for (Change change : CHANGES)
            player.getAttribute(change.attribute).addOrUpdateTransientModifier(new AttributeModifier(ID, change.amount, change.operation));
    }

    static void end(ServerPlayer player) {
        for (Change change : CHANGES) player.getAttribute(change.attribute).removeModifier(ID);
    }
}
