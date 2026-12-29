package dev.alan.mechanism;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

/** What happens when a switch is used, and the sequences that are running. */
final class Switches {
    private Switches() {}

    static void pressed(ServerLevel level, SwitchBlockEntity entity, SwitchBlock.Type type, boolean on, @Nullable ServerPlayer player) {
        var store = Mechanisms.store(level);
        var moved = new HashSet<Integer>();
        for (int id : entity.links()) {
            if (store.get(id) != null) moved.add(id);
            if (type == SwitchBlock.Type.BUTTON) {
                if (on) Mechanisms.toggle(level, id, player);
            } else Mechanisms.hold(level, id, on, type == SwitchBlock.Type.LEVER, player);
        }
        Sequence sequence = entity.sequence();
        // A lever starts its sequence whichever way it is pulled.
        if (!sequence.steps().isEmpty() && (on || type == SwitchBlock.Type.LEVER)) {
            for (Step step : sequence.steps()) if (step.act().moves() && store.get(step.target()) != null) moved.add(step.target());
            var running = store.running(entity.key());
            Sequence.Run run;
            if (running != null) {
                run = running.run().again();
                if (run != null) entity.through(!run.backwards());
            } else {
                run = entity.through() && sequence.back() && sequence.times() > 0 ? Sequence.Run.backwards(sequence) : Sequence.Run.forwards(sequence);
                entity.through(!run.backwards());
            }
            if (run == null) store.stop(entity.key());
            else store.run(new MechanismStore.Running(entity.key(), level.dimension(), run));
        }
        if (on && player != null && moved.size() >= 5) Guide.grant(player, "ch9/five_at_once");
    }

    static void tick(ServerLevel level) {
        var store = Mechanisms.store(level);
        for (var running : store.running()) {
            if (running.dimension() != level.dimension()) continue;
            var run = running.run();
            // Steps follow each other at once; only waiting and starting over take time.
            for (int i = 0; i <= Sequence.MOST_STEPS && !run.over(); i++) {
                Step step = run.step();
                if (step != null) act(level, step);
                run = run.after();
                if (step == null || run.pause() > 0) break;
            }
            if (run.over() && run.pause() == 0) store.stop(running.key());
            else store.run(new MechanismStore.Running(running.key(), running.dimension(), run));
        }
    }

    private static void act(ServerLevel level, Step step) {
        switch (step.act()) {
            case OPEN -> Mechanisms.want(level, step.target(), true, null);
            case CLOSE -> Mechanisms.want(level, step.target(), false, null);
            case TOGGLE -> Mechanisms.toggle(level, step.target(), null);
            case SIGNAL -> Signals.pulse(level, step.pos(), step.amount());
            case SOUND -> sound(level, step);
            case WAIT -> {}
        }
    }

    /** Heard where the step says; a stone door, a bell, chimes or a deep gong. */
    private static void sound(ServerLevel level, Step step) {
        BlockPos at = step.pos();
        SoundEvent sound = switch (step.amount()) {
            case 1 -> SoundEvents.BELL_BLOCK;
            case 2 -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case 3 -> SoundEvents.BELL_RESONATE;
            default -> SoundEvents.GRINDSTONE_USE;
        };
        if (level.isLoaded(at)) level.playSound(null, at, sound, SoundSource.BLOCKS, 1.5f, step.amount() == 0 ? 0.5f : 1);
    }
}
