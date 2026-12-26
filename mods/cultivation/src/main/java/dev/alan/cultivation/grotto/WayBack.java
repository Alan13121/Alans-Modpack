package dev.alan.cultivation.grotto;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where a player was before entering the grotto; a demonic cultivator's two bodies each remember their own. Immutable. */
public record WayBack(Optional<Spot> self, Optional<Spot> avatar) {
    public static final WayBack NONE = new WayBack(Optional.empty(), Optional.empty());
    public static final Codec<WayBack> CODEC = RecordCodecBuilder.create(i -> i.group(Spot.CODEC.optionalFieldOf("self").forGetter(WayBack::self),
        Spot.CODEC.optionalFieldOf("avatar").forGetter(WayBack::avatar)).apply(i, WayBack::new));

    /** @param age which of the realms of a gate this was, when it is in a secret realm: another may be there by now */
    public record Spot(ResourceKey<Level> dimension, Vec3 position, float yaw, float pitch, int age) {
        static final Codec<Spot> CODEC = RecordCodecBuilder.create(i -> i.group(ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Spot::dimension),
            Vec3.CODEC.fieldOf("position").forGetter(Spot::position), Codec.FLOAT.fieldOf("yaw").forGetter(Spot::yaw), Codec.FLOAT.fieldOf("pitch").forGetter(Spot::pitch),
            Codec.INT.optionalFieldOf("age", 0).forGetter(Spot::age)).apply(i, Spot::new));
    }

    Optional<Spot> of(boolean ofAvatar) { return ofAvatar ? avatar : self; }

    WayBack with(boolean ofAvatar, Spot spot) { return ofAvatar ? new WayBack(self, Optional.of(spot)) : new WayBack(Optional.of(spot), avatar); }
}
