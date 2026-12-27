package dev.alan.cultivation.garden;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A whole tree packed into an item, on its way to another place. Immutable.
 * @param grown  ticks of growth
 * @param mature game ticks it has been ancient
 * @param seed   decides what it looks like
 */
public record SpiritTree(long grown, long mature, long seed) {
    public static final Codec<SpiritTree> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.LONG.fieldOf("grown").forGetter(SpiritTree::grown),
        Codec.LONG.optionalFieldOf("mature", 0L).forGetter(SpiritTree::mature), Codec.LONG.fieldOf("seed").forGetter(SpiritTree::seed)).apply(i, SpiritTree::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, SpiritTree> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, SpiritTree::grown,
        ByteBufCodecs.VAR_LONG, SpiritTree::mature, ByteBufCodecs.LONG, SpiritTree::seed, SpiritTree::new);

    public static SpiritTree of(PlantStage stage, long seed) { return new SpiritTree(stage.from, 0, seed); }

    public PlantStage stage() { return PlantStage.of(grown); }
    public int days() { return Growth.of(grown, mature, 0).days(); }
}
