package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** How fast blocks glide at most, in blocks per tick. */
public enum Speed implements StringRepresentable {
    SLOW(2), MEDIUM(4), FAST(8);

    public static final Codec<Speed> CODEC = StringRepresentable.fromEnum(Speed::values);
    public final double perTick;
    Speed(double perSecond) { perTick = perSecond / 20; }

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    public String key() { return "mechanism.speed." + getSerializedName(); }
}
