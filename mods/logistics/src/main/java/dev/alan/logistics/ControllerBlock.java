package dev.alan.logistics;

import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The brain of a warehouse network. Exactly one per network; right-click reports the network's state. */
public final class ControllerBlock extends NodeEntityBlock {
    public ControllerBlock(Properties properties) { super(properties); }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            Warehouse network = Warehouse.at(level, pos);
            long[] items = {0};
            network.forEach((key, count) -> items[0] += count);
            player.sendOverlayMessage(switch (network.status) {
                case OK -> Component.translatable("logistics.controller.ok", network.typeCount(), items[0]);
                case MULTIPLE_CONTROLLERS -> Component.translatable("logistics.status.multiple");
                case MULTIPLE_CHANNELS -> Component.translatable("logistics.status.channels");
                case MULTIPLE_LOADERS -> Component.translatable("logistics.status.loaders");
                case NO_CONTROLLER -> Component.translatable("logistics.status.none");
            });
        }
        return InteractionResult.SUCCESS;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ControllerBlockEntity(pos, state); }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (by instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof ControllerBlockEntity controller) controller.setOwner(player.getUUID());
    }
}
