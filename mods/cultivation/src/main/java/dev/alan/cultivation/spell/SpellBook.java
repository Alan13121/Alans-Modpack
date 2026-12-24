package dev.alan.cultivation.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Spirit energy gathered per element, and the spell the cast key releases. Immutable. */
public record SpellBook(Map<Element, Integer> energy, Optional<Spell> selected) {
    public static final SpellBook EMPTY = new SpellBook(Map.of(), Optional.empty());
    public static final Codec<SpellBook> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.unboundedMap(Element.CODEC, Codec.INT).optionalFieldOf("energy", Map.of()).forGetter(SpellBook::energy),
        Spell.CODEC.optionalFieldOf("selected").forGetter(SpellBook::selected)).apply(i, SpellBook::new));
    public static final StreamCodec<ByteBuf, SpellBook> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public SpellBook { energy = Map.copyOf(energy); }

    public int energy(Element element) { return energy.getOrDefault(element, 0); }

    public boolean gathered(Element element) { return energy(element) >= Element.LEARN; }

    public SpellBook gather(Element element, int amount) {
        var next = new HashMap<>(energy);
        next.put(element, (int) Math.min(Integer.MAX_VALUE, (long) energy(element) + amount));
        return new SpellBook(next, selected);
    }

    public SpellBook select(Spell spell) { return new SpellBook(energy, Optional.of(spell)); }
}
