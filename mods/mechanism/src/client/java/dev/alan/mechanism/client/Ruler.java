package dev.alan.mechanism.client;

import dev.alan.mechanism.FloorSignBlockEntity;
import dev.alan.mechanism.Frame;
import dev.alan.mechanism.Kind;
import dev.alan.mechanism.Mechanism;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.SwitchBlockEntity;
import dev.alan.mechanism.Triggers;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What one does with the ruler in the hand. All of it is planned here; the server only hears of it when it is finished. */
public final class Ruler {
    static final double RANGE = 64;

    /** A side of the frame that is being pulled. @param at where it was taken hold of */
    record Pull(Direction side, Vec3 at, Frame before) {}

    private static @Nullable BlockPos first;
    /** What is being made or changed. */
    private static @Nullable Mechanism draft;
    private static @Nullable Pull pull;
    private static boolean pulled, down;
    /** The switch or sign whose connections are being made. */
    private static @Nullable BlockPos from;
    /** What to do with the next block that is clicked. */
    private static @Nullable Consumer<BlockPos> picking;
    private static List<Mechanism> near = List.of();

    private Ruler() {}

    public static @Nullable Mechanism draft() { return draft; }
    static void draft(Mechanism mechanism) { draft = mechanism; }
    static @Nullable BlockPos first() { return first; }
    static @Nullable BlockPos from() { return from; }
    public static List<Mechanism> near() { return near; }
    static @Nullable Mechanism near(int id) {
        for (Mechanism mechanism : near) if (mechanism.id() == id) return mechanism;
        return null;
    }

    static void forget() {
        first = null;
        draft = null;
        pull = null;
        from = null;
        picking = null;
    }

