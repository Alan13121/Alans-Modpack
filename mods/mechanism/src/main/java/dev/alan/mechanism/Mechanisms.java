package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/** What makes the mechanisms of a world go. Everything here runs on the server. */
public final class Mechanisms {
    /** What need not be saved. */
    private static final class Live {
        boolean moving;
        /** What keeps it open at the moment; null until it has been looked at once. */
        @Nullable Boolean near, powered, day;
        /** Ticks since nobody has needed it open. */
        int idle;
        /** When to try again after something was in the way. */
        long later;
        /** Whether it goes by itself, so that it waits when something is in the way instead of giving up. */
        boolean patient;
        @Nullable UUID asker;
        int knocks;
        long knocked;
    }

    private static final Map<Integer, Live> LIVE = new HashMap<>();
    /** How far a player may be from what they build. */
    public static final int REACH = 72;

    private Mechanisms() {}

    static void clear() { LIVE.clear(); }

    private static Live live(int id) { return LIVE.computeIfAbsent(id, key -> new Live()); }
    static MechanismStore store(ServerLevel level) { return MechanismStore.get(level.getServer()); }
    public static boolean moving(int id) { return live(id).moving; }

    /** The mechanism that a block belongs to as it is now, or null. */
    public static @Nullable Mechanism at(ServerLevel level, BlockPos pos, int except) {
        for (Mechanism mechanism : store(level).all()) if (mechanism.id() != except && mechanism.dimension() == level.dimension() && covers(mechanism, pos)) return mechanism;
        return null;
    }

    /** Whether one of its blocks is there now. */
    public static boolean covers(Mechanism mechanism, BlockPos pos) {
        int at = mechanism.state().at();
        if (mechanism.stairs() && at != 0) return mechanism.frame().has(pos.relative(mechanism.plan().way(), -mechanism.reach(pos, at)));
        if (!mechanism.shifted(at).inside(pos)) return false;
        if (mechanism.plan().kind() != Kind.SPLIT || at == 0) return mechanism.shifted(at).has(pos);
        for (var side : Direction.AxisDirection.values()) {
            BlockPos home = pos.relative(Direction.fromAxisAndDirection(mechanism.plan().way().getAxis(), side), -at);
            if (mechanism.frame().has(home) && mechanism.way(home).getAxisDirection() == side) return true;
        }
        return false;
    }

    // --- making and changing

    /** Checks everything a client says about a mechanism. */
    private static Moves.Result check(ServerPlayer player, Mechanism wanted) {
        String problem = wanted.problem();
        if (!problem.isEmpty()) return new Moves.Result(problem, null);
        ServerLevel level = player.level();
        if (player.isSpectator() || !player.mayBuild() || wanted.dimension() != level.dimension()) return new Moves.Result("not_allowed", null);
        var box = AABB.encapsulatingFullBlocks(wanted.frame().min(), wanted.frame().max());
        if (box.distanceToSqr(player.position()) > REACH * REACH) return new Moves.Result("too_far", null);
        for (Mechanism other : store(level).in(level.dimension())) if (other.id() != wanted.id() && other.frame().shares(wanted.frame())) return new Moves.Result("taken", other.frame().min());
        int count = 0;
        for (BlockPos pos : wanted.frame().all()) {
            if (!level.isLoaded(pos)) return new Moves.Result("unloaded", pos);
            var state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (state.is(MechanismsMod.FIXED) || state.getDestroySpeed(level, pos) < 0) return new Moves.Result("fixed", pos);
            if (!level.mayInteract(player, pos)) return new Moves.Result("not_allowed", pos);
            if (++count > Moves.MOST_BLOCKS) return new Moves.Result("too_many", null);
        }
        if (count == 0) return new Moves.Result("empty", null);
        if (level.structureManager().getStructureWithPieceAt(wanted.frame().min(), MechanismsMod.NOT_HERE).isValid()) return new Moves.Result("not_here", null);
        return Moves.Result.OK;
    }

