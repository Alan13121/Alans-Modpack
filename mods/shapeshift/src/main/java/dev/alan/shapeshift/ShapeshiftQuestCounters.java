package dev.alan.shapeshift;

import dev.alan.guide.api.QuestCounterPlugin;
import dev.alan.shapeshift.api.FormsApi;

/** Running totals for the quest book; only loaded when it is installed. */
public final class ShapeshiftQuestCounters implements QuestCounterPlugin {
    @Override public void register(Registry registry) {
        registry.add("ch5/ten_forms", player -> new Count(FormsApi.unlockedCount(player), 10));
        registry.add("ch5/thirty_forms", player -> new Count(FormsApi.unlockedCount(player), 30));
        registry.add("ch5/all_forms", player -> new Count(FormsApi.unlockedCount(player), FormsApi.collectable().size()));
    }
}
