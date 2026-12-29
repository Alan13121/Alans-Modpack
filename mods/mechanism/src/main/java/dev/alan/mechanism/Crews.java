package dev.alan.mechanism;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/**
 * Puppets that do the same work in the same place. Each has a share that it does first, and nobody touches what another one is busy with.
 * Whoever has not been heard of for a while no longer counts, so that the others go on with what they were doing.
 */
final class Crews {
    /** Ticks without a sign of life until a puppet is not counted any more. */
    private static final int GONE = 40;
    private static final int MANY = 10;

    /** The block that somebody stands on. */
    record Ground(BlockPos pos) {}

    /** A tree that is only half cut, for whoever comes next. */
    record Half(Block wood, List<BlockPos> logs, List<BlockPos> leaves) {}

    static final class Crew {
        private final Object about;
        private final List<Puppet> members = new ArrayList<>();
        private int changes;
        final List<Half> halves = new ArrayList<>();

        private Crew(Object about) { this.about = about; }

        int size() { return members.size(); }
        int seat(Puppet puppet) { return members.indexOf(puppet); }
        /** Another number whenever the shares have changed. */
        int changes() { return changes; }
        /** Somebody else in it. */
        @Nullable Puppet other(Puppet puppet) {
            for (Puppet member : members) if (member != puppet) return member;
            return null;
        }
        List<Puppet> members() { return members; }
    }

    private static final class Seat {
        private Crew crew;
        private long seen;
        private List<Object> claims = List.of();
    }

    private static final class Desk {
        private final Map<Object, Crew> crews = new HashMap<>();
        private final Map<Puppet, Seat> seats = new HashMap<>();
        private final Map<Object, Puppet> claims = new HashMap<>();
        private long time = -1;
    }

    private static final Map<ServerLevel, Desk> DESKS = new WeakHashMap<>();

    private Crews() {}

    static void clear() { DESKS.clear(); }

    private static Desk desk(ServerLevel level) {
        var desk = DESKS.computeIfAbsent(level, l -> new Desk());
        long now = level.getGameTime();
        if (desk.time == now) return desk;
        desk.time = now;
        List<Puppet> gone = null;
        for (var seat : desk.seats.entrySet()) if (seat.getKey().isRemoved() || now - seat.getValue().seen > GONE) (gone == null ? gone = new ArrayList<>() : gone).add(seat.getKey());
        if (gone != null) for (Puppet puppet : gone) leave(desk, puppet);
        return desk;
    }

    /** To be called in every tick in which it works. @param about what those have in common who work together */
    static Crew join(ServerLevel level, Object about, Puppet puppet) {
        var desk = desk(level);
        Seat seat = desk.seats.computeIfAbsent(puppet, p -> new Seat());
        seat.seen = desk.time;
        if (seat.crew != null && seat.crew.about.equals(about)) return seat.crew;
        leave(desk, puppet);
        desk.seats.put(puppet, seat);
        seat.claims = List.of();
        seat.crew = desk.crews.computeIfAbsent(about, Crew::new);
        seat.crew.members.add(puppet);
        seat.crew.changes++;
        return seat.crew;
    }

    /** Now and then: whoever has ten puppets busy at once. */
    static void tick(ServerLevel level) {
        if (level.getGameTime() % 100 != 0) return;
        var desk = DESKS.get(level);
        if (desk == null || desk.seats.size() < MANY) return;
        var busy = new HashMap<UUID, Integer>();
        for (Puppet puppet : desk.seats.keySet()) {
            Work work = puppet.work();
            if (work != null && !work.done() && work.trouble() == Trouble.NONE && puppet.owner() != null && busy.merge(puppet.owner(), 1, Integer::sum) == MANY) puppet.praise("ch9/ten_at_once");
        }
    }

    static void leave(ServerLevel level, Puppet puppet) { leave(desk(level), puppet); }

    private static void leave(Desk desk, Puppet puppet) {
        Seat seat = desk.seats.remove(puppet);
        if (seat == null) return;
        for (Object claim : seat.claims) desk.claims.remove(claim, puppet);
        if (seat.crew == null) return;
        // The last one takes the empty place, so that the others keep theirs.
        var members = seat.crew.members;
        int place = members.indexOf(puppet);
        Puppet last = members.removeLast();
        if (last != puppet) members.set(place, last);
        seat.crew.changes++;
        if (members.isEmpty()) desk.crews.remove(seat.crew.about);
    }

    /** From now on it is busy with these, and no longer with what it had before. */
    static void claim(ServerLevel level, Puppet puppet, Collection<?> things) {
        var desk = desk(level);
        Seat seat = desk.seats.get(puppet);
        if (seat == null) return;
        for (Object claim : seat.claims) desk.claims.remove(claim, puppet);
        if (things.isEmpty()) {
            seat.claims = List.of();
            return;
        }
        var mine = new ArrayList<Object>(things.size());
        for (Object thing : things) if (desk.claims.putIfAbsent(thing, puppet) == null) mine.add(thing);
        seat.claims = mine;
    }

    /** Whether somebody else is busy with it. */
    static boolean taken(ServerLevel level, Puppet puppet, Object thing) {
        Puppet holder = desk(level).claims.get(thing);
        return holder != null && holder != puppet;
    }
}
