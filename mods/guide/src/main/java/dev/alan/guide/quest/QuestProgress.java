package dev.alan.guide.quest;

import dev.alan.guide.quest.QuestBook.Page;
import dev.alan.guide.quest.QuestBook.Quest;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.List;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

/** How far one player is, one entry per quest in the order of {@link QuestBook#quests()}. Immutable; all the rules of the book live here. */
public record QuestProgress(List<Entry> entries) {
    /**
     * @param steps how many of the quest's steps are met
     * @param count the running total of an unfinished quest, out of {@code goal}; a goal of 0 means nobody counts
     */
    public record Entry(boolean done, boolean claimed, int steps, int count, int goal) {
        public static final Entry NONE = new Entry(false, false, 0);
        public Entry(boolean done, boolean claimed, int steps) { this(done, claimed, steps, 0, 0); }
        public boolean counted() { return goal > 0; }

        /** One byte for most quests: three flags and the steps; the total and its goal only follow when there are any. */
        static final StreamCodec<ByteBuf, Entry> CODEC = StreamCodec.of((buffer, e) -> {
            VarInt.write(buffer, (e.done ? 1 : 0) | (e.claimed ? 2 : 0) | (e.counted() ? 4 : 0) | e.steps << 3);
            if (!e.counted()) return;
            VarInt.write(buffer, e.count);
            VarInt.write(buffer, e.goal);
        }, buffer -> {
            int bits = VarInt.read(buffer);
            boolean counted = (bits & 4) != 0;
            return new Entry((bits & 1) != 0, (bits & 2) != 0, bits >>> 3, counted ? VarInt.read(buffer) : 0, counted ? VarInt.read(buffer) : 0);
        });
    }

    public enum State { LOCKED, OPEN, CLAIMABLE, DONE }

    public static final QuestProgress EMPTY = new QuestProgress(Collections.nCopies(QuestBook.get().quests().size(), Entry.NONE));
    public static final StreamCodec<ByteBuf, QuestProgress> CODEC = Entry.CODEC.apply(ByteBufCodecs.list()).map(QuestProgress::new, QuestProgress::entries);

    public QuestProgress {
        entries = List.copyOf(entries);
    }

    /** The other side may run another version of the mod: what it does not mention has not been started. */
    public Entry of(Quest quest) {
        int i = QuestBook.get().indexOf(quest.id());
        return i >= 0 && i < entries.size() ? entries.get(i) : Entry.NONE;
    }

    /** LOCKED is only a hint about the order: the quest can still be done, and then counts as such. */
    public State state(Quest quest) {
        Entry entry = of(quest);
        if (entry.done) return entry.claimed ? State.DONE : State.CLAIMABLE;
        Quest parent = QuestBook.get().quest(quest.parent());
        return parent == null || of(parent).done ? State.OPEN : State.LOCKED;
    }

    /** The first stage with a main quest left to do, or the number of stages when there is none. */
    public int stage(Page page) {
        int stage = page.stages();
        for (Quest quest : QuestBook.get().quests(page)) if (!quest.side() && !of(quest).done) stage = Math.min(stage, quest.stage());
        return stage;
    }

    public int done(Page page) {
        return (int) QuestBook.get().quests(page).stream().filter(q -> of(q).done).count();
    }

    public boolean claimable(Page page) {
        return QuestBook.get().quests(page).stream().anyMatch(q -> state(q) == State.CLAIMABLE);
    }

    public boolean anyClaimable() {
        return QuestBook.get().quests().stream().anyMatch(q -> state(q) == State.CLAIMABLE);
    }

    /** What to do next on a page: main quests before side quests, early stages first. Null when nothing is open. */
    public @Nullable Quest next(Page page) {
        Quest best = null;
        for (Quest quest : QuestBook.get().quests(page)) {
            if (state(quest) != State.OPEN) continue;
            if (best == null || best.side() && !quest.side()) best = quest;   // the list is already in order of stage and row
        }
        return best;
    }
}
