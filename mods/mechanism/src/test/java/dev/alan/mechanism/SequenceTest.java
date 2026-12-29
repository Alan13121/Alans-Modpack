package dev.alan.mechanism;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class SequenceTest {
    private static Step step(Step.Act act, int target, int amount) { return new Step(act, target, amount, BlockPos.ZERO); }
    private static final List<Step> STEPS = List.of(step(Step.Act.OPEN, 1, 0), step(Step.Act.WAIT, 0, 5), step(Step.Act.CLOSE, 2, 0));

    /** What is done in which tick, as the server does it. */
    private static List<String> run(Sequence.Run run, int most) {
        var done = new ArrayList<String>();
        for (int tick = 0; tick < most && !(run.over() && run.pause() == 0); tick++)
            while (!run.over() || run.pause() > 0) {
                Step step = run.step();
                if (step != null && step.act() != Step.Act.WAIT) done.add(tick + " " + step.act() + " " + step.target());
                run = run.after();
                if (step == null || run.pause() > 0) break;
            }
        return done;
    }

    @Test void oneAfterTheOther() { assertEquals(List.of("0 OPEN 1", "6 CLOSE 2"), run(Sequence.Run.forwards(new Sequence(STEPS, 1, false)), 100)); }

    @Test void backwardsUndoesIt() { assertEquals(List.of("0 OPEN 2", "6 CLOSE 1"), run(Sequence.Run.backwards(new Sequence(STEPS, 1, true)), 100)); }

    @Test void asOftenAsItSays() {
        assertEquals(6, run(Sequence.Run.forwards(new Sequence(STEPS, 3, false)), 1000).size());
        assertEquals(6, run(Sequence.Run.backwards(new Sequence(STEPS, 3, true)), 1000).size());
    }

    @Test void foreverNeverEndsAndTakesTime() {
        var sequence = new Sequence(List.of(step(Step.Act.TOGGLE, 1, 0)), 0, false);
        int count = run(Sequence.Run.forwards(sequence), 100).size();
        assertTrue(count > 10 && count <= 100, "" + count);
        assertNull(Sequence.Run.forwards(sequence).again());
    }

    @Test void turnsAroundOnTheWay() {
        var run = Sequence.Run.forwards(new Sequence(STEPS, 1, true)).after();
        assertEquals(1, run.next());
        assertEquals(List.of("0 CLOSE 1"), run(run.again(), 100));
        assertEquals(0, Sequence.Run.forwards(new Sequence(STEPS, 1, false)).after().again().next());
    }

    @Test void nothingToDoIsOverAtOnce() { for (int times : new int[] {0, 1, 5}) assertTrue(Sequence.Run.forwards(new Sequence(List.of(), times, false)).over()); }
}
