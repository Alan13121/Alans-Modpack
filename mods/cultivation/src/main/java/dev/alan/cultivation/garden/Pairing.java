package dev.alan.cultivation.garden;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;

/**
 * Two plants that stand close enough to have a seedling. Kept by one of them. Immutable.
 * @param where the root of the other one
 * @param plant what stood there; anything else is a new pair
 * @param since the game time from which their time counts
 * @param done  whether the seedling has come up; there is no other until somebody asks for one
 */
public record Pairing(BlockPos where, Plant plant, long since, boolean done) {
    public static final Codec<Pairing> CODEC = RecordCodecBuilder.create(i -> i.group(
        BlockPos.CODEC.fieldOf("where").forGetter(Pairing::where),
        Plant.CODEC.fieldOf("plant").forGetter(Pairing::plant),
        Codec.LONG.fieldOf("since").forGetter(Pairing::since),
        Codec.BOOL.optionalFieldOf("done", false).forGetter(Pairing::done)).apply(i, Pairing::new));

    /** Whether the time is up and no seedling there yet. */
    public boolean due(long now) { return !done && now - since >= Breeding.TIME; }
    Pairing finished() { return new Pairing(where, plant, since, true); }
    Pairing again(long now) { return new Pairing(where, plant, now, false); }
}
