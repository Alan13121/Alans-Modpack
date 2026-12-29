package dev.alan.mechanism;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

/** A puppet that is folded up. */
public final class PuppetItem extends Item {
    public PuppetItem(Properties properties) { super(properties); }

    /** A puppet can carry boxes, so it does not go into any. */
    @Override public boolean canFitInsideContainerItems() { return false; }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player != null && !player.mayBuild()) return InteractionResult.FAIL;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos clicked = context.getClickedPos(), next = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty() ? clicked : clicked.relative(context.getClickedFace());
        BlockPos place = Footing.best(level, next.offset(-1, -2, -1), next.offset(1, 1, 1), pos -> pos.distSqr(next));
        if (place == null) {
            if (player != null) player.sendOverlayMessage(Component.translatable("mechanism.puppet.no_room"));
            return InteractionResult.FAIL;
        }
        ItemStack stack = context.getItemInHand();
        Puppet puppet = Puppets.unfold(level, place, context.getRotation() + 180, stack);
        if (puppet == null) return InteractionResult.FAIL;
        // In creative mode as well: it may have things in its pack, and there must not be two of them. The game gives this stack its old count back there, so the hand has to let go of it.
        if (player == null) stack.shrink(1);
        else player.setItemInHand(context.getHand(), ItemStack.EMPTY);
        level.playSound(null, place, SoundEvents.BAMBOO_WOOD_PLACE, SoundSource.NEUTRAL, 0.8f, 1.2f);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override @SuppressWarnings("deprecation") public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        var packed = stack.getOrDefault(MechanismsMod.PACKED, Packed.PLAIN);
        lines.accept(Component.translatable("mechanism.puppet.parts", Puppets.name(packed.look().body()), Puppets.name(packed.look().craft()), Puppets.name(packed.look().jade())).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("mechanism.puppet.pack", packed.used(), packed.look().body().pack).withStyle(ChatFormatting.GRAY));
    }
}
