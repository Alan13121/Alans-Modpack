package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

/** What a mechanism does. */
public enum Kind implements StringRepresentable {
    /** All of it one way. */
    SLIDE,
    /** Two halves, each to its side. */
    SPLIT,
    /** Into the ground, or up. */
    SINK,
    /** A floor that goes from storey to storey. */
    LIFT,
    /** Framed the way it lies when it is out; it rests there and goes into the wall. */
    BRIDGE,
    /** A small door that opens when it is knocked on. */
    SECRET,
    /** A floor whose blocks go down one after the other, or up, and become stairs. */
    STAIRS;

    public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public String key() { return "mechanism.kind." + getSerializedName(); }

    /** Whether it can go that way at all. */
    public boolean allows(Direction way) {
        return switch (this) {
            case LIFT -> way == Direction.UP;
            case SINK, STAIRS -> way.getAxis() == Direction.Axis.Y;
            case BRIDGE -> way.getAxis() != Direction.Axis.Y;
            default -> true;
        };
    }

    public boolean door() { return this != LIFT && this != BRIDGE && this != STAIRS; }
}
