package dev.alan.cultivation.secret;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** What has to be passed on the trial island of a secret realm. */
public enum Trial implements StringRepresentable {
    /** A corridor swept by flying swords. */
    GALLERY("gallery"),
    /** Ten strikes of lightning inside a ring. */
    THUNDER("thunder"),
    /** Three waves of beasts that are after a stele. */
    STELE("stele");

    public static final Codec<Trial> CODEC = StringRepresentable.fromEnum(Trial::values);
    private final String key;

    Trial(String key) { this.key = key; }

    @Override public String getSerializedName() { return key; }
    public String translationKey() { return "cultivation.trial." + key; }
}
