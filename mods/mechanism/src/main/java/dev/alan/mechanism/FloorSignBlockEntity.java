package dev.alan.mechanism;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The name of a storey, how high its floor is, and which doors open when the platform is there. */
public final class FloorSignBlockEntity extends BlockEntity {
    public static final int LONGEST_NAME = 20, MOST_OFF = 8;
    private String name = "";
    /** The floor, in blocks from the sign. */
    private int below = -2;
    private List<Integer> doors = List.of();

    public FloorSignBlockEntity(BlockPos pos, BlockState state) { super(MechanismsMod.SIGN_ENTITY, pos, state); }

    public String name() { return name; }
    /** The height of the topmost block one walks on here. */
    public int floor() { return worldPosition.getY() + below; }
    public List<Integer> doors() { return doors; }

    /** Looks for the floor beneath the sign. */
    void found() {
        for (int i = 1; i <= 5; i++) {
            BlockPos pos = worldPosition.below(i);
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
            below = -i;
            break;
        }
        changed();
    }

    void set(String name, int floor) {
        this.name = name;
        below = Math.clamp(floor - worldPosition.getY(), -MOST_OFF, MOST_OFF);
        changed();
    }

    boolean link(int mechanism) {
        doors = SwitchBlockEntity.flip(doors, mechanism);
        changed();
        return doors.contains(mechanism);
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("name", name);
        out.putInt("below", below);
        out.store("doors", SwitchBlock.LINKS, doors);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        name = in.getStringOr("name", "");
        below = in.getIntOr("below", -2);
        doors = in.read("doors", SwitchBlock.LINKS).orElse(List.of());
    }

    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
}
