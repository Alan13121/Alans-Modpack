package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;

/**
 * What is on its way, in a file of its own that is on the disk before the first block is taken away. After a crash all of it is put where it was going.
 * Chunks are saved at any time and each on its own, so every chunk notes in itself what has been taken from it and what has arrived.
 * That way nothing is lost, and nothing that had already arrived is put there a second time. A file is deleted once the chunks are saved as well.
 * Blocks that are inside walls are nowhere in the world; they have files of their own, one for each mechanism, written the moment they get there.
 */
final class Journal {
    /** @param arrived whether what comes to this chunk is there; otherwise only what leaves it is gone */
    record Mark(long move, boolean arrived) {
        static final Codec<Mark> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.LONG.fieldOf("move").forGetter(Mark::move), Codec.BOOL.fieldOf("arrived").forGetter(Mark::arrived)).apply(i, Mark::new));
    }
    private static final AttachmentType<List<Mark>> MARKS = AttachmentRegistry.createPersistent(MechanismsMod.id("moves"), Mark.CODEC.listOf());

    /** The moves that have a file, in order; the number says how many saves have begun since they arrived, or -1 on the way. */
    private final TreeMap<Long, Integer> open = new TreeMap<>();
    private final Path folder, keep;
    /** What was finished after a crash: players who were saved on the way still hang in the air there. */
    private record Finished(ServerLevel level, List<Group> groups, int from, int to) {}
    private final List<Finished> finished = new ArrayList<>();

    Journal(MinecraftServer server) {
        var root = server.getWorldPath(LevelResource.ROOT).resolve("mechanism");
        folder = root.resolve("moves");
        keep = root.resolve("kept");
    }

    /** Makes the class known to the game before a world is loaded. */
    static void register() {}

    long next() { return Math.max(System.currentTimeMillis() * 1000, open.isEmpty() ? 0 : open.lastKey() + 1); }
    private Path file(long id) { return folder.resolve(id + ".nbt"); }

    /** Returns once it is on the disk. */
    private static void write(Path file, CompoundTag tag) {
        try {
            Files.createDirectories(file.getParent());
            var bytes = new ByteArrayOutputStream(1 << 16);
            var out = new DataOutputStream(new BufferedOutputStream(bytes));
            NbtIo.write(tag, out);
            out.flush();
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (var channel = FileChannel.open(temporary, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                var buffer = ByteBuffer.wrap(bytes.toByteArray());
                while (buffer.hasRemaining()) channel.write(buffer);
                channel.force(false);
            }
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            // Without the file nothing may be taken away.
            throw new UncheckedIOException(e);
        }
    }

    /** @param mechanism as it is before the move; after a crash it may not have been saved yet */
    void write(long id, ServerLevel level, Mechanism mechanism, List<Group> groups, int from, int to) {
        var tag = Group.save(groups);
        tag.store("mechanism", Mechanism.CODEC, mechanism);
        tag.putInt("from", from);
        tag.putInt("to", to);
        write(file(id), tag);
        open.put(id, -1);
    }

    // --- what is inside walls

    private Path kept(int mechanism) { return keep.resolve(mechanism + ".nbt"); }

    List<Group> kept(MinecraftServer server, int mechanism) {
        try {
            CompoundTag tag = NbtIo.read(kept(mechanism));
            if (tag == null) throw new IOException("There is no file " + kept(mechanism));
            return Group.load(tag, server.registryAccess().lookupOrThrow(Registries.BLOCK));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Called once the blocks are there; until the chunks are saved, the file of the move says so as well. */
    void keep(int mechanism, List<Group> groups) {
        if (!groups.isEmpty()) write(kept(mechanism), Group.save(groups));
        else try {
            Files.deleteIfExists(kept(mechanism));
        } catch (IOException e) {
            MechanismsMod.LOG.warn("Could not delete {}", kept(mechanism), e);
        }
    }

    // --- what the chunks know

    private static Set<ChunkPos> chunks(List<Group> groups, int offset) {
        var chunks = new LinkedHashSet<ChunkPos>();
        for (Group group : groups) for (Cells.Cell cell : group.cells().all) if (!cell.hidden(offset)) chunks.add(ChunkPos.containing(cell.at(group.way(), offset)));
        return chunks;
    }

    void departed(ServerLevel level, long id, List<Group> groups, int from) { for (ChunkPos chunk : chunks(groups, from)) mark(level.getChunk(chunk.x(), chunk.z()), id, false); }

    void arrived(ServerLevel level, long id, List<Group> groups, int to) {
        for (ChunkPos chunk : chunks(groups, to)) mark(level.getChunk(chunk.x(), chunk.z()), id, true);
        open.put(id, 0);
    }

    private void mark(LevelChunk chunk, long id, boolean arrived) {
        var marks = new ArrayList<Mark>();
        // Whatever has no file any more is of no interest.
        for (Mark mark : chunk.getAttachedOrElse(MARKS, List.of())) if (mark.move != id && open.containsKey(mark.move)) marks.add(mark);
        marks.add(new Mark(id, arrived));
        chunk.setAttached(MARKS, List.copyOf(marks));
        chunk.markUnsaved();
    }

    private static Mark mark(LevelChunk chunk, long id) {
        for (Mark mark : chunk.getAttachedOrElse(MARKS, List.of())) if (mark.move == id) return mark;
        return null;
    }

    /** Chunks are handed over while saving and written a little later, so a file goes only when the save after that is done. */
    void saved(boolean flushed) {
        var over = new ArrayList<Long>();
        open.replaceAll((id, saves) -> saves < 0 ? saves : saves + 1);
        open.forEach((id, saves) -> { if (saves >= (flushed ? 1 : 2)) over.add(id); });
        for (long id : over) delete(id);
    }

    private void delete(long id) {
        open.remove(id);
        try {
            Files.deleteIfExists(file(id));
        } catch (IOException e) {
            MechanismsMod.LOG.warn("Could not delete {}", file(id), e);
        }
    }

    /** Finishes everything the last session did not. */
    void recover(MinecraftServer server) {
        if (!Files.isDirectory(folder)) return;
        try (var files = Files.newDirectoryStream(folder, "*.nbt")) {
            for (Path file : files) open.put(Long.parseLong(file.getFileName().toString().replace(".nbt", "")), -1);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        for (long id : List.copyOf(open.keySet())) {
            try {
                CompoundTag tag = NbtIo.read(file(id));
                var mechanism = tag.read("mechanism", Mechanism.CODEC).orElseThrow();
                var level = server.getLevel(mechanism.dimension());
                if (level == null) {
                    MechanismsMod.LOG.warn("The world of {} is gone; the file stays", file(id));
                    continue;
                }
                recover(level, id, mechanism, Group.load(tag, server.registryAccess().lookupOrThrow(Registries.BLOCK)), tag.getIntOr("from", 0), tag.getIntOr("to", 0));
            } catch (IOException | RuntimeException e) {
                // Leave it where it is: somebody may still get the blocks out of it.
                MechanismsMod.LOG.error("Could not finish {}", file(id), e);
            }
        }
    }

    private void recover(ServerLevel level, long id, Mechanism mechanism, List<Group> groups, int from, int to) {
        var take = new ArrayList<BlockPos>();
        var place = new LinkedHashMap<BlockPos, Cells.Cell>();
        for (Group group : groups) for (Cells.Cell cell : group.cells().all) {
            BlockPos start = cell.at(group.way(), from), end = cell.at(group.way(), to);
            if (!cell.hidden(from) && mark(level.getChunkAt(start), id) == null) take.add(start);
            if (cell.hidden(to)) continue;
            Mark there = mark(level.getChunkAt(end), id);
            if (there == null || !there.arrived) place.put(end, cell);
        }
        for (BlockPos pos : take) Swap.remove(level, pos);
        place.forEach((pos, cell) -> Swap.place(level, cell, pos));
        keep(mechanism.id(), Group.hidden(groups, to, true));
        departed(level, id, groups, from);
        arrived(level, id, groups, to);
        Mechanisms.recovered(level, mechanism, groups, to);
        finished.add(new Finished(level, groups, from, to));
        MechanismsMod.LOG.info("Finished a move the last session did not: {} blocks taken away, {} put in place", take.size(), place.size());
    }

    /** Puts a player who was on a platform during the crash back on it. */
    void join(ServerPlayer player) {
        for (Finished move : finished) for (Group group : move.groups) {
            if (move.level != player.level() || group.way().getAxis() != Direction.Axis.Y || move.from == move.to) continue;
            double floor = Double.NaN;
            for (Cells.Cell cell : group.cells().all) {
                if (cell.hidden(move.to)) continue;
                var box = player.getBoundingBox();
                var pos = cell.pos();
                if (pos.getX() >= box.maxX || pos.getX() + 1 <= box.minX || pos.getZ() >= box.maxZ || pos.getZ() + 1 <= box.minZ) continue;
                var shape = cell.state().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                if (shape.isEmpty()) continue;
                int start = cell.at(group.way(), move.from).getY() - pos.getY(), end = cell.at(group.way(), move.to).getY() - pos.getY();
                double top = pos.getY() + shape.max(Direction.Axis.Y), above = player.getY() - top;
                if (above >= Math.min(start, end) - 1 && above <= Math.max(start, end) + 1 && !(top + end <= floor)) floor = top + end;
            }
            if (Double.isNaN(floor)) continue;
            player.teleportTo(player.getX(), floor, player.getZ());
            player.resetFallDistance();
            return;
        }
    }
}
