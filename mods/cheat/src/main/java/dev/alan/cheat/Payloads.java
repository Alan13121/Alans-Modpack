package dev.alan.cheat;

import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** What client and server say to each other about the menu. The client only ever names entries, never commands. */
public final class Payloads {
    /** No row has more groups of options than this. */
    static final int MAX_GROUPS = 16;

    private Payloads() {}

    /** Client → server: the key was pressed. */
    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(CheatMod.id("request"));
        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.unit(new Request());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client → server: a button was pressed. @param options what was picked in every group of the row, by group */
    public record Run(String tab, String row, String choice, Map<String, String> options) implements CustomPacketPayload {
        public static final Type<Run> TYPE = new Type<>(CheatMod.id("run"));
        public static final StreamCodec<ByteBuf, Run> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Run::tab,
            ByteBufCodecs.STRING_UTF8, Run::row, ByteBufCodecs.STRING_UTF8, Run::choice,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8, MAX_GROUPS), Run::options, Run::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record ChoiceView(String id, String name) {
        static final StreamCodec<ByteBuf, ChoiceView> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ChoiceView::id,
            ByteBufCodecs.STRING_UTF8, ChoiceView::name, ChoiceView::new);
    }

    public record GroupView(String id, List<ChoiceView> choices) {
        static final StreamCodec<ByteBuf, GroupView> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, GroupView::id,
            ChoiceView.CODEC.apply(ByteBufCodecs.list()), GroupView::choices, GroupView::new);
    }

    public record RowView(String id, String icon, List<GroupView> options, List<ChoiceView> choices) {
        static final StreamCodec<ByteBuf, RowView> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, RowView::id,
            ByteBufCodecs.STRING_UTF8, RowView::icon, GroupView.CODEC.apply(ByteBufCodecs.list()), RowView::options, ChoiceView.CODEC.apply(ByteBufCodecs.list()), RowView::choices, RowView::new);
    }

    public record TabView(String id, String icon, List<RowView> rows) {
        static final StreamCodec<ByteBuf, TabView> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, TabView::id,
            ByteBufCodecs.STRING_UTF8, TabView::icon, RowView.CODEC.apply(ByteBufCodecs.list()), TabView::rows, TabView::new);
    }

    /** Server → client: open the menu with these entries. */
    public record Open(List<TabView> tabs) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(CheatMod.id("open"));
        public static final StreamCodec<ByteBuf, Open> CODEC = TabView.CODEC.apply(ByteBufCodecs.list()).map(Open::new, Open::tabs);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        static Open current() {
            return new Open(Cheats.tabs().entrySet().stream().map(e -> new TabView(e.getKey(), e.getValue().icon(), e.getValue().rows().stream()
                .map(row -> new RowView(row.id(), row.icon(),
                    row.options().stream().map(g -> new GroupView(g.id(), g.choices().stream().map(o -> new ChoiceView(o.id(), o.nameKey())).toList())).toList(),
                    row.buttons().stream().map(c -> new ChoiceView(c.id(), c.nameKey())).toList())).toList())).toList());
        }
    }
}
