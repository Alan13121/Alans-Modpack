package dev.alan.atlas;

import dev.alan.guide.api.QuestCounterPlugin;

/** Tells the quest book how many kinds of places somebody has found. */
public final class AtlasQuestCounters implements QuestCounterPlugin {
    @Override public void register(Registry registry) { registry.add("ch8/five_places", player -> new Count(Explorer.kinds(player), Explorer.QUEST_KINDS)); }
}
