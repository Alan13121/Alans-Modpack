package dev.alan.cultivation.soul;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * Everything inside a soul banner. It belongs to the cultivator, not to the item, so a lost banner loses no souls. Immutable.
 * @param souls   how many souls of every kind of creature; they are never used up
 * @param pending soul power that was gathered but not refined yet
 * @param mains   the kinds condensed into main souls
 * @param vessel  the soul to let into the own body
 * @param sight   whether living things show through walls
 */
public record SoulStore(Map<Identifier, Integer> souls, int pending, List<Identifier> mains, Optional<Identifier> vessel, boolean sight) {
    public static final SoulStore EMPTY = new SoulStore(Map.of(), 0, List.of(), Optional.empty(), true);
    /** Souls of one kind it takes to condense a main soul; one is enough for great creatures. */
    public static final int CONDENSE = 10;
    /** Main souls that can be kept, by realm. */
    private static final int[] MAINS = {0, 0, 3, 6, 9};
    /** Ordinary souls that answer a wave of the banner, by realm. */
    private static final int[] HOST = {0, 4, 6, 8, 12};

    public static final Codec<SoulStore> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.unboundedMap(Identifier.CODEC, Codec.INT).optionalFieldOf("souls", Map.of()).forGetter(SoulStore::souls),
        Codec.INT.optionalFieldOf("pending", 0).forGetter(SoulStore::pending),
        Identifier.CODEC.listOf().optionalFieldOf("mains", List.of()).forGetter(SoulStore::mains),
        Identifier.CODEC.optionalFieldOf("vessel").forGetter(SoulStore::vessel),
        Codec.BOOL.optionalFieldOf("sight", true).forGetter(SoulStore::sight)).apply(i, SoulStore::new));
    public static final StreamCodec<ByteBuf, SoulStore> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public SoulStore {
        souls = Map.copyOf(souls);
        mains = List.copyOf(mains);
    }

    public static int maxMains(int realm) { return MAINS[Math.clamp(realm, 0, MAINS.length - 1)]; }
    public static int host(int realm) { return HOST[Math.clamp(realm, 0, HOST.length - 1)]; }

    public int count(Identifier type) { return souls.getOrDefault(type, 0); }

    public int total() { return (int) Math.min(Integer.MAX_VALUE, souls.values().stream().mapToLong(Integer::longValue).sum()); }

    /** The more souls, the stronger everything the banner does; there is no end to it. */
    public double strength() { return strength(total()); }
    public static double strength(int total) { return 1 + Math.sqrt(total) / 25; }

    /** A main soul grows with every further soul of its kind. */
    public double growth(Identifier type) { return 1 + Math.sqrt(count(type)) / 10; }

    public SoulStore gather(Identifier type, int amount, int power) {
        var next = new HashMap<>(souls);
        next.merge(type, amount, (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
        return new SoulStore(next, (int) Math.min(Integer.MAX_VALUE, (long) pending + power), mains, vessel, sight);
    }

    public SoulStore refine(int power) { return new SoulStore(souls, Math.max(0, pending - power), mains, vessel, sight); }

    public boolean canCondense(Identifier type, boolean great) { return count(type) >= (great ? 1 : CONDENSE); }

    /** Condenses a main soul, or lets it go again. The souls themselves stay either way. */
    public SoulStore toggleMain(Identifier type) {
        var next = new ArrayList<>(mains);
        if (!next.remove(type)) next.add(type);
        return new SoulStore(souls, pending, next, vessel, sight);
    }

    public SoulStore withVessel(Identifier type) { return new SoulStore(souls, pending, mains, Optional.of(type), sight); }
    public SoulStore toggleSight() { return new SoulStore(souls, pending, mains, vessel, !sight); }

    /** Soul power of one soul: harmless creatures give half their health, monsters all of it, mighty ones double and bosses five times. */
    public static int worth(double maxHealth, boolean harmless, boolean mighty, boolean boss) {
        return Math.max(1, (int) Math.round(maxHealth * (boss ? 5 : mighty ? 2 : harmless ? 0.5 : 1)));
    }
}
