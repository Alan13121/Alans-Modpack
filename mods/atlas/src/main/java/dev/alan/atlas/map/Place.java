package dev.alan.atlas.map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Something the map has written down by itself. */
public record Place(PlaceKind kind, int x, int y, int z) {
    public static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(PlaceKind.CODEC.fieldOf("kind").forGetter(Place::kind),
        Codec.INT.fieldOf("x").forGetter(Place::x), Codec.INT.fieldOf("y").forGetter(Place::y), Codec.INT.fieldOf("z").forGetter(Place::z)).apply(i, Place::new));

    /** Buildings settle on the ground only when their blocks are put there, so their height says nothing about which one it is. */
    public boolean same(Place other) { return kind == other.kind && x == other.x && z == other.z && (y == other.y || kind.structure()); }
}
