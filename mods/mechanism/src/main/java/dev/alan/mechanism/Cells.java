package dev.alan.mechanism;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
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
import net.minecraft.world.level.ChunkPos;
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
     * @param most how far from home it stops while others go on, as a step of stairs; 0 if it goes all the way
     */
    public record Cell(BlockPos pos, BlockState state, @Nullable CompoundTag data, int limit, int most) {
        public boolean hidden(double offset) { return limit > 0 && reach(offset) >= limit; }
        /** How far it is from home itself when the whole is this far. */
        public double reach(double offset) { return most > 0 ? Math.min(offset, most) : offset; }
        BlockPos at(Direction way, int offset) { return pos.relative(way, most > 0 ? Math.min(offset, most) : offset); }

        static Cell take(Level level, BlockPos home, BlockPos at, int limit, int most) {
            BlockState state = level.getBlockState(at);
            BlockEntity inside = state.hasBlockEntity() ? level.getBlockEntity(at) : null;
            return new Cell(home.immutable(), state, inside == null ? null : inside.saveWithFullMetadata(level.registryAccess()), limit, most);
        }
    }

    public final List<Cell> all;
    public final AABB bounds;
    private final Long2IntOpenHashMap index = new Long2IntOpenHashMap();
    private static final int[] ALL_THE_WAY = {0};
    /** For stairs, where the blocks above and below each other stop; what hangs on a step may be under another one. */
    private final Long2ObjectOpenHashMap<int[]> steps = new Long2ObjectOpenHashMap<>();

    public Cells(List<Cell> all) {
        if (all.isEmpty()) throw new IllegalArgumentException("no blocks");
        this.all = List.copyOf(all);
        index.defaultReturnValue(-1);
        AABB box = null;
        for (int i = 0; i < all.size(); i++) {
            var pos = all.get(i).pos;
            index.put(pos.asLong(), i);
            box = box == null ? new AABB(pos) : box.minmax(new AABB(pos));
            int most = all.get(i).most;
            if (most == 0) continue;
            long column = ChunkPos.pack(pos.getX(), pos.getZ());
            int[] there = steps.get(column);
            if (there == null) steps.put(column, new int[] {most});
            else if (Arrays.stream(there).noneMatch(each -> each == most)) {
                there = Arrays.copyOf(there, there.length + 1);
                there[there.length - 1] = most;
                steps.put(column, there);
            }
        }
        bounds = box;
    }

    public int indexOf(long pos) { return index.get(pos); }

    /** Whether not all of them go the same distance. */
    public boolean stepped() { return !steps.isEmpty(); }
    /** Where the blocks of a column stop. */
    int[] steps(int x, int z) { return steps.isEmpty() ? ALL_THE_WAY : steps.getOrDefault(ChunkPos.pack(x, z), ALL_THE_WAY); }
    /** All the room they take at this distance from home. */
    public AABB bounds(Direction way, double offset) {
        AABB there = bounds.move(way.getStepX() * offset, way.getStepY() * offset, way.getStepZ() * offset);
        return stepped() ? there.minmax(bounds) : there;
    }

    /** What is next to a block and stays next to it. */
    public BlockState beside(Cell cell, Direction side) { return with(cell, cell.pos.relative(side)); }
    /** What is there, if it goes as far as this block does. */
    public BlockState with(Cell cell, BlockPos pos) {
        int i = index.get(pos.asLong());
        return i < 0 || all.get(i).most != cell.most ? Blocks.AIR.defaultBlockState() : all.get(i).state;
    }
    boolean has(Cell cell, Direction side) {
        int i = index.get(cell.pos.relative(side).asLong());
        return i >= 0 && all.get(i).most == cell.most;
    }

    /** Whether another block hides this side. */
    public boolean covered(Cell cell, Direction side) { return beside(cell, side).isSolidRender(); }

    /** Those that are blocks in the world at this distance from home, or those that are not. */
    List<Cell> hidden(int offset, boolean hidden) { return all.stream().filter(cell -> cell.hidden(offset) == hidden).toList(); }

    // --- on disk

    /** Numbers for each block; before there were stairs it was one less. */
    private static final int NUMBERS = 6;

    public CompoundTag save() {
        var tag = new CompoundTag();
        var palette = new ListTag();
        var known = new HashMap<BlockState, Integer>();
        var data = new ListTag();
        var cells = new int[all.size() * NUMBERS];
        for (int i = 0; i < all.size(); i++) {
            Cell cell = all.get(i);
            Integer state = known.get(cell.state);
            if (state == null) {
                known.put(cell.state, state = known.size());
                palette.add(NbtUtils.writeBlockState(cell.state));
            }
            cells[i * NUMBERS] = cell.pos.getX();
            cells[i * NUMBERS + 1] = cell.pos.getY();
            cells[i * NUMBERS + 2] = cell.pos.getZ();
            cells[i * NUMBERS + 3] = state;
            cells[i * NUMBERS + 4] = cell.limit;
            cells[i * NUMBERS + 5] = cell.most;
            if (cell.data != null) {
                var entry = new CompoundTag();
                entry.putInt("cell", i);
                entry.put("data", cell.data);
                data.add(entry);
            }
        }
        tag.put("palette", palette);
        tag.putIntArray("cells", cells);
        tag.putInt("numbers", NUMBERS);
        tag.put("data", data);
        return tag;
    }

    public static Cells load(CompoundTag tag, HolderGetter<Block> blocks) {
        var palette = tag.getListOrEmpty("palette");
        var states = new BlockState[palette.size()];
        for (int i = 0; i < states.length; i++) states[i] = NbtUtils.readBlockState(blocks, palette.getCompoundOrEmpty(i));
        int[] cells = tag.getIntArray("cells").orElseThrow();
        int numbers = tag.getIntOr("numbers", 5);
        var data = new CompoundTag[cells.length / numbers];
        var list = tag.getListOrEmpty("data");
        for (int i = 0; i < list.size(); i++) {
            var entry = list.getCompoundOrEmpty(i);
            data[entry.getIntOr("cell", 0)] = entry.getCompoundOrEmpty("data");
        }
        var all = new ArrayList<Cell>();
        for (int i = 0; i < data.length; i++) {
            int at = i * numbers;
            all.add(new Cell(new BlockPos(cells[at], cells[at + 1], cells[at + 2]), states[cells[at + 3]], data[i], cells[at + 4], numbers > 5 ? cells[at + 5] : 0));
        }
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
            all.add(new Cell(cell.pos, cell.state, shown, cell.limit, cell.most));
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
            out.writeVarInt(cell.most);
        }
    }

    public static Cells read(RegistryFriendlyByteBuf in) {
        int size = in.readVarInt();
        var all = new ArrayList<Cell>();
        for (int i = 0; i < size; i++) all.add(new Cell(in.readBlockPos(), Block.stateById(in.readVarInt()), in.readNbt(), in.readVarInt(), in.readVarInt()));
        return new Cells(all);
    }
}
