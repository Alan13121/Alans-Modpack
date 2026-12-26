package dev.alan.guide.api;

import java.util.function.Function;
import net.minecraft.server.level.ServerPlayer;

/**
 * Lets another mod show running totals in the quest book, such as 12 of 30 forms. Implement it, name the class under the
 * "guide" entrypoint of fabric.mod.json and only compile against this mod: without the quest book the class is never loaded.
 * A total is only shown; whether the quest is done is still up to its advancement.
 */
public interface QuestCounterPlugin {
    void register(Registry registry);

    interface Registry {
        /**
         * @param quest   path of the quest, such as "ch5/ten_forms"; its label is in COUNTERS of scripts/guide_quest_map.py
         * @param counter runs on the server a few times a second for every player who has not finished the quest, so keep it cheap
         */
        void add(String quest, Function<ServerPlayer, Count> counter);
    }

    record Count(int value, int goal) {
        public Count {
            goal = Math.max(1, goal);
            value = Math.clamp(value, 0, goal);
        }
    }
}
