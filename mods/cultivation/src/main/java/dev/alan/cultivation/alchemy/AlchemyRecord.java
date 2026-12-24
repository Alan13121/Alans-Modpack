package dev.alan.cultivation.alchemy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a player has done with cauldrons. Immutable.
 * @param forged   whether a cauldron was ever forged; that opens the pill path
 * @param brewed   for every grade, the kinds of pills brewed, one bit each
 * @param selected what the cast key does
 * @param warded   grade of the tribulation pill waiting for the next tribulation, 0 for none
 */
public record AlchemyRecord(boolean forged, List<Integer> brewed, Optional<CauldronSkill> selected, int warded) {
    public static final AlchemyRecord EMPTY = new AlchemyRecord(false, List.of(), Optional.empty(), 0);
    public static final Codec<AlchemyRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.optionalFieldOf("forged", false).forGetter(AlchemyRecord::forged),
        Codec.INT.listOf().optionalFieldOf("brewed", List.of()).forGetter(AlchemyRecord::brewed),
        CauldronSkill.CODEC.optionalFieldOf("selected").forGetter(AlchemyRecord::selected),
        Codec.INT.optionalFieldOf("warded", 0).forGetter(AlchemyRecord::warded)).apply(i, AlchemyRecord::new));
    public static final StreamCodec<ByteBuf, AlchemyRecord> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public AlchemyRecord { brewed = List.copyOf(brewed); }

    private int mask(int grade) { return grade >= 1 && grade <= brewed.size() ? brewed.get(grade - 1) : 0; }

    public boolean hasBrewed(Pill pill, int grade) { return (mask(grade) >> pill.ordinal() & 1) != 0; }

    /** How many different kinds were brewed at a grade. */
    public int kinds(int grade) { return Integer.bitCount(mask(grade)); }

    /** The highest grade ever brewed, 0 for none. Brewing above one's own grade is what allows a tribulation. */
    public int best() {
        for (int grade = brewed.size(); grade > 0; grade--) if (mask(grade) != 0) return grade;
        return 0;
    }

    public AlchemyRecord brew(Pill pill, int grade) {
        if (hasBrewed(pill, grade)) return this;
        var next = new ArrayList<>(brewed);
        if (next.size() < grade) next.addAll(Collections.nCopies(grade - next.size(), 0));
        next.set(grade - 1, next.get(grade - 1) | 1 << pill.ordinal());
        return new AlchemyRecord(forged, next, selected, warded);
    }

    public AlchemyRecord forge() { return new AlchemyRecord(true, brewed, selected, warded); }
    public AlchemyRecord select(CauldronSkill skill) { return new AlchemyRecord(forged, brewed, Optional.of(skill), warded); }
    public AlchemyRecord ward(int grade) { return new AlchemyRecord(forged, brewed, selected, grade); }
}