    /** Makes a mechanism, or changes one. It goes home first if it has to be framed there. */
    public static Moves.Result save(ServerPlayer player, Mechanism wanted) {
        ServerLevel level = player.level();
        var store = store(level);
        Mechanism old = store.get(wanted.id());
        if (wanted.id() != 0 && (old == null || old.dimension() != level.dimension())) return new Moves.Result("gone", null);
        if (old != null) {
            boolean same = old.frame().equals(wanted.frame()) && old.plan().kind() == wanted.plan().kind() && old.plan().way() == wanted.plan().way() && old.plan().distance() == wanted.plan().distance();
            if (!same) {
                var home = home(level, old);
                if (!home.ok()) return home;
                old = store.get(old.id());
            } else if (wanted.frame().fits() && old.state().at() != 0) {
                // Its blocks are elsewhere, so there is nothing to look at.
                store.put(new Mechanism(old.id(), old.owner(), old.dimension(), old.frame(), wanted.plan(), wanted.triggers(), old.state()));
                LIVE.remove(old.id());
                Signals.refresh(level);
                return Moves.Result.OK;
            }
        }
        var result = check(player, wanted);
        if (!result.ok()) return result;
        int id = old == null ? store.nextId() : old.id();
        store.put(new Mechanism(id, old == null ? player.getUUID() : old.owner(), level.dimension(), wanted.frame(), wanted.plan(), wanted.triggers(), old == null ? Mechanism.State.HOME : old.state()));
        if (old != null && !moving(id)) LIVE.remove(id);
        Signals.refresh(level);
        if (old == null && wanted.plan().kind().door()) Guide.grant(player, "ch9/first_door");
        return Moves.Result.OK;
    }

    /** Makes one without asking whether it may be there. */
    public static int make(ServerLevel level, UUID owner, Frame frame, Mechanism.Plan plan, Triggers triggers) {
        var store = store(level);
        int id = store.nextId();
        store.put(new Mechanism(id, owner, level.dimension(), frame, plan, triggers, Mechanism.State.HOME));
        Signals.refresh(level);
        return id;
    }

    /** Puts it home at once, with everything it has inside walls. */
    private static Moves.Result home(ServerLevel level, Mechanism mechanism) {
        Moves.hurry(mechanism.id());
        mechanism = store(level).get(mechanism.id());
        if (mechanism.state().at() == 0) return Moves.Result.OK;
        store(level).put(mechanism.with(mechanism.state().wishing(0)));
        int id = mechanism.id();
        return Moves.jump(level, mechanism, 0, (there, groups, at, through) -> arrived(there, id, groups, at, through));
    }

    /** Takes a mechanism apart; its blocks stay, at home. */
    public static Moves.Result remove(ServerPlayer player, int id) {
        ServerLevel level = player.level();
        Mechanism mechanism = store(level).get(id);
        if (mechanism == null || mechanism.dimension() != level.dimension()) return new Moves.Result("gone", null);
        if (player.isSpectator() || !player.mayBuild()) return new Moves.Result("not_allowed", null);
        var box = AABB.encapsulatingFullBlocks(mechanism.now().min(), mechanism.now().max());
        if (box.distanceToSqr(player.position()) > REACH * REACH) return new Moves.Result("too_far", null);
        // A lift may stay on any storey.
        if (mechanism.lift()) Moves.hurry(id);
        else {
            var home = home(level, mechanism);
            if (!home.ok()) return home;
        }
        store(level).remove(id);
        LIVE.remove(id);
        Signals.refresh(level);
        return Moves.Result.OK;
    }

    /** Drops one whose blocks have been replaced anyway. */
    static void forget(ServerLevel level, int id) {
        store(level).remove(id);
        LIVE.remove(id);
        Moves.forget(id);
    }

    // --- wishes

    /** Asks a mechanism to open or close. It does so as soon as it can, even if it is not loaded now. */
    public static void want(ServerLevel level, int id, boolean open, @Nullable ServerPlayer asker) {
        Mechanism mechanism = store(level).get(id);
        if (mechanism == null) return;
        if (mechanism.lift()) Lifts.step(level, mechanism, open ? 1 : -1, true, asker);
        else go(level, mechanism, mechanism.place(open), asker, false);
    }

    /** Asks it to do the opposite of what it did last. A lift goes to the next storey. */
    public static void toggle(ServerLevel level, int id, @Nullable ServerPlayer asker) {
        Mechanism mechanism = store(level).get(id);
        if (mechanism == null) return;
        if (mechanism.lift()) Lifts.next(level, mechanism, asker);
        else go(level, mechanism, mechanism.place(!mechanism.wantsOpen()), asker, false);
    }

    /** A lever or plate keeps it open, or no longer does. @param atOnce whether it closes at once rather than after its time */
    public static void hold(ServerLevel level, int id, boolean on, boolean atOnce, @Nullable ServerPlayer asker) {
        Mechanism mechanism = store(level).get(id);
        if (mechanism == null) return;
        if (mechanism.lift()) {
            if (on) Lifts.next(level, mechanism, asker);
            return;
        }
        mechanism = mechanism.with(mechanism.state().holding(on));
        store(level).put(mechanism);
        live(id).idle = 0;
        if (on || atOnce || mechanism.plan().close() == 0) go(level, mechanism, mechanism.place(on), asker, true);
    }

    /** Sends a lift to some height. */
    public static void send(ServerLevel level, int id, int to) {
        Mechanism mechanism = store(level).get(id);
        if (mechanism != null) go(level, mechanism, to, null, false);
    }

