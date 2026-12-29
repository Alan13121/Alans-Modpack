package dev.alan.mechanism.client;

import dev.alan.mechanism.Kind;
import dev.alan.mechanism.Mechanism;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.Speed;
import dev.alan.mechanism.Steps;
import dev.alan.mechanism.Triggers;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** What the framed blocks should do, and when. The world beside it shows what will come of it. */
public final class MechanismScreen extends ScrollScreen {
    private static final int ROWS = 10;
    private static boolean second;
    private EditBox name;

    MechanismScreen() { super(Component.translatable("mechanism.screen.title")); }

    /** Opens the page on which one has just been picking a block. */
    static void again(boolean triggers) {
        second = triggers;
        net.minecraft.client.Minecraft.getInstance().gui.setScreen(new MechanismScreen());
    }

    private static Component option(String key, Component value) { return Component.translatable("options.generic_value", Component.translatable(key), value); }
    private static Component number(String key, int number, String none) { return option(key, number == 0 ? Component.translatable(none) : Component.literal(Integer.toString(number))); }

    private void plan(Mechanism.Plan plan) { change(() -> Ruler.draft(Ruler.with(plan))); }
    private void triggers(Triggers triggers) { change(() -> Ruler.draft(Ruler.with(triggers))); }

    @Override protected void init() {
        Mechanism draft = Ruler.draft();
        if (draft == null) {
            onClose();
            return;
        }
        sheet(12, 176, ROWS);
        int half = inner() / 2;
        button(0, 0, half - 1, Component.translatable("mechanism.screen.shape"), () -> change(() -> second = false)).chosen(!second);
        button(half + 1, 0, half - 1, Component.translatable("mechanism.screen.triggers"), () -> change(() -> second = true)).chosen(second);
        if (second) triggersPage(draft, half);
        else shapePage(draft, half);
        button(0, ROWS - 1, half - 1, Component.translatable(draft.id() == 0 ? "mechanism.screen.make" : "mechanism.screen.save"), () -> {
            ClientPlayNetworking.send(new Payloads.Save(Ruler.draft()));
            onClose();
        });
        button(half + 1, ROWS - 1, half - 1, Component.translatable("mechanism.screen.drop"), "mechanism.screen.drop.hint", () -> {
            Ruler.forget();
            onClose();
        });
        if (draft.id() == 0) return;
        button(0, ROWS - 2, half - 1, Component.translatable("mechanism.screen.try"), "mechanism.screen.try.hint", () -> ClientPlayNetworking.send(new Payloads.Try(draft.id())));
        button(half + 1, ROWS - 2, half - 1, Component.translatable("mechanism.screen.remove"), "mechanism.screen.remove.hint", () -> {
            ClientPlayNetworking.send(new Payloads.Remove(draft.id()));
            onClose();
        });
    }

    private void stepper(int row, Component text, String hint, Runnable less, Runnable more) {
        button(0, row, 18, Component.literal("-"), less);
        button(20, row, inner() - 40, text, hint, more);
        button(inner() - 18, row, 18, Component.literal("+"), more);
    }

    private static List<Direction> ways(Kind kind) {
        var ways = new ArrayList<Direction>();
        for (Direction way : Direction.values()) if (kind.allows(way) && (kind != Kind.SPLIT || way.getAxisDirection() == Direction.AxisDirection.POSITIVE)) ways.add(way);
        return ways;
    }

