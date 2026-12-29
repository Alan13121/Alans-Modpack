package dev.alan.atlas.map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;

/** A place somebody wants to find again. @param death made by the game where the player died; it has no name of its own */
public record Marker(UUID id, String name, int x, int y, int z, int color, int icon, boolean hidden, boolean death) {
    /** Colours of the seals and the beams. */
    public static final int[] COLORS = {0xB3352B, 0xD9822B, 0xD6B52C, 0x4F9A3C, 0x2E9C9C, 0x3466C2, 0x8145B0, 0x5B5B5B};
    public static final int ICONS = 8, SKULL = 7, MAX_NAME = 32;

    private static final Codec<UUID> ID = Codec.STRING.xmap(UUID::fromString, UUID::toString);
    public static final Codec<Marker> CODEC = RecordCodecBuilder.create(i -> i.group(
        ID.fieldOf("id").forGetter(Marker::id), Codec.STRING.fieldOf("name").forGetter(Marker::name),
        Codec.INT.fieldOf("x").forGetter(Marker::x), Codec.INT.fieldOf("y").forGetter(Marker::y), Codec.INT.fieldOf("z").forGetter(Marker::z),
        Codec.intRange(0, COLORS.length - 1).fieldOf("color").forGetter(Marker::color), Codec.intRange(0, ICONS - 1).fieldOf("icon").forGetter(Marker::icon),
        Codec.BOOL.optionalFieldOf("hidden", false).forGetter(Marker::hidden), Codec.BOOL.optionalFieldOf("death", false).forGetter(Marker::death)).apply(i, Marker::new));

    public static Marker of(String name, int x, int y, int z, int color, int icon) { return new Marker(UUID.randomUUID(), name, x, y, z, color, icon, false, false); }
    public static Marker death(int x, int y, int z) { return new Marker(UUID.randomUUID(), "", x, y, z, COLORS.length - 1, SKULL, false, true); }

    public Marker hidden(boolean hidden) { return new Marker(id, name, x, y, z, color, icon, hidden, death); }
    public int argb() { return 0xFF000000 | COLORS[color]; }
    public double distance(double toX, double toY, double toZ) {
        double dx = x + 0.5 - toX, dy = y + 0.5 - toY, dz = z + 0.5 - toZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
