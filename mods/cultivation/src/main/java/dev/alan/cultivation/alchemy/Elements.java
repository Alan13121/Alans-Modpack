package dev.alan.cultivation.alchemy;

import com.mojang.serialization.Codec;
import dev.alan.cultivation.spell.Element;
import io.netty.buffer.ByteBuf;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.LongBinaryOperator;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** An amount of each of the five elements; zero amounts are left out. Immutable. */
public record Elements(Map<Element, Long> amounts) {
    public static final Elements NONE = new Elements(Map.of());
    public static final Codec<Elements> CODEC = Codec.unboundedMap(Element.CODEC, Codec.LONG).xmap(Elements::new, Elements::amounts);
    public static final StreamCodec<ByteBuf, Elements> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public Elements {
        var kept = new EnumMap<Element, Long>(Element.class);
        amounts.forEach((element, amount) -> { if (amount > 0) kept.put(element, amount); });
        amounts = Map.copyOf(kept);
    }

    public static Elements of(Element element, long amount) { return new Elements(Map.of(element, amount)); }
    public static Elements of(Element a, long x, Element b, long y) { return of(a, x).plus(of(b, y)); }

    /** The same amount of every element. */
    public static Elements each(long amount) {
        var all = new EnumMap<Element, Long>(Element.class);
        for (Element element : Element.values()) all.put(element, amount);
        return new Elements(all);
    }

    public long get(Element element) { return amounts.getOrDefault(element, 0L); }
    public boolean isEmpty() { return amounts.isEmpty(); }

    private Elements combine(Elements other, LongBinaryOperator operator) {
        var next = new EnumMap<Element, Long>(Element.class);
        for (Element element : Element.values()) next.put(element, operator.applyAsLong(get(element), other.get(element)));
        return new Elements(next);
    }

    public Elements plus(Elements other) { return combine(other, (a, b) -> a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b); }
    /** Takes away at most what is there. */
    public Elements minus(Elements other) { return combine(other, (a, b) -> Math.max(0, a - b)); }
    public Elements min(Elements other) { return combine(other, Math::min); }
    public Elements times(long factor) { return combine(this, (a, b) -> a * factor); }
    public boolean covers(Elements cost) { return times(cost) > 0; }

    /** How often a cost can be paid. A free cost can be paid as often as you like. */
    public long times(Elements cost) {
        long times = Long.MAX_VALUE;
        for (var entry : cost.amounts.entrySet()) times = Math.min(times, get(entry.getKey()) / entry.getValue());
        return times;
    }
}
