package dev.alan.mechanism;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * A building on paper: blocks as they are when they are new, and of what is in them only the words on signs and the patterns of banners.
 * It never changes, so that any number of scrolls can speak of the same one.
 */
public final class Blueprint {
    public static final int MOST_SIDE = Order.MOST_SIDE, LONGEST_NAME = 32;
    /** What it may hold at most when it is unpacked. */
    static final long MOST_BYTES = 64L << 20;
    private static final int LONGEST_LINE = 256, MOST_NOTES = 8192;

    public final Vec3i size;
    /** The first one is air. */
    public final List<BlockState> palette;
    private final short[] cells;
    /** Signs and banners. */
    private final Map<Integer, CompoundTag> notes;
    public final int blocks;

    /** @param cells is kept, not copied */
    Blueprint(Vec3i size, List<BlockState> palette, short[] cells, Map<Integer, CompoundTag> notes) {
        this.size = size;
        this.palette = List.copyOf(palette);
        this.cells = cells;
        this.notes = Map.copyOf(notes);
        int blocks = 0;
        for (int i = 0; i < cells.length; i++) {
            BlockState state = state(i);
            // Half a door is none.
            Direction way = Materials.other(state);
            if (way != null && !joined(i, state, way)) cells[i] = 0;
            if (cells[i] != 0 && !state.isAir() && !Materials.second(state)) blocks++;
        }
        this.blocks = blocks;
    }

    private boolean joined(int index, BlockState state, Direction way) {
        int x = index % size.getX() + way.getStepX(), z = index / size.getX() % size.getZ() + way.getStepZ(), y = index / size.getX() / size.getZ() + way.getStepY();
        if (x < 0 || y < 0 || z < 0 || x >= size.getX() || y >= size.getY() || z >= size.getZ()) return false;
        BlockState there = state(index(x, y, z));
        return there.is(state.getBlock()) && Materials.other(there) == way.getOpposite() && Materials.second(there) != Materials.second(state);
    }

    public int index(int x, int y, int z) { return (y * size.getZ() + z) * size.getX() + x; }
    public int cells() { return cells.length; }
    public int kind(int index) { return cells[index] & 0xFFFF; }
    public BlockState state(int index) { return palette.get(kind(index)); }
    @Nullable CompoundTag note(int index) { return notes.get(index); }

    /** Whether something else stands where a block should be. */
    public static boolean blocked(BlockState wanted, BlockState there) { return !wanted.isAir() && !there.isAir() && !there.canBeReplaced() && !Materials.same(wanted, there); }

    static boolean fits(Vec3i size) { return size.getX() >= 1 && size.getY() >= 1 && size.getZ() >= 1 && size.getX() <= MOST_SIDE && size.getY() <= MOST_SIDE && size.getZ() <= MOST_SIDE; }

    // --- words and patterns

    /** What may be kept of what is in a block; null if there is nothing. */
    static @Nullable CompoundTag note(BlockEntity entity, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        var tag = new CompoundTag();
        if (entity instanceof SignBlockEntity sign) {
            for (var slot : SignTextSlot.values()) if (!plain(sign.getText(slot)).equals(SignText.EMPTY)) tag.store(slot.name(), SignText.CODEC, ops, plain(sign.getText(slot)));
        } else if (entity instanceof BannerBlockEntity banner && !banner.getPatterns().equals(BannerPatternLayers.EMPTY)) tag.store("patterns", BannerPatternLayers.CODEC, ops, banner.getPatterns());
        return tag.isEmpty() ? null : tag;
    }

    /** Only the words: a sign could also run commands. */
    private static SignText plain(SignText text) {
        var lines = text.getMessages(false).stream().<Component>map(line -> {
            String words = line.getString();
            return Component.literal(words.length() > LONGEST_LINE ? words.substring(0, LONGEST_LINE) : words);
        }).toList();
        return lines.stream().allMatch(line -> line.getString().isEmpty()) ? SignText.EMPTY : new SignText(lines, lines, text.getColor(), text.hasGlowingText());
    }

    static void apply(CompoundTag note, BlockEntity entity, HolderLookup.Provider registries) {
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        if (entity instanceof SignBlockEntity sign) {
            for (var slot : SignTextSlot.values()) note.read(slot.name(), SignText.CODEC, ops).ifPresent(text -> sign.setText(plain(text), slot));
        } else if (entity instanceof BannerBlockEntity banner) note.read("patterns", BannerPatternLayers.CODEC, ops).ifPresent(patterns -> {
            var stack = new net.minecraft.world.item.ItemStack(banner.getBlockState().getBlock());
            stack.set(net.minecraft.core.component.DataComponents.BANNER_PATTERNS, new BannerPatternLayers(patterns.layers().subList(0, Math.min(patterns.layers().size(), BannerBlockEntity.MAX_PATTERNS))));
            banner.applyComponentsFromItemStack(stack);
        });
    }

