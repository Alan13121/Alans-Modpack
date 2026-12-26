package dev.alan.cultivation.secret;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Remembers which realm lies behind a gate. Everything else about the realm is kept in {@link RealmStore}. */
public final class GateCoreBlockEntity extends BlockEntity {
    private int realm = -1;

    public GateCoreBlockEntity(BlockPos pos, BlockState state) { super(SecretContent.CORE_ENTITY, pos, state); }

    /** The number of the realm, or -1 for a gate that has never been opened. */
    public int realm() { return realm; }

    void setRealm(int realm) {
        this.realm = realm;
        setChanged();
    }

    BlockPos base() { return worldPosition.below(GateShape.CORE); }
    Direction facing() { return getBlockState().getValue(GateCoreBlock.FACING); }
    SecretRealm.Gate gate() { return new SecretRealm.Gate(GlobalPos.of(level.dimension(), base()), facing()); }

    /** The core is gone, and the whole gate goes with it. */
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!(level instanceof ServerLevel server)) return;
        GateShape.remove(server, base(), state.getValue(GateCoreBlock.FACING));
        SecretRealms.unhinge(server, realm, base());
    }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("realm", realm);
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        realm = input.getIntOr("realm", -1);
    }
}
