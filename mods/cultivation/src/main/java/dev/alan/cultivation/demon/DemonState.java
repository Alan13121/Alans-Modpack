package dev.alan.cultivation.demon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.alan.cultivation.Cultivation;
import dev.alan.cultivation.Path;
import dev.alan.cultivation.Realm;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What only a demonic cultivator has. Immutable.
 * @param avatar      whether the avatar is the body in use right now
 * @param nourishment what is left of the cultivation from before the fall; the seed digests it realm by realm
 * @param move        what the cast key does
 * @param other       the body that is not in use; empty until an avatar was made
 */
public record DemonState(boolean avatar, int nourishment, Optional<DemonMove> move, Optional<Body> other) {
    public static final DemonState NONE = new DemonState(false, 0, Optional.empty(), Optional.empty());
    public static final Codec<DemonState> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("avatar", false).forGetter(DemonState::avatar),
        Codec.INT.optionalFieldOf("nourishment", 0).forGetter(DemonState::nourishment),
        DemonMove.CODEC.optionalFieldOf("move").forGetter(DemonState::move),
        Body.CODEC.optionalFieldOf("other").forGetter(DemonState::other)).apply(i, DemonState::new));
    public static final StreamCodec<ByteBuf, DemonState> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    /** Realm indexes on the demonic ladder. */
    public static final int INFANT = 3, HEAVENLY = 4;
    /** A creature bled on the altar is worth this many times its soul. */
    public static final int SACRIFICE = 4;
    /** Other paths brought to nascent soul that open the last realm, and that complete it. */
    public static final int FOR_HEAVENLY = 2, FOR_PEAK = 5;

    public DemonState digest(int amount) { return new DemonState(avatar, Math.max(0, nourishment - amount), move, other); }
    public DemonState select(DemonMove next) { return new DemonState(avatar, nourishment, Optional.of(next), other); }
    /** The other body rests from now on, and the one that rested gets up. */
    public DemonState swap(Body resting) { return new DemonState(!avatar, nourishment, move, Optional.of(resting)); }
    public DemonState withOther(Body body) { return new DemonState(avatar, nourishment, move, Optional.of(body)); }

    /** What everything reached before the fall is worth to the demon seed. */
    public static int nourishment(Cultivation before) {
        long sum = 0;
        for (Path path : Path.all()) {
            var progress = before.progress().get(path.id());
            if (progress == null) continue;
            var ladder = path.realms();
            int realm = Math.clamp(progress.realm(), 0, ladder.size() - 1);
            if (ladder.getFirst().kinds()) {
                // Grades count kinds of pills: take the same share of the common ladder instead.
                double share = (realm + Math.min(1, progress.cultivation() / (double) ladder.get(realm).need())) / ladder.size();
                sum += Math.round(share * Realm.COMMON.stream().mapToLong(Realm::need).sum());
            } else {
                for (int i = 0; i < realm; i++) sum += ladder.get(i).need();
                sum += Math.min(ladder.get(realm).need(), progress.cultivation());
            }
        }
        return (int) Math.min(Integer.MAX_VALUE, sum);
    }

    /** What a death is worth: the kill itself, and the soul for everyone close enough to snatch it. */
    public static int worth(int realm, int soul, boolean strong, boolean killer, boolean near, boolean sacrificed) {
        if (realm >= HEAVENLY || realm >= INFANT && !strong) return 0;
        if (sacrificed && killer) return (int) Math.min(Integer.MAX_VALUE, (long) soul * SACRIFICE);
        return (int) Math.min(Integer.MAX_VALUE, (long) soul * ((killer ? 1 : 0) + (near ? 1 : 0)));
    }

    /** How many other paths someone has brought to nascent soul (for alchemists: the sixth grade). */
    public static int nascent(Cultivation cultivation, Path demon) {
        int count = 0;
        for (Path path : Path.all()) if (path != demon && cultivation.on(path.id()).realm() >= path.arts().nascentRealm()) count++;
        return count;
    }

    /** Cultivation of the heavenly demon, in percent: it only follows the avatar's paths. */
    public static int heavenly(Cultivation avatar, Path demon) {
        int count = nascent(avatar, demon), others = 0;
        boolean deity = false;
        for (Path path : Path.all()) {
            if (path == demon) continue;
            others++;
            deity |= avatar.on(path.id()).atLastRealm(path.realms());
        }
        if (count >= FOR_PEAK || others < FOR_PEAK && count == others && deity) return 100;
        return count >= 4 ? 60 : count == 3 ? 30 : 0;
    }
}
