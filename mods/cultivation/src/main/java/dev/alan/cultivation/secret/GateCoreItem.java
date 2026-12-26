package dev.alan.cultivation.secret;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/** Placing the core on the ground raises the whole gate above it. */
public final class GateCoreItem extends BlockItem {
    public GateCoreItem(Block block, Item.Properties properties) { super(block, properties); }

    @Override public InteractionResult place(BlockPlaceContext context) {
        if (!context.canPlace()) return InteractionResult.FAIL;
        BlockPos base = context.getClickedPos();
        Direction facing = context.getHorizontalDirection();
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        var player = context.getPlayer();
        if (SecretRealms.in(level)) return refuse(player, Component.translatable("cultivation.gate.not_here"));
        if (!GateShape.fits(level, base, facing)) return refuse(player, Component.translatable("cultivation.gate.no_room", GateShape.WIDTH, GateShape.HEIGHT, GateShape.DEPTH));
        ItemStack stack = context.getItemInHand();
        raise(level, base, facing, stack.get(SecretContent.BOND));
        level.playSound(null, base, SoundEvents.RAVAGER_STUNNED, SoundSource.BLOCKS, 1, 0.5f);
        level.playSound(null, base, SoundEvents.DEEPSLATE_BRICKS_PLACE, SoundSource.BLOCKS, 1.5f, 0.7f);
        // Nobody is left standing inside a step.
        if (player != null && !level.noCollision(player)) player.teleportTo(player.getX(), base.getY() + 1, player.getZ());
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult refuse(net.minecraft.world.entity.player.@org.jspecify.annotations.Nullable Player player, Component why) {
        if (player instanceof ServerPlayer server) {
            server.sendOverlayMessage(why);
            // The client believed it was gone.
            server.inventoryMenu.sendAllDataToRemote();
        }
        return InteractionResult.FAIL;
    }

    /** Puts up a gate with its core; with a bond it leads where it led before. */
    static GateCoreBlockEntity raise(ServerLevel level, BlockPos base, Direction facing, @org.jspecify.annotations.Nullable GateBond bond) {
        GateShape.build(level, base, facing, pos -> true);
        level.setBlock(GateShape.core(base), SecretContent.GATE_CORE.defaultBlockState().setValue(GateCoreBlock.FACING, facing), GateShape.FLAGS);
        var core = (GateCoreBlockEntity) level.getBlockEntity(GateShape.core(base));
        if (bond != null) SecretRealms.hang(level, core, bond.realm());
        return core;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, lines, flag);
        var bond = stack.get(SecretContent.BOND);
        lines.accept((bond == null ? Component.translatable("cultivation.gate.unopened") : SecretRealms.name(bond.element(), bond.grade())).withStyle(bond == null ? ChatFormatting.GRAY : ChatFormatting.GOLD));
        lines.accept(Component.translatable("cultivation.gate.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
