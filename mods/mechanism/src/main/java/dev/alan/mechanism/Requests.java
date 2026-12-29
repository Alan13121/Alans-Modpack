package dev.alan.mechanism;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What players ask for with the ruler and in its screens. Nothing the client says is taken for granted. */
final class Requests {
    private static final Map<UUID, List<Mechanism>> SHOWN = new HashMap<>();

    private Requests() {}

    static void clear() { SHOWN.clear(); }
    static void left(ServerPlayer player) { SHOWN.remove(player.getUUID()); }

    static void register() {
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Save.TYPE, (what, context) -> {
            var wanted = what.mechanism();
            var plan = wanted.plan().withName(clean(wanted.plan().name(), Mechanism.Plan.LONGEST_NAME));
            wanted = new Mechanism(wanted.id(), wanted.owner(), wanted.dimension(), wanted.frame(), plan, wanted.triggers(), Mechanism.State.HOME);
            var result = Mechanisms.save(context.player(), wanted);
            context.player().sendOverlayMessage(result.ok() ? Component.translatable(wanted.id() == 0 ? "mechanism.made" : "mechanism.changed") : result.message());
            ServerPlayNetworking.send(context.player(), new Payloads.Answer(result.ok()));
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Remove.TYPE, (what, context) -> {
            var result = Mechanisms.remove(context.player(), what.mechanism());
            context.player().sendOverlayMessage(result.ok() ? Component.translatable("mechanism.removed") : result.message());
            ServerPlayNetworking.send(context.player(), new Payloads.Answer(result.ok()));
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Try.TYPE, (what, context) -> {
            var mechanism = near(context.player(), what.mechanism());
            if (mechanism != null) Mechanisms.toggle(context.player().level(), mechanism.id(), context.player());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Link.TYPE, (what, context) -> link(context.player(), what.from(), what.mechanism()));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Write.TYPE, (what, context) -> {
            if (!reaches(context.player(), what.pos()) || !(context.player().level().getBlockEntity(what.pos()) instanceof SwitchBlockEntity entity)) return;
            if (what.plain()) entity.look(null);
            entity.sequence(what.sequence());
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.SaveSign.TYPE, (what, context) -> {
            if (!reaches(context.player(), what.pos()) || !(context.player().level().getBlockEntity(what.pos()) instanceof FloorSignBlockEntity sign)) return;
            sign.set(clean(what.name(), FloorSignBlockEntity.LONGEST_NAME), what.floor());
            Lifts.look(context.player().level(), sign);
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Assemble.TYPE, (what, context) -> tell(context.player(), Puppets.assemble(context.player(), what.bench(), what.look()), "mechanism.bench.made"));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Change.TYPE, (what, context) -> {
            if (context.player().level().getEntity(what.puppet()) instanceof Puppet puppet) tell(context.player(), Puppets.change(context.player(), puppet, what.look()), "mechanism.bench.changed");
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Assign.TYPE, (what, context) -> {
            if (context.player().level().getEntity(what.puppet()) instanceof Puppet puppet) tell(context.player(), Puppets.assign(context.player(), puppet, what.area(), what.depot(), what.from()), "mechanism.warrant.given");
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Draw.TYPE, (what, context) -> tell(context.player(), Blueprints.draw(context.player(), what.area(), clean(what.name(), Blueprint.LONGEST_NAME)), "mechanism.scroll.drawing"));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Rename.TYPE, (what, context) -> Blueprints.rename(context.player(), clean(what.name(), Blueprint.LONGEST_NAME)));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Copy.TYPE, (what, context) -> Blueprints.copy(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.AskPlan.TYPE, (what, context) -> Blueprints.ask(context.player(), what.plan()));
        ServerPlayNetworking.registerGlobalReceiver(Payloads.Build.TYPE, (what, context) -> {
            if (context.player().level().getEntity(what.puppet()) instanceof Puppet puppet) Puppets.build(context.player(), puppet, what.at(), what.turn(), problem -> tell(context.player(), problem, "mechanism.scroll.given"));
        });
        ServerPlayNetworking.registerGlobalReceiver(Payloads.GoTo.TYPE, (what, context) -> Lifts.choose(context.player(), what.lift(), what.at()));
    }

    private static void tell(ServerPlayer player, @Nullable Component problem, String done) { player.sendOverlayMessage(problem == null ? Component.translatable(done) : problem); }

    private static String clean(String text, int longest) {
        String clean = StringUtil.filterText(text).strip();
        return clean.length() > longest ? clean.substring(0, longest) : clean;
    }

    private static boolean reaches(ServerPlayer player, BlockPos pos) {
        return !player.isSpectator() && player.mayBuild() && player.level().isLoaded(pos) && player.position().distanceToSqr(Vec3.atCenterOf(pos)) < Mechanisms.REACH * Mechanisms.REACH;
    }

    private static Mechanism near(ServerPlayer player, int id) {
        Mechanism mechanism = Mechanisms.store(player.level()).get(id);
        if (mechanism == null || player.isSpectator() || mechanism.dimension() != player.level().dimension() || !shows(player, mechanism)) return null;
        return mechanism;
    }

    /** The switch may be far away, even where nothing is loaded; the player only has to stand at the mechanism. */
    private static void link(ServerPlayer player, BlockPos from, int id) {
        ServerLevel level = player.level();
        var mechanism = near(player, id);
        if (mechanism == null || !player.mayBuild() || !level.isInWorldBounds(from)) return;
        var entity = level.getBlockEntity(from);
        boolean linked;
        if (entity instanceof SwitchBlockEntity one) linked = one.link(id);
        else if (entity instanceof FloorSignBlockEntity sign && !mechanism.lift()) {
            linked = sign.link(id);
            var lift = Lifts.of(level, from);
            if (linked && lift != null && !Mechanisms.moving(lift.id()) && lift.state().at() == sign.floor() - lift.frame().min().getY()) Mechanisms.hold(level, id, true, true, null);
        } else return;
        player.sendOverlayMessage(Component.translatable(linked ? "mechanism.linked" : "mechanism.unlinked", Mechanisms.name(mechanism)));
    }

    private static boolean shows(ServerPlayer player, Mechanism mechanism) {
        Frame now = mechanism.now(), home = mechanism.frame();
        return apart(player, home) <= Mechanisms.REACH || apart(player, now) <= Mechanisms.REACH;
    }

    private static double apart(ServerPlayer player, Frame frame) {
        double x = Math.max(0, Math.max(frame.min().getX() - player.getX(), player.getX() - frame.max().getX() - 1)), z = Math.max(0, Math.max(frame.min().getZ() - player.getZ(), player.getZ() - frame.max().getZ() - 1));
        return Math.max(x, z);
    }

    /** Tells every player about the mechanisms around, twice a second at most and only when something has changed. */
    static void tick(ServerLevel level) {
        if (level.getGameTime() % 10 != 0) return;
        var all = Mechanisms.store(level).in(level.dimension());
        for (ServerPlayer player : level.players()) {
            var near = all.stream().filter(mechanism -> shows(player, mechanism)).map(Mechanism::brief).toList();
            if (near.equals(SHOWN.put(player.getUUID(), near)) || !ServerPlayNetworking.canSend(player, Payloads.Near.TYPE)) continue;
            ServerPlayNetworking.send(player, new Payloads.Near(near));
        }
    }
}
