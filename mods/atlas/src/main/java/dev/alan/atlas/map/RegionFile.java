package dev.alan.atlas.map;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * How a region is kept on disk. The whole file is written next to the old one and only then takes its place, so when the game is
 * killed half way through, the old one is still there. The compressed part ends with a checksum of its own (zlib).
 */
public final class RegionFile {
    private static final int MAGIC = 0x41544C53, VERSION = 2;
    private RegionFile() {}

    public static byte[] encode(Region region) throws IOException {
        var bytes = new ByteArrayOutputStream(1 << 16);
        var head = new DataOutputStream(bytes);
        head.writeInt(MAGIC);
        head.writeByte(VERSION);
        var deflater = new Deflater(Deflater.BEST_SPEED);
        try (var out = new DataOutputStream(new DeflaterOutputStream(bytes, deflater, 1 << 13))) {
            var palette = new LinkedHashMap<String, Integer>();
            for (var chunk : region.surface) if (chunk != null) for (String biome : chunk.biomes()) palette.putIfAbsent(biome, palette.size());
            out.writeShort(palette.size());
            for (String biome : palette.keySet()) out.writeUTF(biome);
            for (int i = 0; i < Region.CHUNKS; i++) {
                var chunk = region.surface[i];
                int[] floors = region.caves[i];
                out.writeByte((chunk == null ? 0 : 1) | (floors == null ? 0 : 2));
                if (chunk != null) {
                    out.write(chunk.columns());
                    out.write(pack(chunk.heights()));
                    for (String biome : chunk.biomes()) out.writeShort(palette.get(biome));
                }
                if (floors != null) {
                    out.writeInt(floors.length);
                    for (int floor : floors) out.writeInt(floor);
                }
            }
        } finally {
            deflater.end();
        }
        return bytes.toByteArray();
    }

    /** @param x the region's own coordinates: a file does not say where it belongs */
    public static Region decode(byte[] bytes, int x, int z) throws IOException {
        var head = new DataInputStream(new ByteArrayInputStream(bytes));
        if (head.readInt() != MAGIC) throw new IOException("not a map file");
        int version = head.readByte();
        if (version != VERSION) throw new IOException("unknown version " + version);
        try (var in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(head)))) {
            var palette = new String[in.readUnsignedShort()];
            for (int i = 0; i < palette.length; i++) palette[i] = in.readUTF().intern();
            var region = new Region();
            for (int i = 0; i < Region.CHUNKS; i++) {
                int parts = in.readByte();
                if (parts < 0 || parts > 3) throw new IOException("unknown parts " + parts);
                if ((parts & 1) != 0) {
                    byte[] columns = in.readNBytes(256);
                    if (columns.length != 256) throw new EOFException();
                    short[] heights = unpack(in.readNBytes(512), 256);
                    var biomes = new String[16];
                    for (int j = 0; j < 16; j++) {
                        int biome = in.readUnsignedShort();
                        if (biome >= palette.length) throw new IOException("unknown biome " + biome);
                        biomes[j] = palette[biome];
                    }
                    region.surface[i] = new ChunkSample(x * Coords.REGION_CHUNKS + i % Coords.REGION_CHUNKS, z * Coords.REGION_CHUNKS + i / Coords.REGION_CHUNKS, columns, heights, biomes);
                }
                if ((parts & 2) != 0) {
                    int size = in.readInt();
                    if (size < 0 || size > 256 * 2048) throw new IOException("impossible number of floors " + size);
                    var floors = new int[size];
                    for (int j = 0; j < size; j++) {
                        floors[j] = in.readInt();
                        if (floors[j] < 0 || Caves.column(floors[j]) > 255) throw new IOException("impossible floor");
                    }
                    region.caves[i] = floors;
                }
            }
            // Reading on to the end is what checks the sum.
            if (in.read() != -1) throw new IOException("too long");
            return region;
        }
    }

    public static void write(Path file, Region region) throws IOException { replace(file, encode(region)); }

    /** Puts a whole file in the place of another, or does nothing at all. */
    static void replace(Path file, byte[] content) throws IOException {
        Files.createDirectories(file.getParent());
        Path fresh = file.resolveSibling(file.getFileName() + ".new");
        try (var channel = FileChannel.open(fresh, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            var bytes = ByteBuffer.wrap(content);
            while (bytes.hasRemaining()) channel.write(bytes);
            channel.force(true);
        }
        try {
            Files.move(fresh, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static Region read(Path file, int x, int z) throws IOException { return decode(Files.readAllBytes(file), x, z); }

    private static byte[] pack(short[] values) {
        var bytes = ByteBuffer.allocate(values.length * 2);
        bytes.asShortBuffer().put(values);
        return bytes.array();
    }

    private static short[] unpack(byte[] bytes, int count) throws IOException {
        if (bytes.length != count * 2) throw new IOException("wrong length");
        var values = new short[count];
        ByteBuffer.wrap(bytes).asShortBuffer().get(values);
        return values;
    }
}