    static boolean held(@Nullable Player player) { return player != null && player.getMainHandItem().is(MechanismsMod.RULER); }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Near.TYPE, (what, context) -> near = what.all());
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Answer.TYPE, (what, context) -> {
            if (!what.ok()) return;
            draft = null;
            first = null;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(() -> {
            forget();
            near = List.of();
        }));
        // Failing on the client keeps the click from being sent.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> use(player));
        UseItemCallback.EVENT.register((player, level, hand) -> use(player));
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> use(player));
        ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            if (!held(player)) return false;
            if (clicks > 0) hit(player);
            return true;
        });
        ClientTickEvents.END_CLIENT_TICK.register(Ruler::tick);
    }

    static void say(String key, Object... more) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.sendOverlayMessage(Component.translatable(key, more));
    }

    static @Nullable BlockPos target(LocalPlayer player) {
        return player.pick(RANGE, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    private static InteractionResult use(Player who) {
        if (!who.level().isClientSide() || !held(who) || !(who instanceof LocalPlayer player)) return InteractionResult.PASS;
        // The game repeats the click while the button is held.
        if (!down) {
            down = true;
            click(player);
        }
        return InteractionResult.FAIL;
    }

    private static void click(LocalPlayer player) {
        BlockPos at = target(player);
        if (picking != null) {
            if (at == null) return;
            var then = picking;
            picking = null;
            then.accept(at);
            return;
        }
        if (draft != null) {
            pull = side(player, draft.frame());
            pulled = false;
            if (pull == null) say("mechanism.ruler.framed");
            return;
        }
        if (at == null) return;
        if (first != null) {
            var frame = Frame.of(first, at);
            if (!frame.fits()) say("mechanism.problem.too_large");
            else {
                Kind kind = frame.size(Direction.Axis.Y) == 1 && frame.size(Direction.Axis.X) > 1 && frame.size(Direction.Axis.Z) > 1 ? Kind.LIFT : Kind.SLIDE;
                draft = new Mechanism(0, player.getUUID(), player.level().dimension(), frame, Mechanism.Plan.usual("", kind, frame), Triggers.usual(kind), Mechanism.State.HOME);
                first = null;
                say("mechanism.ruler.framed");
            }
            return;
        }
        BlockEntity there = player.level().getBlockEntity(at);
        if (there instanceof SwitchBlockEntity || there instanceof FloorSignBlockEntity) {
            if (player.isSecondaryUseActive()) {
                if (there instanceof SwitchBlockEntity one) Minecraft.getInstance().gui.setScreen(new SequenceScreen(at, one));
                else if (there instanceof FloorSignBlockEntity sign) Minecraft.getInstance().gui.setScreen(new SignScreen(at, sign.name(), sign.floor()));
            } else {
                from = at.equals(from) ? null : at;
                say(from == null ? "mechanism.ruler.link_done" : there instanceof SwitchBlockEntity ? "mechanism.ruler.link" : "mechanism.ruler.link_sign");
            }
            return;
        }
        Mechanism mechanism = at(at);
        if (from != null) {
            if (mechanism != null) ClientPlayNetworking.send(new Payloads.Link(from, mechanism.id()));
            else {
                from = null;
                say("mechanism.ruler.link_done");
            }
            return;
        }
        if (mechanism == null) {
            first = at;
            say("mechanism.ruler.first");
        } else if (player.isSecondaryUseActive()) {
            draft = mechanism;
            Minecraft.getInstance().gui.setScreen(new MechanismScreen());
        } else say("mechanism.ruler.belongs", name(mechanism));
    }

    static Component name(Mechanism mechanism) { return dev.alan.mechanism.Mechanisms.name(mechanism); }

    private static void hit(LocalPlayer player) {
        if (player.isSecondaryUseActive()) {
            if (draft != null || first != null || from != null || picking != null) say("mechanism.ruler.dropped");
            forget();
            return;
        }
        BlockPos at = target(player);
        if (draft != null && at != null && draft.frame().inside(at)) draft = framed(draft, draft.frame().flip(at));
    }

    static Mechanism framed(Mechanism mechanism, Frame frame) { return new Mechanism(mechanism.id(), mechanism.owner(), mechanism.dimension(), frame, mechanism.plan(), mechanism.triggers(), mechanism.state()); }

    /** The mechanism that a block belongs to, as far as the client knows; one that is open is found where it is now. */
    static @Nullable Mechanism at(BlockPos pos) {
        for (Mechanism mechanism : near) if (dev.alan.mechanism.Mechanisms.covers(mechanism, pos)) return mechanism;
        // The blocks of an open one may be inside a wall, so its frame has to do.
        for (Mechanism mechanism : near) if (mechanism.frame().inside(pos)) return mechanism;
        return null;
    }

    /** Leaves the screen until a block has been clicked. */
    static void pick(String hint, Consumer<BlockPos> then) {
        Minecraft.getInstance().gui.setScreen(null);
        picking = then;
        down = true;
        say(hint);
    }

    // --- pulling the sides

    static AABB box(Frame frame) { return AABB.encapsulatingFullBlocks(frame.min(), frame.max()); }

    /** The side one looks at; from inside, the one at the back. */
    static @Nullable Pull side(LocalPlayer player, Frame frame) {
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1);
        AABB box = box(frame);
        double enter = Double.NEGATIVE_INFINITY, leave = Double.POSITIVE_INFINITY;
        Direction in = null, out = null;
        for (var axis : Direction.Axis.VALUES) {
            double start = eye.get(axis), step = look.get(axis);
            if (Math.abs(step) < 1e-7) {
                if (start < box.min(axis) || start > box.max(axis)) return null;
                continue;
            }
            double low = (box.min(axis) - start) / step, high = (box.max(axis) - start) / step;
            var towards = Direction.fromAxisAndDirection(axis, step > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
            if (Math.min(low, high) > enter) {
                enter = Math.min(low, high);
                in = towards.getOpposite();
            }
            if (Math.max(low, high) < leave) {
                leave = Math.max(low, high);
                out = towards;
            }
        }
        if (enter > leave || leave < 0) return null;
        double t = enter >= 0 ? enter : leave;
        return t > RANGE ? null : new Pull(enter >= 0 ? in : out, eye.add(look.scale(t)), frame);
    }

    /** How far along the line through {@code at} one now looks. */
    static double along(Vec3 at, Vec3 way, Vec3 eye, Vec3 look) {
        double b = way.dot(look), rest = 1 - b * b;
        if (rest < 1e-4) return 0;
        Vec3 w = at.subtract(eye);
        return (b * look.dot(w) - way.dot(w)) / rest;
    }

    static Frame pulled(Frame frame, Direction side, int by, int most) {
        var axis = side.getAxis();
        by = Math.clamp(by, 1 - frame.size(axis), most - frame.size(axis));
        return side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? frame.resized(frame.min(), frame.max().relative(side, by)) : frame.resized(frame.min().relative(side, by), frame.max());
    }

    private static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        boolean button = client.options.keyUse.isDown();
        if (player == null || client.gui.screen() != null) {
            if (!button) down = false;
            pull = null;
            if (player != null && held(player)) Outlines.draw(client, player);
            return;
        }
        if (pull != null && draft != null && held(player)) {
            var before = pull.before;
            int by = (int) Math.round(along(pull.at, pull.side.getUnitVec3(), player.getEyePosition(), player.getViewVector(1)));
            if (by != 0) pulled = true;
            if (button) {
                var frame = pulled(before, pull.side, by, Frame.MOST_SIDE);
                if (!frame.equals(draft.frame())) {
                    // A door that went exactly as far as it is wide still does.
                    var plan = draft.plan();
                    if (plan.distance() == Mechanism.Plan.full(plan.kind(), plan.way(), draft.frame())) plan = plan.withDistance(Mechanism.Plan.full(plan.kind(), plan.way(), frame));
                    draft = new Mechanism(draft.id(), draft.owner(), draft.dimension(), frame, plan, draft.triggers(), draft.state());
                }
            } else {
                pull = null;
                if (!pulled) client.gui.setScreen(new MechanismScreen());
            }
        }
        if (!button) down = false;
        if (held(player)) Outlines.draw(client, player);
    }

    // --- changes from the screens

    static void knockAt(@Nullable BlockPos pos) { if (draft != null) draft = with(draft.triggers().withKnockAt(Optional.ofNullable(pos))); }
    static Mechanism with(Triggers triggers) { return new Mechanism(draft.id(), draft.owner(), draft.dimension(), draft.frame(), draft.plan(), triggers, draft.state()); }
    static Mechanism with(Mechanism.Plan plan) { return new Mechanism(draft.id(), draft.owner(), draft.dimension(), draft.frame(), plan, draft.triggers(), draft.state()); }

    static void signal(BlockPos pos, boolean open) {
        if (draft == null) return;
        var signals = new ArrayList<>(draft.triggers().signals());
        signals.removeIf(signal -> signal.pos().equals(pos));
        if (signals.size() < Triggers.MOST_SIGNALS) signals.add(new Triggers.Signal(pos, open));
        draft = with(draft.triggers().withSignals(signals));
    }
}