    /** @param patient whether it tries again when something is in the way */
    static void go(ServerLevel level, Mechanism mechanism, int to, @Nullable ServerPlayer asker, boolean patient) {
        var live = live(mechanism.id());
        live.patient = patient;
        live.asker = asker == null ? null : asker.getUUID();
        live.later = 0;
        live.idle = 0;
        if (mechanism.state().wish() != to) store(level).put(mechanism.with(mechanism.state().wishing(to)));
    }

    // --- every tick

    /** The world that a mechanism is in, for those that are triggered from elsewhere. */
    static void tick(ServerLevel level) {
        for (Mechanism each : store(level).in(level.dimension())) {
            var live = live(each.id());
            if (live.moving || !loaded(level, each)) continue;
            triggers(level, each, live);
            Mechanism mechanism = store(level).get(each.id());
            if (mechanism.state().wish() != mechanism.state().at()) {
                if (level.getGameTime() >= live.later) start(level, mechanism, live);
            } else if (!mechanism.lift()) close(level, mechanism, live);
        }
    }

    private static boolean loaded(ServerLevel level, Mechanism mechanism) {
        for (int at : new int[] {mechanism.state().at(), mechanism.state().wish()}) {
            Frame frame = mechanism.shifted(at);
            for (int x = SectionPos.blockToSectionCoord(frame.min().getX() - 1); x <= SectionPos.blockToSectionCoord(frame.max().getX() + 1); x++)
                for (int z = SectionPos.blockToSectionCoord(frame.min().getZ() - 1); z <= SectionPos.blockToSectionCoord(frame.max().getZ() + 1); z++) if (!level.hasChunk(x, z)) return false;
        }
        return true;
    }

    private static void start(ServerLevel level, Mechanism mechanism, Live live) {
        int id = mechanism.id();
        var result = Moves.start(level, mechanism, mechanism.state().wish(), (there, groups, at, through) -> arrived(there, id, groups, at, through));
        if (result.ok()) {
            live.moving = true;
            if (mechanism.lift()) Lifts.left(level, mechanism);
            Signals.refresh(level);
            return;
        }
        if (result.problem().equals("unloaded")) {
            live.later = level.getGameTime() + 20;
            return;
        }
        giveUp(level, mechanism, live, result);
    }

    private static void giveUp(ServerLevel level, Mechanism mechanism, Live live, Moves.Result why) {
        if (live.asker != null && level.getServer().getPlayerList().getPlayer(live.asker) instanceof ServerPlayer asker) asker.sendOverlayMessage(why.message());
        live.asker = null;
        if (live.patient && !why.problem().equals("empty")) live.later = level.getGameTime() + 20;
        else store(level).put(mechanism.with(mechanism.state().wishing(mechanism.state().at())));
    }

    private static Mechanism settled(Mechanism mechanism, List<Group> groups, int at) {
        var out = new ArrayList<BlockPos>();
        boolean kept = false;
        if (at != 0 && !mechanism.lift()) for (Group group : groups) for (Cells.Cell cell : group.cells().all) {
            if (cell.hidden(at)) kept = true;
            else out.add(cell.pos());
        }
        return mechanism.with(new Mechanism.State(at, mechanism.state().wish(), mechanism.state().held(), out, kept));
    }

    private static void arrived(ServerLevel level, int id, List<Group> groups, int at, boolean through) {
        var live = live(id);
        live.moving = false;
        live.idle = 0;
        Mechanism mechanism = store(level).get(id);
        if (mechanism == null) return;
        mechanism = settled(mechanism, groups, at);
        store(level).put(mechanism);
        if (!through) giveUp(level, mechanism, live, new Moves.Result("squeezed", null));
        else {
            if (live.asker != null && level.getServer().getPlayerList().getPlayer(live.asker) instanceof ServerPlayer asker && mechanism.open() && live.knocked != 0 && mechanism.plan().kind() == Kind.SECRET)
                Guide.grant(asker, "ch9/secret");
            live.knocked = 0;
        }
        if (mechanism.lift()) Lifts.arrived(level, mechanism);
        Signals.refresh(level);
    }

    /** After a crash: the journal knows better than the last save where a mechanism is, and may even be the only one to know it. */
    static void recovered(ServerLevel level, Mechanism mechanism, List<Group> groups, int at) {
        Mechanism known = store(level).get(mechanism.id());
        mechanism = settled(known == null ? mechanism : known, groups, at);
        store(level).put(mechanism.with(mechanism.state().wishing(at)));
    }

    // --- triggers

