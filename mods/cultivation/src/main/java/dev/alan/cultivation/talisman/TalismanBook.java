package dev.alan.cultivation.talisman;

import com.mojang.serialization.Codec;
import java.util.EnumMap;
import java.util.Map;

/** The best quality someone has ever drawn of each talisman. Kinds never drawn are absent. */
public record TalismanBook(Map<Talisman, Integer> best) {
    public static final TalismanBook EMPTY = new TalismanBook(Map.of());
    public static final Codec<TalismanBook> CODEC = Codec.unboundedMap(Talisman.CODEC, Codec.intRange(1, Tracing.MAX_QUALITY)).xmap(TalismanBook::new, TalismanBook::best);

    public TalismanBook { best = Map.copyOf(best); }

    /** 0 when it was never drawn. */
    public int quality(Talisman talisman) { return best.getOrDefault(talisman, 0); }

    /** The same object when it is no better than before. */
    public TalismanBook drawn(Talisman talisman, int quality) {
        if (quality <= quality(talisman)) return this;
        var all = new EnumMap<Talisman, Integer>(Talisman.class);
        all.putAll(best);
        all.put(talisman, quality);
        return new TalismanBook(all);
    }
}
