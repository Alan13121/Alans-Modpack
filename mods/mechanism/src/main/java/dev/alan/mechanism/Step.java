package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;

/**
 * One line of a sequence.
 * @param target the mechanism, for the first three
 * @param amount ticks to wait or to give a signal, or which sound
 * @param pos where to give a signal
 */
public record Step(Act act, int target, int amount, BlockPos pos) {
    public static final int LONGEST = 20 * 60, SOUNDS = 4;

    public enum Act implements StringRepresentable {
        OPEN, CLOSE, TOGGLE, WAIT, SIGNAL, SOUND;
        static final Codec<Act> CODEC = StringRepresentable.fromEnum(Act::values);
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
        public String key() { return "mechanism.step." + getSerializedName(); }
        public boolean moves() { return ordinal() <= TOGGLE.ordinal(); }
    }

    public static final Codec<Step> CODEC = RecordCodecBuilder.create(i -> i.group(
        Act.CODEC.fieldOf("act").forGetter(Step::act), Codec.INT.optionalFieldOf("target", 0).forGetter(Step::target),
        Codec.intRange(0, LONGEST).optionalFieldOf("amount", 0).forGetter(Step::amount), BlockPos.CODEC.optionalFieldOf("pos", BlockPos.ZERO).forGetter(Step::pos)
    ).apply(i, Step::new));

    /** What undoes it. */
    Step back() {
        return switch (act) {
            case OPEN -> new Step(Act.CLOSE, target, amount, pos);
            case CLOSE -> new Step(Act.OPEN, target, amount, pos);
            default -> this;
        };
    }
}
