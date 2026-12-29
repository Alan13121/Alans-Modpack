package dev.alan.mechanism;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** Blocks as they were when they were picked up, with everything inside them. Positions are those they have at home. */
public final class Cells {
    /**
     * @param data the block entity with all it holds; on the client only what can be seen of it
     * @param limit how far from home it has vanished into a wall, or 0 if it never does
     */
    public record Cell(BlockPos pos, BlockState state, @Nullable CompoundTag data, int limit) {
        public boolean hidden(double offset) { return limit > 0 && offset >= limit; }

        static Cell take(Level level, BlockPos home, BlockPos at, int limit) {
            BlockState state = level.getBlockState(at);
            BlockEntity inside = state.hasBlockEntity() ? level.getBlockEntity(at) : null;
            return new Cell(home.immutable(), state, inside == null ? null : inside.saveWithFullMetadata(level.registryAccess()), limit);
        }
    }

    public final List<Cell> all;
    public final AABB bounds;
    private final Long2IntOpenHashMap index = new Long2IntOpenHashMap();

    public Cells(List<Cell> all) {
        if (all.isEmpty()) throw new IllegalArgumentException("no blocks");
        this.all = List.copyOf(all);
        index.defaultReturnValue(-1);
        AABB box = null;
        for (int i = 0; i < all.size(); i++) {
            var pos = all.get(i).pos;
            index.put(pos.asLong(), i);
            box = box == null ? new AABB(pos) : box.minmax(new AABB(pos));
        }
        bounds = box;
    }

    public int indexOf(long pos) { return index.get(pos); }
    public boolean has(BlockPos pos) { return index.containsKey(pos.asLong()); }
    public BlockState state(BlockPos pos) {
        int i = index.get(pos.asLong());
        return i < 0 ? Blocks.AIR.defaultBlockState() : all.get(i).state;
    }

    /** Whether another block hides this side. */
    public boolean covered(BlockPos pos, Direction side) { return state(pos.relative(side)).isSolidRender(); }

    /** Those that are blocks in the world at this distance from home, or those that are not. */
    List<Cell> hidden(int offset, boolean hidden) { return all.stream().filter(cell -> cell.hidden(offset) == hidden).toList(); }

    // --- on disk

    public CompoundTag save() {
        var tag = new CompoundTag();
        var palette = new ListTag();
        var known = new HashMap<BlockState, Integer>();
        var data = new ListTag();
        var cells = new int[all.size() * 5];
        for (int i = 0; i < all.size(); i++) {
            Cell cell = all.get(i);
            Integer state = known.get(cell.state);
            if (state == null) {
                known.put(cell.state, state = known.size());
                palette.add(NbtUtils.writeBlockState(cell.state));
            }
            cells[i * 5] = cell.pos.getX();
            cells[i * 5 + 1] = cell.pos.getY();
            cells[i * 5 + 2] = cell.pos.getZ();
            cells[i * 5 + 3] = state;
            cells[i * 5 + 4] = cell.limit;
            if (cell.data != null) {
                var entry = new CompoundTag();
                entry.putInt("cell", i);
                entry.put("data", cell.data);
                data.add(entry);
            }
        }
        tag.put("palette", palette);
        tag.putIntArray("cells", cells);
        tag.put("data", data);
        return tag;
    }

    public static Cells load(CompoundTag tag, HolderGetter<Block> blocks) {
        var palette = tag.getListOrEmpty("palette");
        var states = new BlockState[palette.size()];
        for (int i = 0; i < states.length; i++) states[i] = NbtUtils.readBlockState(blocks, palette.getCompoundOrEmpty(i));
        int[] cells = tag.getIntArray("cells").orElseThrow();
        var data = new CompoundTag[cells.length / 5];
        var list = tag.getListOrEmpty("data");
        for (int i = 0; i < list.size(); i++) {
            var entry = list.getCompoundOrEmpty(i);
            data[entry.getIntOr("cell", 0)] = entry.getCompoundOrEmpty("data");
        }
        var all = new ArrayList<Cell>();
        for (int i = 0; i < data.length; i++) all.add(new Cell(new BlockPos(cells[i * 5], cells[i * 5 + 1], cells[i * 5 + 2]), states[cells[i * 5 + 3]], data[i], cells[i * 5 + 4]));
        return new Cells(all);
    }

    // --- to the client

    /** What is inside chests stays on the server; only what they show is sent. */
    public static Cells visible(Cells cells, HolderLookup.Provider registries) {
        var all = new ArrayList<Cell>(cells.all.size());
        for (Cell cell : cells.all) {
            CompoundTag shown = null;
            if (cell.data != null) {
                BlockEntity inside = BlockEntity.loadStatic(cell.pos, cell.state, cell.data, registries);
                if (inside != null) {
                    shown = inside.getUpdateTag(registries);
                    cell.data.getString("id").ifPresent(shownId(shown));
                }
            }
            all.add(new Cell(cell.pos, cell.state, shown, cell.limit));
        }
        return new Cells(all);
    }

    private static java.util.function.Consumer<String> shownId(CompoundTag tag) { return id -> tag.putString("id", id); }

    public void write(RegistryFriendlyByteBuf out) {
        out.writeVarInt(all.size());
        for (Cell cell : all) {
            out.writeBlockPos(cell.pos);
            out.writeVarInt(Block.getId(cell.state));
            out.writeNbt(cell.data);
            out.writeVarInt(cell.limit);
        }
    }

    public static Cells read(RegistryFriendlyByteBuf in) {
        int size = in.readVarInt();
        var all = new ArrayList<Cell>();
        for (int i = 0; i < size; i++) all.add(new Cell(in.readBlockPos(), Block.stateById(in.readVarInt()), in.readNbt(), in.readVarInt()));
        return new Cells(all);
    }
}
