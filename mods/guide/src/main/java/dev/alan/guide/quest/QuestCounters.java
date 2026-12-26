package dev.alan.guide.quest;

import dev.alan.guide.GuideMod;
import dev.alan.guide.api.QuestCounterPlugin;
import dev.alan.guide.api.QuestCounterPlugin.Count;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/** The running totals other mods provide through the "guide" entrypoint. */
public final class QuestCounters {
    private static @Nullable Map<String, Function<ServerPlayer, Count>> counters;

    private QuestCounters() {}

    /** The quests somebody counts for; asked for the first time once every mod is up. */
    static synchronized Map<String, Function<ServerPlayer, Count>> all() {
        if (counters == null) {
            var found = new HashMap<String, Function<ServerPlayer, Count>>();
            for (var plugin : FabricLoader.getInstance().getEntrypointContainers("guide", QuestCounterPlugin.class)) {
                try {
                    plugin.getEntrypoint().register((id, counter) -> {
                        var quest = QuestBook.get().quest(id);
                        if (quest == null || !quest.counted()) GuideMod.LOG.error("{} counts for {}, which shows no total", plugin.getProvider().getMetadata().getId(), id);
                        else found.put(id, counter);
                    });
                } catch (RuntimeException | LinkageError e) {
                    GuideMod.LOG.error("No quest totals from {}", plugin.getProvider().getMetadata().getId(), e);
                }
            }
            counters = found;
        }
        return counters;
    }

    static @Nullable Count count(ServerPlayer player, String quest) {
        var counter = all().get(quest);
        return counter == null ? null : counter.apply(player);
    }
}
