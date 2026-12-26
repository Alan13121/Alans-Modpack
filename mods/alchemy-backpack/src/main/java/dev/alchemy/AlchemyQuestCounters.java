package dev.alchemy;

import dev.alan.guide.api.QuestCounterPlugin;
import net.minecraft.server.level.ServerPlayer;

/** Running totals for the quest book; only loaded when it is installed. */
public final class AlchemyQuestCounters implements QuestCounterPlugin {
    @Override public void register(Registry registry) {
        registry.add("ch2/scholar", player -> new Count(mostLearned(player), BagMenu.SCHOLAR));
    }

    /** Every backpack learns for itself, so the one that knows the most counts. */
    private static int mostLearned(ServerPlayer player) {
        int most = 0;
        for (var stack : player.getInventory()) {
            BagData data = stack.get(AlchemyMod.DATA);
            if (data != null) most = Math.max(most, data.learned().size());
        }
        return most;
    }
}
