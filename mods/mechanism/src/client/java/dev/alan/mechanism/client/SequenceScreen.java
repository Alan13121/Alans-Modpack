package dev.alan.mechanism.client;

import dev.alan.mechanism.Mechanism;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.Sequence;
import dev.alan.mechanism.Step;
import dev.alan.mechanism.SwitchBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** What a switch does, line by line. */
public final class SequenceScreen extends ScrollScreen {
    private static final int SHOWN = 6;
    private final BlockPos pos;
    private final int links;
    private final boolean disguised;
    private final List<Step> steps;
    private int times, scroll;
    private boolean back, plain;

    SequenceScreen(BlockPos pos, SwitchBlockEntity entity) {
        super(Component.translatable("mechanism.sequence.title"));
        this.pos = pos.immutable();
        links = entity.links().size();
        disguised = entity.look() != null;
        steps = new ArrayList<>(entity.sequence().steps());
        times = entity.sequence().times();
        back = entity.sequence().back();
    }

    @Override protected void init() {
        sheet((width - 300) / 2, 300, SHOWN + 4);
        scroll = Math.clamp(scroll, 0, Math.max(0, steps.size() - SHOWN));
        var info = button(0, 0, inner(), Component.translatable(steps.isEmpty() ? "mechanism.sequence.links" : "mechanism.sequence.links_and", links, steps.size(), Sequence.MOST_STEPS), "mechanism.sequence.hint", () -> {});
        info.active = false;
        for (int i = scroll; i < Math.min(steps.size(), scroll + SHOWN); i++) line(i, 1 + i - scroll);
        int row = SHOWN + 1, third = inner() / 3;
        button(0, row, third - 1, Component.translatable("mechanism.sequence.add"), () -> change(() -> {
            Mechanism target = Ruler.near().isEmpty() ? null : Ruler.near().getFirst();
            steps.add(target == null ? new Step(Step.Act.WAIT, 0, 20, pos) : new Step(Step.Act.OPEN, target.id(), 0, pos));
            scroll = steps.size();
        })).active = steps.size() < Sequence.MOST_STEPS;
        button(third, row, 18, Component.literal("-"), () -> change(() -> times = times == 0 ? Sequence.MOST_TIMES : times - 1));
        button(third + 19, row, third - 39, times == 0 ? Component.translatable("mechanism.sequence.forever") : Component.translatable("mechanism.sequence.times", times), "mechanism.sequence.times.hint", () -> change(() -> times = times == 0 ? 1 : 0));
        button(2 * third - 19, row, 18, Component.literal("+"), () -> change(() -> times = times == Sequence.MOST_TIMES ? 0 : times + 1));
        button(2 * third, row, third, Component.translatable(back ? "mechanism.sequence.back" : "mechanism.sequence.anew"), "mechanism.sequence.again.hint", () -> change(() -> back = !back));
        row++;
        button(0, row, third - 1, Component.translatable("mechanism.sequence.clear"), () -> change(steps::clear)).active = !steps.isEmpty();
        button(third, row, 2 * third, Component.translatable(plain ? "mechanism.sequence.plain.yes" : "mechanism.sequence.plain"), "mechanism.sequence.plain.hint", () -> change(() -> plain = !plain)).active = disguised;
        row++;
        button(0, row, inner() / 2 - 1, Component.translatable("mechanism.screen.save"), () -> {
            ClientPlayNetworking.send(new Payloads.Write(pos, new Sequence(steps, times, back), plain));
            onClose();
        });
        button(inner() / 2 + 1, row, inner() / 2 - 1, Component.translatable("gui.cancel"), this::onClose);
    }

    private void set(int i, Step step) { change(() -> steps.set(i, step)); }

    private void line(int i, int row) {
        Step step = steps.get(i);
        int end = inner() - 57;
        button(0, row, 84, Component.translatable("mechanism.sequence.line", i + 1, Component.translatable(step.act().key())), () -> {
            var act = Step.Act.values()[(step.act().ordinal() + 1) % Step.Act.values().length];
            int target = act.moves() && step.target() == 0 && !Ruler.near().isEmpty() ? Ruler.near().getFirst().id() : step.target();
            set(i, new Step(act, target, act == Step.Act.WAIT || act == Step.Act.SIGNAL ? 20 : 0, step.pos().equals(BlockPos.ZERO) ? pos : step.pos()));
        });
        switch (step.act()) {
            case OPEN, CLOSE, TOGGLE -> {
                var target = Ruler.near(step.target());
                button(86, row, end - 88, target != null ? Ruler.name(target) : Component.translatable(step.target() == 0 ? "mechanism.sequence.choose" : "mechanism.sequence.far", step.target()), "mechanism.sequence.target.hint", () -> {
                    var near = Ruler.near();
                    if (!near.isEmpty()) set(i, new Step(step.act(), near.get((near.indexOf(target) + 1) % near.size()).id(), 0, step.pos()));
                });
            }
            case WAIT, SIGNAL -> {
                int space = step.act() == Step.Act.SIGNAL ? 50 : 0;
                button(86, row, 18, Component.literal("-"), () -> set(i, amount(step, -5)));
                button(105, row, end - 126 - space, Component.translatable("mechanism.sequence.seconds", String.format(java.util.Locale.ROOT, "%.2f", step.amount() / 20.0)), () -> set(i, amount(step, 20)));
                button(end - 20 - space, row, 18, Component.literal("+"), () -> set(i, amount(step, 5)));
                if (space > 0) button(end - 50, row, 48, Component.translatable("mechanism.sequence.where"), "mechanism.sequence.where.hint", () -> Ruler.pick("mechanism.ruler.pick_signal", at -> {
                    steps.set(i, new Step(step.act(), 0, step.amount(), at.immutable()));
                    minecraft.gui.setScreen(this);
                }));
            }
            case SOUND -> button(86, row, end - 88, Component.translatable("mechanism.sound." + Math.floorMod(step.amount(), Step.SOUNDS)), () -> set(i, new Step(step.act(), 0, (step.amount() + 1) % Step.SOUNDS, step.pos())));
        }
        button(end, row, 18, Component.literal("↑"), () -> change(() -> steps.add(i - 1, steps.remove(i)))).active = i > 0;
        button(end + 19, row, 18, Component.literal("↓"), () -> change(() -> steps.add(i + 1, steps.remove(i)))).active = i < steps.size() - 1;
        button(end + 38, row, 18, Component.literal("×"), () -> change(() -> steps.remove(i)));
    }

    private static Step amount(Step step, int by) { return new Step(step.act(), step.target(), Math.clamp(step.amount() + by, 1, Step.LONGEST), step.pos()); }

    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        change(() -> scroll -= (int) Math.signum(scrollY));
        return true;
    }
}