    private void shapePage(Mechanism draft, int half) {
        var plan = draft.plan();
        name = addRenderableWidget(new EditBox(font, left + EDGE + 1, row(1), inner() - 2, HIGH, name, Component.translatable("mechanism.screen.name")));
        name.setMaxLength(Mechanism.Plan.LONGEST_NAME);
        name.setHint(Component.translatable("mechanism.screen.name"));
        name.setValue(plan.name());
        name.setResponder(text -> { if (Ruler.draft() != null) Ruler.draft(Ruler.with(Ruler.draft().plan().withName(text))); });
        int third = inner() / 3, quarter = inner() / 4;
        for (Kind kind : Kind.values()) {
            // Three above and four below.
            boolean above = kind.ordinal() < 3;
            var button = button(above ? kind.ordinal() * third : (kind.ordinal() - 3) * quarter, above ? 2 : 3, (above ? third : quarter) - 1, Component.translatable(kind.key() + ".short"), kind.key() + ".hint", () -> change(() -> {
                var now = Ruler.draft();
                Ruler.draft(Ruler.with(Mechanism.Plan.usual(now.plan().name(), kind, now.frame())));
                // What somebody chose stays, but a secret door that nobody can knock on would be of no use.
                if (now.triggers().equals(Triggers.usual(now.plan().kind()))) Ruler.draft(Ruler.with(Triggers.usual(kind)));
                else if (kind == Kind.SECRET && now.triggers().knock() == 0) Ruler.draft(Ruler.with(now.triggers().withKnock(1)));
            }));
            button.chosen(plan.kind() == kind);
        }
        button(0, 4, draft.stairs() ? half - 1 : inner(), option("mechanism.screen.speed", Component.translatable(plan.speed().key())), () -> plan(Ruler.draft().plan().withSpeed(Speed.values()[(plan.speed().ordinal() + 1) % Speed.values().length])));
        if (draft.stairs()) {
            // Straight ones begin at one end or the other.
            int turns = Steps.straight(draft.frame()) ? 2 : Steps.TURNS, turn = plan.turn() % turns;
            button(half + 1, 4, half - 1, Component.translatable("mechanism.screen.turn", turn + 1, turns), "mechanism.screen.turn.hint", () -> plan(Ruler.draft().plan().withTurn((turn + 1) % turns)));
        }
        if (draft.lift()) {
            button(0, 5, inner(), option("mechanism.screen.steer", CommonComponents.optionStatus(plan.steer())), "mechanism.screen.steer.hint", () -> plan(Ruler.draft().plan().withSteer(!plan.steer())));
            return;
        }
        var ways = ways(plan.kind());
        String way = plan.kind() == Kind.SPLIT ? "mechanism.axis." + plan.way().getAxis().getSerializedName() : "mechanism.way." + plan.way().getSerializedName();
        button(0, 5, half - 1, Component.translatable(way), "mechanism.screen.way.hint", () -> {
            Direction next = ways.get((ways.indexOf(plan.way()) + 1) % ways.size());
            plan(Ruler.draft().plan().withWay(next).withDistance(Mechanism.Plan.full(plan.kind(), next, draft.frame())));
        });
        button(half + 1, 5, half - 1, option("mechanism.screen.into", CommonComponents.optionStatus(plan.into())), "mechanism.screen.into.hint", () -> plan(Ruler.draft().plan().withInto(!plan.into())));
        stepper(6, option("mechanism.screen.distance", Component.literal(Integer.toString(plan.distance()))), "mechanism.screen.distance.hint",
            () -> plan(Ruler.draft().plan().withDistance(Math.max(1, plan.distance() - 1))), () -> plan(Ruler.draft().plan().withDistance(Math.min(Mechanism.Plan.MOST_DISTANCE, plan.distance() + 1))));
        stepper(7, plan.close() == 0 ? Component.translatable("mechanism.screen.stays") : Component.translatable("mechanism.screen.closes", plan.close()), "mechanism.screen.close.hint",
            () -> plan(Ruler.draft().plan().withClose(Math.max(0, plan.close() - 1))), () -> plan(Ruler.draft().plan().withClose(Math.min(Mechanism.Plan.MOST_CLOSE, plan.close() + 1))));
    }

    private void triggersPage(Mechanism draft, int half) {
        var triggers = draft.triggers();
        int row = 1;
        if (!draft.lift()) {
            stepper(row++, number("mechanism.screen.near", triggers.near(), "options.off"), "mechanism.screen.near.hint", () -> triggers(triggers.withNear(Math.max(0, triggers.near() - 1))), () -> triggers(triggers.withNear(Math.min(Triggers.MOST_NEAR, triggers.near() + 1))));
            button(0, row++, inner(), option("mechanism.screen.who", Component.translatable(triggers.who().key())), () -> triggers(triggers.withWho(Triggers.Who.values()[(triggers.who().ordinal() + 1) % 3]))).active = triggers.near() > 0;
            button(0, row, half - 1, number("mechanism.screen.knock", triggers.knock(), "options.off"), "mechanism.screen.knock.hint", () -> triggers(triggers.withKnock(triggers.knock() == 0 ? 1 : triggers.knock() == 1 ? 3 : 0)));
            button(half + 1, row++, half - 1, Component.translatable(triggers.knockAt().isPresent() ? "mechanism.screen.knock_at.one" : "mechanism.screen.knock_at.any"), "mechanism.screen.knock_at.hint", () -> {
                if (triggers.knockAt().isPresent()) triggers(triggers.withKnockAt(java.util.Optional.empty()));
                else Ruler.pick("mechanism.ruler.pick_knock", pos -> {
                    Ruler.knockAt(pos);
                    again(true);
                });
            }).active = triggers.knock() > 0;
            button(0, row++, inner(), option("mechanism.screen.clock", Component.translatable(triggers.clock().key())), () -> triggers(triggers.withClock(Triggers.Clock.values()[(triggers.clock().ordinal() + 1) % 3])));
        }
        button(0, row++, inner(), option("mechanism.screen.redstone", CommonComponents.optionStatus(triggers.redstone())), draft.lift() ? "mechanism.screen.redstone.lift" : "mechanism.screen.redstone.hint", () -> triggers(triggers.withRedstone(!triggers.redstone())));
        boolean room = triggers.signals().size() < Triggers.MOST_SIGNALS;
        button(0, row, half - 1, Component.translatable("mechanism.screen.signal.moving"), "mechanism.screen.signal.hint", () -> signal(false)).active = room;
        button(half + 1, row++, half - 1, Component.translatable("mechanism.screen.signal.open"), "mechanism.screen.signal.hint", () -> signal(true)).active = room;
        button(0, row, inner(), Component.translatable("mechanism.screen.signal.none", triggers.signals().size()), () -> triggers(triggers.withSignals(List.of()))).active = !triggers.signals().isEmpty();
    }

    private void signal(boolean open) {
        Ruler.pick("mechanism.ruler.pick_signal", pos -> {
            Ruler.signal(pos, open);
            again(true);
        });
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        Mechanism draft = Ruler.draft();
        if (draft == null || !draft.lift()) return;
        int y = row(second ? 5 : 6);
        for (var line : font.split(Component.translatable(second ? "mechanism.screen.lift.switches" : "mechanism.screen.lift.signs"), inner())) {
            g.text(font, line, left + EDGE, y, INK, false);
            y += 10;
        }
    }
}
