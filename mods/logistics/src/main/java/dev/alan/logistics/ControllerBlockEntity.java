package dev.alan.logistics;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Remembers who built the warehouse, so that the map can show them where it is. */
public final class ControllerBlockEntity extends BlockEntity {
    private @Nullable UUID owner;

    public ControllerBlockEntity(BlockPos pos, BlockState state) { super(LogisticsMod.CONTROLLER_ENTITY, pos, state); }

    /** Who put it there; null when that was no player. */
    public @Nullable UUID owner() { return owner; }

    public void setOwner(UUID owner) {
        this.owner = owner;
        setChanged();
    }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("owner", UUIDUtil.CODEC, owner);
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
    }
}
