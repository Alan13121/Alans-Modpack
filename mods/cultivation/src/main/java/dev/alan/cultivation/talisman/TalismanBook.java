package dev.alan.cultivation.talisman;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** The best quality someone has ever drawn of each talisman, and which combinations they have set off. Kinds never drawn are absent. */
public record TalismanBook(Map<Talisman, Integer> best, Set<Combo> combos) {
    public static final TalismanBook EMPTY = new TalismanBook(Map.of());
    private static final Codec<Map<Talisman, Integer>> BEST = Codec.unboundedMap(Talisman.CODEC, Codec.intRange(1, Tracing.MAX_QUALITY));
    /** Before there were combinations it was nothing but the first part. */
    public static final Codec<TalismanBook> CODEC = Codec.withAlternative(RecordCodecBuilder.<TalismanBook>create(i -> i.group(BEST.fieldOf("best").forGetter(TalismanBook::best),
        Combo.CODEC.listOf().<Set<Combo>>xmap(Set::copyOf, all -> all.stream().sorted().toList()).optionalFieldOf("combos", Set.of()).forGetter(TalismanBook::combos)).apply(i, TalismanBook::new)), BEST.xmap(TalismanBook::new, TalismanBook::best));

    public TalismanBook {
        best = Map.copyOf(best);
        combos = Set.copyOf(combos);
    }

    public TalismanBook(Map<Talisman, Integer> best) { this(best, Set.of()); }

    /** 0 when it was never drawn. */
    public int quality(Talisman talisman) { return best.getOrDefault(talisman, 0); }
    public boolean knows(Combo combo) { return combos.contains(combo); }

    /** The same object when it is no better than before. */
    public TalismanBook drawn(Talisman talisman, int quality) {
        if (quality <= quality(talisman)) return this;
        var all = new EnumMap<Talisman, Integer>(Talisman.class);
        all.putAll(best);
        all.put(talisman, quality);
        return new TalismanBook(all, combos);
    }

    /** The same object when it is nothing new. */
    public TalismanBook tried(Combo combo) {
        if (knows(combo)) return this;
        var all = EnumSet.of(combo);
        all.addAll(combos);
        return new TalismanBook(best, all);
    }
}