    // --- on disk and on the way to the client

    /** @param notes whether signs and banners go along */
    CompoundTag write(boolean notes) {
        var tag = new CompoundTag();
        tag.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
        tag.store("size", Vec3i.CODEC, size);
        tag.store("palette", BlockState.CODEC.listOf(), palette);
        // How often the same one comes in a row, and which it is.
        var out = new ByteArrayOutputStream(1 << 14);
        for (int i = 0; i < cells.length; ) {
            int from = i;
            while (i < cells.length && cells[i] == cells[from]) i++;
            number(out, i - from);
            number(out, kind(from));
        }
        tag.putByteArray("cells", out.toByteArray());
        if (notes && !this.notes.isEmpty()) {
            var list = new ListTag();
            this.notes.forEach((at, note) -> {
                var one = new CompoundTag();
                one.putInt("at", at);
                one.put("note", note);
                list.add(one);
            });
            tag.put("notes", list);
        }
        return tag;
    }

    /** Takes nothing for granted. @throws IllegalArgumentException if it is no blueprint */
    static Blueprint read(CompoundTag tag) {
        Vec3i size = tag.read("size", Vec3i.CODEC).orElseThrow(() -> new IllegalArgumentException("no size"));
        if (!fits(size)) throw new IllegalArgumentException("size " + size);
        var palette = new ArrayList<BlockState>();
        // A block of a mod that is gone becomes air.
        for (var one : tag.getListOrEmpty("palette")) palette.add(Materials.tidy(BlockState.CODEC.parse(NbtOps.INSTANCE, one).result().orElse(Blocks.AIR.defaultBlockState())));
        if (palette.isEmpty() || !palette.getFirst().isAir() || palette.size() > 1 << 16) throw new IllegalArgumentException("palette");
        var cells = new short[size.getX() * size.getY() * size.getZ()];
        byte[] in = tag.getByteArray("cells").orElse(new byte[0]);
        int[] at = {0};
        int filled = 0;
        while (filled < cells.length) {
            int count = number(in, at), kind = number(in, at);
            if (count < 1 || count > cells.length - filled || kind >= palette.size()) throw new IllegalArgumentException("cells");
            Arrays.fill(cells, filled, filled += count, (short) kind);
        }
        var notes = new HashMap<Integer, CompoundTag>();
        for (var one : tag.getListOrEmpty("notes")) if (one instanceof CompoundTag note && notes.size() < MOST_NOTES) {
            int place = note.getIntOr("at", -1);
            if (place >= 0 && place < cells.length) notes.put(place, note.getCompoundOrEmpty("note"));
        }
        return new Blueprint(size, palette, cells, notes);
    }

    byte[] pack() {
        try {
            var out = new ByteArrayOutputStream(1 << 16);
            NbtIo.writeCompressed(write(false), out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** On the client. */
    public static Blueprint unpack(byte[] bytes) {
        try {
            return read(NbtIo.readCompressed(new ByteArrayInputStream(bytes), NbtAccounter.create(MOST_BYTES)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void number(ByteArrayOutputStream out, int number) {
        for (; number >= 128; number >>>= 7) out.write(number & 127 | 128);
        out.write(number);
    }

    private static int number(byte[] in, int[] at) {
        int number = 0;
        for (int shift = 0; shift < 28; shift += 7) {
            if (at[0] >= in.length) throw new IllegalArgumentException("cells end too soon");
            byte next = in[at[0]++];
            number |= (next & 127) << shift;
            if (next >= 0) return number;
        }
        throw new IllegalArgumentException("number");
    }

    /** Puts one together, block by block. */
    static final class Sketch {
        private final Vec3i size;
        private final List<BlockState> palette = new ArrayList<>(List.of(Blocks.AIR.defaultBlockState()));
        private final Map<BlockState, Integer> kinds = new java.util.IdentityHashMap<>();
        private final short[] cells;
        private final Map<Integer, CompoundTag> notes = new HashMap<>();
        private int next;

        Sketch(Vec3i size) {
            this.size = size;
            cells = new short[size.getX() * size.getY() * size.getZ()];
        }

        boolean full() { return next == cells.length; }
        /** Where the next one is, from the corner. */
        BlockPos next() { return new BlockPos(next % size.getX(), next / size.getX() / size.getZ(), next / size.getX() % size.getZ()); }

        void add(BlockState there, @Nullable CompoundTag note) {
            Integer kind = kinds.get(there);
            if (kind == null) {
                BlockState tidy = Materials.tidy(there);
                int known = palette.indexOf(tidy);
                kind = known >= 0 ? known : palette.size() < 1 << 16 ? palette.size() : 0;
                if (kind == palette.size()) palette.add(tidy);
                kinds.put(there, kind);
            }
            if (note != null && kind != 0) notes.put(next, note);
            cells[next++] = (short) (int) kind;
        }

        Blueprint finish() { return new Blueprint(size, palette, cells, notes); }
    }
}