    private static void triggers(ServerLevel level, Mechanism mechanism, Live live) {
        var triggers = mechanism.triggers();
        long time = level.getGameTime() + mechanism.id();
        boolean before = holding(live);
        boolean known = live.near != null;
        if (live.near == null || time % 5 == 0) live.near = triggers.near() > 0 && !mechanism.lift() && somebodyNear(level, mechanism);
        // Large ones are looked at less often.
        int size = mechanism.frame().size(Direction.Axis.X) * mechanism.frame().size(Direction.Axis.Y) * mechanism.frame().size(Direction.Axis.Z);
        if (live.powered == null || time % Math.max(2, size / 256) == 0) live.powered = triggers.redstone() && Signals.reach(level, mechanism);
        live.day = triggers.clock() != Triggers.Clock.NONE && !mechanism.lift() && level.isBrightOutside() == (triggers.clock() == Triggers.Clock.DAY);
        boolean now = holding(live);
        if (!known) {
            // The first look only opens: whoever stands there when the world is loaded should not have to come again.
            if (now && !mechanism.lift() && !mechanism.wantsOpen()) go(level, mechanism, mechanism.place(true), null, true);
            return;
        }
        if (now == before) return;
        if (mechanism.lift()) {
            if (now) Lifts.next(level, mechanism, null);
        } else if (now) go(level, mechanism, mechanism.place(true), null, true);
        else if (mechanism.plan().close() == 0 && !mechanism.state().held()) go(level, mechanism, mechanism.place(false), null, true);
        live.idle = 0;
    }

    private static boolean holding(Live live) { return live.near == Boolean.TRUE || live.powered == Boolean.TRUE || live.day == Boolean.TRUE; }

    private static void close(ServerLevel level, Mechanism mechanism, Live live) {
        if (!mechanism.open() || mechanism.plan().close() == 0 || mechanism.state().held() || holding(live)) {
            live.idle = 0;
            return;
        }
        if (++live.idle < mechanism.plan().close() * 20) return;
        // Whoever stands in the door is waited for.
        if (level.getEntitiesOfClass(LivingEntity.class, (mechanism.stairs() ? box(mechanism.now()) : box(mechanism)).inflate(0.4, 0, 0.4), entity -> !entity.isSpectator()).isEmpty()) go(level, mechanism, mechanism.place(false), null, true);
        else live.idle -= 10;
    }

    private static AABB box(Mechanism mechanism) { return box(mechanism.frame()); }
    private static AABB box(Frame frame) { return AABB.encapsulatingFullBlocks(frame.min(), frame.max()); }

    private static boolean somebodyNear(ServerLevel level, Mechanism mechanism) {
        int far = mechanism.triggers().near();
        var box = box(mechanism);
        return !level.getEntitiesOfClass(LivingEntity.class, box.inflate(far), entity -> entity.isAlive() && !entity.isSpectator() && box.distanceToSqr(entity.position()) <= far * far && switch (mechanism.triggers().who()) {
            case PLAYERS -> entity instanceof Player;
            case OWNER -> entity.getUUID().equals(mechanism.owner());
            case ALL -> true;
        }).isEmpty();
    }

    /** Whether knocking on this block may set something going; the client asks as well. */
    public static boolean knockable(Mechanism mechanism, BlockPos pos) {
        var triggers = mechanism.triggers();
        return triggers.knock() > 0 && !mechanism.lift() && (triggers.knockAt().isPresent() ? triggers.knockAt().get().equals(pos) : covers(mechanism, pos));
    }

    /** Somebody hits a block. Sneaking, they break it as always. */
    static InteractionResult knock(Player player, Level world, BlockPos pos) {
        if (!(world instanceof ServerLevel level) || player.isSpectator() || player.isSecondaryUseActive()) return InteractionResult.PASS;
        InteractionResult result = InteractionResult.PASS;
        for (Mechanism mechanism : store(level).in(level.dimension())) {
            if (!knockable(mechanism, pos)) continue;
            result = InteractionResult.SUCCESS;
            var live = live(mechanism.id());
            long time = level.getGameTime();
            // Holding the button down is one knock.
            if (live.moving || time - live.knocked < 4) {
                live.knocked = time;
                continue;
            }
            live.knocks = time - live.knocked > 30 ? 1 : live.knocks + 1;
            live.knocked = time;
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.WOODEN_DOOR_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 0.4f, 1.6f);
            if (live.knocks < mechanism.triggers().knock()) continue;
            live.knocks = 0;
            toggle(level, mechanism.id(), player instanceof ServerPlayer server ? server : null);
        }
        return result;
    }

    public static Component name(Mechanism mechanism) {
        return mechanism.plan().name().isEmpty() ? Component.translatable("mechanism.unnamed", Component.translatable(mechanism.plan().kind().key()), mechanism.id()) : Component.literal(mechanism.plan().name());
    }
}
