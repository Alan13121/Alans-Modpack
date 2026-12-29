package dev.alan.mechanism;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What a switch does, one step after the other.
 * @param times how often, or 0 for ever
 * @param back whether pressing again runs it backwards; otherwise it starts anew
 */
public record Sequence(List<Step> steps, int times, boolean back) {
    public static final int MOST_STEPS = 32, MOST_TIMES = 99;
    public static final Sequence NONE = new Sequence(List.of(), 1, false);
    public static final Codec<Sequence> CODEC = RecordCodecBuilder.create(i -> i.group(
        Step.CODEC.listOf(0, MOST_STEPS).fieldOf("steps").forGetter(Sequence::steps), Codec.intRange(0, MOST_TIMES).optionalFieldOf("times", 1).forGetter(Sequence::times),
        Codec.BOOL.optionalFieldOf("back", false).forGetter(Sequence::back)
    ).apply(i, Sequence::new));

    /**
     * How far a sequence has come.
     * @param next the step that comes next when it runs forwards; backwards it is the one before
     * @param round how many times it has been through
     * @param pause ticks until it goes on
     */
    public record Run(Sequence sequence, int next, int round, boolean backwards, int pause) {
        public static final Codec<Run> CODEC = RecordCodecBuilder.create(i -> i.group(
            Sequence.CODEC.fieldOf("sequence").forGetter(Run::sequence), Codec.INT.fieldOf("next").forGetter(Run::next), Codec.INT.fieldOf("round").forGetter(Run::round),
            Codec.BOOL.fieldOf("backwards").forGetter(Run::backwards), Codec.INT.fieldOf("wait").forGetter(Run::pause)
        ).apply(i, Run::new));

        static Run forwards(Sequence sequence) { return new Run(sequence, 0, 0, false, 0); }
        static Run backwards(Sequence sequence) { return new Run(sequence, sequence.steps.size(), Math.max(0, sequence.times - 1), true, 0); }

        /** The switch has been pressed once more while it runs. @return null if it stops */
        @Nullable Run again() {
            if (sequence.back) return new Run(sequence, next, round, !backwards, 0);
            // There is no other way to stop one that goes on for ever.
            return sequence.times == 0 ? null : forwards(sequence);
        }

        public boolean over() { return sequence.steps.isEmpty() || (backwards ? next <= 0 && round <= 0 : next >= sequence.steps.size() && sequence.times > 0 && round >= sequence.times - 1); }
        /** What is to be done now, or null while it waits or turns around. */
        public @Nullable Step step() {
            if (pause > 0) return null;
            if (backwards) return next > 0 ? sequence.steps.get(next - 1).back() : null;
            return next < sequence.steps.size() ? sequence.steps.get(next) : null;
        }

        /** After the step has been done, or after a tick of waiting. */
        public Run after() {
            if (pause > 0) return new Run(sequence, next, round, backwards, pause - 1);
            Step step = step();
            // Another round; at least a tick lies in between.
            if (step == null) return new Run(sequence, backwards ? sequence.steps.size() : 0, sequence.times == 0 ? 0 : round + (backwards ? -1 : 1), backwards, 1);
            return new Run(sequence, next + (backwards ? -1 : 1), round, backwards, step.act() == Step.Act.WAIT ? step.amount() : 0);
        }
    }
}
