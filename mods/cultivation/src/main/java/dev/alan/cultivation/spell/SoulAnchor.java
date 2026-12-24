package dev.alan.cultivation.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where a wandering soul left its body. Saved, so a crash or logout can never strand a player as a spectator. */
public record SoulAnchor(ResourceKey<Level> dimension, Vec3 position, float yaw, float pitch, GameType mode) {
    public static final Codec<SoulAnchor> CODEC = RecordCodecBuilder.create(i -> i.group(
        ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(SoulAnchor::dimension),
        Vec3.CODEC.fieldOf("position").forGetter(SoulAnchor::position),
        Codec.FLOAT.fieldOf("yaw").forGetter(SoulAnchor::yaw),
        Codec.FLOAT.fieldOf("pitch").forGetter(SoulAnchor::pitch),
        GameType.CODEC.fieldOf("mode").forGetter(SoulAnchor::mode)).apply(i, SoulAnchor::new));
}
