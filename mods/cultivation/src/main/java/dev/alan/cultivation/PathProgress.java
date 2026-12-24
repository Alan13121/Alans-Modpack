package dev.alan.cultivation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * What a player has reached on one path.
 * @param mastery the path's own second track; for the sword path this is sword intent
 */
public record PathProgress(int realm, int cultivation, int mastery) {
    public static final PathProgress START = new PathProgress(0, 0, 0);
    public static final Codec<PathProgress> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.optionalFieldOf("realm", 0).forGetter(PathProgress::realm),
        Codec.INT.optionalFieldOf("cultivation", 0).forGetter(PathProgress::cultivation),
        Codec.INT.optionalFieldOf("mastery", 0).forGetter(PathProgress::mastery)).apply(i, PathProgress::new));

    /** The current realm; saved numbers beyond the ladder count as its last step. */
    public Realm realm(List<Realm> ladder) { return ladder.get(Math.clamp(realm, 0, ladder.size() - 1)); }

    public Stage stage(List<Realm> ladder) { return realm(ladder).stage(cultivation); }

    public boolean atLastRealm(List<Realm> ladder) { return realm >= ladder.size() - 1; }

    /** Cultivation stops at the realm's peak; mastery never does. */
    public PathProgress practise(List<Realm> ladder, int cultivationGain, int masteryGain) {
        int next = (int) Math.min(realm(ladder).need(), (long) cultivation + cultivationGain);
        return new PathProgress(realm, Math.max(cultivation, next), (int) Math.min(Integer.MAX_VALUE, (long) mastery + masteryGain));
    }

    /** A higher realm, from the start of its early stage. Mastery carries over. */
    public PathProgress breakthrough(List<Realm> ladder, int to) {
        return to <= realm || to >= ladder.size() ? this : new PathProgress(to, 0, mastery);
    }
}
