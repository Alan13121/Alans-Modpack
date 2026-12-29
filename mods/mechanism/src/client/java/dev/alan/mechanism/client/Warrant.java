package dev.alan.mechanism.client;

import dev.alan.mechanism.Frame;
import dev.alan.mechanism.MechanismsMod;
import dev.alan.mechanism.Order;
import dev.alan.mechanism.Payloads;
import dev.alan.mechanism.Puppet;
import java.util.Optional;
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
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What one does with the warrant in the hand: an area as with the ruler, chests to bring things to and to take them from, and then the puppets it is for. */
public final class Warrant {
    private static final int GOLD = 0xFFF2C14E, RED = 0xFFE0705A, JADE = 0xFF78ECE2;
    /** Ticks for which an area is shown without the warrant in the hand. */
    private static final int SHOWN = 200;

    private static @Nullable BlockPos first, depot, from;
    private static @Nullable Frame area;
    private static Ruler.@Nullable Pull pull;
    private static boolean down;
    private static @Nullable ResourceKey<Level> dimension;
    private static int shown;

    private Warrant() {}

    public static @Nullable Frame area() { return area; }
    public static @Nullable BlockPos depot() { return depot; }
    public static @Nullable BlockPos from() { return from; }

    /** For tests, which do not click on both corners. */
    public static void frame(Frame what) { area = what; }

    static void forget() {
        first = depot = from = null;
        area = null;
        pull = null;
        shown = 0;
    }

    /** Shows what a puppet has been told, so that it can be seen and changed. */
    static void show(Order order) {
        forget();
        dimension = order.dimension();
        area = order.area().orElse(null);
        depot = order.depot().orElse(null);
        from = order.from().orElse(null);
        shown = SHOWN;
    }

    private static boolean held(@Nullable Player player) { return player != null && player.getMainHandItem().is(MechanismsMod.WARRANT); }

    static void register() {
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(Warrant::forget));
        // Failing on the client keeps the click from being sent.
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> use(player, null));
        UseItemCallback.EVENT.register((player, level, hand) -> use(player, null));
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> use(player, entity));
        ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            if (!held(player)) return false;
            if (clicks > 0 && player.isSecondaryUseActive()) {
                forget();
                Ruler.say("mechanism.ruler.dropped");
            }
            return true;
        });
        ClientTickEvents.END_CLIENT_TICK.register(Warrant::tick);
    }

    private static InteractionResult use(Player who, @Nullable Entity entity) {
        if (!who.level().isClientSide() || !held(who) || !(who instanceof LocalPlayer player)) return InteractionResult.PASS;
        // With nothing to tell it, a puppet does what it does for an empty hand.
        if (!down && entity instanceof Puppet && (player.isSecondaryUseActive() || area == null && depot == null && from == null)) return InteractionResult.PASS;
        if (!down) {
            down = true;
            if (entity instanceof Puppet puppet) ClientPlayNetworking.send(new Payloads.Assign(puppet.getId(), Optional.ofNullable(area), Optional.ofNullable(depot), Optional.ofNullable(from)));
            else click(player);
        }
        return InteractionResult.FAIL;
    }

    private static void click(LocalPlayer player) {
        BlockPos at = Ruler.target(player);
        if (at != null && first == null && player.level().getBlockEntity(at) instanceof Container) {
            if (player.isSecondaryUseActive()) {
                from = at.equals(from) ? null : at;
                if (at.equals(depot)) depot = null;
                Ruler.say(from == null ? "mechanism.warrant.chest_off" : "mechanism.warrant.from");
            } else {
                depot = at.equals(depot) ? null : at;
                if (at.equals(from)) from = null;
                Ruler.say(depot == null ? "mechanism.warrant.chest_off" : "mechanism.warrant.depot");
            }
            return;
        }
        if (area != null && player.isSecondaryUseActive()) {
            Minecraft.getInstance().gui.setScreen(new DrawScreen(area));
            return;
        }
        if (area != null) {
            pull = Ruler.side(player, area);
            if (pull == null) Ruler.say("mechanism.warrant.framed");
            return;
        }
        if (at == null) return;
        if (first == null) {
            first = at;
            Ruler.say("mechanism.ruler.first");
            return;
        }
        var frame = Frame.of(first, at);
        if (!Order.fits(frame)) {
            Ruler.say("mechanism.warrant.too_large", Order.MOST_SIDE);
            return;
        }
        area = frame;
        first = null;
        Ruler.say("mechanism.warrant.framed");
    }

    private static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        boolean button = client.options.keyUse.isDown();
        if (!button) down = false;
        if (player == null) return;
        if (dimension != player.level().dimension()) {
            forget();
            dimension = player.level().dimension();
        }
        if (shown > 0) shown--;
        if (!held(player) || client.gui.screen() != null) pull = null;
        if (pull != null && area != null) {
            if (button) area = Ruler.pulled(pull.before(), pull.side(), (int) Math.round(Ruler.along(pull.at(), pull.side().getUnitVec3(), player.getEyePosition(), player.getViewVector(1))), Order.MOST_SIDE);
            else pull = null;
        }
        if (held(player) || shown > 0) draw(client, player);
    }

    private static void draw(Minecraft client, LocalPlayer player) {
        try (var ignored = client.collectPerTickGizmos()) {
            if (first != null) {
                Gizmos.cuboid(first, 0.01f, GizmoStyle.stroke(GOLD, 3)).setAlwaysOnTop();
                BlockPos at = Ruler.target(player);
                if (at != null) {
                    var frame = Frame.of(first, at);
                    boolean fits = Order.fits(frame);
                    Gizmos.cuboid(Ruler.box(frame).inflate(0.02), GizmoStyle.strokeAndFill(fits ? GOLD : RED, 2, fits ? 0x20F2C14E : 0x30E0705A)).setAlwaysOnTop();
                }
            }
            if (area != null) {
                AABB box = Ruler.box(area);
                Gizmos.cuboid(box.inflate(0.015), GizmoStyle.strokeAndFill(GOLD, 3, 0x14F2C14E)).setAlwaysOnTop();
                label(area.size(Direction.Axis.X) + "×" + area.size(Direction.Axis.Y) + "×" + area.size(Direction.Axis.Z), box.getCenter().with(Direction.Axis.Y, box.maxY + 0.4), GOLD);
            }
            chest(depot, "mechanism.warrant.depot.name", JADE);
            chest(from, "mechanism.warrant.from.name", RED);
        }
    }

    private static void chest(@Nullable BlockPos pos, String name, int colour) {
        if (pos == null) return;
        Gizmos.cuboid(pos, 0.03f, GizmoStyle.stroke(colour, 3)).setAlwaysOnTop();
        label(Component.translatable(name).getString(), Vec3.atCenterOf(pos).add(0, 0.9, 0), colour);
    }

    private static void label(String text, Vec3 at, int colour) { Gizmos.billboardText(text, at, TextGizmo.Style.forColorAndCentered(colour).withScale(0.5f)).setAlwaysOnTop(); }
}
