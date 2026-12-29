package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** What a switch looks like, which mechanisms it is connected to, and what it does. It takes all of that along when it is moved. */
public final class SwitchBlockEntity extends BlockEntity {
    private @Nullable BlockState look;
    private List<Integer> links = List.of();
    private Sequence sequence = Sequence.NONE;
    private UUID key = UUID.randomUUID();
    /** Whether the sequence has run through, so that the next press takes it back. */
    private boolean through;

    public SwitchBlockEntity(BlockPos pos, BlockState state) { super(MechanismsMod.SWITCH_ENTITY, pos, state); }

    public @Nullable BlockState look() { return look; }
    public List<Integer> links() { return links; }
    public Sequence sequence() { return sequence; }
    UUID key() { return key; }
    boolean through() { return through; }

    void look(@Nullable BlockState look) {
        this.look = look;
        changed();
    }

    /** Connects a mechanism, or takes it off again. @return whether it is connected now */
    boolean link(int mechanism) {
        links = flip(links, mechanism);
        changed();
        return links.contains(mechanism);
    }

    static List<Integer> flip(List<Integer> links, int mechanism) {
        var all = new ArrayList<>(links);
        if (!all.remove((Integer) mechanism)) all.add(mechanism);
        return List.copyOf(all);
    }

    void sequence(Sequence sequence) {
        this.sequence = sequence;
        through = false;
        changed();
    }

    void through(boolean through) {
        this.through = through;
        setChanged();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override public @Nullable Object getRenderData() { return look; }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.storeNullable("look", BlockState.CODEC, look);
        out.store("links", SwitchBlock.LINKS, links);
        out.store("sequence", Sequence.CODEC, sequence);
        out.store("key", UUIDUtil.CODEC, key);
        out.putBoolean("through", through);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        BlockState before = look;
        look = in.read("look", BlockState.CODEC).orElse(null);
        links = in.read("links", SwitchBlock.LINKS).orElse(List.of());
        sequence = in.read("sequence", Sequence.CODEC).orElse(Sequence.NONE);
        key = in.read("key", UUIDUtil.CODEC).orElseGet(UUID::randomUUID);
        through = in.getBooleanOr("through", false);
        // Its picture is part of the chunk's.
        if (level != null && level.isClientSide() && before != look) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE | Block.UPDATE_ALL);
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
}
